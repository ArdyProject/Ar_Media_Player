package com.ardyproject.armediaplayer.theme;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.ardyproject.armediaplayer.R;

public class ThemeManager {
    private static final String PREFS_NAME = "ar_media_prefs";
    private static final String KEY_THEME = "selected_theme";
    private static final String KEY_AUTO_NEXT = "auto_next";
    private static final String KEY_VIDEO_RESUME = "video_resume";

    public static final String THEME_CYAN = "cyan";
    public static final String THEME_CRIMSON = "crimson";
    public static final String THEME_EMERALD = "emerald";

    public static void applyTheme(Activity activity) {
        String theme = getSelectedTheme(activity);
        switch (theme) {
            case THEME_CRIMSON:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Crimson);
                break;
            case THEME_EMERALD:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Emerald);
                break;
            case THEME_CYAN:
            default:
                activity.setTheme(R.style.Theme_ARMediaPlayer);
                break;
        }
    }

    public static void setSelectedTheme(Context context, String theme) {
        getPrefs(context).edit().putString(KEY_THEME, theme).apply();
    }

    public static String getSelectedTheme(Context context) {
        return getPrefs(context).getString(KEY_THEME, THEME_CYAN);
    }

    public static void setAutoNext(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_AUTO_NEXT, enabled).apply();
    }

    public static boolean isAutoNextEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_AUTO_NEXT, true);
    }

    public static void setVideoResume(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_VIDEO_RESUME, enabled).apply();
    }

    public static boolean isVideoResumeEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_VIDEO_RESUME, true);
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
