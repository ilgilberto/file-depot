package it.gilberto.filedepot.web;

import it.gilberto.filedepot.security.DepotPrincipal;
import it.gilberto.filedepot.storage.EntryKind;
import it.gilberto.filedepot.storage.FileEntryResponse;
import it.gilberto.filedepot.storage.FileStorageService;
import it.gilberto.filedepot.storage.StorageException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FileEntryControllerTest {

    private final FileStorageService service = mock(FileStorageService.class);
    private final FileEntryController controller = new FileEntryController(service);
    private final DepotPrincipal principal = new DepotPrincipal("mario", false);
    private final UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
            "mario",
            "password",
            List.of(new SimpleGrantedAuthority("ROLE_USER"))
    );

    @Test
    void uploadsMultipleFilesAndReportsIndividualFailures() {
        var first = new MockMultipartFile(
                "files", "primo.txt", "text/plain", "primo".getBytes(StandardCharsets.UTF_8));
        var duplicate = new MockMultipartFile(
                "files", "duplicato.txt", "text/plain", "secondo".getBytes(StandardCharsets.UTF_8));
        var uploaded = response("primo.txt");

        when(service.upload(eq(principal), eq(null), same(first))).thenReturn(uploaded);
        when(service.upload(eq(principal), eq(null), same(duplicate)))
                .thenThrow(new StorageException(HttpStatus.CONFLICT,
                        "Esiste già un file o una cartella con questo nome"));

        var result = controller.uploadMultiple(null, List.of(first, duplicate), authentication);

        assertThat(result.uploaded()).containsExactly(uploaded);
        assertThat(result.failures()).containsExactly(new UploadFailure(
                "duplicato.txt", "Esiste già un file o una cartella con questo nome"));
        verify(service).upload(principal, null, first);
        verify(service).upload(principal, null, duplicate);
    }

    @Test
    void rejectsEmptyMultipleUpload() {
        assertThatThrownBy(() -> controller.uploadMultiple(null, List.of(), authentication))
                .isInstanceOf(StorageException.class)
                .hasMessage("Selezionare almeno un file");
    }

    private FileEntryResponse response(String name) {
        return new FileEntryResponse(
                UUID.randomUUID(),
                null,
                name,
                EntryKind.FILE,
                "text/plain",
                5,
                "5 B",
                Instant.parse("2026-07-24T18:00:00Z"),
                0,
                "mario",
                "txt",
                "document",
                "document-row"
        );
    }
}
