package com.ardyproject.armediaplayer.utils;

import android.content.Context;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.ardyproject.armediaplayer.player.FloatingVideoManager;
import com.ardyproject.armediaplayer.service.PlaybackService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

public class SleepTimerManager {

    public interface SleepTimerListener {
        void onSleepTimerTick(long remainingMs);
        void onSleepTimerFinished();
    }

    private static CountDownTimer activeTimer;
    private static long endRealtimeMs = 0L;
    private static final CopyOnWriteArrayList<SleepTimerListener> listeners = new CopyOnWriteArrayList<>();

    public static void addListener(SleepTimerListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public static void removeListener(SleepTimerListener listener) {
        listeners.remove(listener);
    }

    public static boolean isRunning() {
        return activeTimer != null && getRemainingMs() > 0L;
    }

    public static long getRemainingMs() {
        if (endRealtimeMs <= 0L) return 0L;
        long rem = endRealtimeMs - SystemClock.elapsedRealtime();
        return Math.max(0L, rem);
    }

    public static String formatRemainingShort() {
        long rem = getRemainingMs();
        if (rem <= 0L) return "";
        long totalSec = (rem + 999L) / 1000L;
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return String.format(Locale.US, "%02d:%02d", mins, secs);
    }

    public static void startTimerMinutes(Context context, int minutes) {
        cancelTimer(null, false);
        long durationMs = minutes * 60_000L;
        endRealtimeMs = SystemClock.elapsedRealtime() + durationMs;

        activeTimer = new CountDownTimer(durationMs, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                for (SleepTimerListener l : listeners) {
                    l.onSleepTimerTick(millisUntilFinished);
                }
            }

            @Override
            public void onFinish() {
                activeTimer = null;
                endRealtimeMs = 0L;
                PlaybackService.pauseAudioIfPlaying();
                FloatingVideoManager.requestClose();
                for (SleepTimerListener l : listeners) {
                    l.onSleepTimerFinished();
                }
            }
        }.start();

        if (context != null) {
            Toast.makeText(context, "Mode Waktu Tidur aktif: " + minutes + " menit", Toast.LENGTH_SHORT).show();
        }
    }

    public static void cancelTimer(Context context, boolean showToast) {
        if (activeTimer != null) {
            activeTimer.cancel();
            activeTimer = null;
        }
        endRealtimeMs = 0L;
        for (SleepTimerListener l : listeners) {
            l.onSleepTimerTick(0L);
        }
        if (showToast && context != null) {
            Toast.makeText(context, "Mode Waktu Tidur dimatikan", Toast.LENGTH_SHORT).show();
        }
    }

    public static void showSleepTimerDialog(Context context, Runnable onChanged) {
        List<String> labels = new ArrayList<>();
        List<Integer> minutesList = new ArrayList<>();

        labels.add("10 Menit");
        minutesList.add(10);
        labels.add("15 Menit");
        minutesList.add(15);
        labels.add("30 Menit");
        minutesList.add(30);
        labels.add("45 Menit");
        minutesList.add(45);
        labels.add("60 Menit");
        minutesList.add(60);

        if (isRunning()) {
            labels.add("Matikan Timer (" + formatRemainingShort() + ")");
            minutesList.add(0);
        }

        String title = isRunning()
                ? "Mode Waktu Tidur (Sisa " + formatRemainingShort() + ")"
                : "Mode Waktu Tidur";

        new AlertDialog.Builder(context)
                .setTitle(title)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    int chosen = minutesList.get(which);
                    if (chosen > 0) {
                        startTimerMinutes(context, chosen);
                    } else {
                        cancelTimer(context, true);
                    }
                    if (onChanged != null) {
                        onChanged.run();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
