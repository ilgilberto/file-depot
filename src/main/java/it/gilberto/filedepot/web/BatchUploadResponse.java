package it.gilberto.filedepot.web;

import it.gilberto.filedepot.storage.FileEntryResponse;

import java.util.List;

public record BatchUploadResponse(
        List<FileEntryResponse> uploaded,
        List<UploadFailure> failures
) {
    public BatchUploadResponse {
        uploaded = List.copyOf(uploaded);
        failures = List.copyOf(failures);
    }
}
