package it.gilberto.filedepot.storage;

import java.time.Instant;
import java.util.UUID;

public record FileEntryResponse(
        UUID id,
        UUID parentId,
        String name,
        EntryKind kind,
        String contentType,
        long sizeBytes,
        String sizeLabel,
        Instant uploadedAt,
        int position,
        String owner,
        String extension,
        String icon,
        String styleClass
) {
    public boolean directory() {
        return kind == EntryKind.DIRECTORY;
    }
}
