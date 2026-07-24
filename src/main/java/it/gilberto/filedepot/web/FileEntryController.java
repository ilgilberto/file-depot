package it.gilberto.filedepot.web;

import it.gilberto.filedepot.security.SecuritySupport;
import it.gilberto.filedepot.storage.BreadcrumbResponse;
import it.gilberto.filedepot.storage.FileEntryResponse;
import it.gilberto.filedepot.storage.FileStorageService;
import it.gilberto.filedepot.storage.FolderCreateRequest;
import it.gilberto.filedepot.storage.MoveEntryRequest;
import it.gilberto.filedepot.storage.RenameRequest;
import it.gilberto.filedepot.storage.ReorderRequest;
import it.gilberto.filedepot.storage.StorageException;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/entries")
public class FileEntryController {

    private final FileStorageService service;

    public FileEntryController(FileStorageService service) {
        this.service = service;
    }

    @GetMapping
    List<FileEntryResponse> list(@RequestParam(required = false) UUID parentId, Authentication authentication) {
        return service.list(SecuritySupport.principal(authentication), parentId);
    }

    @GetMapping("/breadcrumbs")
    List<BreadcrumbResponse> breadcrumbs(@RequestParam(required = false) UUID folderId, Authentication authentication) {
        return service.breadcrumbs(SecuritySupport.principal(authentication), folderId);
    }

    @PostMapping("/folders")
    FileEntryResponse createFolder(@RequestBody FolderCreateRequest request, Authentication authentication) {
        return service.createDirectory(SecuritySupport.principal(authentication), request);
    }

    @PostMapping(value = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    FileEntryResponse upload(@RequestParam(required = false) UUID parentId,
                             @RequestParam("file") MultipartFile file,
                             Authentication authentication) {
        return service.upload(SecuritySupport.principal(authentication), parentId, file);
    }

    @PostMapping(value = "/files/batch", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    BatchUploadResponse uploadMultiple(@RequestParam(required = false) UUID parentId,
                                       @RequestParam("files") List<MultipartFile> files,
                                       Authentication authentication) {
        if (files == null || files.isEmpty()) {
            throw new StorageException(HttpStatus.BAD_REQUEST, "Selezionare almeno un file");
        }

        var principal = SecuritySupport.principal(authentication);
        var uploaded = new ArrayList<FileEntryResponse>(files.size());
        var failures = new ArrayList<UploadFailure>();

        for (var file : files) {
            try {
                uploaded.add(service.upload(principal, parentId, file));
            } catch (StorageException exception) {
                failures.add(new UploadFailure(
                        Objects.requireNonNullElse(file.getOriginalFilename(), "file"),
                        exception.getMessage()
                ));
            }
        }

        return new BatchUploadResponse(uploaded, failures);
    }

    @PatchMapping("/{id}/name")
    FileEntryResponse rename(@PathVariable UUID id,
                             @RequestBody RenameRequest request,
                             Authentication authentication) {
        return service.rename(SecuritySupport.principal(authentication), id, request);
    }

    @PatchMapping("/{id}/parent")
    FileEntryResponse move(@PathVariable UUID id,
                           @RequestBody MoveEntryRequest request,
                           Authentication authentication) {
        return service.move(SecuritySupport.principal(authentication), id, request);
    }

    @PatchMapping("/order")
    void reorder(@RequestBody ReorderRequest request, Authentication authentication) {
        service.reorder(SecuritySupport.principal(authentication), request);
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable UUID id, Authentication authentication) {
        service.delete(SecuritySupport.principal(authentication), id);
    }

    @GetMapping("/{id}/download")
    ResponseEntity<InputStreamResource> download(@PathVariable UUID id, Authentication authentication) throws IOException {
        var file = service.download(SecuritySupport.principal(authentication), id);
        var disposition = ContentDisposition.attachment()
                .filename(file.name(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new InputStreamResource(Files.newInputStream(file.path())));
    }
}
