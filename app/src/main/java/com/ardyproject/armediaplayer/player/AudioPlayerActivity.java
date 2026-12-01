package com.ardyproject.armediaplayer.player;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.audiofx.Equalizer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.data.AppDatabase;
import com.ardyproject.armediaplayer.data.PlaybackHistoryEntity;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.service.PlaybackService;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.ardyproject.armediaplayer.ui.AudioSpectrumSeekBar;
import com.ardyproject.armediaplayer.ui.LyricsAdapter;
import com.ardyproject.armediaplayer.utils.FormatUtils;
import com.ardyproject.armediaplayer.utils.LrcParser;
import com.ardyproject.armediaplayer.utils.SleepTimerManager;
import com.ardyproject.armediaplayer.utils.ThumbnailLoader;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class AudioPlayerActivity extends AppCompatActivity implements SleepTimerManager.SleepTimerListener {

    public static final String EXTRA_QUEUE = "extra_queue";
    public static final String EXTRA_INDEX = "extra_index";
    public static final String EXTRA_SHUFFLE = "extra_shuffle";

    private ImageView ivFullScreenAlbumArt;
    private TextView tvTitle, tvArtist, tvCurrentTime, tvTotalTime, tvVisualizerStatus, tvNoLyricsHint;
    private AudioSpectrumSeekBar spectrumSeekBar;
    private FloatingActionButton fabPlayPause;
    private ImageButton btnShuffleAudio, btnSleepTimerAudio;
    private View lyricsOverlayCard;
    private RecyclerView rvLyrics;
    private LyricsAdapter lyricsAdapter;
    private List<LrcParser.LyricLine> currentLyrics = new ArrayList<>();
    private boolean isLyricsVisible = false;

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

    private final ActivityResultLauncher<String[]> lrcPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && mediaController != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) {
                    }
                    MediaItem current = mediaController.getCurrentMediaItem();
                    if (current != null && current.localConfiguration != null) {
                        ThemeManager.setCustomLrcUri(this, current.localConfiguration.uri.toString(), uri);
                        loadLyricsForCurrentTrack();
                        Toast.makeText(this, "File lirik dimuat!", Toast.LENGTH_SHORT).show();
                    }
                }
            });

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
                if (isLyricsVisible && !currentLyrics.isEmpty()) {
                    int activeIdx = LrcParser.findActiveLineIndex(currentLyrics, pos);
                    if (activeIdx >= 0 && activeIdx != lyricsAdapter.getActiveIndex()) {
                        lyricsAdapter.setActiveIndex(activeIdx);
                        rvLyrics.smoothScrollToPosition(activeIdx);
                    }
                }
            }
            handler.postDelayed(this, 120);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_audio_player);

        // Close floating popup video if active so audio & video don't overlap
        FloatingVideoManager.requestClose();

        ivFullScreenAlbumArt = findViewById(R.id.ivFullScreenAlbumArt);
        tvTitle = findViewById(R.id.tvAudioTitle);
        tvArtist = findViewById(R.id.tvAudioArtist);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        tvVisualizerStatus = findViewById(R.id.tvVisualizerStatus);
        spectrumSeekBar = findViewById(R.id.spectrumSeekBarAudio);
        fabPlayPause = findViewById(R.id.fabPlayPauseAudio);
        btnSleepTimerAudio = findViewById(R.id.btnSleepTimerAudio);
        btnShuffleAudio = findViewById(R.id.btnShuffleAudio);
        lyricsOverlayCard = findViewById(R.id.lyricsOverlayCard);
        tvNoLyricsHint = findViewById(R.id.tvNoLyricsHint);
        rvLyrics = findViewById(R.id.rvLyrics);

        ImageButton btnBack = findViewById(R.id.btnBackAudio);
        ImageButton btnPrev = findViewById(R.id.btnPrevAudio);
        ImageButton btnNext = findViewById(R.id.btnNextAudio);
        MaterialButton btnEqualizer = findViewById(R.id.btnEqualizer);
        MaterialButton btnSpectrumTheme = findViewById(R.id.btnSpectrumTheme);
        MaterialButton btnLyrics = findViewById(R.id.btnLyrics);
        MaterialButton btnLoadLrcFile = findViewById(R.id.btnLoadLrcFile);

        rvLyrics.setLayoutManager(new LinearLayoutManager(this));
        lyricsAdapter = new LyricsAdapter(line -> {
            if (mediaController != null && line.isSynced()) {
                mediaController.seekTo(line.timestampMs);
            }
        });
        rvLyrics.setAdapter(lyricsAdapter);

        btnBack.setOnClickListener(v -> finish());
        btnSleepTimerAudio.setOnClickListener(v -> SleepTimerManager.showSleepTimerDialog(this, this::updateShuffleAndStatusUI));
        parseIntentQueue();

        fabPlayPause.setOnClickListener(v -> {
            if (mediaController == null) return;
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                FloatingVideoManager.requestClose();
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

        btnLyrics.setOnClickListener(v -> {
            isLyricsVisible = !isLyricsVisible;
            lyricsOverlayCard.setVisibility(isLyricsVisible ? View.VISIBLE : View.GONE);
            if (isLyricsVisible) {
                loadLyricsForCurrentTrack();
            }
        });

        btnLoadLrcFile.setOnClickListener(v -> lrcPickerLauncher.launch(new String[]{"*/*"}));
    }

    private void loadLyricsForCurrentTrack() {
        if (mediaController == null) return;
        MediaItem currentItem = mediaController.getCurrentMediaItem();
        if (currentItem == null || currentItem.localConfiguration == null) return;

        final Uri uri = currentItem.localConfiguration.uri;
        final String trackTitle = tvTitle.getText() != null ? tvTitle.getText().toString() : "";

        Executors.newSingleThreadExecutor().execute(() -> {
            List<LrcParser.LyricLine> loaded = LrcParser.loadLyricsForTrack(
                    getApplicationContext(), uri, trackTitle);
            runOnUiThread(() -> applyParsedLyrics(loaded));
        });
    }

    private void applyParsedLyrics(List<LrcParser.LyricLine> loaded) {
        currentLyrics = loaded != null ? loaded : new ArrayList<>();
        lyricsAdapter.setLines(currentLyrics);
        if (currentLyrics.isEmpty()) {
            tvNoLyricsHint.setVisibility(View.VISIBLE);
            rvLyrics.setVisibility(View.GONE);
        } else {
            tvNoLyricsHint.setVisibility(View.GONE);
            rvLyrics.setVisibility(View.VISIBLE);
            if (mediaController != null) {
                int idx = LrcParser.findActiveLineIndex(currentLyrics, mediaController.getCurrentPosition());
                if (idx >= 0) {
                    lyricsAdapter.setActiveIndex(idx);
                    rvLyrics.scrollToPosition(idx);
                }
            }
        }
    }

    private void recordAudioHistory() {
        if (mediaController == null) return;
        MediaItem currentItem = mediaController.getCurrentMediaItem();
        if (currentItem == null || currentItem.localConfiguration == null) return;

        Uri uri = currentItem.localConfiguration.uri;
        MediaMetadata meta = mediaController.getMediaMetadata();
        String title = meta.title != null ? meta.title.toString() : "Playing Audio";
        String artist = meta.artist != null ? meta.artist.toString() : "Unknown Artist";
        String album = meta.albumTitle != null ? meta.albumTitle.toString() : "Music";
        long dur = Math.max(0L, mediaController.getDuration());
        long pos = Math.max(0L, mediaController.getCurrentPosition());

        AppDatabase.getInstance(this).mediaDao().savePlaybackHistory(
                new PlaybackHistoryEntity(
                        uri.toString(),
                        title,
                        artist,
                        album,
                        dur,
                        false,
                        pos,
                        System.currentTimeMillis()
                )
        );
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
        SleepTimerManager.addListener(this);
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
        recordAudioHistory();
        if (isLyricsVisible) {
            loadLyricsForCurrentTrack();
        }

        mediaController.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                fabPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
                if (isPlaying) {
                    recordAudioHistory();
                }
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                updateMetadataUI();
                recordAudioHistory();
                if (isLyricsVisible) {
                    loadLyricsForCurrentTrack();
                }
            }

            @Override
            public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
                updateShuffleAndStatusUI();
            }
        });
        handler.post(progressRunnable);
    }

    @Override
    public void onSleepTimerTick(long remainingMs) {
        updateShuffleAndStatusUI();
    }

    @Override
    public void onSleepTimerFinished() {
        if (mediaController != null && mediaController.isPlaying()) {
            mediaController.pause();
        }
        updateShuffleAndStatusUI();
        Toast.makeText(this, "Waktu tidur selesai — pemutaran dijeda", Toast.LENGTH_LONG).show();
    }

    private void updateShuffleAndStatusUI() {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true);

        boolean shuffleOn = mediaController != null && mediaController.getShuffleModeEnabled();
        if (shuffleOn) {
            btnShuffleAudio.setColorFilter(tv.data);
            btnShuffleAudio.setAlpha(1.0f);
        } else {
            btnShuffleAudio.clearColorFilter();
            btnShuffleAudio.setAlpha(0.55f);
        }

        boolean sleepOn = SleepTimerManager.isRunning();
        if (btnSleepTimerAudio != null) {
            if (sleepOn) {
                btnSleepTimerAudio.setColorFilter(tv.data);
                btnSleepTimerAudio.setAlpha(1.0f);
            } else {
                btnSleepTimerAudio.clearColorFilter();
                btnSleepTimerAudio.setAlpha(0.60f);
            }
        }

        String specLabel = ThemeManager.getSpectrumThemeLabel(ThemeManager.getSpectrumTheme(this));
        String sleepPart = sleepOn ? (" | Tidur: " + SleepTimerManager.formatRemainingShort()) : "";
        tvVisualizerStatus.setText("EQ: " + eqPresets[eqPresetIndex]
                + " | Acak: " + (shuffleOn ? "ON" : "OFF")
                + " | Spectrum: " + specLabel
                + sleepPart);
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
        SleepTimerManager.removeListener(this);
        handler.removeCallbacks(progressRunnable);
        spectrumSeekBar.releaseVisualizer();
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
        super.onStop();
    }
}
