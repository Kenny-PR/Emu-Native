package dev.peanuts.ui;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/**
 * The app's peanut (res/drawable/ic_banana.xml of the peanuts source set: the same shell, 108 units across) split along its seam: drawn by PrepareCover
 * while shaders are prepared, by CrackedPeanut on About, and by Crack when a peanut of the background is tapped. A crack runs down the seam, the halves
 * swing apart about the foot (54, 90) and show the two kernels. Coordinates are the drawable's 108 units; the caller scales.
 * EMU NATIVE: the Emu Native build draws its own logo here instead (the launcher icon's blue-to-purple gradient disc with the white emu
 * silhouette), so the shader screen, the game's start cover, the first-run setup, About, the user switch and the amiibo stand show it in place
 * of the peanut. It stays whole: no crack, no split halves, no kernels.
 */
final class PeanutArt {
    static final float[] ZIG = {54, 18, 57, 27, 51, 36, 57, 45, 52, 54, 57, 63, 51, 72, 56, 81, 54, 92};   // the seam, top to foot
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shell = new Path(), shade = new Path(), left = new Path(), right = new Path(), crack = new Path();
    static final boolean EMU = dev.nxnative.android.BuildConfig.APPLICATION_ID.contains("emunative");   // EMU NATIVE: the Emu Native app's logo instead of the peanut
    private final Path emu = new Path();   // EMU NATIVE: the emu silhouette, in the disc
    private int ink = 255;   // a falling half's alpha, drawn on each of its paints (no layer a frame: the setup's peanut draws in software)

