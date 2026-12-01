package com.ardyproject.armediaplayer.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.media.audiofx.Visualizer;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.theme.ThemeManager;

public class AudioSpectrumSeekBar extends View {

    public interface OnSeekListener {
        void onSeekTo(long positionMs);
    }

    private static final int BAR_COUNT = 54;
    private final float[] barHeights = new float[BAR_COUNT];
    private final float[] targetHeights = new float[BAR_COUNT];
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private final Path wavePath = new Path();

    private long durationMs = 0L;
    private long positionMs = 0L;
    private boolean isPlaying = false;
    private float phase = 0f;
    private int accentColor;
    private String spectrumStyle = ThemeManager.SPEC_BARS;
    private OnSeekListener seekListener;
    private Visualizer visualizer;

    public AudioSpectrumSeekBar(Context context) {
        super(context);
        init(context);
    }

    public AudioSpectrumSeekBar(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AudioSpectrumSeekBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        accentColor = resolveThemeAccent(context);
        spectrumStyle = ThemeManager.getSpectrumTheme(context);

        activePaint.setColor(accentColor);
        activePaint.setStyle(Paint.Style.FILL);

        inactivePaint.setColor(0x5594A3B8);
        inactivePaint.setStyle(Paint.Style.FILL);

        glowPaint.setColor(accentColor);
        glowPaint.setAlpha(95);
        glowPaint.setStyle(Paint.Style.FILL);

        thumbPaint.setColor(0xFFFFFFFF);
        thumbPaint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < BAR_COUNT; i++) {
            barHeights[i] = 0.22f;
            targetHeights[i] = 0.22f;
        }
    }

    public void reloadSpectrumStyle() {
        spectrumStyle = ThemeManager.getSpectrumTheme(getContext());
        invalidate();
    }

    private int resolveThemeAccent(Context context) {
        TypedValue tv = new TypedValue();
        if (context.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)) {
            return tv.data;
        }
        return context.getColor(R.color.accent_cyan);
    }

    public void setOnSeekListener(OnSeekListener listener) {
        this.seekListener = listener;
    }

    public void setProgress(long positionMs, long durationMs, boolean isPlaying) {
        this.positionMs = Math.max(0L, positionMs);
        this.durationMs = Math.max(0L, durationMs);
        this.isPlaying = isPlaying;

        if (isPlaying && visualizer == null) {
            phase += 0.38f;
            for (int i = 0; i < BAR_COUNT; i++) {
                double wave1 = Math.sin(phase + i * 0.42);
                double wave2 = Math.cos(phase * 1.4 - i * 0.27);
                double envelope = 0.35 + 0.65 * Math.sin((Math.PI * i) / (BAR_COUNT - 1));
                float normalized = (float) (0.18 + 0.78 * Math.abs((wave1 + wave2) * 0.5) * envelope);
                targetHeights[i] = Math.min(1.0f, Math.max(0.15f, normalized));
            }
        } else if (!isPlaying) {
            for (int i = 0; i < BAR_COUNT; i++) {
                targetHeights[i] = 0.18f;
            }
        }
        invalidate();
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
                            float re = fft[idx];
                            float im = fft[idx + 1];
                            float mag = (float) Math.hypot(re, im);
                            float norm = Math.min(1.0f, Math.max(0.16f, (mag / 48f) + 0.16f));
                            targetHeights[i] = norm;
                        }
                    }
                    postInvalidate();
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

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float progressRatio = durationMs > 0 ? Math.min(1f, Math.max(0f, (float) positionMs / durationMs)) : 0f;
        float progressX = progressRatio * width;

        float slotWidth = (float) width / BAR_COUNT;
        float barWidth = Math.max(3f, slotWidth * 0.58f);
        float maxBarHeight = height * 0.86f;
        float centerY = height / 2f;

        boolean needsMoreFrames = false;
        for (int i = 0; i < BAR_COUNT; i++) {
            float diff = targetHeights[i] - barHeights[i];
            if (Math.abs(diff) > 0.01f) {
                barHeights[i] += diff * 0.35f;
                needsMoreFrames = true;
            } else {
                barHeights[i] = targetHeights[i];
            }
        }

        if (ThemeManager.SPEC_WAVE.equals(spectrumStyle)) {
            drawFluidWave(canvas, width, height, progressX, centerY, maxBarHeight);
        } else {
            for (int i = 0; i < BAR_COUNT; i++) {
                float left = i * slotWidth + (slotWidth - barWidth) / 2f;
                float right = left + barWidth;
                float currentH = Math.max(6f, barHeights[i] * maxBarHeight);
                boolean isPlayed = (left + barWidth / 2f) <= progressX;

                if (ThemeManager.SPEC_RAINBOW.equals(spectrumStyle) && isPlayed) {
                    float hue = (i * 360f) / BAR_COUNT;
                    activePaint.setColor(Color.HSVToColor(new float[]{hue, 0.85f, 1.0f}));
                } else {
                    activePaint.setColor(accentColor);
                }

                Paint p = isPlayed ? activePaint : inactivePaint;

                if (ThemeManager.SPEC_MIRROR.equals(spectrumStyle)) {
                    float halfH = currentH * 0.45f;
                    barRect.set(left, centerY - halfH - 2f, right, centerY - 2f);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                    barRect.set(left, centerY + 2f, right, centerY + halfH + 2f);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                } else if (ThemeManager.SPEC_GLOW.equals(spectrumStyle)) {
                    float top = centerY - currentH / 2f;
                    float bottom = centerY + currentH / 2f;
                    if (isPlayed) {
                        barRect.set(left - 2f, top - 3f, right + 2f, bottom + 3f);
                        canvas.drawRoundRect(barRect, barWidth, barWidth, glowPaint);
                    }
                    barRect.set(left, top, right, bottom);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                    if (isPlayed) {
                        canvas.drawCircle(left + barWidth / 2f, top - 4f, barWidth * 0.45f, thumbPaint);
                    }
                } else {
                    // Classic Neon Bars
                    float top = centerY - currentH / 2f;
                    float bottom = centerY + currentH / 2f;
                    barRect.set(left, top, right, bottom);
                    canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
                }
            }
        }

        if (durationMs > 0) {
            float indicatorX = Math.max(3f, Math.min(width - 3f, progressX));
            canvas.drawRoundRect(indicatorX - 2.5f, height * 0.06f, indicatorX + 2.5f, height * 0.94f, 4f, 4f, thumbPaint);
        }

        if (isPlaying || needsMoreFrames) {
            postInvalidateOnAnimation();
        }
    }

    private void drawFluidWave(Canvas canvas, int width, int height, float progressX, float centerY, float maxBarHeight) {
        float slotWidth = (float) width / (BAR_COUNT - 1);

        // Draw inactive full waveform
        wavePath.reset();
        wavePath.moveTo(0, centerY);
        for (int i = 0; i < BAR_COUNT; i++) {
            float x = i * slotWidth;
            float y = centerY - (barHeights[i] * maxBarHeight * 0.48f);
            wavePath.lineTo(x, y);
        }
        for (int i = BAR_COUNT - 1; i >= 0; i--) {
            float x = i * slotWidth;
            float y = centerY + (barHeights[i] * maxBarHeight * 0.48f);
            wavePath.lineTo(x, y);
        }
        wavePath.close();
        canvas.drawPath(wavePath, inactivePaint);

        // Draw active clipped waveform up to progressX
        canvas.save();
        canvas.clipRect(0, 0, progressX, height);
        activePaint.setColor(accentColor);
        canvas.drawPath(wavePath, activePaint);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (durationMs <= 0) return super.onTouchEvent(event);
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
            float ratio = Math.max(0f, Math.min(1f, event.getX() / Math.max(1, getWidth())));
            long targetMs = (long) (ratio * durationMs);
            this.positionMs = targetMs;
            invalidate();
            if (action == MotionEvent.ACTION_UP && seekListener != null) {
                seekListener.onSeekTo(targetMs);
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseVisualizer();
        super.onDetachedFromWindow();
    }
}
