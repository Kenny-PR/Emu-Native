package dev.peanuts.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

public final class KeyGlyph extends Drawable {
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG), letter = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String key;
    private final int size;
    private final Rect bounds = new Rect();
    private final android.graphics.Path path = new android.graphics.Path();

    public KeyGlyph(Context c, String key, int ink, int cut) {
        this(c, key, ink, cut, 22);
    }

    public KeyGlyph(Context c, String key, int ink, int cut, int diameterDp) {
        this.key = PadGlyphs.shape(Pads.style(c), key);
        size = PUi.dp(c, diameterDp);
        disc.setColor(ink);
        letter.setColor(cut);
        letter.setTypeface(Typeface.create(Typeface.SANS_SERIF, 800, false));
        letter.setTextSize(PUi.dp(c, 12f * diameterDp / 22 * (this.key.length() > 1 && !isShape() ? 0.8f : 1f)));
        letter.setTextAlign(Paint.Align.CENTER);
        line.setColor(cut);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(PUi.dp(c, 1.8f * diameterDp / 22));
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    private boolean isShape() { return key.equals("cross") || key.equals("circle") || key.equals("square") || key.equals("triangle"); }

    @Override public void draw(Canvas canvas) {
        Rect r = getBounds();
        float cx = r.exactCenterX(), cy = r.exactCenterY(), rad = Math.min(r.width(), r.height()) / 2f, s = rad * 0.42f;
        canvas.drawCircle(cx, cy, rad, disc);
        switch (key) {
            case "cross":
                canvas.drawLine(cx - s, cy - s, cx + s, cy + s, line);
                canvas.drawLine(cx - s, cy + s, cx + s, cy - s, line);
                return;
            case "circle":
                canvas.drawCircle(cx, cy, s * 1.05f, line);
                return;
            case "square":
                canvas.drawRect(cx - s * 0.9f, cy - s * 0.9f, cx + s * 0.9f, cy + s * 0.9f, line);
                return;
            case "triangle":
                path.rewind();
                path.moveTo(cx, cy - s * 1.05f);
                path.lineTo(cx + s * 1.1f, cy + s * 0.8f);
                path.lineTo(cx - s * 1.1f, cy + s * 0.8f);
                path.close();
                canvas.drawPath(path, line);
                return;
            default:
                letter.getTextBounds(key, 0, key.length(), bounds);
                canvas.drawText(key, cx, cy - bounds.exactCenterY(), letter);
        }
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { disc.setAlpha(alpha); letter.setAlpha(alpha); line.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter cf) { disc.setColorFilter(cf); letter.setColorFilter(cf); line.setColorFilter(cf); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
