package com.ardyproject.armediaplayer.utils;

import java.util.Locale;

public class FormatUtils {
    public static String formatDuration(long durationMs) {
        if (durationMs <= 0) return "00:00";
        long totalSeconds = durationMs / 1000;
        long seconds = totalSeconds % 60;
        long minutes = (totalSeconds / 60) % 60;
        long hours = totalSeconds / 3600;
        if (hours > 0) {
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }
}
