package it.gilberto.filedepot.tool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RootPasswordYamlEditorTest {

    @TempDir
    Path tempDir;

    @Test
    void replacesOnlyRootPassword() throws Exception {
        var yaml = tempDir.resolve("application.yaml");
        Files.writeString(yaml, """
                spring:
                  datasource:
                    password: db-password
                app:
                  root:
                    username: root
                    password: 'old-hash'
                  storage:
                    root: ./data
                """);

        RootPasswordYamlEditor.replaceRootPassword(yaml, "$2a$12$new-hash");

        var content = Files.readString(yaml);
        assertThat(content).contains("password: db-password");
        assertThat(content).contains("password: '$2a$12$new-hash'");
        assertThat(content).doesNotContain("old-hash");
    }
}
