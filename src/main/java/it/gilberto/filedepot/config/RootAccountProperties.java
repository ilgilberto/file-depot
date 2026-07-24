package it.gilberto.filedepot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.root")
public record RootAccountProperties(String username, String password) {
}
