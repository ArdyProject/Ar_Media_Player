package com.ardy.armediaplayer.ui.settings;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.MainActivity;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.utils.Settings;
import com.ardy.armediaplayer.utils.ThemeUtil;
import com.bumptech.glide.Glide;

public class SettingsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_settings, container, false);

        Spinner theme = root.findViewById(R.id.spin_theme);
        ArrayAdapter<String> themeAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Dark", "Light", "System default"});
        theme.setAdapter(themeAdapter);
        String mode = Settings.themeMode(requireContext());
        theme.setSelection("light".equals(mode) ? 1 : ("system".equals(mode) ? 2 : 0), false);
        theme.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String value = position == 1 ? "light" : (position == 2 ? "system" : "dark");
                if (value.equals(Settings.themeMode(requireContext()))) {
                    return;
                }
                Settings.setThemeMode(requireContext(), value);
                ThemeUtil.applyNightMode(value);
                if (getActivity() != null) {
                    getActivity().recreate();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        Spinner accent = root.findViewById(R.id.spin_accent);
        ArrayAdapter<String> accentAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, ThemeUtil.ACCENT_NAMES);
        accent.setAdapter(accentAdapter);
        int currentAccent = Settings.accentColor(requireContext());
        for (int i = 0; i < ThemeUtil.ACCENTS.length; i++) {
            if (ThemeUtil.ACCENTS[i] == currentAccent) {
                accent.setSelection(i, false);
            }
        }
        accent.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Settings.setAccentColor(requireContext(), ThemeUtil.ACCENTS[position]);
                if (getActivity() != null) {
                    ThemeUtil.applyAccent(getActivity());
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        EditText minDuration = root.findViewById(R.id.edit_min_duration);
        minDuration.setText(String.valueOf(Settings.minDurationMs(requireContext()) / 1000L));
        minDuration.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                try {
                    long seconds = Long.parseLong(s.toString().trim());
                    Settings.setMinDurationMs(requireContext(), seconds * 1000L);
                } catch (Exception ignored) {
                    // Keep the previous value while the field is empty.
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        Switch visualizer = root.findViewById(R.id.switch_visualizer);
        visualizer.setChecked(Settings.visualizer(requireContext()));
        visualizer.setOnCheckedChangeListener((buttonView, isChecked) -> Settings.setVisualizer(requireContext(), isChecked));

        Switch autoNext = root.findViewById(R.id.switch_autonext);
        autoNext.setChecked(Settings.autoNext(requireContext()));
        autoNext.setOnCheckedChangeListener((buttonView, isChecked) -> Settings.setAutoNext(requireContext(), isChecked));

        Switch resume = root.findViewById(R.id.switch_resume);
        resume.setChecked(Settings.resumeVideo(requireContext()));
        resume.setOnCheckedChangeListener((buttonView, isChecked) -> Settings.setResumeVideo(requireContext(), isChecked));

        Button rescan = root.findViewById(R.id.btn_rescan);
        rescan.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).rescan();
            }
        });

        Button clear = root.findViewById(R.id.btn_clear);
        clear.setOnClickListener(v -> App.get().io().execute(() -> Glide.get(requireContext()).clearDiskCache()));

        TextView storage = root.findViewById(R.id.txt_storage);
        TextView about = root.findViewById(R.id.txt_about);
        about.setText("AR Media Player\nVersion 1.0.0\nDeveloper: ARDY LASRO GANDA SIHOMBING\nProject: ArdyProject\n\nMedia3 (ExoPlayer), Room, Glide, AndroidX - Apache 2.0 licences.");

        App.get().io().execute(() -> {
            int audio = App.get().db().mediaDao().countAudio();
            int video = App.get().db().mediaDao().countVideo();
            long dbSize = requireContext().getDatabasePath("ar_media.db").length();
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> storage.setText(
                    audio + " songs  ·  " + video + " videos\nDatabase: "
                            + com.ardy.armediaplayer.utils.FormatUtil.size(dbSize)));
        });

        root.findViewById(R.id.btn_about).setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("About AR Media Player")
                .setMessage(about.getText())
                .setPositiveButton("Close", null)
                .show());

        root.findViewById(R.id.btn_licenses).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://developer.android.com/jetpack/androidx"));
            startActivity(intent);
        });

        return root;
    }
}
