package it.gilberto.filedepot.storage;

import it.gilberto.filedepot.config.StorageProperties;
import it.gilberto.filedepot.security.DepotPrincipal;
import jakarta.annotation.PostConstruct;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FileStorageService {

    private final FileEntryRepository repository;
    private final EntryPositionRepository positionRepository;
    private final Path storageRoot;
    private final Path objectRoot;

    public FileStorageService(FileEntryRepository repository,
                              EntryPositionRepository positionRepository,
                              StorageProperties properties) {
        this.repository = repository;
        this.positionRepository = positionRepository;
        this.storageRoot = properties.root().toAbsolutePath().normalize();
        this.objectRoot = storageRoot.resolve("objects");
    }

    @PostConstruct
    void initializeStorage() {
        try {
            Files.createDirectories(objectRoot);
        } catch (IOException exception) {
            throw new IllegalStateException("Impossibile inizializzare lo storage " + storageRoot, exception);
        }
    }

    @Transactional(readOnly = true)
    public List<FileEntryResponse> list(DepotPrincipal principal, UUID parentId) {
        validateParent(principal, parentId);
        var entries = principal.root()
                ? listForRoot(parentId)
                : listForUser(parentId, principal.username());
        return orderedResponses(entries, principal.root() && parentId == null);
    }

    @Transactional(readOnly = true)
    public List<BreadcrumbResponse> breadcrumbs(DepotPrincipal principal, UUID folderId) {
        if (folderId == null) {
            return List.of();
        }

        var result = new ArrayList<BreadcrumbResponse>();
        var currentId = folderId;
        while (currentId != null) {
            var entry = findAccessible(principal, currentId);
            if (!entry.isDirectory()) {
                throw new StorageException(HttpStatus.BAD_REQUEST, "Il percorso contiene un elemento che non è una cartella");
            }
            result.add(new BreadcrumbResponse(entry.getId(), entry.getName()));
            currentId = entry.getParentId();
        }
        Collections.reverse(result);
        return List.copyOf(result);
    }

    @Transactional
    public FileEntryResponse createDirectory(DepotPrincipal principal, FolderCreateRequest request) {
        var name = EntryNameValidator.normalize(request.name());
        var owner = ownerForNewEntry(principal, request.parentId());
        verifyUniqueName(owner, request.parentId(), name, null);

        var entry = repository.save(FileEntry.directory(request.parentId(), owner, name));
        var position = positionRepository.save(new EntryPosition(
                entry.getId(), request.parentId(), owner, nextPosition(owner, request.parentId())));
        return toResponse(entry, position.getPositionIndex());
    }

    @Transactional
    public FileEntryResponse upload(DepotPrincipal principal, UUID parentId, MultipartFile multipartFile) {
        if (multipartFile == null || multipartFile.isEmpty()) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "Selezionare un file non vuoto");
        }

        var name = EntryNameValidator.normalize(Objects.requireNonNullElse(multipartFile.getOriginalFilename(), "file"));
        var owner = ownerForNewEntry(principal, parentId);
        verifyUniqueName(owner, parentId, name, null);

        var storageKey = UUID.randomUUID().toString();
        var destination = safeObjectPath(storageKey);
        try {
            Files.copy(multipartFile.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);
            var entry = repository.save(FileEntry.file(
                    parentId,
                    owner,
                    name,
                    storageKey,
                    Objects.requireNonNullElse(multipartFile.getContentType(), "application/octet-stream"),
                    multipartFile.getSize()
            ));
            var position = positionRepository.save(new EntryPosition(
                    entry.getId(), parentId, owner, nextPosition(owner, parentId)));
            return toResponse(entry, position.getPositionIndex());
        } catch (IOException exception) {
            deleteQuietly(destination);
            throw new StorageException(HttpStatus.INTERNAL_SERVER_ERROR, "Upload del file non riuscito", exception);
        } catch (RuntimeException exception) {
            deleteQuietly(destination);
            throw exception;
        }
    }

    @Transactional
    public FileEntryResponse rename(DepotPrincipal principal, UUID entryId, RenameRequest request) {
        var entry = findAccessible(principal, entryId);
        var newName = EntryNameValidator.normalize(request.name());
        verifyUniqueName(entry.getOwnerUsername(), entry.getParentId(), newName, entry.getId());
        entry.rename(newName);
        return toResponse(entry, positionOf(entry.getId()));
    }

    @Transactional
    public void delete(DepotPrincipal principal, UUID entryId) {
        deleteRecursively(findAccessible(principal, entryId));
    }

    @Transactional(readOnly = true)
    public DownloadFile download(DepotPrincipal principal, UUID entryId) {
        var entry = findAccessible(principal, entryId);
        if (entry.isDirectory()) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "Una cartella non può essere scaricata come file");
        }

        var path = safeObjectPath(entry.getStorageKey());
        if (!Files.isRegularFile(path)) {
            throw new StorageException(HttpStatus.NOT_FOUND, "Contenuto fisico del file non trovato");
        }
        return new DownloadFile(path, entry.getName(), entry.getContentType(), entry.getSizeBytes());
    }

    @Transactional
    public FileEntryResponse move(DepotPrincipal principal, UUID entryId, MoveEntryRequest request) {
        var entry = findAccessible(principal, entryId);
        var destinationParentId = request.destinationParentId();

        if (Objects.equals(entry.getParentId(), destinationParentId)) {
            return toResponse(entry, positionOf(entry.getId()));
        }

        var destinationOwner = validateMoveDestination(principal, entry, destinationParentId);
        verifyUniqueName(destinationOwner, destinationParentId, entry.getName(), entry.getId());

        var destinationPosition = nextPosition(destinationOwner, destinationParentId);
        entry.moveTo(destinationParentId);

        var position = positionRepository.findById(entry.getId())
                .orElseGet(() -> new EntryPosition(
                        entry.getId(), destinationParentId, entry.getOwnerUsername(), destinationPosition));
        position.moveTo(destinationParentId, destinationPosition);
        positionRepository.save(position);

        return toResponse(entry, destinationPosition);
    }

    @Transactional
    public void reorder(DepotPrincipal principal, ReorderRequest request) {
        var ids = request.entryIds() == null ? List.<UUID>of() : request.entryIds();
        if (ids.isEmpty()) {
            return;
        }

        var entries = ids.stream().map(id -> findAccessible(principal, id)).toList();
        if (entries.stream().anyMatch(entry -> !Objects.equals(entry.getParentId(), request.parentId()))) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "Gli elementi da riordinare non appartengono alla cartella corrente");
        }
        if (entries.stream().map(FileEntry::getId).distinct().count() != entries.size()) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "La richiesta di riordinamento contiene duplicati");
        }

        var expectedIds = (principal.root() ? listForRoot(request.parentId()) : listForUser(request.parentId(), principal.username()))
                .stream().map(FileEntry::getId).collect(Collectors.toSet());
        if (!expectedIds.equals(ids.stream().collect(Collectors.toSet()))) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "La richiesta deve contenere tutti gli elementi della cartella corrente");
        }

        var countersByOwner = new LinkedHashMap<String, Integer>();
        for (var entry : entries) {
            var next = countersByOwner.getOrDefault(entry.getOwnerUsername(), 0);
            var position = positionRepository.findById(entry.getId())
                    .orElseGet(() -> new EntryPosition(entry.getId(), entry.getParentId(), entry.getOwnerUsername(), next));
            position.setPositionIndex(next);
            positionRepository.save(position);
            countersByOwner.put(entry.getOwnerUsername(), next + 1);
        }
    }

    @Transactional
    public void renameOwner(String oldUsername, String newUsername) {
        repository.renameOwner(oldUsername, newUsername);
        positionRepository.renameOwner(oldUsername, newUsername);
    }

    @Transactional
    public void deleteAllOwnedBy(String username) {
        var entries = repository.findByOwnerUsername(username);
        entries.stream()
                .filter(entry -> entry.getKind() == EntryKind.FILE)
                .map(FileEntry::getStorageKey)
                .filter(Objects::nonNull)
                .map(this::safeObjectPath)
                .forEach(this::deleteQuietly);
        positionRepository.deleteByOwner(username);
        repository.deleteAllInBatch(entries);
    }

    private void deleteRecursively(FileEntry entry) {
        if (entry.isDirectory()) {
            repository.findByParentId(entry.getId()).forEach(this::deleteRecursively);
        } else {
            deletePhysicalFile(entry);
        }
        positionRepository.deleteById(entry.getId());
        repository.delete(entry);
    }

    private void deletePhysicalFile(FileEntry entry) {
        try {
            Files.deleteIfExists(safeObjectPath(entry.getStorageKey()));
        } catch (IOException exception) {
            throw new StorageException(HttpStatus.INTERNAL_SERVER_ERROR, "Impossibile eliminare il file fisico", exception);
        }
    }

    private void validateParent(DepotPrincipal principal, UUID parentId) {
        if (parentId == null) {
            return;
        }
        var parent = findAccessible(principal, parentId);
        if (!parent.isDirectory()) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "La destinazione non è una cartella");
        }
    }

    private String validateMoveDestination(DepotPrincipal principal, FileEntry entry, UUID destinationParentId) {
        if (destinationParentId == null) {
            return entry.getOwnerUsername();
        }
        if (entry.getId().equals(destinationParentId)) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "Una cartella non può essere spostata dentro sé stessa");
        }

        var destination = findAccessible(principal, destinationParentId);
        if (!destination.isDirectory()) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "La destinazione non è una cartella");
        }
        if (!entry.getOwnerUsername().equalsIgnoreCase(destination.getOwnerUsername())) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "Non è possibile spostare elementi tra utenti diversi");
        }
        if (entry.isDirectory()) {
            verifyDestinationIsNotDescendant(entry.getId(), destination);
        }
        return destination.getOwnerUsername();
    }

    private void verifyDestinationIsNotDescendant(UUID movingDirectoryId, FileEntry destination) {
        var current = destination;
        while (current != null) {
            if (current.getId().equals(movingDirectoryId)) {
                throw new StorageException(HttpStatus.BAD_REQUEST,
                        "Una cartella non può essere spostata dentro una propria sottocartella");
            }
            current = current.getParentId() == null
                    ? null
                    : repository.findById(current.getParentId()).orElse(null);
        }
    }

    private String ownerForNewEntry(DepotPrincipal principal, UUID parentId) {
        if (parentId == null) {
            return principal.username();
        }
        var parent = findAccessible(principal, parentId);
        if (!parent.isDirectory()) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "La destinazione non è una cartella");
        }
        return parent.getOwnerUsername();
    }

    private FileEntry findAccessible(DepotPrincipal principal, UUID id) {
        var entry = repository.findById(id)
                .orElseThrow(() -> new StorageException(HttpStatus.NOT_FOUND, "Elemento non trovato"));
        if (!principal.root() && !entry.getOwnerUsername().equalsIgnoreCase(principal.username())) {
            throw new StorageException(HttpStatus.FORBIDDEN, "Elemento non accessibile");
        }
        return entry;
    }

    private List<FileEntry> listForRoot(UUID parentId) {
        return parentId == null ? repository.findByParentIdIsNull() : repository.findByParentId(parentId);
    }

    private List<FileEntry> listForUser(UUID parentId, String username) {
        return parentId == null
                ? repository.findByParentIdIsNullAndOwnerUsername(username)
                : repository.findByParentIdAndOwnerUsername(parentId, username);
    }

    private int nextPosition(String owner, UUID parentId) {
        var positions = parentId == null
                ? positionRepository.findByParentIdIsNullAndOwnerUsername(owner)
                : positionRepository.findByParentIdAndOwnerUsername(parentId, owner);
        return positions.stream().mapToInt(EntryPosition::getPositionIndex).max().orElse(-1) + 1;
    }

    private int positionOf(UUID entryId) {
        return positionRepository.findById(entryId).map(EntryPosition::getPositionIndex).orElse(0);
    }

    private List<FileEntryResponse> orderedResponses(List<FileEntry> entries, boolean groupByOwner) {
        if (entries.isEmpty()) {
            return List.of();
        }
        var positions = positionRepository.findByEntryIdIn(entries.stream().map(FileEntry::getId).toList())
                .stream().collect(Collectors.toMap(EntryPosition::getEntryId, Function.identity()));
        Comparator<FileEntry> comparator = Comparator.comparingInt(entry ->
                positions.getOrDefault(entry.getId(), new EntryPosition(entry.getId(), entry.getParentId(), entry.getOwnerUsername(), 0))
                        .getPositionIndex());
        if (groupByOwner) {
            comparator = Comparator.comparing(FileEntry::getOwnerUsername, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(comparator);
        }

        return entries.stream()
                .sorted(comparator.thenComparing(FileEntry::getUploadedAt))
                .map(entry -> toResponse(entry, positions.containsKey(entry.getId())
                        ? positions.get(entry.getId()).getPositionIndex()
                        : 0))
                .toList();
    }

    private void verifyUniqueName(String owner, UUID parentId, String name, UUID excludedId) {
        var entries = listForUser(parentId, owner);
        var duplicate = entries.stream().anyMatch(entry ->
                !entry.getId().equals(excludedId) && entry.getName().equalsIgnoreCase(name));
        if (duplicate) {
            throw new StorageException(HttpStatus.CONFLICT, "Esiste già un file o una cartella con questo nome");
        }
    }

    private Path safeObjectPath(String storageKey) {
        if (storageKey == null || !storageKey.matches("[0-9a-fA-F-]{36}")) {
            throw new StorageException(HttpStatus.INTERNAL_SERVER_ERROR, "Riferimento fisico del file non valido");
        }
        var path = objectRoot.resolve(storageKey).normalize();
        if (!path.startsWith(objectRoot)) {
            throw new StorageException(HttpStatus.INTERNAL_SERVER_ERROR, "Percorso fisico del file non valido");
        }
        return path;
    }

    private FileEntryResponse toResponse(FileEntry entry, int position) {
        return new FileEntryResponse(
                entry.getId(),
                entry.getParentId(),
                entry.getName(),
                entry.getKind(),
                entry.getContentType(),
                entry.getSizeBytes(),
                entry.isDirectory() ? "Cartella" : HumanSizeFormatter.format(entry.getSizeBytes()),
                entry.getUploadedAt(),
                position,
                entry.getOwnerUsername(),
                FilePresentation.extension(entry.getName()),
                entry.isDirectory() ? "folder" : FilePresentation.iconType(entry.getName(), entry.getContentType()),
                entry.isDirectory() ? "folder-row" : FilePresentation.styleClass(entry.getName(), entry.getContentType())
        );
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Best effort durante il rollback di un upload o una cancellazione amministrativa.
        }
    }
}
