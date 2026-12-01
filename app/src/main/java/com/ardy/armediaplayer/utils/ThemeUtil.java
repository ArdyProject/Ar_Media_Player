package com.ardy.armediaplayer.utils;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;

import androidx.appcompat.app.AppCompatDelegate;

import com.ardy.armediaplayer.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public final class ThemeUtil {

    public static final int[] ACCENTS = {
            0xFF06B6D4,
            0xFFFF8A3D,
            0xFF3B82F6,
            0xFFA855F7,
            0xFF22D3EE,
            0xFFEF4444
    };

    public static final String[] ACCENT_NAMES = {
            "Cyan",
            "Orange",
            "Blue",
            "Purple",
            "Neon",
            "Red"
    };

    private ThemeUtil() {
    }

    public static void applyNightMode(String mode) {
        if ("light".equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if ("dark".equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public static void applyAccent(Activity activity) {
        int accent = Settings.accentColor(activity);
        int idle = Color.parseColor("#94A3B8");
        BottomNavigationView navigation = activity.findViewById(R.id.bottom_nav);
        if (navigation == null) {
            return;
        }
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        navigation.setItemIconTintList(new ColorStateList(states, new int[]{accent, idle}));
        navigation.setItemTextColor(new ColorStateList(states, new int[]{accent, idle}));
    }
}
