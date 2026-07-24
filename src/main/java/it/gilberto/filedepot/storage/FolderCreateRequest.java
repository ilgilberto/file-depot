package it.gilberto.filedepot.storage;

import java.util.UUID;

public record FolderCreateRequest(String name, UUID parentId) {
}
