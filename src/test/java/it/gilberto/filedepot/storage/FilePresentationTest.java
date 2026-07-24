package it.gilberto.filedepot.storage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FilePresentationTest {

    @Test
    void classifiesKnownFiles() {
        assertThat(FilePresentation.styleClass("manuale.pdf", null)).isEqualTo("file-pdf");
        assertThat(FilePresentation.styleClass("foto.bin", "image/png")).isEqualTo("file-image");
        assertThat(FilePresentation.iconType("dati.xlsx", null)).isEqualTo("sheet");
        assertThat(FilePresentation.extension("README")).isEmpty();
    }
}
