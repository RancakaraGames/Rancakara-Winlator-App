package com.winlator;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/**
 * Lightweight Rancakara desktop chrome drawn above the Wine desktop.
 * The Wine/X11 surface remains responsible for running Windows applications.
 */
public final class RancakaraDesktopOverlay extends View {
    public interface Listener {
        void onDesktopAction(int action);
    }

    public static final int ACTION_KEYBOARD = 1;
    public static final int ACTION_TASK_MANAGER = 2;
    public static final int ACTION_INPUT_CONTROLS = 3;
    public static final int ACTION_CLOSE = 4;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final Listener listener;
    private boolean startOpen;

    public RancakaraDesktopOverlay(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
    }

    private float dp(float value) { return value * density; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float barH = dp(54);
        float barTop = h - barH;

        // Translucent dark taskbar with a subtle upper highlight.
        paint.setColor(0xE91A2232);
        canvas.drawRect(0, barTop, w, h, paint);
        paint.setColor(0x553E8DCE);
        canvas.drawRect(0, barTop, w, barTop + dp(1), paint);

        float startW = dp(112);
        RectF start = new RectF(w / 2f - startW / 2f, barTop + dp(7),
                w / 2f + startW / 2f, h - dp(7));
        paint.setColor(startOpen ? 0xFF244B70 : 0xFF26364A);
        canvas.drawRoundRect(start, dp(12), dp(12), paint);
        drawWindowsMark(canvas, w / 2f - dp(35), barTop + dp(17), dp(18));
        drawText(canvas, "Start", w / 2f - dp(8), barTop + dp(33), dp(14), 0xFFFFFFFF, true);

        drawText(canvas, "RANCAKARA DESKTOP", dp(18), barTop + dp(32),
                dp(11), 0xFFB9C9DA, true);
        drawText(canvas, "Winlator", dp(18), barTop + dp(45),
                dp(9), 0xFF8498AD, false);
        drawText(canvas, "Wi-Fi   •   Android", w - dp(18), barTop + dp(31),
                dp(10), 0xFFDCE7F2, false);

        if (startOpen) drawStartMenu(canvas, w, barTop);
    }

    private void drawStartMenu(Canvas canvas, float screenW, float barTop) {
        float menuW = Math.min(dp(390), screenW - dp(24));
        float menuH = dp(330);
        float left = (screenW - menuW) / 2f;
        float top = Math.max(dp(12), barTop - menuH - dp(10));
        RectF panel = new RectF(left, top, left + menuW, top + menuH);

        paint.setColor(0xF21B2738);
        canvas.drawRoundRect(panel, dp(18), dp(18), paint);
        paint.setColor(0xFF34465D);
        canvas.drawRoundRect(new RectF(left + dp(1), top + dp(1),
                left + menuW - dp(1), top + dp(52)), dp(17), dp(17), paint);

        drawText(canvas, "Rancakara", left + dp(20), top + dp(33),
                dp(18), 0xFFFFFFFF, true);
        drawText(canvas, "APLIKASI & ALAT", left + dp(20), top + dp(77),
                dp(10), 0xFF8FA7C2, true);

        String[] labels = {"Keyboard", "Task Manager", "Touch Controls", "Close Desktop"};
        String[] details = {"Ketik pada aplikasi Windows", "Lihat proses yang berjalan",
                "Atur kontrol layar sentuh", "Keluar dari sesi desktop"};
        int[] colors = {0xFF3B82F6, 0xFF16A085, 0xFF8B5CF6, 0xFFCF5966};
        for (int i = 0; i < labels.length; i++) {
            float y = top + dp(91 + i * 55);
            paint.setColor(0xFF26364A);
            canvas.drawRoundRect(new RectF(left + dp(12), y, left + menuW - dp(12),
                    y + dp(48)), dp(10), dp(10), paint);
            paint.setColor(colors[i]);
            canvas.drawRoundRect(new RectF(left + dp(22), y + dp(10),
                    left + dp(50), y + dp(38)), dp(8), dp(8), paint);
            drawText(canvas, labels[i], left + dp(62), y + dp(20),
                    dp(13), 0xFFFFFFFF, true);
            drawText(canvas, details[i], left + dp(62), y + dp(36),
                    dp(9), 0xFF9FB0C3, false);
        }
        drawText(canvas, "Rancakara Winlator", left + dp(20), top + menuH - dp(14),
                dp(10), 0xFF9FB0C3, false);
    }

    private void drawWindowsMark(Canvas canvas, float x, float y, float size) {
        float gap = dp(2);
        float half = (size - gap) / 2f;
        paint.setColor(0xFF48A8F5);
        canvas.drawRect(x, y, x + half, y + half, paint);
        canvas.drawRect(x + half + gap, y, x + size, y + half, paint);
        canvas.drawRect(x, y + half + gap, x + half, y + size, paint);
        canvas.drawRect(x + half + gap, y + half + gap, x + size, y + size, paint);
    }

    private void drawText(Canvas canvas, String text, float x, float y,
                          float size, int color, boolean bold) {
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTypeface(bold ? Typeface.create("sans-serif", Typeface.BOLD)
                : Typeface.create("sans-serif", Typeface.NORMAL));
        canvas.drawText(text, x, y, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP) return true;
        float w = getWidth();
        float h = getHeight();
        float barTop = h - dp(54);
        float x = event.getX();
        float y = event.getY();

        if (startOpen) {
            float menuW = Math.min(dp(390), w - dp(24));
            float menuH = dp(330);
            float left = (w - menuW) / 2f;
            float top = Math.max(dp(12), barTop - menuH - dp(10));
            if (x >= left && x <= left + menuW && y >= top + dp(91)
                    && y < top + dp(91 + 4 * 55)) {
                int index = (int)((y - top - dp(91)) / dp(55));
                startOpen = false;
                invalidate();
                if (listener != null) listener.onDesktopAction(index + 1);
                return true;
            }
            startOpen = false;
            invalidate();
            if (y < barTop) return true;
        }

        if (y >= barTop) {
            startOpen = !startOpen;
            invalidate();
            return true;
        }
        return false;
    }
}
