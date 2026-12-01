package com.ardyproject.armediaplayer.player;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.media.audiofx.Equalizer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.service.PlaybackService;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.ardyproject.armediaplayer.ui.AudioSpectrumSeekBar;
import com.ardyproject.armediaplayer.utils.FormatUtils;
import com.ardyproject.armediaplayer.utils.ThumbnailLoader;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class AudioPlayerActivity extends AppCompatActivity {

    public static final String EXTRA_QUEUE = "extra_queue";
    public static final String EXTRA_INDEX = "extra_index";
    public static final String EXTRA_SHUFFLE = "extra_shuffle";

    private ImageView ivFullScreenAlbumArt;
    private TextView tvTitle, tvArtist, tvCurrentTime, tvTotalTime, tvVisualizerStatus;
    private AudioSpectrumSeekBar spectrumSeekBar;
    private FloatingActionButton fabPlayPause;
    private ImageButton btnShuffleAudio;
    private MediaController mediaController;
    private ListenableFuture<MediaController> controllerFuture;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final ArrayList<MediaItemModel> queue = new ArrayList<>();
    private int startIndex = 0;
    private boolean hasNewQueueFromIntent = false;
    private boolean initialShuffleFromIntent = false;
    private int eqPresetIndex = 0;
    private final String[] eqPresets = {"Flat", "Bass Boost", "Vocal Clarity", "Rock / Live"};
    private final String[] spectrumModes = {
            ThemeManager.SPEC_BARS,
            ThemeManager.SPEC_MIRROR,
            ThemeManager.SPEC_RAINBOW,
            ThemeManager.SPEC_GLOW,
            ThemeManager.SPEC_WAVE
    };

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaController != null) {
                long duration = mediaController.getDuration();
                long pos = mediaController.getCurrentPosition();
                boolean playing = mediaController.isPlaying();
                if (duration > 0) {
                    spectrumSeekBar.setProgress(pos, duration, playing);
                    tvCurrentTime.setText(FormatUtils.formatDuration(pos));
                    tvTotalTime.setText(FormatUtils.formatDuration(duration));
                }
            }
            handler.postDelayed(this, 100);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_audio_player);

        ivFullScreenAlbumArt = findViewById(R.id.ivFullScreenAlbumArt);
        tvTitle = findViewById(R.id.tvAudioTitle);
        tvArtist = findViewById(R.id.tvAudioArtist);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        tvVisualizerStatus = findViewById(R.id.tvVisualizerStatus);
        spectrumSeekBar = findViewById(R.id.spectrumSeekBarAudio);
        fabPlayPause = findViewById(R.id.fabPlayPauseAudio);
        btnShuffleAudio = findViewById(R.id.btnShuffleAudio);
        ImageButton btnBack = findViewById(R.id.btnBackAudio);
        ImageButton btnPrev = findViewById(R.id.btnPrevAudio);
        ImageButton btnNext = findViewById(R.id.btnNextAudio);
        MaterialButton btnEqualizer = findViewById(R.id.btnEqualizer);
        MaterialButton btnSpectrumTheme = findViewById(R.id.btnSpectrumTheme);
        MaterialButton btnLyrics = findViewById(R.id.btnLyrics);

        btnBack.setOnClickListener(v -> finish());
        parseIntentQueue();

        fabPlayPause.setOnClickListener(v -> {
            if (mediaController == null) return;
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                mediaController.play();
            }
        });

        btnNext.setOnClickListener(v -> {
            if (mediaController != null && mediaController.hasNextMediaItem()) {
                mediaController.seekToNextMediaItem();
            }
        });

        btnPrev.setOnClickListener(v -> {
            if (mediaController != null && mediaController.hasPreviousMediaItem()) {
                mediaController.seekToPreviousMediaItem();
            }
        });

        btnShuffleAudio.setOnClickListener(v -> {
            if (mediaController == null) return;
            boolean nextShuffle = !mediaController.getShuffleModeEnabled();
            mediaController.setShuffleModeEnabled(nextShuffle);
            updateShuffleAndStatusUI();
            Toast.makeText(this, nextShuffle ? "Mode Acak: AKTIF" : "Mode Acak: NONAKTIF", Toast.LENGTH_SHORT).show();
        });

        spectrumSeekBar.setOnSeekListener(positionMs -> {
            if (mediaController != null) {
                mediaController.seekTo(positionMs);
            }
        });

        btnEqualizer.setOnClickListener(v -> {
            eqPresetIndex = (eqPresetIndex + 1) % eqPresets.length;
            updateShuffleAndStatusUI();
            try {
                int sessionId = PlaybackService.getCurrentAudioSessionId();
                Equalizer eq = new Equalizer(0, sessionId);
                eq.setEnabled(true);
                if (eq.getNumberOfPresets() > 0) {
                    short preset = (short) (eqPresetIndex % eq.getNumberOfPresets());
                    eq.usePreset(preset);
                }
                eq.release();
            } catch (Exception ignored) {
            }
        });

        btnSpectrumTheme.setOnClickListener(v -> {
            String current = ThemeManager.getSpectrumTheme(this);
            int idx = 0;
            for (int i = 0; i < spectrumModes.length; i++) {
                if (spectrumModes[i].equals(current)) {
                    idx = (i + 1) % spectrumModes.length;
                    break;
                }
            }
            ThemeManager.setSpectrumTheme(this, spectrumModes[idx]);
            spectrumSeekBar.reloadSpectrumStyle();
            updateShuffleAndStatusUI();
        });

        btnLyrics.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Lyrics Viewer")
                .setMessage("Track: " + tvTitle.getText() + "\nArtist: " + tvArtist.getText()
                        + "\n\n[No embedded LRC lyrics file found in this track's metadata.]")
                .setPositiveButton("Close", null)
                .show());
    }

    private void parseIntentQueue() {
        queue.clear();
        hasNewQueueFromIntent = false;
        Object rawQueue = getIntent().getSerializableExtra(EXTRA_QUEUE);
        if (rawQueue instanceof ArrayList<?>) {
            for (Object item : (ArrayList<?>) rawQueue) {
                if (item instanceof MediaItemModel) {
                    queue.add((MediaItemModel) item);
                }
            }
            if (!queue.isEmpty()) {
                hasNewQueueFromIntent = true;
            }
        }
        startIndex = getIntent().getIntExtra(EXTRA_INDEX, 0);
        initialShuffleFromIntent = getIntent().getBooleanExtra(EXTRA_SHUFFLE, false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                setupPlayer();
            } catch (Exception e) {
                Toast.makeText(this, "Playback service error", Toast.LENGTH_SHORT).show();
            }
        }, MoreExecutors.directExecutor());
    }

    private void setupPlayer() {
        if (hasNewQueueFromIntent && !queue.isEmpty()) {
            List<MediaItem> mediaItems = new ArrayList<>();
            for (MediaItemModel item : queue) {
                MediaMetadata metadata = new MediaMetadata.Builder()
                        .setTitle(item.getTitle())
                        .setArtist(item.getArtist())
                        .setAlbumTitle(item.getAlbum())
                        .build();
                mediaItems.add(new MediaItem.Builder()
                        .setUri(item.getUri())
                        .setMediaMetadata(metadata)
                        .build());
            }
            mediaController.setShuffleModeEnabled(initialShuffleFromIntent);
            mediaController.setMediaItems(mediaItems, startIndex, 0L);
            mediaController.prepare();
            mediaController.play();
            hasNewQueueFromIntent = false;
        }

        spectrumSeekBar.reloadSpectrumStyle();
        spectrumSeekBar.attachAudioSession(PlaybackService.getCurrentAudioSessionId());
        updateMetadataUI();
        updateShuffleAndStatusUI();

        mediaController.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                fabPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                updateMetadataUI();
            }

            @Override
            public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
                updateShuffleAndStatusUI();
            }
        });
        handler.post(progressRunnable);
    }

    private void updateShuffleAndStatusUI() {
        boolean shuffleOn = mediaController != null && mediaController.getShuffleModeEnabled();
        if (shuffleOn) {
            TypedValue tv = new TypedValue();
            getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true);
            btnShuffleAudio.setColorFilter(tv.data);
            btnShuffleAudio.setAlpha(1.0f);
        } else {
            btnShuffleAudio.clearColorFilter();
            btnShuffleAudio.setAlpha(0.55f);
        }
        String specLabel = ThemeManager.getSpectrumThemeLabel(ThemeManager.getSpectrumTheme(this));
        tvVisualizerStatus.setText("EQ: " + eqPresets[eqPresetIndex]
                + " | Acak: " + (shuffleOn ? "ON" : "OFF")
                + " | Spectrum: " + specLabel);
    }

    private void updateMetadataUI() {
        if (mediaController == null) return;
        MediaMetadata meta = mediaController.getMediaMetadata();
        tvTitle.setText(meta.title != null ? meta.title : "Playing Audio");
        tvArtist.setText(meta.artist != null ? meta.artist : "AR Media Player");
        fabPlayPause.setImageResource(mediaController.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);

        MediaItem currentItem = mediaController.getCurrentMediaItem();
        if (currentItem != null && currentItem.localConfiguration != null) {
            Uri uri = currentItem.localConfiguration.uri;
            Executors.newSingleThreadExecutor().execute(() -> {
                Bitmap art = ThumbnailLoader.extractBitmapSync(this, uri, false, 1080);
                runOnUiThread(() -> {
                    if (art != null) {
                        ivFullScreenAlbumArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        ivFullScreenAlbumArt.setImageBitmap(art);
                    } else {
                        ivFullScreenAlbumArt.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                        ivFullScreenAlbumArt.setImageResource(R.drawable.ic_music);
                    }
                });
            });
        }
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(progressRunnable);
        spectrumSeekBar.releaseVisualizer();
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
        super.onStop();
    }
}
