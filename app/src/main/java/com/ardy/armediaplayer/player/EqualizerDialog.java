package com.ardy.armediaplayer.player;

import android.content.Context;
import android.graphics.Color;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.Virtualizer;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

public final class EqualizerDialog {

    private EqualizerDialog() {
    }

    public static void show(Context context, int sessionId) {
        if (sessionId == 0) {
            new AlertDialog.Builder(context)
                    .setTitle("Equalizer")
                    .setMessage("Start a track first. The equalizer needs an active audio session.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        final Equalizer equalizer;
        try {
            equalizer = new Equalizer(0, sessionId);
            equalizer.setEnabled(true);
        } catch (Exception e) {
            new AlertDialog.Builder(context)
                    .setTitle("Equalizer")
                    .setMessage("This device does not expose an audio equalizer.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        BassBoost bassBoost = null;
        Virtualizer virtualizer = null;
        try {
            bassBoost = new BassBoost(0, sessionId);
            bassBoost.setEnabled(true);
        } catch (Exception ignored) {
            bassBoost = null;
        }
        try {
            virtualizer = new Virtualizer(0, sessionId);
            virtualizer.setEnabled(true);
        } catch (Exception ignored) {
            virtualizer = null;
        }

        final BassBoost bass = bassBoost;
        final Virtualizer virtual = virtualizer;

        int density = (int) context.getResources().getDisplayMetrics().density;
        ScrollView scroll = new ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = density * 18;
        root.setPadding(pad, pad, pad, pad);

        short bands = equalizer.getNumberOfBands();
        final short minLevel = equalizer.getBandLevelRange()[0];
        final short maxLevel = equalizer.getBandLevelRange()[1];

        TextView presetLabel = new TextView(context);
        presetLabel.setText("Preset");
        presetLabel.setTextSize(12f);
        presetLabel.setPadding(0, 0, 0, density * 4);
        root.addView(presetLabel);

        Spinner presets = new Spinner(context);
        ArrayAdapter<String> presetAdapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item);
        for (short i = 0; i < equalizer.getNumberOfPresets(); i++) {
            presetAdapter.add(equalizer.getPresetName(i));
        }
        presets.setAdapter(presetAdapter);
        root.addView(presets, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final SeekBar[] bandBars = new SeekBar[bands];
        for (short i = 0; i < bands; i++) {
            TextView label = new TextView(context);
            short centerFreq = equalizer.getCenterFreq(i);
            label.setText((centerFreq / 1000) + " Hz");
            label.setTextSize(11f);
            label.setPadding(0, density * 10, 0, 0);
            root.addView(label);

            SeekBar bar = new SeekBar(context);
            bar.setMax(maxLevel - minLevel);
            bar.setProgress(equalizer.getBandLevel(i) - minLevel);
            final short band = i;
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        try {
                            equalizer.setBandLevel(band, (short) (progress + minLevel));
                        } catch (Exception ignored) {
                            // Out of range on this device.
                        }
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
            root.addView(bar);
            bandBars[i] = bar;
        }

        presets.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                try {
                    equalizer.usePreset((short) position);
                    for (short i = 0; i < bands; i++) {
                        bandBars[i].setProgress(equalizer.getBandLevel(i) - minLevel);
                    }
                } catch (Exception ignored) {
                    // Unsupported preset.
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        if (bass != null && bass.getStrengthSupported()) {
            TextView bassLabel = new TextView(context);
            bassLabel.setText("Bass boost");
            bassLabel.setTextSize(11f);
            bassLabel.setPadding(0, density * 12, 0, 0);
            root.addView(bassLabel);
            SeekBar bassBar = new SeekBar(context);
            bassBar.setMax(1000);
            bassBar.setProgress(bass.getRoundedStrength());
            bassBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        try {
                            bass.setStrength((short) progress);
                        } catch (Exception ignored) {
                            // Ignored.
                        }
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
            root.addView(bassBar);
        }

        if (virtual != null && virtual.getStrengthSupported()) {
            TextView virtualLabel = new TextView(context);
            virtualLabel.setText("Virtualizer");
            virtualLabel.setTextSize(11f);
            virtualLabel.setPadding(0, density * 12, 0, 0);
            root.addView(virtualLabel);
            SeekBar virtualBar = new SeekBar(context);
            virtualBar.setMax(1000);
            virtualBar.setProgress(virtual.getRoundedStrength());
            virtualBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        try {
                            virtual.setStrength((short) progress);
                        } catch (Exception ignored) {
                            // Ignored.
                        }
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
            root.addView(virtualBar);
        }

        scroll.addView(root);

        new AlertDialog.Builder(context)
                .setTitle("Equalizer")
                .setView(scroll)
                .setPositiveButton("Done", (dialog, which) -> {
                    try {
                        equalizer.setEnabled(false);
                        equalizer.release();
                    } catch (Exception ignored) {
                        // Ignored.
                    }
                    if (bass != null) {
                        try {
                            bass.setEnabled(false);
                            bass.release();
                        } catch (Exception ignored) {
                            // Ignored.
                        }
                    }
                    if (virtual != null) {
                        try {
                            virtual.setEnabled(false);
                            virtual.release();
                        } catch (Exception ignored) {
                            // Ignored.
                        }
                    }
                })
                .show();
    }
}
