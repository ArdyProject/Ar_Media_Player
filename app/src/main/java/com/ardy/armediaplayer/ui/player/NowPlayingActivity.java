package com.ardy.armediaplayer.ui.player;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;

import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.data.repository.MediaRepository;
import com.ardy.armediaplayer.player.EqualizerDialog;
import com.ardy.armediaplayer.player.PlaybackHelper;
import com.ardy.armediaplayer.player.PlaybackService;
import com.ardy.armediaplayer.player.visualizer.VisualizerView;
import com.ardy.armediaplayer.utils.FormatUtil;
import com.ardy.armediaplayer.utils.Settings;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class NowPlayingActivity extends AppCompatActivity implements Player.Listener {

    private MediaController controller;
    private ImageView artwork;
    private TextView title;
    private TextView artist;
    private TextView positionLabel;
    private TextView durationLabel;
    private TextView lyricsView;
    private SeekBar seekBar;
    private ImageButton playButton;
    private ImageButton favoriteButton;
    private ImageButton shuffleButton;
    private ImageButton repeatButton;
    private VisualizerView visualizer;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Long> lyricTimes = new ArrayList<>();
    private final List<String> lyricLines = new ArrayList<>();
    private boolean syncedLyrics;
    private boolean userSeeking;
    private String currentMediaId;
    private boolean favorite;

    private final ActivityResultLauncher<String[]> lyricsPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    loadLyricsFile(uri);
                }
            });

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 500L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_now_playing);

        artwork = findViewById(R.id.img_art);
        title = findViewById(R.id.txt_title);
        artist = findViewById(R.id.txt_artist);
        positionLabel = findViewById(R.id.txt_position);
        durationLabel = findViewById(R.id.txt_duration);
        lyricsView = findViewById(R.id.txt_lyrics);
        seekBar = findViewById(R.id.seek_bar);
        playButton = findViewById(R.id.btn_play);
        favoriteButton = findViewById(R.id.btn_favorite);
        shuffleButton = findViewById(R.id.btn_shuffle);
        repeatButton = findViewById(R.id.btn_repeat);
        visualizer = findViewById(R.id.visualizer);

        findViewById(R.id.btn_close).setOnClickListener(v -> finish());
        findViewById(R.id.btn_prev).setOnClickListener(v -> {
            if (controller != null) {
                controller.seekToPreviousMediaItem();
            }
        });
        findViewById(R.id.btn_next).setOnClickListener(v -> {
            if (controller != null) {
                controller.seekToNextMediaItem();
            }
        });
        playButton.setOnClickListener(v -> {
            if (controller == null) {
                return;
            }
            if (controller.isPlaying()) {
                controller.pause();
            } else {
                controller.play();
            }
        });
        shuffleButton.setOnClickListener(v -> {
            if (controller != null) {
                controller.setShuffleModeEnabled(!controller.getShuffleModeEnabled());
                Toast.makeText(this, controller.getShuffleModeEnabled() ? "Shuffle on" : "Shuffle off", Toast.LENGTH_SHORT).show();
            }
        });
        repeatButton.setOnClickListener(v -> cycleRepeat());
        favoriteButton.setOnClickListener(v -> toggleFavorite());
        findViewById(R.id.btn_queue).setOnClickListener(v -> showQueue());
        findViewById(R.id.btn_equalizer).setOnClickListener(v -> EqualizerDialog.show(this, PlaybackService.getAudioSessionId()));
        findViewById(R.id.btn_lyrics).setOnClickListener(v -> lyricsPicker.launch(new String[]{"text/plain", "application/octet-stream", "*/*"}));
        findViewById(R.id.btn_speed).setOnClickListener(v -> showSpeedDialog());

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    positionLabel.setText(FormatUtil.duration(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                userSeeking = false;
                if (controller != null) {
                    controller.seekTo(bar.getProgress());
                }
            }
        });

        PlaybackHelper.withController(this, c -> {
            controller = c;
            controller.addListener(this);
            bindCurrentItem();
        });
    }

    private void bindCurrentItem() {
        if (controller == null || controller.getCurrentMediaItem() == null) {
            finish();
            return;
        }
        MediaItem item = controller.getCurrentMediaItem();
        currentMediaId = item.mediaId;
        CharSequence itemTitle = item.mediaMetadata.title;
        CharSequence itemArtist = item.mediaMetadata.artist;
        title.setText(itemTitle == null ? "Unknown track" : itemTitle);
        artist.setText(itemArtist == null ? "" : itemArtist);
        Uri art = item.mediaMetadata.artworkUri;
        if (art != null) {
            artwork.setImageURI(art);
        } else {
            artwork.setImageResource(R.drawable.ic_placeholder);
        }
        updatePlayIcon();
        updateShuffleRepeat();
        loadFavorite();
        loadLyrics();
        setupVisualizer();
    }

    private void setupVisualizer() {
        if (!Settings.visualizer(this)) {
            visualizer.setVisibility(View.GONE);
            return;
        }
        int session = PlaybackService.getAudioSessionId();
        boolean started = visualizer.start(session);
        visualizer.setVisibility(started ? View.VISIBLE : View.GONE);
    }

    private void updatePlayIcon() {
        if (controller != null && controller.isPlaying()) {
            playButton.setImageResource(R.drawable.ic_pause);
        } else {
            playButton.setImageResource(R.drawable.ic_play);
        }
    }

    private void updateShuffleRepeat() {
        if (controller == null) {
            return;
        }
        shuffleButton.setAlpha(controller.getShuffleModeEnabled() ? 1f : 0.55f);
        repeatButton.setAlpha(controller.getRepeatMode() == Player.REPEAT_MODE_OFF ? 0.55f : 1f);
    }

    private void cycleRepeat() {
        if (controller == null) {
            return;
        }
        int mode = controller.getRepeatMode();
        if (mode == Player.REPEAT_MODE_OFF) {
            controller.setRepeatMode(Player.REPEAT_MODE_ALL);
            Toast.makeText(this, "Repeat all", Toast.LENGTH_SHORT).show();
        } else if (mode == Player.REPEAT_MODE_ALL) {
            controller.setRepeatMode(Player.REPEAT_MODE_ONE);
            Toast.makeText(this, "Repeat one", Toast.LENGTH_SHORT).show();
        } else {
            controller.setRepeatMode(Player.REPEAT_MODE_OFF);
            Toast.makeText(this, "Repeat off", Toast.LENGTH_SHORT).show();
        }
        updateShuffleRepeat();
    }

    private void toggleFavorite() {
        if (currentMediaId == null) {
            return;
        }
        favorite = !favorite;
        MediaRepository.get().setFavorite(currentMediaId, favorite, result -> {
            favoriteButton.setImageResource(result ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
            Toast.makeText(this, result ? "Added to favorites" : "Removed from favorites", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadFavorite() {
        if (currentMediaId == null) {
            return;
        }
        MediaRepository.get().isFavorite(currentMediaId, result -> {
            favorite = result;
            favoriteButton.setImageResource(result ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        });
    }

    private void showQueue() {
        if (controller == null) {
            return;
        }
        int count = controller.getMediaItemCount();
        final String[] labels = new String[count];
        for (int i = 0; i < count; i++) {
            MediaItem item = controller.getMediaItemAt(i);
            CharSequence itemTitle = item.mediaMetadata.title;
            labels[i] = (i + 1) + ". " + (itemTitle == null ? "Unknown" : itemTitle.toString());
        }
        new AlertDialog.Builder(this)
                .setTitle("Queue")
                .setItems(labels, (dialog, which) -> {
                    controller.seekTo(which, 0L);
                    controller.play();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showSpeedDialog() {
        final String[] speeds = {"0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x"};
        final float[] values = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f};
        new AlertDialog.Builder(this)
                .setTitle("Playback speed")
                .setItems(speeds, (dialog, which) -> {
                    if (controller != null) {
                        controller.setPlaybackSpeed(values[which]);
                    }
                })
                .show();
    }

    private void loadLyrics() {
        lyricTimes.clear();
        lyricLines.clear();
        syncedLyrics = false;
        lyricsView.setText("");
        if (currentMediaId == null) {
            return;
        }
        String stored = Settings.lyricsFor(this, currentMediaId);
        if (stored == null) {
            lyricsView.setText("No lyrics yet. Tap the lyrics button to pick an .lrc or .txt file.");
            return;
        }
        applyLyrics(stored);
    }

    private void applyLyrics(String raw) {
        lyricTimes.clear();
        lyricLines.clear();
        for (String line : raw.split("\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("[") && trimmed.indexOf(']') > 0) {
                int close = trimmed.indexOf(']');
                String stamp = trimmed.substring(1, close);
                int colon = stamp.indexOf(':');
                if (colon > 0) {
                    try {
                        int minutes = Integer.parseInt(stamp.substring(0, colon).trim());
                        double seconds = Double.parseDouble(stamp.substring(colon + 1).trim());
                        lyricTimes.add((long) (minutes * 60000L + seconds * 1000L));
                        lyricLines.add(trimmed.substring(close + 1).trim());
                        continue;
                    } catch (Exception ignored) {
                        // Not a timestamp line.
                    }
                }
            }
            if (!trimmed.isEmpty() && lyricTimes.isEmpty()) {
                lyricLines.add(trimmed);
            }
        }
        syncedLyrics = !lyricTimes.isEmpty();
        lyricsView.setText(joinLines());
    }

    private String joinLines() {
        StringBuilder builder = new StringBuilder();
        for (String line : lyricLines) {
            builder.append(line).append("\n");
        }
        return builder.toString();
    }

    private void loadLyricsFile(Uri uri) {
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            if (input == null) {
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(input));
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append("\n");
            }
            reader.close();
            String content = builder.toString();
            if (currentMediaId != null) {
                Settings.setLyricsFor(this, currentMediaId, content);
            }
            applyLyrics(content);
            Toast.makeText(this, "Lyrics loaded", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not read that lyrics file", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateProgress() {
        if (controller == null) {
            return;
        }
        long duration = controller.getDuration();
        long position = controller.getCurrentPosition();
        if (duration > 0) {
            seekBar.setMax((int) duration);
            if (!userSeeking) {
                seekBar.setProgress((int) position);
            }
            durationLabel.setText(FormatUtil.duration(duration));
            positionLabel.setText(FormatUtil.duration(position));
        }
        if (syncedLyrics) {
            highlightLyric(position);
        }
    }

    private void highlightLyric(long position) {
        int active = -1;
        for (int i = 0; i < lyricTimes.size(); i++) {
            if (lyricTimes.get(i) <= position) {
                active = i;
            } else {
                break;
            }
        }
        if (active < 0 || active >= lyricLines.size()) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < lyricLines.size(); i++) {
            if (i == active) {
                builder.append("> ").append(lyricLines.get(i)).append("\n");
            } else {
                builder.append(lyricLines.get(i)).append("\n");
            }
        }
        lyricsView.setText(builder.toString());
    }

    @Override
    public void onIsPlayingChanged(boolean isPlaying) {
        updatePlayIcon();
    }

    @Override
    public void onMediaItemTransition(MediaItem mediaItem, int reason) {
        bindCurrentItem();
    }

    @Override
    public void onRepeatModeChanged(int repeatMode) {
        updateShuffleRepeat();
    }

    @Override
    public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
        updateShuffleRepeat();
    }

    @Override
    protected void onStart() {
        super.onStart();
        handler.post(ticker);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(ticker);
        visualizer.stop();
        if (controller != null) {
            controller.removeListener(this);
        }
    }
}
