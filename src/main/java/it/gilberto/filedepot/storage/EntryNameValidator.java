package it.gilberto.filedepot.storage;

import org.springframework.http.HttpStatus;

public final class EntryNameValidator {

    private static final int MAX_LENGTH = 180;

    private EntryNameValidator() {
    }

    public static String normalize(String value) {
        if (value == null) {
            throw invalid("Il nome è obbligatorio");
        }

        var normalized = value.strip();
        if (normalized.isEmpty()) {
            throw invalid("Il nome è obbligatorio");
        }
        if (normalized.length() > MAX_LENGTH) {
            throw invalid("Il nome non può superare %d caratteri".formatted(MAX_LENGTH));
        }
        if (normalized.equals(".") || normalized.equals("..") || normalized.indexOf('/') >= 0 || normalized.indexOf('\\') >= 0) {
            throw invalid("Il nome contiene caratteri non ammessi");
        }
        if (normalized.chars().anyMatch(Character::isISOControl)) {
            throw invalid("Il nome contiene caratteri di controllo non ammessi");
        }
        return normalized;
    }

    private static StorageException invalid(String message) {
        return new StorageException(HttpStatus.BAD_REQUEST, message);
    }
}
