package com.ardyproject.armediaplayer.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.core.app.NotificationCompat;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.CommandButton;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.player.AudioPlayerActivity;
import com.ardyproject.armediaplayer.utils.FormatUtils;
import com.ardyproject.armediaplayer.utils.SpectrumBitmapRenderer;
import com.ardyproject.armediaplayer.utils.ThumbnailLoader;
import com.google.common.collect.ImmutableList;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@OptIn(markerClass = UnstableApi.class)
public class PlaybackService extends MediaSessionService {

    private static final String CHANNEL_ID = "ar_media_playback_spectrum_channel";
    private static final int NOTIFICATION_ID = 2026;

    private static final String ACTION_PREV = "com.ardyproject.armediaplayer.ACTION_PREV";
    private static final String ACTION_PLAY_PAUSE = "com.ardyproject.armediaplayer.ACTION_PLAY_PAUSE";
    private static final String ACTION_NEXT = "com.ardyproject.armediaplayer.ACTION_NEXT";

    private MediaSession mediaSession;
    private ExoPlayer player;
    private static ExoPlayer activeAudioPlayer;
    private static int currentAudioSessionId = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SpectrumBitmapRenderer spectrumRenderer = new SpectrumBitmapRenderer();
    private final ExecutorService artExecutor = Executors.newSingleThreadExecutor();

    private String cachedArtUri = "";
    private Bitmap cachedAlbumBitmap = null;
    private PendingIntent sessionActivityPendingIntent;

    private final Runnable notifSpectrumTicker = new Runnable() {
        @Override
        public void run() {
            if (player != null && mediaSession != null && player.getMediaItemCount() > 0) {
                postSpectrumNotification();
                if (player.isPlaying()) {
                    handler.postDelayed(this, 420L);
                }
            }
        }
    };

    public static int getCurrentAudioSessionId() {
        return currentAudioSessionId;
    }