    PeanutArt() {
        shell.moveTo(54, 20); shell.cubicTo(65, 20, 71, 29, 69, 39); shell.cubicTo(68, 46, 62, 50, 58, 54); shell.cubicTo(62, 58, 69, 62, 70, 71);
        shell.cubicTo(72, 82, 65, 90, 54, 90); shell.cubicTo(43, 90, 36, 82, 38, 71); shell.cubicTo(39, 62, 46, 58, 50, 54); shell.cubicTo(46, 50, 40, 46, 39, 39);
        shell.cubicTo(37, 29, 43, 20, 54, 20); shell.close();
        shade.moveTo(58, 54); shade.cubicTo(62, 58, 69, 62, 70, 71); shade.cubicTo(72, 82, 65, 90, 54, 90); shade.cubicTo(49, 90, 45, 88, 42, 85);
        shade.cubicTo(50, 85, 59, 80, 61, 70); shade.cubicTo(63, 62, 60, 56, 58, 54); shade.close();
        left.moveTo(0, 0); right.moveTo(108, 0);
        for (int i = 0; i < ZIG.length; i += 2) { left.lineTo(ZIG[i], ZIG[i + 1]); right.lineTo(ZIG[i], ZIG[i + 1]); }
        left.lineTo(0, 108); left.close(); right.lineTo(108, 108); right.close();
        line.setStyle(Paint.Style.STROKE); line.setStrokeJoin(Paint.Join.ROUND); line.setStrokeCap(Paint.Cap.ROUND);
        if (EMU) {   // EMU NATIVE: the shell is the logo's disc; the emu silhouette in it (the launcher icon's shape, same path data as
            // android/app/src/emunative/res/drawable/ic_banana.xml), scaled to fit whole inside the disc
            shell.rewind(); shell.addCircle(54, 55, 35, Path.Direction.CW);
            emu.moveTo(69.82f, 24.0f);
            emu.lineTo(71.32f, 24.2f);
            emu.lineTo(72.75f, 24.75f);
            emu.lineTo(73.16f, 24.75f);
            emu.lineTo(73.43f, 25.16f);
            emu.lineTo(73.7f, 24.95f);
            emu.lineTo(73.98f, 25.57f);
            emu.lineTo(73.98f, 26.45f);
            emu.lineTo(76.16f, 28.02f);
            emu.lineTo(77.11f, 28.43f);
            emu.lineTo(77.39f, 28.7f);
            emu.lineTo(77.25f, 29.18f);
            emu.lineTo(75.2f, 28.91f);
            emu.lineTo(73.43f, 28.98f);
            emu.lineTo(71.73f, 29.86f);
            emu.lineTo(71.05f, 31.02f);
            emu.lineTo(71.05f, 32.25f);
            emu.lineTo(71.32f, 33.68f);
            emu.lineTo(72.89f, 37.91f);
            emu.lineTo(73.3f, 40.09f);
            emu.lineTo(73.91f, 41.18f);
            emu.lineTo(74.25f, 43.36f);
            emu.lineTo(74.25f, 44.8f);
            emu.lineTo(74.05f, 45.14f);
            emu.lineTo(74.18f, 47.39f);
            emu.lineTo(73.77f, 48.75f);
            emu.lineTo(73.16f, 49.7f);
            emu.lineTo(73.02f, 51.07f);
            emu.lineTo(72.68f, 52.43f);
            emu.lineTo(71.52f, 54.07f);
            emu.lineTo(71.25f, 54.2f);
            emu.lineTo(70.98f, 54.0f);
            emu.lineTo(69.48f, 56.32f);
            emu.lineTo(68.25f, 57.41f);
            emu.lineTo(67.57f, 57.68f);
            emu.lineTo(67.09f, 57.55f);
            emu.lineTo(65.52f, 58.7f);
            emu.lineTo(64.98f, 58.91f);
            emu.lineTo(63.95f, 58.7f);
            emu.lineTo(61.98f, 59.52f);
            emu.lineTo(61.64f, 59.52f);
            emu.lineTo(61.64f, 59.05f);
            emu.lineTo(61.5f, 58.91f);
            emu.lineTo(60.75f, 59.45f);
            emu.lineTo(60.14f, 59.66f);
            emu.lineTo(58.91f, 59.66f);
            emu.lineTo(57.89f, 59.39f);
            emu.lineTo(56.59f, 60.75f);
            emu.lineTo(55.77f, 61.23f);
            emu.lineTo(55.36f, 61.98f);
            emu.lineTo(54.34f, 65.32f);
            emu.lineTo(54.14f, 66.89f);
            emu.lineTo(53.8f, 68.18f);
            emu.lineTo(53.93f, 72.82f);
            emu.lineTo(54.68f, 78.95f);
            emu.lineTo(55.16f, 80.52f);
            emu.lineTo(55.57f, 81.0f);
            emu.lineTo(56.86f, 81.55f);
            emu.lineTo(59.32f, 82.02f);
            emu.lineTo(60.27f, 82.84f);
            emu.lineTo(59.32f, 82.7f);
            emu.lineTo(58.57f, 82.98f);
            emu.lineTo(56.32f, 82.77f);
            emu.lineTo(56.18f, 83.05f);
            emu.lineTo(56.52f, 83.32f);
            emu.lineTo(56.32f, 83.32f);
            emu.lineTo(53.8f, 82.77f);
            emu.lineTo(53.39f, 82.5f);
            emu.lineTo(53.11f, 81.95f);
            emu.lineTo(52.23f, 72.14f);
            emu.lineTo(51.89f, 69.82f);
            emu.lineTo(50.93f, 66.34f);
            emu.lineTo(51.07f, 65.39f);
            emu.lineTo(52.43f, 62.39f);
            emu.lineTo(52.7f, 60.95f);
            emu.lineTo(52.57f, 60.75f);
            emu.lineTo(50.66f, 61.91f);
            emu.lineTo(49.5f, 64.36f);
            emu.lineTo(49.09f, 66.48f);
            emu.lineTo(48.41f, 68.05f);
            emu.lineTo(48.14f, 69.14f);
            emu.lineTo(47.59f, 74.25f);
            emu.lineTo(47.39f, 79.3f);
            emu.lineTo(47.66f, 81.0f);
            emu.lineTo(47.93f, 81.27f);
            emu.lineTo(49.23f, 81.82f);
            emu.lineTo(51.34f, 82.43f);
            emu.lineTo(52.09f, 82.84f);
            emu.lineTo(52.7f, 83.59f);
            emu.lineTo(51.82f, 83.32f);
            emu.lineTo(50.73f, 83.52f);
            emu.lineTo(47.25f, 83.05f);
            emu.lineTo(47.18f, 84.0f);
            emu.lineTo(46.7f, 83.52f);
            emu.lineTo(46.23f, 83.52f);
            emu.lineTo(45.95f, 83.25f);
            emu.lineTo(45.41f, 82.02f);
            emu.lineTo(45.2f, 80.8f);
            emu.lineTo(45.68f, 78.14f);
            emu.lineTo(46.16f, 71.86f);
            emu.lineTo(46.16f, 69.2f);
            emu.lineTo(45.75f, 65.45f);
            emu.lineTo(46.02f, 64.64f);
            emu.lineTo(47.25f, 62.86f);
            emu.lineTo(47.93f, 61.36f);
            emu.lineTo(47.39f, 59.66f);
            emu.lineTo(47.25f, 58.64f);
            emu.lineTo(47.11f, 58.5f);
            emu.lineTo(44.39f, 59.39f);
            emu.lineTo(43.23f, 59.39f);
            emu.lineTo(42.55f, 59.05f);
            emu.lineTo(42.14f, 58.5f);
            emu.lineTo(41.32f, 58.7f);
            emu.lineTo(40.57f, 58.5f);
            emu.lineTo(40.16f, 57.75f);
            emu.lineTo(39.55f, 58.16f);
            emu.lineTo(38.93f, 57.95f);
            emu.lineTo(38.05f, 58.7f);
            emu.lineTo(37.23f, 59.05f);
            emu.lineTo(36.75f, 58.98f);
            emu.lineTo(36.68f, 58.64f);
            emu.lineTo(36.34f, 58.5f);
            emu.lineTo(34.57f, 60.14f);
            emu.lineTo(34.3f, 60.0f);
            emu.lineTo(34.3f, 59.52f);
            emu.lineTo(34.09f, 59.39f);
            emu.lineTo(33.07f, 60.95f);
            emu.lineTo(32.8f, 61.16f);
            emu.lineTo(32.25f, 61.16f);
            emu.lineTo(31.64f, 60.61f);
            emu.lineTo(31.3f, 59.18f);
            emu.lineTo(30.75f, 58.64f);
            emu.lineTo(30.61f, 58.23f);
            emu.lineTo(30.75f, 55.7f);
            emu.lineTo(31.3f, 53.8f);
            emu.lineTo(32.05f, 52.23f);
            emu.lineTo(32.8f, 51.07f);
            emu.lineTo(35.45f, 48.55f);
            emu.lineTo(42.55f, 43.5f);
            emu.lineTo(44.66f, 42.34f);
            emu.lineTo(47.39f, 41.32f);
            emu.lineTo(49.91f, 40.84f);
            emu.lineTo(52.43f, 40.84f);
            emu.lineTo(53.8f, 41.05f);
            emu.lineTo(57.14f, 42.07f);
            emu.lineTo(60.41f, 43.64f);
            emu.lineTo(63.27f, 44.66f);
            emu.lineTo(64.7f, 45.0f);
            emu.lineTo(65.8f, 45.0f);
            emu.lineTo(66.68f, 44.66f);
            emu.lineTo(67.7f, 43.3f);
            emu.lineTo(68.05f, 42.07f);
            emu.lineTo(68.25f, 40.36f);
            emu.lineTo(68.73f, 39.55f);
            emu.lineTo(69.0f, 39.34f);
            emu.lineTo(68.93f, 37.43f);
            emu.lineTo(67.43f, 32.25f);
            emu.lineTo(67.02f, 29.93f);
            emu.lineTo(67.02f, 28.64f);
            emu.lineTo(66.82f, 28.16f);
            emu.lineTo(67.98f, 25.7f);
            emu.lineTo(67.98f, 25.16f);
            emu.lineTo(68.59f, 24.48f);
            emu.lineTo(69.82f, 24.0f);
            emu.close();
            Matrix m = new Matrix(); m.setScale(0.8f, 0.8f, 54, 54); emu.transform(m);
        }
    }

