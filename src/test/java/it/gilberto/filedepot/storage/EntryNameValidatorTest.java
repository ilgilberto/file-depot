package it.gilberto.filedepot.storage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EntryNameValidatorTest {

    @Test
    void normalizesValidName() {
        assertThat(EntryNameValidator.normalize("  report.pdf  ")).isEqualTo("report.pdf");
    }

    @Test
    void rejectsTraversalAndEmptyNames() {
        assertThatThrownBy(() -> EntryNameValidator.normalize("../segreto"))
                .isInstanceOf(StorageException.class);
        assertThatThrownBy(() -> EntryNameValidator.normalize("   "))
                .isInstanceOf(StorageException.class);
    }
}
