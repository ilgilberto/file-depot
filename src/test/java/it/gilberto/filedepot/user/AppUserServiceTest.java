package it.gilberto.filedepot.user;

import it.gilberto.filedepot.config.RootAccountProperties;
import it.gilberto.filedepot.storage.FileStorageService;
import it.gilberto.filedepot.storage.StorageException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppUserServiceTest {

    private final AppUserRepository repository = mock(AppUserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final FileStorageService fileStorageService = mock(FileStorageService.class);
    private final AppUserService service = new AppUserService(
            repository,
            passwordEncoder,
            new RootAccountProperties("root", "$2a$12$hash"),
            fileStorageService
    );

    @Test
    void createsUserWithEncodedPassword() {
        when(repository.findByUsernameIgnoreCase("mario")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Password1")).thenReturn("encoded");
        when(repository.saveAndFlush(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(new UserRequest("mario", "Password1"));

        verify(passwordEncoder).encode("Password1");
        verify(repository).saveAndFlush(any(AppUser.class));
    }

    @Test
    void updatesOwnerAndKeepsPasswordWhenBlank() {
        var user = new AppUser("mario", "old-hash");
        when(repository.findById(7L)).thenReturn(Optional.of(user));
        when(repository.findByUsernameIgnoreCase("luigi")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(user)).thenReturn(user);

        service.update(7L, new UserRequest("luigi", ""));

        verify(fileStorageService).renameOwner("mario", "luigi");
        verify(passwordEncoder, never()).encode(any(CharSequence.class));
    }

    @Test
    void deletingUserDeletesOwnedContent() {
        var user = new AppUser("mario", "hash");
        when(repository.findById(7L)).thenReturn(Optional.of(user));

        service.delete(7L);

        verify(fileStorageService).deleteAllOwnedBy("mario");
        verify(repository).delete(user);
    }

    @Test
    void rejectsReservedRootUsername() {
        assertThatThrownBy(() -> service.create(new UserRequest("ROOT", "Password1")))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining("root");
    }
}
