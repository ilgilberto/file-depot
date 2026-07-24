package it.gilberto.filedepot.config;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Prepara la directory padre di un database H2 file-based prima che Spring Boot
 * inizializzi il DataSource e Hibernate.
 */
public final class DatabaseDirectoryInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final String H2_FILE_PREFIX = "jdbc:h2:file:";

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        Optional.ofNullable(applicationContext.getEnvironment().getProperty("spring.datasource.url"))
                .flatMap(DatabaseDirectoryInitializer::databasePath)
                .map(Path::getParent)
                .ifPresent(DatabaseDirectoryInitializer::createDirectory);
    }

    static Optional<Path> databasePath(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith(H2_FILE_PREFIX)) {
            return Optional.empty();
        }

        var location = jdbcUrl.substring(H2_FILE_PREFIX.length());
        var parametersIndex = location.indexOf(';');
        if (parametersIndex >= 0) {
            location = location.substring(0, parametersIndex);
        }

        if (location.isBlank() || location.startsWith("mem:")) {
            return Optional.empty();
        }

        if (location.equals("~")) {
            location = System.getProperty("user.home");
        } else if (location.startsWith("~/") || location.startsWith("~\\")) {
            location = Path.of(System.getProperty("user.home"), location.substring(2)).toString();
        }

        return Optional.of(Path.of(location).toAbsolutePath().normalize());
    }

    private static void createDirectory(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Impossibile creare la directory del database H2: " + directory,
                    exception
            );
        }
    }
}
