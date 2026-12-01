package com.ardy.armediaplayer.utils;

import java.util.Locale;

public final class FormatUtil {

    private FormatUtil() {
    }

    public static String duration(long millis) {
        if (millis <= 0) {
            return "0:00";
        }
        long totalSeconds = millis / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0) {
            return hours + ":" + two(minutes) + ":" + two(seconds);
        }
        return minutes + ":" + two(seconds);
    }

    public static String size(long bytes) {
        if (bytes <= 0) {
            return "0 MB";
        }
        double megabytes = bytes / (1024.0 * 1024.0);
        if (megabytes >= 1024.0) {
            return String.format(Locale.US, "%.1f GB", megabytes / 1024.0);
        }
        return String.format(Locale.US, "%.1f MB", megabytes);
    }

    public static String resolution(int width, int height) {
        if (width <= 0 || height <= 0) {
            return "";
        }
        return width + "x" + height;
    }

    private static String two(long value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }
}
