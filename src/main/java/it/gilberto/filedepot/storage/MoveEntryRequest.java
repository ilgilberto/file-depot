package it.gilberto.filedepot.storage;

import java.util.UUID;

public record MoveEntryRequest(UUID destinationParentId) {
}
