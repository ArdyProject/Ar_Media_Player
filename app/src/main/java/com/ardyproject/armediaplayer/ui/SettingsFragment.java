package com.ardyproject.armediaplayer.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class SettingsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);

        RadioGroup rgTheme = view.findViewById(R.id.rgThemeSelector);
        SwitchMaterial switchAutoNext = view.findViewById(R.id.switchAutoNext);
        SwitchMaterial switchVideoResume = view.findViewById(R.id.switchVideoResume);

        String currentTheme = ThemeManager.getSelectedTheme(requireContext());
        if (ThemeManager.THEME_CRIMSON.equals(currentTheme)) {
            rgTheme.check(R.id.rbThemeCrimson);
        } else if (ThemeManager.THEME_EMERALD.equals(currentTheme)) {
            rgTheme.check(R.id.rbThemeEmerald);
        } else {
            rgTheme.check(R.id.rbThemeCyan);
        }

        rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
            String selected = ThemeManager.THEME_CYAN;
            if (checkedId == R.id.rbThemeCrimson) {
                selected = ThemeManager.THEME_CRIMSON;
            } else if (checkedId == R.id.rbThemeEmerald) {
                selected = ThemeManager.THEME_EMERALD;
            }
            if (!selected.equals(ThemeManager.getSelectedTheme(requireContext()))) {
                ThemeManager.setSelectedTheme(requireContext(), selected);
                requireActivity().recreate();
            }
        });

        switchAutoNext.setChecked(ThemeManager.isAutoNextEnabled(requireContext()));
        switchAutoNext.setOnCheckedChangeListener((btn, isChecked) ->
                ThemeManager.setAutoNext(requireContext(), isChecked));

        switchVideoResume.setChecked(ThemeManager.isVideoResumeEnabled(requireContext()));
        switchVideoResume.setOnCheckedChangeListener((btn, isChecked) ->
                ThemeManager.setVideoResume(requireContext(), isChecked));

        return view;
    }
}
