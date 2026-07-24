package it.gilberto.filedepot.storage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HumanSizeFormatterTest {

    @Test
    void formatsBytesAndBinaryUnits() {
        assertThat(HumanSizeFormatter.format(12)).isEqualTo("12 B");
        assertThat(HumanSizeFormatter.format(1024)).isEqualTo("1,0 KB");
        assertThat(HumanSizeFormatter.format(10 * 1024)).isEqualTo("10 KB");
        assertThat(HumanSizeFormatter.format(5L * 1024 * 1024)).isEqualTo("5,0 MB");
    }
}
