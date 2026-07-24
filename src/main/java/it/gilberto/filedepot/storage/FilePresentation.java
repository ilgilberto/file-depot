package it.gilberto.filedepot.storage;

import java.util.Locale;

public final class FilePresentation {

    private FilePresentation() {
    }

    public static String extension(String name) {
        var index = name.lastIndexOf('.');
        return index > 0 && index < name.length() - 1
                ? name.substring(index + 1).toLowerCase(Locale.ROOT)
                : "";
    }

    public static String styleClass(String name, String contentType) {
        var extension = extension(name);
        if (contentType != null) {
            if (contentType.startsWith("image/")) return "file-image";
            if (contentType.startsWith("audio/")) return "file-audio";
            if (contentType.startsWith("video/")) return "file-video";
            if (contentType.equals("application/pdf")) return "file-pdf";
        }

        return switch (extension) {
            case "pdf" -> "file-pdf";
            case "png", "jpg", "jpeg", "gif", "webp", "svg", "bmp" -> "file-image";
            case "mp3", "wav", "flac", "ogg", "m4a" -> "file-audio";
            case "mp4", "mov", "avi", "mkv", "webm" -> "file-video";
            case "zip", "7z", "rar", "tar", "gz" -> "file-archive";
            case "xls", "xlsx", "ods", "csv" -> "file-sheet";
            case "doc", "docx", "odt", "rtf", "txt", "md" -> "file-document";
            case "java", "js", "ts", "html", "css", "xml", "json", "yaml", "yml", "sql", "py", "sh" -> "file-code";
            default -> "file-generic";
        };
    }

    public static String iconType(String name, String contentType) {
        var style = styleClass(name, contentType);
        return switch (style) {
            case "file-pdf" -> "pdf";
            case "file-image" -> "image";
            case "file-audio" -> "audio";
            case "file-video" -> "video";
            case "file-archive" -> "archive";
            case "file-sheet" -> "sheet";
            case "file-document" -> "document";
            case "file-code" -> "code";
            default -> "file";
        };
    }
}
