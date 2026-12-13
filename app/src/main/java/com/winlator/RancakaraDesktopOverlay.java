package com.winlator;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/**
 * Minimal Rancakara desktop branding.
 * Winlator's original navigation drawer and Wine desktop controls remain untouched.
 */
public final class RancakaraDesktopOverlay extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private boolean startOpen;

    public RancakaraDesktopOverlay(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
    }

    private float dp(float value) { return value * density; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        float barHeight = dp(48);
        float barTop = height - barHeight;

        paint.setColor(0xE9162030);
        canvas.drawRect(0, barTop, width, height, paint);
        paint.setColor(0xFF3C91D4);
        canvas.drawRect(0, barTop, width, barTop + dp(1), paint);

        float buttonWidth = dp(108);
        RectF startButton = new RectF(width / 2f - buttonWidth / 2f,
                barTop + dp(6), width / 2f + buttonWidth / 2f, height - dp(6));
        paint.setColor(startOpen ? 0xFF315B80 : 0xFF26384D);
        canvas.drawRoundRect(startButton, dp(10), dp(10), paint);
        drawWindowsMark(canvas, width / 2f - dp(34), barTop + dp(15), dp(17));
        drawText(canvas, "Start", width / 2f - dp(9), barTop + dp(30),
                dp(13), 0xFFFFFFFF, true);

        drawText(canvas, "RANCAKARA", dp(16), barTop + dp(29),
                dp(11), 0xFFD6E3F0, true);

        if (startOpen) drawStartPanel(canvas, width, barTop);
    }

    private void drawStartPanel(Canvas canvas, float screenWidth, float barTop) {
        float panelWidth = Math.min(dp(340), screenWidth - dp(24));
        float panelHeight = dp(112);
        float left = (screenWidth - panelWidth) / 2f;
        float top = Math.max(dp(12), barTop - panelHeight - dp(10));

        paint.setColor(0xF21B2738);
        canvas.drawRoundRect(new RectF(left, top, left + panelWidth,
                top + panelHeight), dp(16), dp(16), paint);
        drawText(canvas, "Rancakara Desktop", left + dp(18), top + dp(34),
                dp(17), 0xFFFFFFFF, true);
        drawText(canvas, "Gunakan Start Menu Windows di desktop",
                left + dp(18), top + dp(61), dp(10), 0xFFB7C7D8, false);
        drawText(canvas, "Fitur keyboard dan kontrol tetap di menu Winlator",
                left + dp(18), top + dp(82), dp(9), 0xFF8FA5BC, false);
    }

    private void drawWindowsMark(Canvas canvas, float x, float y, float size) {
        float gap = dp(2);
        float half = (size - gap) / 2f;
        paint.setColor(0xFF48A8F5);
        canvas.drawRect(x, y, x + half, y + half, paint);
        canvas.drawRect(x + half + gap, y, x + size, y + half, paint);
        canvas.drawRect(x, y + half + gap, x + half, y + size, paint);
        canvas.drawRect(x + half + gap, y + half + gap,
                x + size, y + size, paint);
    }

    private void drawText(Canvas canvas, String text, float x, float y,
                          float size, int color, boolean bold) {
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTypeface(Typeface.create("sans-serif",
                bold ? Typeface.BOLD : Typeface.NORMAL));
        canvas.drawText(text, x, y, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP) return true;
        float barTop = getHeight() - dp(48);
        if (event.getY() >= barTop) {
            startOpen = !startOpen;
            invalidate();
            return true;
        }
        if (startOpen) {
            startOpen = false;
            invalidate();
            return true;
        }
        return false;
    }
}
