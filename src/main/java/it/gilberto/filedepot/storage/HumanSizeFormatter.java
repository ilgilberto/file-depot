package it.gilberto.filedepot.storage;

import java.util.Locale;

public final class HumanSizeFormatter {

    private static final String[] UNITS = {"B", "KB", "MB", "GB", "TB"};

    private HumanSizeFormatter() {
    }

    public static String format(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }

        var value = (double) bytes;
        var unit = 0;
        while (value >= 1024 && unit < UNITS.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format(Locale.ITALY, value >= 10 ? "%.0f %s" : "%.1f %s", value, UNITS[unit]);
    }
}
