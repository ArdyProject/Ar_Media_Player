package com.ardy.armediaplayer.ui.player;

import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.data.db.VideoProgressEntity;
import com.ardy.armediaplayer.data.repository.MediaRepository;
import com.ardy.armediaplayer.player.PlaybackHelper;
import com.ardy.armediaplayer.utils.FormatUtil;
import com.ardy.armediaplayer.utils.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@OptIn(markerClass = UnstableApi.class)
public class VideoPlayerActivity extends AppCompatActivity implements Player.Listener {

    public static final String EXTRA_MEDIA_ID = "media_id";
    public static final String EXTRA_QUEUE = "queue";

    private PlayerView playerView;
    private TextView hint;
    private ImageButton lockButton;
    private MediaController controller;
    private AudioManager audioManager;

    private boolean locked;
    private boolean gestureModeDecided;
    private boolean adjustingVolume;
    private boolean adjustingBrightness;
    private boolean seeking;
    private float startX;
    private float startY;
    private int startVolume;
    private float startBrightness;
    private long seekStartPosition;
    private long seekTarget;
    private GestureDetector gestureDetector;

    private final ActivityResultLauncher<String[]> subtitlePicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && controller != null) {
                    applySubtitle(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_player);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        playerView = findViewById(R.id.player_view);
        hint = findViewById(R.id.txt_hint);
        lockButton = findViewById(R.id.btn_lock);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        lockButton.setOnClickListener(v -> {
            locked = !locked;
            lockButton.setImageResource(locked ? R.drawable.ic_lock : R.drawable.ic_lock_open);
            playerView.setUseController(!locked);
            Toast.makeText(this, locked ? "Screen locked" : "Screen unlocked", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btn_subtitle).setOnClickListener(v -> subtitlePicker.launch(new String[]{"*/*"}));
        findViewById(R.id.btn_speed).setOnClickListener(v -> showSpeedDialog());
        findViewById(R.id.btn_aspect).setOnClickListener(v -> cycleAspect());
        findViewById(R.id.btn_orientation).setOnClickListener(v -> cycleOrientation());
        findViewById(R.id.btn_pip).setOnClickListener(v -> enterPip());

        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (locked || controller == null) {
                    return false;
                }
                if (e.getX() < playerView.getWidth() / 2f) {
                    long target = Math.max(0, controller.getCurrentPosition() - 10000L);
                    controller.seekTo(target);
                    showHint("-10s  " + FormatUtil.duration(target));
                } else {
                    long target = Math.min(controller.getDuration(), controller.getCurrentPosition() + 10000L);
                    controller.seekTo(target);
                    showHint("+10s  " + FormatUtil.duration(target));
                }
                return true;
            }
        });

        playerView.setOnTouchListener((view, event) -> handleGesture(event));

        loadQueue();
    }

    private void loadQueue() {
        final Uri directUri = getIntent().getData();
        if (directUri != null) {
            playDirect(directUri);
            return;
        }
        final String mediaId = getIntent().getStringExtra(EXTRA_MEDIA_ID);
        ArrayList<String> queue = getIntent().getStringArrayListExtra(EXTRA_QUEUE);
        if (queue == null || queue.isEmpty()) {
            queue = new ArrayList<>();
            if (mediaId != null) {
                queue.add(mediaId);
            }
        }
        MediaRepository.get().loadSongs(queue, this::startPlayback);
    }

    private void playDirect(Uri uri) {
        String name = uri.getLastPathSegment();
        MediaItem item = new MediaItem.Builder()
                .setUri(uri)
                .setMediaMetadata(new androidx.media3.common.MediaMetadata.Builder()
                        .setTitle(name == null ? "Video" : name)
                        .build())
                .build();
        PlaybackHelper.withController(this, c -> {
            controller = c;
            playerView.setPlayer(controller);
            controller.addListener(this);
            controller.setMediaItem(item);
            controller.prepare();
            controller.play();
        });
    }

    private void startPlayback(List<MediaEntity> songs) {
        if (songs.isEmpty()) {
            Toast.makeText(this, "That video is no longer available", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        List<MediaItem> items = new ArrayList<>();
        for (MediaEntity song : songs) {
            items.add(PlaybackHelper.toMediaItem(song));
        }
        final MediaEntity first = songs.get(0);

        PlaybackHelper.withController(this, c -> {
            controller = c;
            playerView.setPlayer(controller);
            controller.addListener(this);
            controller.setMediaItems(items, 0, 0L);
            controller.prepare();
            controller.play();

            if (Settings.resumeVideo(this)) {
                offerResume(first);
            }
            String subtitle = Settings.subtitleFor(this, first.id);
            if (subtitle != null) {
                applySubtitle(Uri.parse(subtitle));
            }
        });
    }

    private void offerResume(MediaEntity entity) {
        App.get().io().execute(() -> {
            final VideoProgressEntity progress = App.get().db().mediaDao().videoProgress(entity.id);
            if (progress == null || progress.positionMs < 5000L) {
                return;
            }
            if (progress.durationMs > 0 && progress.positionMs > progress.durationMs - 10000L) {
                return;
            }
            runOnUiThread(() -> showResumeDialog(progress));
        });
    }

    private void showResumeDialog(VideoProgressEntity progress) {
        if (controller == null) {
            return;
        }
        controller.pause();
        new AlertDialog.Builder(this)
                .setTitle("Resume playback?")
                .setMessage("Continue from " + FormatUtil.duration(progress.positionMs) + "?")
                .setPositiveButton("Resume", (dialog, which) -> {
                    controller.seekTo(progress.positionMs);
                    controller.play();
                })
                .setNegativeButton("Start over", (dialog, which) -> {
                    controller.seekTo(0L);
                    controller.play();
                })
                .setCancelable(false)
                .show();
    }

    private boolean handleGesture(MotionEvent event) {
        gestureDetector.onTouchEvent(event);
        if (locked || controller == null) {
            return true;
        }
        int width = playerView.getWidth();
        int height = playerView.getHeight();
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getX();
                startY = event.getY();
                gestureModeDecided = false;
                adjustingVolume = false;
                adjustingBrightness = false;
                seeking = false;
                startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                startBrightness = getWindow().getAttributes().screenBrightness;
                if (startBrightness < 0) {
                    startBrightness = 0.5f;
                }
                seekStartPosition = controller.getCurrentPosition();
                seekTarget = seekStartPosition;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - startX;
                float dy = event.getY() - startY;
                if (!gestureModeDecided) {
                    if (Math.abs(dx) > 24f || Math.abs(dy) > 24f) {
                        gestureModeDecided = true;
                        if (Math.abs(dx) > Math.abs(dy)) {
                            seeking = true;
                        } else if (startX > width * 0.6f) {
                            adjustingVolume = true;
                        } else {
                            adjustingBrightness = true;
                        }
                    }
                }
                if (seeking) {
                    long delta = (long) (dx / width * 90000L);
                    seekTarget = Math.max(0, Math.min(controller.getDuration(), seekStartPosition + delta));
                    showHint(FormatUtil.duration(seekTarget) + " / " + FormatUtil.duration(controller.getDuration()));
                } else if (adjustingVolume) {
                    int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int target = (int) (startVolume + (-dy / height) * max);
                    target = Math.max(0, Math.min(max, target));
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
                    showHint("Volume " + (int) ((float) target / max * 100) + "%");
                } else if (adjustingBrightness) {
                    float target = startBrightness + (-dy / height);
                    target = Math.max(0.05f, Math.min(1f, target));
                    WindowManager.LayoutParams params = getWindow().getAttributes();
                    params.screenBrightness = target;
                    getWindow().setAttributes(params);
                    showHint("Brightness " + (int) (target * 100) + "%");
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (seeking) {
                    controller.seekTo(seekTarget);
                }
                seeking = false;
                adjustingVolume = false;
                adjustingBrightness = false;
                hint.setVisibility(View.GONE);
                return true;
            default:
                return false;
        }
    }

    private void showHint(String text) {
        hint.setText(text);
        hint.setVisibility(View.VISIBLE);
    }

    private void applySubtitle(Uri uri) {
        if (controller == null) {
            return;
        }
        MediaItem current = controller.getCurrentMediaItem();
        if (current == null) {
            return;
        }
        String mime = uri.toString().toLowerCase().endsWith(".vtt")
                ? androidx.media3.common.MimeTypes.TEXT_VTT
                : androidx.media3.common.MimeTypes.APPLICATION_SUBRIP;
        MediaItem.SubtitleConfiguration subtitle = new MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mime)
                .setLanguage("und")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build();
        MediaItem updated = current.buildUpon()
                .setSubtitleConfigurations(Collections.singletonList(subtitle))
                .build();
        long position = controller.getCurrentPosition();
        controller.replaceMediaItem(controller.getCurrentMediaItemIndex(), updated);
        controller.seekTo(position);
        if (current.mediaId != null) {
            Settings.setSubtitleFor(this, current.mediaId, uri.toString());
        }
        Toast.makeText(this, "Subtitle loaded", Toast.LENGTH_SHORT).show();
    }

    private void showSpeedDialog() {
        final String[] labels = {"0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x"};
        final float[] values = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f};
        new AlertDialog.Builder(this)
                .setTitle("Playback speed")
                .setItems(labels, (dialog, which) -> {
                    if (controller != null) {
                        controller.setPlaybackSpeed(values[which]);
                    }
                })
                .show();
    }

    private void cycleAspect() {
        int mode = playerView.getResizeMode();
        if (mode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
            Toast.makeText(this, "Aspect: fill", Toast.LENGTH_SHORT).show();
        } else if (mode == AspectRatioFrameLayout.RESIZE_MODE_FILL) {
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
            Toast.makeText(this, "Aspect: zoom", Toast.LENGTH_SHORT).show();
        } else {
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
            Toast.makeText(this, "Aspect: fit", Toast.LENGTH_SHORT).show();
        }
    }

    private void cycleOrientation() {
        int current = getRequestedOrientation();
        if (current == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            Toast.makeText(this, "Portrait", Toast.LENGTH_SHORT).show();
        } else if (current == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            Toast.makeText(this, "Automatic rotation", Toast.LENGTH_SHORT).show();
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            Toast.makeText(this, "Landscape", Toast.LENGTH_SHORT).show();
        }
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(this, "Picture-in-Picture needs Android 8 or newer", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            PictureInPictureParams.Builder builder = new PictureInPictureParams.Builder();
            int width = playerView.getWidth();
            int height = playerView.getHeight();
            if (width > 0 && height > 0) {
                builder.setAspectRatio(new Rational(width, height));
            }
            enterPictureInPictureMode(builder.build());
        } catch (Exception e) {
            Toast.makeText(this, "Picture-in-Picture is not available here", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && controller != null && controller.isPlaying()) {
            enterPip();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, @NonNull Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        int visibility = isInPictureInPictureMode ? View.GONE : View.VISIBLE;
        findViewById(R.id.btn_subtitle).setVisibility(visibility);
        findViewById(R.id.btn_speed).setVisibility(visibility);
        findViewById(R.id.btn_aspect).setVisibility(visibility);
        findViewById(R.id.btn_orientation).setVisibility(visibility);
        findViewById(R.id.btn_pip).setVisibility(visibility);
        lockButton.setVisibility(visibility);
        if (isInPictureInPictureMode) {
            hint.setVisibility(View.GONE);
        }
    }

    @Override
    public void onPlaybackStateChanged(int state) {
        if (state == Player.STATE_ENDED) {
            saveProgress(true);
            if (Settings.autoNext(this) && controller != null && controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem();
                controller.play();
            }
        }
    }

    private void saveProgress(boolean finished) {
        if (controller == null) {
            return;
        }
        MediaItem item = controller.getCurrentMediaItem();
        if (item == null || item.mediaId == null) {
            return;
        }
        VideoProgressEntity progress = new VideoProgressEntity();
        progress.mediaId = item.mediaId;
        progress.durationMs = controller.getDuration();
        progress.positionMs = finished ? 0L : controller.getCurrentPosition();
        progress.updatedAt = System.currentTimeMillis();
        final VideoProgressEntity snapshot = progress;
        final boolean clear = finished || progress.positionMs < 5000L;
        App.get().io().execute(() -> {
            if (clear) {
                App.get().db().mediaDao().clearVideoProgress(snapshot.mediaId);
            } else {
                App.get().db().mediaDao().saveVideoProgress(snapshot);
            }
        });
        MediaRepository.get().markPlayed(item.mediaId);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!isInPictureInPictureMode()) {
            saveProgress(false);
        }
    }

    @Override
    protected void onDestroy() {
        if (controller != null) {
            controller.removeListener(this);
            playerView.setPlayer(null);
        }
        super.onDestroy();
    }
}
