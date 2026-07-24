package it.gilberto.filedepot.storage;

import java.util.List;
import java.util.UUID;

public record ReorderRequest(UUID parentId, List<UUID> entryIds) {
}
