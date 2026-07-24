package it.gilberto.filedepot;

import it.gilberto.filedepot.config.DatabaseDirectoryInitializer;
import it.gilberto.filedepot.config.RootAccountProperties;
import it.gilberto.filedepot.config.StorageProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({RootAccountProperties.class, StorageProperties.class})
public class FileDepotApplication {

    public static void main(String[] args) {
        var application = new SpringApplication(FileDepotApplication.class);
        application.addInitializers(new DatabaseDirectoryInitializer());
        application.run(args);
    }
}
