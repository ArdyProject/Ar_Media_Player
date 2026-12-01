package com.ardyproject.armediaplayer.player;

import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.data.AppDatabase;
import com.ardyproject.armediaplayer.data.PlaybackHistoryEntity;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.service.PlaybackService;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.ardyproject.armediaplayer.ui.AudioSpectrumSeekBar;
import com.ardyproject.armediaplayer.utils.FormatUtils;
import com.ardyproject.armediaplayer.utils.SleepTimerManager;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.ArrayList;
import java.util.List;

public class VideoPlayerActivity extends AppCompatActivity implements SleepTimerManager.SleepTimerListener {

    public static final String EXTRA_VIDEO_QUEUE = "extra_video_queue";
    public static final String EXTRA_VIDEO_INDEX = "extra_video_index";
    public static final String EXTRA_START_POSITION_MS = "extra_start_position_ms";

    private static final String ACTION_PIP_CONTROL = "com.ardyproject.armediaplayer.ACTION_PIP_CONTROL";
    private static final String EXTRA_PIP_CONTROL_TYPE = "pip_control_type";
    private static final int PIP_CONTROL_PREV = 1;
    private static final int PIP_CONTROL_PLAY_PAUSE = 2;
    private static final int PIP_CONTROL_NEXT = 3;

    private PlayerView playerView;
    private ExoPlayer exoPlayer;
    private TextView tvVideoTitle, tvGestureIndicator, tvCurrentTime, tvTotalTime;
    private View videoTopOverlay, videoBottomOverlay;
    private ImageButton btnPlayPause, btnVideoSleepTimer;
    private AudioSpectrumSeekBar spectrumSeekBar;

    private final ArrayList<MediaItemModel> videoQueue = new ArrayList<>();
    private int startIndex = 0;
    private long explicitStartPosMs = -1L;

    private AudioManager audioManager;
    private GestureDetector gestureDetector;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean overlaysVisible = true;

    private boolean isHorizontalSeeking = false;
    private long seekStartPositionMs = 0L;
    private long pendingSeekTargetMs = -1L;