    /**
     * crackT: how far the seam has run (0 to 1); swing: how far the halves have opened (0 to 1, the kernels show and the seam's line fades with it); deg:
     * each half's angle about the foot; alpha: the whole peanut's (255: opaque, drawn without a layer)
     */
    void draw(Canvas c, float crackT, float swing, float deg, int alpha) { draw(c, crackT, swing, deg, alpha, 0, 0, 0); }

    /**
     * The same, with the open shell falling away and its kernels after it (the first-run setup's end, SetupPeanut): shellDrop how far the halves have fallen,
     * dropTop and dropBottom how far each kernel has; 0 in place, 1 gone below it (each fades on the way)
     */
    void draw(Canvas c, float crackT, float swing, float deg, int alpha, float shellDrop, float dropTop, float dropBottom) {
        int layer = alpha < 255 ? c.saveLayerAlpha(0, 0, 108, 108, Math.max(0, alpha)) : -1;
        if (EMU) { whole(c); if (layer >= 0) c.restoreToCount(layer); return; }   // EMU NATIVE: the logo stays whole — no crack, no split halves, no kernels
        if (swing > 0) {   // the kernels, under the halves
            kernel(c, swing, dropTop, 45, 27, 63, 51, 49, 30, 54, 40);
            kernel(c, swing, dropBottom, 44, 58, 64, 84, 48, 62, 54, 73);
            fill.setAlpha(255);
        }
        if (swing <= 0 && deg == 0) whole(c);   // still closed: one shell, so no hairline shows between two clipped halves
        else { half(c, left, -deg, -1, shellDrop); half(c, right, deg, 1, shellDrop); }
        if (crackT > 0 && swing < 1) {   // the seam, as far as it has run
            crack.rewind();
            float end = 18 + (92 - 18) * crackT;
            crack.moveTo(ZIG[0], ZIG[1]);
            for (int i = 2; i < ZIG.length; i += 2) {
                if (ZIG[i + 1] <= end) { crack.lineTo(ZIG[i], ZIG[i + 1]); continue; }
                float f = (end - ZIG[i - 1]) / (ZIG[i + 1] - ZIG[i - 1]);
                crack.lineTo(ZIG[i - 2] + (ZIG[i] - ZIG[i - 2]) * f, end);
                break;
            }
            line.setColor(EMU ? 0xFF1B1446 : 0xFF5E3A17); line.setStrokeWidth(1.8f); line.setAlpha((int) (255 * (1 - swing)));
            c.save(); c.clipPath(shell); c.drawPath(crack, line); c.restore();
            line.setAlpha(255);
        }
        if (layer >= 0) c.restoreToCount(layer);
    }

