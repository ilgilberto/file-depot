package it.gilberto.filedepot.storage;

import it.gilberto.filedepot.config.StorageProperties;
import it.gilberto.filedepot.security.DepotPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class FileStorageServiceTest {

    @Autowired
    private FileEntryRepository repository;

    @Autowired
    private EntryPositionRepository positionRepository;

    @TempDir
    Path tempDir;

    private FileStorageService service;
    private final DepotPrincipal mario = new DepotPrincipal("mario", false);

    @BeforeEach
    void setUp() {
        service = new FileStorageService(repository, positionRepository, new StorageProperties(tempDir));
        service.initializeStorage();
    }

    @Test
    void createsFolderUploadsAndDownloadsFile() throws Exception {
        var folder = service.createDirectory(mario, new FolderCreateRequest("Documenti", null));
        var upload = new MockMultipartFile(
                "file", "nota.txt", "text/plain", "contenuto".getBytes(StandardCharsets.UTF_8));

        var file = service.upload(mario, folder.id(), upload);
        var entries = service.list(mario, folder.id());
        var download = service.download(mario, file.id());

        assertThat(entries).extracting(FileEntryResponse::name).containsExactly("nota.txt");
        assertThat(download.name()).isEqualTo("nota.txt");
        assertThat(Files.readString(download.path())).isEqualTo("contenuto");
    }

    @Test
    void keepsPersistedOrderAfterDragAndDrop() {
        var first = service.createDirectory(mario, new FolderCreateRequest("Prima", null));
        var second = service.createDirectory(mario, new FolderCreateRequest("Seconda", null));

        service.reorder(mario, new ReorderRequest(null, List.of(second.id(), first.id())));

        assertThat(service.list(mario, null)).extracting(FileEntryResponse::name)
                .containsExactly("Seconda", "Prima");
    }

    @Test
    void movesFileIntoFolderAndPersistsItsNewPosition() {
        var folder = service.createDirectory(mario, new FolderCreateRequest("Destinazione", null));
        var file = service.upload(mario, null,
                new MockMultipartFile("file", "nota.txt", "text/plain", "x".getBytes(StandardCharsets.UTF_8)));

        var moved = service.move(mario, file.id(), new MoveEntryRequest(folder.id()));

        assertThat(moved.parentId()).isEqualTo(folder.id());
        assertThat(service.list(mario, null)).extracting(FileEntryResponse::name)
                .containsExactly("Destinazione");
        assertThat(service.list(mario, folder.id())).extracting(FileEntryResponse::name)
                .containsExactly("nota.txt");
        assertThat(positionRepository.findById(file.id()).orElseThrow().getParentId())
                .isEqualTo(folder.id());
    }

    @Test
    void movesEntryFromCurrentFolderToItsParent() {
        var parent = service.createDirectory(mario, new FolderCreateRequest("Padre", null));
        var child = service.createDirectory(mario, new FolderCreateRequest("Figlia", parent.id()));
        var file = service.upload(mario, child.id(),
                new MockMultipartFile("file", "nota.txt", "text/plain", "x".getBytes(StandardCharsets.UTF_8)));

        service.move(mario, file.id(), new MoveEntryRequest(parent.id()));

        assertThat(service.list(mario, child.id())).isEmpty();
        assertThat(service.list(mario, parent.id())).extracting(FileEntryResponse::name)
                .containsExactly("Figlia", "nota.txt");
    }

    @Test
    void rejectsMovingDirectoryIntoItsDescendant() {
        var parent = service.createDirectory(mario, new FolderCreateRequest("Padre", null));
        var child = service.createDirectory(mario, new FolderCreateRequest("Figlia", parent.id()));

        assertThatThrownBy(() -> service.move(mario, parent.id(), new MoveEntryRequest(child.id())))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining("sottocartella");
    }

    @Test
    void rootCannotMoveEntriesBetweenDifferentOwners() {
        var marioFile = service.upload(mario, null,
                new MockMultipartFile("file", "nota.txt", "text/plain", "x".getBytes(StandardCharsets.UTF_8)));
        var luigiFolder = service.createDirectory(new DepotPrincipal("luigi", false),
                new FolderCreateRequest("Privata", null));
        var root = new DepotPrincipal("root", true);

        assertThatThrownBy(() -> service.move(root, marioFile.id(), new MoveEntryRequest(luigiFolder.id())))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining("utenti diversi");
    }

    @Test
    void rejectsMoveWhenDestinationAlreadyContainsTheSameName() {
        var destination = service.createDirectory(mario, new FolderCreateRequest("Destinazione", null));
        service.upload(mario, destination.id(),
                new MockMultipartFile("file", "nota.txt", "text/plain", "a".getBytes(StandardCharsets.UTF_8)));
        var source = service.upload(mario, null,
                new MockMultipartFile("file", "nota.txt", "text/plain", "b".getBytes(StandardCharsets.UTF_8)));

        assertThatThrownBy(() -> service.move(mario, source.id(), new MoveEntryRequest(destination.id())))
                .isInstanceOf(StorageException.class)
                .hasMessage("Esiste già un file o una cartella con questo nome");
    }

    @Test
    void userCannotReadAnotherUsersFolder() {
        var luigiFolder = service.createDirectory(new DepotPrincipal("luigi", false),
                new FolderCreateRequest("Privata", null));

        assertThatThrownBy(() -> service.list(mario, luigiFolder.id()))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining("accessibile");
    }

    @Test
    void rootSeesAllTopLevelEntries() {
        service.createDirectory(mario, new FolderCreateRequest("Mario", null));
        service.createDirectory(new DepotPrincipal("luigi", false), new FolderCreateRequest("Luigi", null));

        assertThat(service.list(new DepotPrincipal("root", true), null))
                .extracting(FileEntryResponse::owner)
                .containsExactly("luigi", "mario");
    }

    @Test
    void deletingFolderRemovesNestedPhysicalFiles() {
        var folder = service.createDirectory(mario, new FolderCreateRequest("Da eliminare", null));
        var file = service.upload(mario, folder.id(),
                new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes(StandardCharsets.UTF_8)));
        var physicalPath = service.download(mario, file.id()).path();

        service.delete(mario, folder.id());

        assertThat(repository.findAll()).isEmpty();
        assertThat(positionRepository.findAll()).isEmpty();
        assertThat(physicalPath).doesNotExist();
    }
}