    private final BroadcastReceiver pipActionReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !ACTION_PIP_CONTROL.equals(intent.getAction()) || exoPlayer == null) {
                return;
            }
            int type = intent.getIntExtra(EXTRA_PIP_CONTROL_TYPE, 0);
            if (type == PIP_CONTROL_PLAY_PAUSE) {
                if (exoPlayer.isPlaying()) {
                    exoPlayer.pause();
                } else {
                    stopBackgroundMusic();
                    exoPlayer.play();
                }
                updatePipParams();
            } else if (type == PIP_CONTROL_PREV) {
                if (exoPlayer.hasPreviousMediaItem()) {
                    saveCurrentVideoProgress();
                    exoPlayer.seekToPreviousMediaItem();
                } else {
                    exoPlayer.seekTo(0L);
                }
            } else if (type == PIP_CONTROL_NEXT) {
                if (exoPlayer.hasNextMediaItem()) {
                    saveCurrentVideoProgress();
                    exoPlayer.seekToNextMediaItem();
                }
            }
        }
    };

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (exoPlayer != null && !isHorizontalSeeking) {
                long duration = exoPlayer.getDuration();
                long pos = exoPlayer.getCurrentPosition();
                boolean playing = exoPlayer.isPlaying();
                updateKeepScreenOn(playing);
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
        super.onCreate(savedInstanceState);
        updateKeepScreenOn(true);
        setContentView(R.layout.activity_video_player);

        // Close any existing floating popup and stop background music
        FloatingVideoManager.requestClose();
        stopBackgroundMusic();

        ContextCompat.registerReceiver(
                this,
                pipActionReceiver,
                new IntentFilter(ACTION_PIP_CONTROL),
                ContextCompat.RECEIVER_NOT_EXPORTED
        );

        playerView = findViewById(R.id.playerView);
        tvVideoTitle = findViewById(R.id.tvVideoTitle);
        tvGestureIndicator = findViewById(R.id.tvGestureIndicator);
        tvCurrentTime = findViewById(R.id.tvVideoCurrentTime);
        tvTotalTime = findViewById(R.id.tvVideoTotalTime);
        videoTopOverlay = findViewById(R.id.videoTopOverlay);
        videoBottomOverlay = findViewById(R.id.videoBottomOverlay);
        btnPlayPause = findViewById(R.id.btnVideoPlayPause);
        spectrumSeekBar = findViewById(R.id.spectrumSeekBarVideo);

        ImageButton btnBack = findViewById(R.id.btnVideoBack);
        btnVideoSleepTimer = findViewById(R.id.btnVideoSleepTimer);
        ImageButton btnRotate = findViewById(R.id.btnVideoRotate);
        ImageButton btnPopup = findViewById(R.id.btnVideoPopup);
        ImageButton btnPip = findViewById(R.id.btnVideoPip);
        ImageButton btnPrev = findViewById(R.id.btnVideoPrev);
        ImageButton btnNext = findViewById(R.id.btnVideoNext);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        Object rawQueue = getIntent().getSerializableExtra(EXTRA_VIDEO_QUEUE);
        if (rawQueue instanceof ArrayList<?>) {
            for (Object item : (ArrayList<?>) rawQueue) {
                if (item instanceof MediaItemModel) {
                    videoQueue.add((MediaItemModel) item);
                }
            }
        }
        startIndex = getIntent().getIntExtra(EXTRA_VIDEO_INDEX, 0);
        explicitStartPosMs = getIntent().getLongExtra(EXTRA_START_POSITION_MS, -1L);

        btnBack.setOnClickListener(v -> finish());
        btnVideoSleepTimer.setOnClickListener(v -> SleepTimerManager.showSleepTimerDialog(this, this::updateSleepButtonState));
        updateSleepButtonState();
        btnRotate.setOnClickListener(v -> toggleScreenOrientation());
        btnPopup.setOnClickListener(v -> openInFloatingPopup());
        btnPip.setOnClickListener(v -> enterPipMode());

        btnPlayPause.setOnClickListener(v -> {
            if (exoPlayer == null) return;
            if (exoPlayer.isPlaying()) {
                exoPlayer.pause();
            } else {
                stopBackgroundMusic();
                exoPlayer.play();
            }
        });

        btnNext.setOnClickListener(v -> {
            if (exoPlayer != null && exoPlayer.hasNextMediaItem()) {
                saveCurrentVideoProgress();
                exoPlayer.seekToNextMediaItem();
            }
        });

        btnPrev.setOnClickListener(v -> {
            if (exoPlayer != null && exoPlayer.hasPreviousMediaItem()) {
                saveCurrentVideoProgress();
                exoPlayer.seekToPreviousMediaItem();
            }
        });

        spectrumSeekBar.setOnSeekListener(positionMs -> {
            if (exoPlayer != null) {
                exoPlayer.seekTo(positionMs);
                saveCurrentVideoProgress();
            }
        });

        setupGestures();
        initializePlayer();
    }

    private void openInFloatingPopup() {
        if (exoPlayer == null || videoQueue.isEmpty()) return;
        int currentIdx = exoPlayer.getCurrentMediaItemIndex();
        if (currentIdx < 0 || currentIdx >= videoQueue.size()) {
            currentIdx = startIndex;
        }
        long currentPos = Math.max(0L, exoPlayer.getCurrentPosition());
        saveCurrentVideoProgress();
        exoPlayer.pause();
        FloatingVideoManager.startPopup(videoQueue, currentIdx, currentPos);
        finish();
    }

    private void updateKeepScreenOn(boolean keepOn) {
        if (keepOn) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        if (playerView != null) {
            playerView.setKeepScreenOn(keepOn);
        }
    }

    private void toggleScreenOrientation() {
        int currentOrientation = getResources().getConfiguration().orientation;
        if (currentOrientation == Configuration.ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            showTemporaryIndicator("Orientasi: Portrait");
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            showTemporaryIndicator("Orientasi: Landscape");
        }
    }

    private void showTemporaryIndicator(String text) {
        tvGestureIndicator.removeCallbacks(hideIndicatorRunnable);
        showGestureText(text);
        tvGestureIndicator.postDelayed(hideIndicatorRunnable, 900);
    }

    private final Runnable hideIndicatorRunnable = () -> {
        if (tvGestureIndicator != null) {
            tvGestureIndicator.setVisibility(View.GONE);
        }
    };

    private void stopBackgroundMusic() {
        PlaybackService.pauseAudioIfPlaying();
        try {
            SessionToken token = new SessionToken(this, new ComponentName(this, PlaybackService.class));
            ListenableFuture<MediaController> future = new MediaController.Builder(this, token).buildAsync();
            future.addListener(() -> {
                try {
                    MediaController controller = future.get();
                    if (controller != null && controller.isPlaying()) {
                        controller.pause();
                    }
                    MediaController.releaseFuture(future);
                } catch (Exception ignored) {
                }
            }, MoreExecutors.directExecutor());
        } catch (Exception ignored) {
        }
    }

    private void initializePlayer() {
        exoPlayer = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(exoPlayer);

        List<MediaItem> mediaItems = new ArrayList<>();
        for (MediaItemModel model : videoQueue) {
            mediaItems.add(MediaItem.fromUri(model.getUri()));
        }

        if (!mediaItems.isEmpty()) {
            MediaItemModel currentModel = videoQueue.get(startIndex);
            tvVideoTitle.setText(currentModel.getTitle());

            long resumePos = 0L;
            if (explicitStartPosMs >= 0L) {
                resumePos = explicitStartPosMs;
            } else if (ThemeManager.isVideoResumeEnabled(this)) {
                Long saved = AppDatabase.getInstance(this).mediaDao().getSavedPosition(currentModel.getUriString());
                if (saved != null && saved > 2000L) {
                    resumePos = saved;
                }
            }

            exoPlayer.setMediaItems(mediaItems, startIndex, resumePos);
            exoPlayer.prepare();
            exoPlayer.play();
            saveCurrentVideoProgress();
        }

        spectrumSeekBar.reloadSpectrumStyle();
        spectrumSeekBar.attachAudioSession(exoPlayer.getAudioSessionId());
        updatePipParams();

        exoPlayer.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                btnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
                updateKeepScreenOn(isPlaying);
                updatePipParams();
                if (isPlaying) {
                    stopBackgroundMusic();
                }
                saveCurrentVideoProgress();
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                int idx = exoPlayer.getCurrentMediaItemIndex();
                if (idx >= 0 && idx < videoQueue.size()) {
                    tvVideoTitle.setText(videoQueue.get(idx).getTitle());
                    saveCurrentVideoProgress();
                }
                updatePipParams();
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_ENDED) {
                    updateKeepScreenOn(false);
                    updatePipParams();
                    saveCurrentVideoProgress();
                    if (!ThemeManager.isAutoNextEnabled(VideoPlayerActivity.this)) {
                        exoPlayer.pause();
                    }
                }
            }
        });

        handler.post(progressRunnable);
    }

    private void saveCurrentVideoProgress() {
        if (exoPlayer != null && !videoQueue.isEmpty()) {
            int idx = exoPlayer.getCurrentMediaItemIndex();
            if (idx >= 0 && idx < videoQueue.size()) {
                MediaItemModel model = videoQueue.get(idx);
                long pos = Math.max(0L, exoPlayer.getCurrentPosition());
                long dur = Math.max(model.getDuration(), exoPlayer.getDuration());
                AppDatabase.getInstance(this).mediaDao().savePlaybackHistory(
                        new PlaybackHistoryEntity(
                                model.getUriString(),
                                model.getTitle(),
                                model.getArtist(),
                                model.getAlbum(),
                                dur,
                                true,
                                pos,
                                System.currentTimeMillis()
                        )
                );
            }
        }
    }

    private void setupGestures() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                isHorizontalSeeking = false;
                pendingSeekTargetMs = -1L;
                if (exoPlayer != null) {
                    seekStartPositionMs = exoPlayer.getCurrentPosition();
                }
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                toggleOverlays();
                return true;
            }

            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (exoPlayer == null) return false;
                float halfWidth = playerView.getWidth() / 2f;
                long delta = e.getX() < halfWidth ? -10_000L : 10_000L;
                long dur = Math.max(0L, exoPlayer.getDuration());
                long target = Math.max(0L, Math.min(dur, exoPlayer.getCurrentPosition() + delta));
                exoPlayer.seekTo(target);
                showTemporaryIndicator((delta > 0 ? "+10s  " : "-10s  ") + FormatUtils.formatDuration(target));
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, @NonNull MotionEvent e2, float distanceX, float distanceY) {
                if (e1 == null || exoPlayer == null) return false;
                float totalDx = e2.getX() - e1.getX();
                float totalDy = e1.getY() - e2.getY();

                if (isHorizontalSeeking || Math.abs(totalDx) > Math.abs(totalDy) && Math.abs(totalDx) > 24f) {
                    isHorizontalSeeking = true;
                    long duration = exoPlayer.getDuration();
                    if (duration > 0) {
                        float width = Math.max(1, playerView.getWidth());
                        long maxSwipeRangeMs = Math.min(duration, 90_000L);
                        long deltaMs = (long) ((totalDx / width) * maxSwipeRangeMs);
                        pendingSeekTargetMs = Math.max(0L, Math.min(duration, seekStartPositionMs + deltaMs));

                        long diffSec = (pendingSeekTargetMs - seekStartPositionMs) / 1000L;
                        String sign = diffSec >= 0 ? "+" : "";
                        showGestureText(sign + diffSec + "s  (" + FormatUtils.formatDuration(pendingSeekTargetMs)
                                + " / " + FormatUtils.formatDuration(duration) + ")");
                        spectrumSeekBar.setProgress(pendingSeekTargetMs, duration, false);
                        tvCurrentTime.setText(FormatUtils.formatDuration(pendingSeekTargetMs));
                    }
                    return true;
                } else if (Math.abs(distanceY) > Math.abs(distanceX)) {
                    float screenWidth = playerView.getWidth();
                    if (e1.getX() < screenWidth / 2f) {
                        adjustBrightness(distanceY > 0 ? 0.04f : -0.04f);
                    } else {
                        adjustVolume(distanceY > 0 ? 1 : -1);
                    }
                    return true;
                }
                return false;
            }
        });

        playerView.setOnTouchListener((v, event) -> {
            gestureDetector.onTouchEvent(event);
            if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (isHorizontalSeeking && pendingSeekTargetMs >= 0 && exoPlayer != null) {
                    exoPlayer.seekTo(pendingSeekTargetMs);
                }
                isHorizontalSeeking = false;
                pendingSeekTargetMs = -1L;
                tvGestureIndicator.postDelayed(hideIndicatorRunnable, 850);
            }
            return true;
        });
    }

    private void showGestureText(String text) {
        tvGestureIndicator.setVisibility(View.VISIBLE);
        tvGestureIndicator.setText(text);
    }

    private void toggleOverlays() {
        overlaysVisible = !overlaysVisible;
        int vis = overlaysVisible ? View.VISIBLE : View.GONE;
        videoTopOverlay.setVisibility(vis);
        videoBottomOverlay.setVisibility(vis);
    }

    private void adjustBrightness(float delta) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        float brightness = lp.screenBrightness;
        if (brightness < 0) brightness = 0.5f;
        brightness = Math.max(0.05f, Math.min(1.0f, brightness + delta));
        lp.screenBrightness = brightness;
        getWindow().setAttributes(lp);
        showGestureText("Brightness: " + Math.round(brightness * 100) + "%");
    }

    private void adjustVolume(int direction) {
        if (audioManager == null) return;
        int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        int nextVol = Math.max(0, Math.min(maxVol, curVol + direction));
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0);

        int pct = Math.round((nextVol * 100f) / Math.max(1, maxVol));
        showGestureText("Volume: " + pct + "%");
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private PictureInPictureParams buildPipParams() {
        boolean isPlaying = exoPlayer != null && exoPlayer.isPlaying();
        ArrayList<RemoteAction> actions = new ArrayList<>();

        Intent prevIntent = new Intent(ACTION_PIP_CONTROL)
                .setPackage(getPackageName())
                .putExtra(EXTRA_PIP_CONTROL_TYPE, PIP_CONTROL_PREV);
        PendingIntent prevPending = PendingIntent.getBroadcast(
                this,
                PIP_CONTROL_PREV,
                prevIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        actions.add(new RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_prev),
                "Previous",
                "Previous Video",
                prevPending
        ));

        Intent playPauseIntent = new Intent(ACTION_PIP_CONTROL)
                .setPackage(getPackageName())
                .putExtra(EXTRA_PIP_CONTROL_TYPE, PIP_CONTROL_PLAY_PAUSE);
        PendingIntent playPausePending = PendingIntent.getBroadcast(
                this,
                PIP_CONTROL_PLAY_PAUSE,
                playPauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        int iconRes = isPlaying ? R.drawable.ic_pause : R.drawable.ic_play;
        String label = isPlaying ? "Pause" : "Play";
        actions.add(new RemoteAction(
                Icon.createWithResource(this, iconRes),
                label,
                label + " Video",
                playPausePending
        ));

        Intent nextIntent = new Intent(ACTION_PIP_CONTROL)
                .setPackage(getPackageName())
                .putExtra(EXTRA_PIP_CONTROL_TYPE, PIP_CONTROL_NEXT);
        PendingIntent nextPending = PendingIntent.getBroadcast(
                this,
                PIP_CONTROL_NEXT,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        actions.add(new RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_next),
                "Next",
                "Next Video",
                nextPending
        ));

        return new PictureInPictureParams.Builder()
                .setAspectRatio(new Rational(16, 9))
                .setActions(actions)
                .build();
    }

    private void updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                setPictureInPictureParams(buildPipParams());
            } catch (Exception ignored) {
            }
        }
    }

    private void enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPictureInPictureMode(buildPipParams());
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, @NonNull Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        int vis = isInPictureInPictureMode ? View.GONE : View.VISIBLE;
        videoTopOverlay.setVisibility(vis);
        videoBottomOverlay.setVisibility(vis);
        updatePipParams();
    }

    private void updateSleepButtonState() {
        if (btnVideoSleepTimer == null) return;
        if (SleepTimerManager.isRunning()) {
            btnVideoSleepTimer.setColorFilter(0xFF38BDF8);
            btnVideoSleepTimer.setAlpha(1.0f);
        } else {
            btnVideoSleepTimer.clearColorFilter();
            btnVideoSleepTimer.setAlpha(0.65f);
        }
    }

    @Override
    public void onSleepTimerTick(long remainingMs) {
        updateSleepButtonState();
    }

    @Override
    public void onSleepTimerFinished() {
        updateSleepButtonState();
        if (exoPlayer != null && exoPlayer.isPlaying()) {
            exoPlayer.pause();
        }
        updateKeepScreenOn(false);
        showTemporaryIndicator("Waktu tidur selesai");
    }

    @Override
    protected void onResume() {
        super.onResume();
        SleepTimerManager.addListener(this);
        updateSleepButtonState();
        updateKeepScreenOn(exoPlayer != null && exoPlayer.isPlaying());
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveCurrentVideoProgress();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) {
            return;
        }
        updateKeepScreenOn(false);
        if (exoPlayer != null) {
            exoPlayer.pause();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(pipActionReceiver);
        } catch (Exception ignored) {
        }
        SleepTimerManager.removeListener(this);
        updateKeepScreenOn(false);
        saveCurrentVideoProgress();
        handler.removeCallbacks(progressRunnable);
        spectrumSeekBar.releaseVisualizer();
        if (exoPlayer != null) {
            exoPlayer.release();
            exoPlayer = null;
        }
        super.onDestroy();
    }
}
