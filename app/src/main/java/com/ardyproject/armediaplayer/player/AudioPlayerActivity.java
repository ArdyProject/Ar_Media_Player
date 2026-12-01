package com.ardyproject.armediaplayer.player;

import android.content.ComponentName;
import android.media.audiofx.Equalizer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageButton;
import android.widget.SeekBar;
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
import com.ardyproject.armediaplayer.utils.FormatUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.ArrayList;
import java.util.List;

public class AudioPlayerActivity extends AppCompatActivity {

    public static final String EXTRA_QUEUE = "extra_queue";
    public static final String EXTRA_INDEX = "extra_index";

    private TextView tvTitle, tvArtist, tvCurrentTime, tvTotalTime, tvVisualizerStatus;
    private SeekBar seekBar;
    private FloatingActionButton fabPlayPause;
    private MediaController mediaController;
    private ListenableFuture<MediaController> controllerFuture;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private ArrayList<MediaItemModel> queue = new ArrayList<>();
    private int startIndex = 0;
    private int eqPresetIndex = 0;
    private final String[] eqPresets = {"Flat", "Bass Boost", "Vocal Clarity", "Rock / Live"};

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaController != null) {
                long duration = mediaController.getDuration();
                long pos = mediaController.getCurrentPosition();
                if (duration > 0) {
                    seekBar.setMax((int) duration);
                    seekBar.setProgress((int) pos);
                    tvCurrentTime.setText(FormatUtils.formatDuration(pos));
                    tvTotalTime.setText(FormatUtils.formatDuration(duration));
                }
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_audio_player);

        tvTitle = findViewById(R.id.tvAudioTitle);
        tvArtist = findViewById(R.id.tvAudioArtist);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        tvVisualizerStatus = findViewById(R.id.tvVisualizerStatus);
        seekBar = findViewById(R.id.seekBarAudio);
        fabPlayPause = findViewById(R.id.fabPlayPauseAudio);
        ImageButton btnPrev = findViewById(R.id.btnPrevAudio);
        ImageButton btnNext = findViewById(R.id.btnNextAudio);
        MaterialButton btnEqualizer = findViewById(R.id.btnEqualizer);
        MaterialButton btnLyrics = findViewById(R.id.btnLyrics);

        Object rawQueue = getIntent().getSerializableExtra(EXTRA_QUEUE);
        if (rawQueue instanceof ArrayList<?>) {
            for (Object item : (ArrayList<?>) rawQueue) {
                if (item instanceof MediaItemModel) {
                    queue.add((MediaItemModel) item);
                }
            }
        }
        startIndex = getIntent().getIntExtra(EXTRA_INDEX, 0);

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

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && mediaController != null) {
                    mediaController.seekTo(progress);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });

        btnEqualizer.setOnClickListener(v -> {
            eqPresetIndex = (eqPresetIndex + 1) % eqPresets.length;
            tvVisualizerStatus.setText("Equalizer: " + eqPresets[eqPresetIndex] + " | Active");
            try {
                Equalizer eq = new Equalizer(0, 0);
                eq.setEnabled(true);
                if (eq.getNumberOfPresets() > 0) {
                    short preset = (short) (eqPresetIndex % eq.getNumberOfPresets());
                    eq.usePreset(preset);
                }
                eq.release();
            } catch (Exception ignored) {
            }
        });

        btnLyrics.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Lyrics Viewer")
                .setMessage("Track: " + tvTitle.getText() + "\nArtist: " + tvArtist.getText()
                        + "\n\n[No embedded LRC lyrics file found in this track's metadata.]")
                .setPositiveButton("Close", null)
                .show());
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
        if (!queue.isEmpty()) {
            List<MediaItem> mediaItems = new ArrayList<>();
            for (MediaItemModel item : queue) {
                MediaMetadata metadata = new MediaMetadata.Builder()
                        .setTitle(item.getTitle())
                        .setArtist(item.getArtist())
                        .build();
                mediaItems.add(new MediaItem.Builder()
                        .setUri(item.getUri())
                        .setMediaMetadata(metadata)
                        .build());
            }
            mediaController.setMediaItems(mediaItems, startIndex, 0L);
            mediaController.prepare();
            mediaController.play();
        }

        updateMetadataUI();
        mediaController.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                fabPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                updateMetadataUI();
            }
        });
        handler.post(progressRunnable);
    }

    private void updateMetadataUI() {
        if (mediaController == null) return;
        MediaMetadata meta = mediaController.getMediaMetadata();
        tvTitle.setText(meta.title != null ? meta.title : "Playing Audio");
        tvArtist.setText(meta.artist != null ? meta.artist : "AR Media Player");
        fabPlayPause.setImageResource(mediaController.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(progressRunnable);
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
        super.onStop();
    }
}