    /** One kernel and its light, drop of the way down (an accelerating fall of 40 units, a slight turn, fading in its last half) */
    private void kernel(Canvas c, float swing, float drop, float l, float t, float r, float b, float hl, float ht, float hr, float hb) {
        if (drop >= 1) return;
        int a = (int) (255 * Math.min(1f, swing * 2) * (drop > 0.5f ? 1 - (drop - 0.5f) * 2 : 1));
        c.save();
        c.translate(0, 40 * drop * drop);
        c.rotate(18 * drop, (l + r) / 2, (t + b) / 2);
        fill.setColor(EMU ? (t < 50 ? 0xFF2E7CF6 : 0xFFA855F7) : 0xFFB5532A); fill.setAlpha(a); c.drawOval(l, t, r, b, fill);   // EMU NATIVE: blue on top, purple below
        fill.setColor(EMU ? (t < 50 ? 0xFF7FB0FF : 0xFFD3A6FF) : 0xFFD9825A); fill.setAlpha(a); c.drawOval(hl, ht, hr, hb, fill);
        c.restore();
    }

    /** One half about the foot; drop of the way down: falling (44 units, accelerating), out to its side and turning on, fading after its first third */
    private void half(Canvas c, Path side, float deg, int out, float drop) {
        if (drop >= 1) return;
        ink = drop > 0.3f ? (int) (255 * (1 - (drop - 0.3f) / 0.7f)) : 255;
        c.save();
        if (drop > 0) c.translate(out * 12 * drop, 44 * drop * drop);
        c.rotate(deg + out * 22 * drop, 54, 90);
        c.clipPath(side);
        shellOnly(c);
        c.restore();
        ink = 255;
    }

    private void whole(Canvas c) {
        c.save();
        shellOnly(c);
        c.restore();
    }

    private void shellOnly(Canvas c) {
        if (EMU) {   // EMU NATIVE: the gradient disc and its white emu, whole
            fill.setShader(new LinearGradient(19, 20, 89, 90, new int[] {0xFF2E7CF6, 0xFF6A5CFF, 0xFFA855F7}, new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            fill.setColor(0xFFFFFFFF); fill.setAlpha(ink); c.drawPath(shell, fill); fill.setShader(null);
            fill.setColor(0xFFFFFFFF); fill.setAlpha(ink); c.drawPath(emu, fill);
            fill.setAlpha(255);
            return;
        }
        fill.setColor(0xFFD9A066); fill.setAlpha(ink); c.drawPath(shell, fill);
        fill.setColor(0xFFC08A52); fill.setAlpha(ink); c.drawPath(shade, fill);
        line.setColor(0xFF8C5A2B); line.setAlpha(ink); line.setStrokeWidth(2f); c.drawPath(shell, line);
        fill.setColor(0xFF8C5A2B); fill.setAlpha(ink);
        c.drawOval(48, 27.2f, 52.4f, 32.8f, fill); c.drawOval(60, 30.7f, 63.6f, 35.3f, fill); c.drawOval(46, 65.7f, 49.6f, 70.3f, fill); c.drawOval(59, 72.2f, 63.4f, 77.8f, fill);
        fill.setAlpha(255); line.setAlpha(255);
    }
}
