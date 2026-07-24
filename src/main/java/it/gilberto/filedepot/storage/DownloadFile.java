package it.gilberto.filedepot.storage;

import java.nio.file.Path;

public record DownloadFile(Path path, String name, String contentType, long size) {
}