    public static void pauseAudioIfPlaying() {
        if (activeAudioPlayer != null) {
            try {
                if (activeAudioPlayer.isPlaying()) {
                    activeAudioPlayer.pause();
                }
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build();

        player = new ExoPlayer.Builder(this)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build();

        activeAudioPlayer = player;
        currentAudioSessionId = player.getAudioSessionId();
        spectrumRenderer.attachAudioSession(currentAudioSessionId);

        Intent openPlayerIntent = new Intent(this, AudioPlayerActivity.class);
        openPlayerIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        sessionActivityPendingIntent = PendingIntent.getActivity(
                this,
                1001,
                openPlayerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        mediaSession = new MediaSession.Builder(this, player)
                .setSessionActivity(sessionActivityPendingIntent)
                .build();

        setMediaNotificationProvider(new MediaNotification.Provider() {
            @NonNull
            @Override
            public MediaNotification createNotification(
                    @NonNull MediaSession session,
                    @NonNull ImmutableList<CommandButton> customLayout,
                    @NonNull MediaNotification.ActionFactory actionFactory,
                    @NonNull Callback onNotificationChangedCallback) {
                return new MediaNotification(NOTIFICATION_ID, buildSpectrumNotification());
            }

            @Override
            public boolean handleCustomCommand(
                    @NonNull MediaSession session,
                    @NonNull String action,
                    @NonNull Bundle extras) {
                return false;
            }
        });

        player.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                handler.removeCallbacks(notifSpectrumTicker);
                postSpectrumNotification();
                if (isPlaying) {
                    handler.postDelayed(notifSpectrumTicker, 420L);
                }
            }

            @Override
            public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
                loadAlbumArtAsync(mediaItem);
                postSpectrumNotification();
            }
        });
    }

    private void loadAlbumArtAsync(@Nullable MediaItem item) {
        if (item == null || item.localConfiguration == null) {
            cachedArtUri = "";
            cachedAlbumBitmap = null;
            return;
        }
        final Uri uri = item.localConfiguration.uri;
        final String uriStr = uri.toString();
        if (uriStr.equals(cachedArtUri)) return;

        cachedArtUri = uriStr;
        cachedAlbumBitmap = null;
        artExecutor.execute(() -> {
            Bitmap bmp = ThumbnailLoader.extractBitmapSync(getApplicationContext(), uri, false, 160);
            if (uriStr.equals(cachedArtUri)) {
                cachedAlbumBitmap = bmp;
                handler.post(this::postSpectrumNotification);
            }
        });
    }

    private PendingIntent createServiceActionIntent(String action, int requestCode) {
        Intent intent = new Intent(this, PlaybackService.class);
        intent.setAction(action);
        return PendingIntent.getService(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private Notification buildSpectrumNotification() {
        String title = "AR Media Player";
        String artist = "Music Playback";
        long pos = 0L;
        long dur = 0L;
        boolean isPlaying = false;

        if (player != null) {
            MediaMetadata meta = player.getMediaMetadata();
            if (meta.title != null && meta.title.length() > 0) {
                title = meta.title.toString();
            }
            if (meta.artist != null && meta.artist.length() > 0) {
                artist = meta.artist.toString();
            }
            pos = Math.max(0L, player.getCurrentPosition());
            dur = Math.max(0L, player.getDuration());
            isPlaying = player.isPlaying();
        }

        Bitmap compactSpectrum = spectrumRenderer.renderFrame(this, 420, 32, pos, dur, isPlaying);
        Bitmap expandedSpectrum = spectrumRenderer.renderFrame(this, 640, 64, pos, dur, isPlaying);

        PendingIntent prevPi = createServiceActionIntent(ACTION_PREV, 201);
        PendingIntent playPausePi = createServiceActionIntent(ACTION_PLAY_PAUSE, 202);
        PendingIntent nextPi = createServiceActionIntent(ACTION_NEXT, 203);
        int playPauseIcon = isPlaying ? R.drawable.ic_pause : R.drawable.ic_play;

        RemoteViews compactView = new RemoteViews(getPackageName(), R.layout.notification_media_spectrum);
        compactView.setTextViewText(R.id.tvNotifTitle, title);
        compactView.setTextViewText(R.id.tvNotifArtist, artist);
        compactView.setImageViewBitmap(R.id.ivNotifSpectrumCompact, compactSpectrum);
        compactView.setImageViewResource(R.id.btnNotifPlayPause, playPauseIcon);
        compactView.setOnClickPendingIntent(R.id.btnNotifPrev, prevPi);
        compactView.setOnClickPendingIntent(R.id.btnNotifPlayPause, playPausePi);
        compactView.setOnClickPendingIntent(R.id.btnNotifNext, nextPi);
        if (cachedAlbumBitmap != null) {
            compactView.setImageViewBitmap(R.id.ivNotifAlbumArt, cachedAlbumBitmap);
        } else {
            compactView.setImageViewResource(R.id.ivNotifAlbumArt, R.drawable.ic_music);
        }

        RemoteViews expandedView = new RemoteViews(getPackageName(), R.layout.notification_media_spectrum_expanded);
        expandedView.setTextViewText(R.id.tvNotifTitleExp, title);
        expandedView.setTextViewText(R.id.tvNotifArtistExp, artist);
        expandedView.setImageViewBitmap(R.id.ivNotifSpectrumExp, expandedSpectrum);
        expandedView.setImageViewResource(R.id.btnNotifPlayPauseExp, playPauseIcon);
        expandedView.setTextViewText(R.id.tvNotifCurTimeExp, FormatUtils.formatDuration(pos));
        expandedView.setTextViewText(R.id.tvNotifTotalTimeExp, FormatUtils.formatDuration(dur));
        expandedView.setOnClickPendingIntent(R.id.btnNotifPrevExp, prevPi);
        expandedView.setOnClickPendingIntent(R.id.btnNotifPlayPauseExp, playPausePi);
        expandedView.setOnClickPendingIntent(R.id.btnNotifNextExp, nextPi);
        if (cachedAlbumBitmap != null) {
            expandedView.setImageViewBitmap(R.id.ivNotifAlbumArtExp, cachedAlbumBitmap);
        } else {
            expandedView.setImageViewResource(R.id.ivNotifAlbumArtExp, R.drawable.ic_music);
        }

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_music)
                .setContentTitle(title)
                .setContentText(artist)
                .setContentIntent(sessionActivityPendingIntent)
                .setCustomContentView(compactView)
                .setCustomBigContentView(expandedView)
                .setOngoing(isPlaying)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void postSpectrumNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIFICATION_ID, buildSpectrumNotification());
            }
        } catch (Exception ignored) {
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "AR Media Playback",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Kontrol pemutaran musik dengan Spectrum Progress Bar");
            channel.setShowBadge(false);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null && player != null) {
            String action = intent.getAction();
            if (ACTION_PREV.equals(action) && player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem();
            } else if (ACTION_NEXT.equals(action) && player.hasNextMediaItem()) {
                player.seekToNextMediaItem();
            } else if (ACTION_PLAY_PAUSE.equals(action)) {
                if (player.isPlaying()) {
                    player.pause();
                } else {
                    player.play();
                }
            }
        }
        super.onStartCommand(intent, flags, startId);
        return START_STICKY;
    }

    @Nullable
    @Override
    public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(notifSpectrumTicker);
        spectrumRenderer.releaseVisualizer();
        artExecutor.shutdownNow();
        activeAudioPlayer = null;
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
