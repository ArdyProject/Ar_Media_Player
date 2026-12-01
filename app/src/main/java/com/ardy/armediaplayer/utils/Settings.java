package com.ardy.armediaplayer.utils;

import android.content.Context;
import android.content.SharedPreferences;

public final class Settings {

    private static final String PREFS = "ar_media_prefs";

    private Settings() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static long minDurationMs(Context context) {
        return prefs(context).getLong("min_duration_ms", 60000L);
    }

    public static void setMinDurationMs(Context context, long value) {
        prefs(context).edit().putLong("min_duration_ms", value).apply();
    }

    public static boolean visualizer(Context context) {
        return prefs(context).getBoolean("visualizer", true);
    }

    public static void setVisualizer(Context context, boolean value) {
        prefs(context).edit().putBoolean("visualizer", value).apply();
    }

    public static boolean autoNext(Context context) {
        return prefs(context).getBoolean("auto_next", true);
    }

    public static void setAutoNext(Context context, boolean value) {
        prefs(context).edit().putBoolean("auto_next", value).apply();
    }

    public static boolean resumeVideo(Context context) {
        return prefs(context).getBoolean("resume_video", true);
    }

    public static void setResumeVideo(Context context, boolean value) {
        prefs(context).edit().putBoolean("resume_video", value).apply();
    }

    public static String themeMode(Context context) {
        return prefs(context).getString("theme_mode", "dark");
    }

    public static void setThemeMode(Context context, String mode) {
        prefs(context).edit().putString("theme_mode", mode).apply();
    }

    public static int accentColor(Context context) {
        return prefs(context).getInt("accent_color", 0xFF06B6D4);
    }

    public static void setAccentColor(Context context, int color) {
        prefs(context).edit().putInt("accent_color", color).apply();
    }

    public static boolean scanned(Context context) {
        return prefs(context).getBoolean("scan_done", false);
    }

    public static void setScanned(Context context, boolean value) {
        prefs(context).edit().putBoolean("scan_done", value).apply();
    }

    public static String lyricsFor(Context context, String mediaId) {
        return prefs(context).getString("lyrics_" + mediaId, null);
    }

    public static void setLyricsFor(Context context, String mediaId, String content) {
        prefs(context).edit().putString("lyrics_" + mediaId, content).apply();
    }

    public static String subtitleFor(Context context, String mediaId) {
        return prefs(context).getString("subtitle_" + mediaId, null);
    }

    public static void setSubtitleFor(Context context, String mediaId, String uri) {
        prefs(context).edit().putString("subtitle_" + mediaId, uri).apply();
    }

    public static String extraFolders(Context context) {
        return prefs(context).getString("extra_folders", "");
    }

    public static void setExtraFolders(Context context, String value) {
        prefs(context).edit().putString("extra_folders", value).apply();
    }
}
