package it.gilberto.filedepot.user;

import it.gilberto.filedepot.config.RootAccountProperties;
import it.gilberto.filedepot.storage.FileStorageService;
import it.gilberto.filedepot.storage.StorageException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class AppUserService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9._-]{3,80}");
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final RootAccountProperties rootAccount;
    private final FileStorageService fileStorageService;

    public AppUserService(AppUserRepository repository,
                          PasswordEncoder passwordEncoder,
                          RootAccountProperties rootAccount,
                          FileStorageService fileStorageService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.rootAccount = rootAccount;
        this.fileStorageService = fileStorageService;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return repository.findAll().stream()
                .sorted((left, right) -> left.getUsername().compareToIgnoreCase(right.getUsername()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public UserResponse create(UserRequest request) {
        var username = normalizeUsername(request.username());
        validatePassword(request.password(), true);
        ensureAvailable(username, null);

        var user = new AppUser(username, passwordEncoder.encode(request.password()));
        return toResponse(repository.saveAndFlush(user));
    }

    @Transactional
    public UserResponse update(long id, UserRequest request) {
        var user = find(id);
        var username = normalizeUsername(request.username());
        ensureAvailable(username, id);

        if (!user.getUsername().equals(username)) {
            fileStorageService.renameOwner(user.getUsername(), username);
            user.setUsername(username);
        }
        if (request.password() != null && !request.password().isBlank()) {
            validatePassword(request.password(), false);
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }

        return toResponse(repository.saveAndFlush(user));
    }

    @Transactional
    public UserResponse updatePassword(long id, UserPasswordRequest request) {
        var user = find(id);
        validatePassword(request.password(), true);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        return toResponse(repository.saveAndFlush(user));
    }

    @Transactional
    public void delete(long id) {
        var user = find(id);
        fileStorageService.deleteAllOwnedBy(user.getUsername());
        repository.delete(user);
    }

    private AppUser find(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new StorageException(HttpStatus.NOT_FOUND, "Utente non trovato"));
    }

    private String normalizeUsername(String value) {
        if (value == null) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "Lo user ID è obbligatorio");
        }
        var username = value.strip();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new StorageException(HttpStatus.BAD_REQUEST,
                    "Lo user ID deve contenere da 3 a 80 caratteri tra lettere, numeri, punto, trattino e underscore");
        }
        if (rootAccount.username().equalsIgnoreCase(username)) {
            throw new StorageException(HttpStatus.CONFLICT, "Lo user ID è riservato all'account root");
        }
        return username;
    }

    private void validatePassword(String password, boolean required) {
        if ((password == null || password.isBlank()) && !required) {
            return;
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new StorageException(HttpStatus.BAD_REQUEST,
                    "La password deve contenere almeno %d caratteri".formatted(MIN_PASSWORD_LENGTH));
        }
    }

    private void ensureAvailable(String username, Long currentId) {
        repository.findByUsernameIgnoreCase(username).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new StorageException(HttpStatus.CONFLICT, "Esiste già un utente con questo user ID");
            }
        });
    }

    private UserResponse toResponse(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getTimestamp());
    }
}
