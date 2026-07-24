package it.gilberto.filedepot.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseDirectoryInitializerTest {

    @Test
    void extractsFileDatabasePathWithoutConnectionParameters() {
        var result = DatabaseDirectoryInitializer.databasePath(
                "jdbc:h2:file:./data/db/file-depot;DB_CLOSE_ON_EXIT=FALSE"
        );

        assertThat(result)
                .contains(Path.of("./data/db/file-depot").toAbsolutePath().normalize());
    }

    @Test
    void ignoresInMemoryAndNonH2Urls() {
        assertThat(DatabaseDirectoryInitializer.databasePath("jdbc:h2:mem:file-depot")).isEmpty();
        assertThat(DatabaseDirectoryInitializer.databasePath("jdbc:postgresql://localhost/file-depot")).isEmpty();
        assertThat(DatabaseDirectoryInitializer.databasePath(null)).isEmpty();
    }
}
