package com.pixler132.commentary;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/** The yellow circle with a "!" that says an update is ready (ADR-0017). */
final class UpdateBadge extends Drawable {
    private static final int YELLOW = 0xffffc107;
    private final Paint circle = new Paint(Paint.ANTI_ALIAS_FLAG), mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;

    UpdateBadge(int sizePx) {
        size = sizePx;
        circle.setColor(YELLOW);
        mark.setColor(0xff000000);
        mark.setTypeface(Typeface.DEFAULT_BOLD);
        mark.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    public void draw(Canvas canvas) {
        float cx = getBounds().exactCenterX(), cy = getBounds().exactCenterY();
        float r = Math.min(getBounds().width(), getBounds().height()) / 2f;
        canvas.drawCircle(cx, cy, r, circle);
        mark.setTextSize(r * 1.4f);
        canvas.drawText("!", cx, cy - (mark.descent() + mark.ascent()) / 2, mark);
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { circle.setAlpha(alpha); mark.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
