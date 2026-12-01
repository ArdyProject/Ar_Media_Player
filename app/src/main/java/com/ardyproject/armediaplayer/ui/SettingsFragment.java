package com.ardyproject.armediaplayer.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class SettingsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);

        RadioGroup rgTheme = view.findViewById(R.id.rgThemeSelector);
        RadioGroup rgSpectrumTheme = view.findViewById(R.id.rgSpectrumTheme);
        SwitchMaterial switchAutoNext = view.findViewById(R.id.switchAutoNext);
        SwitchMaterial switchVideoResume = view.findViewById(R.id.switchVideoResume);
        MaterialButton btnOpenGithub = view.findViewById(R.id.btnOpenGithub);

        if (rgTheme != null) {
            String currentTheme = ThemeManager.getSelectedTheme(requireContext());
            int targetThemeId = R.id.rbThemeCyan;
            if (ThemeManager.THEME_CRIMSON.equals(currentTheme)) {
                targetThemeId = R.id.rbThemeCrimson;
            } else if (ThemeManager.THEME_EMERALD.equals(currentTheme)) {
                targetThemeId = R.id.rbThemeEmerald;
            } else if (ThemeManager.THEME_VIOLET.equals(currentTheme)) {
                targetThemeId = R.id.rbThemeViolet;
            } else if (ThemeManager.THEME_AMBER.equals(currentTheme)) {
                targetThemeId = R.id.rbThemeAmber;
            } else if (ThemeManager.THEME_OCEAN.equals(currentTheme)) {
                targetThemeId = R.id.rbThemeOcean;
            } else if (ThemeManager.THEME_ROSE.equals(currentTheme)) {
                targetThemeId = R.id.rbThemeRose;
            } else if (ThemeManager.THEME_LIME.equals(currentTheme)) {
                targetThemeId = R.id.rbThemeLime;
            }
            if (view.findViewById(targetThemeId) != null) {
                rgTheme.check(targetThemeId);
            }

            rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
                if (!isAdded()) return;
                String selected = ThemeManager.THEME_CYAN;
                if (checkedId == R.id.rbThemeCrimson) {
                    selected = ThemeManager.THEME_CRIMSON;
                } else if (checkedId == R.id.rbThemeEmerald) {
                    selected = ThemeManager.THEME_EMERALD;
                } else if (checkedId == R.id.rbThemeViolet) {
                    selected = ThemeManager.THEME_VIOLET;
                } else if (checkedId == R.id.rbThemeAmber) {
                    selected = ThemeManager.THEME_AMBER;
                } else if (checkedId == R.id.rbThemeOcean) {
                    selected = ThemeManager.THEME_OCEAN;
                } else if (checkedId == R.id.rbThemeRose) {
                    selected = ThemeManager.THEME_ROSE;
                } else if (checkedId == R.id.rbThemeLime) {
                    selected = ThemeManager.THEME_LIME;
                }
                if (!selected.equals(ThemeManager.getSelectedTheme(requireContext()))) {
                    ThemeManager.setSelectedTheme(requireContext(), selected);
                    requireActivity().recreate();
                }
            });
        }

        if (rgSpectrumTheme != null) {
            String currentSpec = ThemeManager.getSpectrumTheme(requireContext());
            int targetSpecId = R.id.rbSpecBars;
            if (ThemeManager.SPEC_MIRROR.equals(currentSpec)) {
                targetSpecId = R.id.rbSpecMirror;
            } else if (ThemeManager.SPEC_RAINBOW.equals(currentSpec)) {
                targetSpecId = R.id.rbSpecRainbow;
            } else if (ThemeManager.SPEC_GLOW.equals(currentSpec)) {
                targetSpecId = R.id.rbSpecGlow;
            } else if (ThemeManager.SPEC_WAVE.equals(currentSpec)) {
                targetSpecId = R.id.rbSpecWave;
            }
            if (view.findViewById(targetSpecId) != null) {
                rgSpectrumTheme.check(targetSpecId);
            }

            rgSpectrumTheme.setOnCheckedChangeListener((group, checkedId) -> {
                if (!isAdded()) return;
                String specSelected = ThemeManager.SPEC_BARS;
                if (checkedId == R.id.rbSpecMirror) {
                    specSelected = ThemeManager.SPEC_MIRROR;
                } else if (checkedId == R.id.rbSpecRainbow) {
                    specSelected = ThemeManager.SPEC_RAINBOW;
                } else if (checkedId == R.id.rbSpecGlow) {
                    specSelected = ThemeManager.SPEC_GLOW;
                } else if (checkedId == R.id.rbSpecWave) {
                    specSelected = ThemeManager.SPEC_WAVE;
                }
                ThemeManager.setSpectrumTheme(requireContext(), specSelected);
            });
        }

        if (switchAutoNext != null) {
            switchAutoNext.setChecked(ThemeManager.isAutoNextEnabled(requireContext()));
            switchAutoNext.setOnCheckedChangeListener((btn, isChecked) -> {
                if (isAdded()) ThemeManager.setAutoNext(requireContext(), isChecked);
            });
        }

        if (switchVideoResume != null) {
            switchVideoResume.setChecked(ThemeManager.isVideoResumeEnabled(requireContext()));
            switchVideoResume.setOnCheckedChangeListener((btn, isChecked) -> {
                if (isAdded()) ThemeManager.setVideoResume(requireContext(), isChecked);
            });
        }

        if (btnOpenGithub != null) {
            btnOpenGithub.setOnClickListener(v -> {
                try {
                    String url = getString(R.string.github_url);
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(browserIntent);
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "Unable to open browser", Toast.LENGTH_SHORT).show();
                }
            });
        }

        return view;
    }
}
