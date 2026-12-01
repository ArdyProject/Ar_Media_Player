package com.ardyproject.armediaplayer.theme;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.ardyproject.armediaplayer.R;

public class ThemeManager {
    private static final String PREFS_NAME = "ar_media_prefs";
    private static final String KEY_THEME = "selected_theme";
    private static final String KEY_SPECTRUM_THEME = "selected_spectrum_theme";
    private static final String KEY_AUTO_NEXT = "auto_next";
    private static final String KEY_VIDEO_RESUME = "video_resume";
    private static final String KEY_AUDIO_FOLDER_URI = "saved_audio_folder_uri";
    private static final String KEY_VIDEO_FOLDER_URI = "saved_video_folder_uri";

    // 8 App Themes
    public static final String THEME_CYAN = "cyan";
    public static final String THEME_CRIMSON = "crimson";
    public static final String THEME_EMERALD = "emerald";
    public static final String THEME_VIOLET = "violet";
    public static final String THEME_AMBER = "amber";
    public static final String THEME_OCEAN = "ocean";
    public static final String THEME_ROSE = "rose";
    public static final String THEME_LIME = "lime";

    // 5 Spectrum Player Themes
    public static final String SPEC_BARS = "bars";
    public static final String SPEC_MIRROR = "mirror";
    public static final String SPEC_RAINBOW = "rainbow";
    public static final String SPEC_GLOW = "glow";
    public static final String SPEC_WAVE = "wave";

    public static void applyTheme(Activity activity) {
        String theme = getSelectedTheme(activity);
        switch (theme) {
            case THEME_CRIMSON:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Crimson);
                break;
            case THEME_EMERALD:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Emerald);
                break;
            case THEME_VIOLET:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Violet);
                break;
            case THEME_AMBER:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Amber);
                break;
            case THEME_OCEAN:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Ocean);
                break;
            case THEME_ROSE:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Rose);
                break;
            case THEME_LIME:
                activity.setTheme(R.style.Theme_ARMediaPlayer_Lime);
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

    public static void setSpectrumTheme(Context context, String specTheme) {
        getPrefs(context).edit().putString(KEY_SPECTRUM_THEME, specTheme).apply();
    }

    public static String getSpectrumTheme(Context context) {
        return getPrefs(context).getString(KEY_SPECTRUM_THEME, SPEC_BARS);
    }

    public static String getSpectrumThemeLabel(String specTheme) {
        switch (specTheme) {
            case SPEC_MIRROR: return "Mirror Wave";
            case SPEC_RAINBOW: return "RGB Rainbow";
            case SPEC_GLOW: return "Cyber Glow";
            case SPEC_WAVE: return "Fluid Wave";
            case SPEC_BARS:
            default: return "Neon Bars";
        }
    }

    public static void setSavedAudioFolderUri(Context context, Uri uri) {
        if (uri == null) {
            getPrefs(context).edit().remove(KEY_AUDIO_FOLDER_URI).apply();
        } else {
            getPrefs(context).edit().putString(KEY_AUDIO_FOLDER_URI, uri.toString()).apply();
        }
    }

    public static Uri getSavedAudioFolderUri(Context context) {
        String raw = getPrefs(context).getString(KEY_AUDIO_FOLDER_URI, null);
        return raw != null ? Uri.parse(raw) : null;
    }

    public static void setSavedVideoFolderUri(Context context, Uri uri) {
        if (uri == null) {
            getPrefs(context).edit().remove(KEY_VIDEO_FOLDER_URI).apply();
        } else {
            getPrefs(context).edit().putString(KEY_VIDEO_FOLDER_URI, uri.toString()).apply();
        }
    }

    public static Uri getSavedVideoFolderUri(Context context) {
        String raw = getPrefs(context).getString(KEY_VIDEO_FOLDER_URI, null);
        return raw != null ? Uri.parse(raw) : null;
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


    public static void setCustomLrcUri(Context context, String audioUriString, Uri lrcUri) {
        if (audioUriString == null) return;
        String key = "lrc_uri_" + audioUriString.hashCode();
        if (lrcUri == null) {
            getPrefs(context).edit().remove(key).apply();
        } else {
            getPrefs(context).edit().putString(key, lrcUri.toString()).apply();
        }
    }

    public static Uri getCustomLrcUri(Context context, String audioUriString) {
        if (audioUriString == null) return null;
        String key = "lrc_uri_" + audioUriString.hashCode();
        String raw = getPrefs(context).getString(key, null);
        return raw != null ? Uri.parse(raw) : null;
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
