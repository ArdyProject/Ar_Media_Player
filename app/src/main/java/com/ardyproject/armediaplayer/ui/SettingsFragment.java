package com.ardyproject.armediaplayer.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

public class SettingsFragment extends Fragment {

    private boolean isBindingState = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        try {
            View view = inflater.inflate(R.layout.fragment_settings, container, false);
            Context context = view.getContext();

            RadioGroup rgTheme = view.findViewById(R.id.rgThemeSelector);
            RadioGroup rgSpectrumTheme = view.findViewById(R.id.rgSpectrumTheme);
            MaterialSwitch switchAutoNext = view.findViewById(R.id.switchAutoNext);
            MaterialSwitch switchVideoResume = view.findViewById(R.id.switchVideoResume);
            MaterialButton btnOpenGithub = view.findViewById(R.id.btnOpenGithub);

            int primaryAccent = resolvePrimaryColor(context);
            ColorStateList accentList = ColorStateList.valueOf(primaryAccent);
            ColorStateList surfaceList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.bg_surface));

            isBindingState = true;

            if (rgTheme != null) {
                String currentTheme = ThemeManager.getSelectedTheme(context);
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
                    if (isBindingState || !isAdded()) return;
                    Context ctx = getContext();
                    if (ctx == null) return;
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
                    if (!selected.equals(ThemeManager.getSelectedTheme(ctx))) {
                        ThemeManager.setSelectedTheme(ctx, selected);
                        Activity activity = getActivity();
                        if (activity != null && !activity.isFinishing()) {
                            activity.recreate();
                        }
                    }
                });
            }

            if (rgSpectrumTheme != null) {
                String currentSpec = ThemeManager.getSpectrumTheme(context);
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
                    if (isBindingState || !isAdded()) return;
                    Context ctx = getContext();
                    if (ctx == null) return;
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
                    ThemeManager.setSpectrumTheme(ctx, specSelected);
                });
            }

            if (switchAutoNext != null) {
                switchAutoNext.setChecked(ThemeManager.isAutoNextEnabled(context));
                switchAutoNext.setOnCheckedChangeListener((btn, isChecked) -> {
                    if (isBindingState || !isAdded()) return;
                    Context ctx = getContext();
                    if (ctx != null) ThemeManager.setAutoNext(ctx, isChecked);
                });
            }

            if (switchVideoResume != null) {
                switchVideoResume.setChecked(ThemeManager.isVideoResumeEnabled(context));
                switchVideoResume.setOnCheckedChangeListener((btn, isChecked) -> {
                    if (isBindingState || !isAdded()) return;
                    Context ctx = getContext();
                    if (ctx != null) ThemeManager.setVideoResume(ctx, isChecked);
                });
            }

            if (btnOpenGithub != null) {
                btnOpenGithub.setBackgroundTintList(surfaceList);
                btnOpenGithub.setTextColor(primaryAccent);
                Drawable ghIcon = ContextCompat.getDrawable(context, R.drawable.ic_github);
                if (ghIcon != null) {
                    btnOpenGithub.setIcon(ghIcon);
                    btnOpenGithub.setIconTint(accentList);
                }
                btnOpenGithub.setOnClickListener(v -> {
                    Context ctx = getContext();
                    if (ctx == null) return;
                    try {
                        String url = getString(R.string.github_url);
                        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        startActivity(browserIntent);
                    } catch (Exception e) {
                        Toast.makeText(ctx, "Unable to open browser", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            isBindingState = false;
            return view;
        } catch (Throwable t) {
            isBindingState = false;
            Context fallbackCtx = container != null ? container.getContext() : requireContext();
            ScrollView sv = new ScrollView(fallbackCtx);
            TextView tv = new TextView(fallbackCtx);
            tv.setPadding(32, 32, 32, 32);
            tv.setTextColor(Color.WHITE);
            tv.setText("Settings Error:\n" + Log.getStackTraceString(t));
            sv.addView(tv);
            return sv;
        }
    }

    private int resolvePrimaryColor(Context context) {
        try {
            TypedValue tv = new TypedValue();
            if (context.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)) {
                if (tv.resourceId != 0) {
                    return ContextCompat.getColor(context, tv.resourceId);
                }
                if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                    return tv.data;
                }
            }
        } catch (Exception ignored) {
        }
        return ContextCompat.getColor(context, R.color.accent_cyan);
    }
}
