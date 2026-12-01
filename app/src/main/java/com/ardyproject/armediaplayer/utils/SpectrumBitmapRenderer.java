package com.ardyproject.armediaplayer.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.media.audiofx.Visualizer;

import com.ardyproject.armediaplayer.theme.ThemeManager;

public class SpectrumBitmapRenderer {

    private static final int BAR_COUNT = 44;
    private final float[] barHeights = new float[BAR_COUNT];
    private final float[] targetHeights = new float[BAR_COUNT];
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private final Path wavePath = new Path();

    private float phase = 0f;
    private Visualizer visualizer;

    public SpectrumBitmapRenderer() {
        activePaint.setStyle(Paint.Style.FILL);
        inactivePaint.setColor(0x6694A3B8);
        inactivePaint.setStyle(Paint.Style.FILL);
        glowPaint.setStyle(Paint.Style.FILL);
        thumbPaint.setColor(Color.WHITE);
        thumbPaint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < BAR_COUNT; i++) {
            barHeights[i] = 0.24f;
            targetHeights[i] = 0.24f;
        }
    }

    public void attachAudioSession(int audioSessionId) {
        releaseVisualizer();
        if (audioSessionId <= 0) return;
        try {
            visualizer = new Visualizer(audioSessionId);
            visualizer.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(Visualizer v, byte[] waveform, int samplingRate) {
                }

                @Override
                public void onFftDataCapture(Visualizer v, byte[] fft, int samplingRate) {
                    if (fft == null || fft.length < 4) return;
                    int bins = Math.min(BAR_COUNT, (fft.length / 2) - 1);
                    for (int i = 0; i < BAR_COUNT; i++) {
                        int idx = ((i * bins) / BAR_COUNT) * 2 + 2;
                        if (idx + 1 < fft.length) {
                            float mag = (float) Math.hypot(fft[idx], fft[idx + 1]);
                            float norm = Math.min(1.0f, Math.max(0.18f, (mag / 46f) + 0.18f));
                            targetHeights[i] = norm;
                        }
                    }
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true);
            visualizer.setEnabled(true);
        } catch (Exception ignored) {
            visualizer = null;
        }
    }

    public void releaseVisualizer() {
        if (visualizer != null) {
            try {
                visualizer.setEnabled(false);
                visualizer.release();
            } catch (Exception ignored) {
            }
            visualizer = null;
        }
    }

    private int resolveAccentColor(Context context) {
        String theme = ThemeManager.getSelectedTheme(context);
        switch (theme) {
            case ThemeManager.THEME_CRIMSON:
                return 0xFFFF2E63;
            case ThemeManager.THEME_EMERALD:
                return 0xFF00C896;
            case ThemeManager.THEME_VIOLET:
                return 0xFFB388FF;
            case ThemeManager.THEME_AMBER:
                return 0xFFFFB300;
            case ThemeManager.THEME_OCEAN:
                return 0xFF2979FF;
            case ThemeManager.THEME_ROSE:
                return 0xFFFF4081;
            case ThemeManager.THEME_LIME:
                return 0xFFC6FF00;
            case ThemeManager.THEME_CYAN:
            default:
                return 0xFF00E5FF;
        }
    }

    public Bitmap renderFrame(Context context, int width, int height, long positionMs, long durationMs, boolean isPlaying) {
        int safeW = Math.max(120, width);
        int safeH = Math.max(24, height);
        Bitmap bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        if (isPlaying && visualizer == null) {
            phase += 0.65f;
            for (int i = 0; i < BAR_COUNT; i++) {
                double w1 = Math.sin(phase + i * 0.45);
                double w2 = Math.cos(phase * 1.35 - i * 0.29);
                double env = 0.38 + 0.62 * Math.sin((Math.PI * i) / (BAR_COUNT - 1));
                float norm = (float) (0.20 + 0.78 * Math.abs((w1 + w2) * 0.5) * env);
                targetHeights[i] = Math.min(1.0f, Math.max(0.18f, norm));
            }
        } else if (!isPlaying) {
            for (int i = 0; i < BAR_COUNT; i++) {
                targetHeights[i] = 0.20f;
            }
        }

        for (int i = 0; i < BAR_COUNT; i++) {
            barHeights[i] += (targetHeights[i] - barHeights[i]) * 0.55f;
        }

        int accent = resolveAccentColor(context);
        String style = ThemeManager.getSpectrumTheme(context);
        activePaint.setColor(accent);
        glowPaint.setColor(accent);
        glowPaint.setAlpha(95);

        float progressRatio = durationMs > 0 ? Math.min(1f, Math.max(0f, (float) positionMs / durationMs)) : 0f;
        float progressX = progressRatio * safeW;
        float slotWidth = (float) safeW / BAR_COUNT;
        float barWidth = Math.max(4f, slotWidth * 0.58f);
        float maxBarHeight = safeH * 0.86f;
        float centerY = safeH / 2f;

        if (ThemeManager.SPEC_WAVE.equals(style)) {
            float step = (float) safeW / (BAR_COUNT - 1);
            wavePath.reset();
            wavePath.moveTo(0, centerY);
            for (int i = 0; i < BAR_COUNT; i++) {
                wavePath.lineTo(i * step, centerY - (barHeights[i] * maxBarHeight * 0.48f));
            }
            for (int i = BAR_COUNT - 1; i >= 0; i--) {
                wavePath.lineTo(i * step, centerY + (barHeights[i] * maxBarHeight * 0.48f));
            }
            wavePath.close();
            canvas.drawPath(wavePath, inactivePaint);

            canvas.save();
            canvas.clipRect(0, 0, progressX, safeH);
            canvas.drawPath(wavePath, activePaint);
            canvas.restore();
        } else {
            for (int i = 0; i < BAR_COUNT; i++) {
                float left = i * slotWidth + (slotWidth - barWidth) / 2f;
                float right = left + barWidth;
                float currentH = Math.max(6f, barHeights[i] * maxBarHeight);
                boolean isPlayed = (left + barWidth / 2f) <= progressX;

                if (ThemeManager.SPEC_RAINBOW.equals(style) && isPlayed) {
                    float hue = (i * 360f) / BAR_COUNT;
                    activePaint.setColor(Color.HSVToColor(new float[]{hue, 0.85f, 1.0f}));
                } else {
                    activePaint.setColor(accent);
                }

                Paint p = isPlayed ? activePaint : inactivePaint;
                if (ThemeManager.SPEC_MIRROR.equals(style)) {
                    float halfH = currentH * 0.45f;
                    barRect.set(left, centerY - halfH - 2f, right, centerY - 2f);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                    barRect.set(left, centerY + 2f, right, centerY + halfH + 2f);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                } else if (ThemeManager.SPEC_GLOW.equals(style)) {
                    float top = centerY - currentH / 2f;
                    float bottom = centerY + currentH / 2f;
                    if (isPlayed) {
                        barRect.set(left - 2f, top - 2f, right + 2f, bottom + 2f);
                        canvas.drawRoundRect(barRect, barWidth, barWidth, glowPaint);
                    }
                    barRect.set(left, top, right, bottom);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                } else {
                    float top = centerY - currentH / 2f;
                    float bottom = centerY + currentH / 2f;
                    barRect.set(left, top, right, bottom);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                }
            }
        }

        if (durationMs > 0) {
            float indicatorX = Math.max(3f, Math.min(safeW - 3f, progressX));
            canvas.drawRoundRect(indicatorX - 2.5f, safeH * 0.08f, indicatorX + 2.5f, safeH * 0.92f, 4f, 4f, thumbPaint);
        }

        return bitmap;
    }
}
