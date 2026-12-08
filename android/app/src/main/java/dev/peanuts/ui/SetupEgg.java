package dev.peanuts.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import dev.nxnative.android.R;
import dev.peanuts.setup.SetupSteps;

/**
 * The first-run setup's egg (the Emu Native build's mark on the stage, in place of the still logo SetupPage showed): one view for the whole setup
 * (SetupPage keeps it), cracking a little further with each step done (SetupSteps.crack), the seam running on from where it stands ({@link #to}). At the
 * end the seam runs through, the top half springs off, and the emu rises from inside, only half of it showing above the shell it hatched from. The end
 * runs on a clock that started with it ({@link #to}), so an egg made again meanwhile (a new window, a turned screen) goes on from where the last one
 * was; SetupPage times the wait after it with the same clock ({@link #endLeft}). A step done is felt (a click), the hatching too. Under reduced motion,
 * or with the system's animations off, it is drawn as it stands. The view is larger than its round tile ({@link #ROOM}): the shell flies above the tile
 * instead of being cut at its edge.
 */
final class SetupEgg extends View {
    /** The view's side over the tile's: room for the shell on its way up */
    static final float ROOM = 1.5f;
    private static final long DELAY_MS = 220, SEAM_MS = 560, SHELL_MS = 550, EMU_MS = 700, STILL_END_MS = 900;
    private static float shownCrack;      // how far the seam has run: an egg made again starts there
    private static long endStart;         // when the end began (uptime), 0 before it
    private static float endFrom;         // how far the seam had run then
    /** The seam's points, left to right across the egg */
    private static final float[] SEAM = {48, 122, 72, 108, 96, 126, 122, 110, 150, 124};
    /** The emu's own bounds in its 108 units, and the rect it hatches into in the egg's units (as the preview: half of it showing) */
    private static final float EMU_X0 = 30, EMU_Y0 = 24, EMU_X1 = 77, EMU_Y1 = 84, EMU_W = 83, EMU_TOP = 65;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG),
            line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path egg = new Path(), cup = new Path(), shell = new Path(), crack = new Path();
    private final Drawable emu;           // the app's emu mark, tinted purple (R.drawable.ic_banana_happy, the launcher icon's mark)
    private float target;
    private boolean open;
    private float crackT, shellT, emuT;
    private int disc;   // the tile's size in pixels: the egg fills it (0: the view's own size over ROOM)
    private ValueAnimator anim;

    SetupEgg(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);   // clipPath of the seam, on every device (as the peanut's)
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        egg.moveTo(100, 18); egg.cubicTo(142, 18, 168, 72, 168, 122); egg.cubicTo(168, 172, 138, 200, 100, 200);
        egg.cubicTo(62, 200, 32, 172, 32, 122); egg.cubicTo(32, 72, 58, 18, 100, 18); egg.close();
        cup.moveTo(32, 122); cup.lineTo(48, 122); cup.lineTo(72, 108); cup.lineTo(96, 126); cup.lineTo(122, 110);
        cup.lineTo(150, 124); cup.lineTo(168, 122); cup.cubicTo(168, 172, 138, 200, 100, 200);
        cup.cubicTo(62, 200, 32, 172, 32, 122); cup.close();
        shell.moveTo(100, 18); shell.cubicTo(142, 18, 168, 72, 168, 122); shell.lineTo(150, 124); shell.lineTo(122, 110);
        shell.lineTo(96, 126); shell.lineTo(72, 108); shell.lineTo(48, 122); shell.lineTo(32, 122);
        shell.cubicTo(32, 72, 58, 18, 100, 18); shell.close();
        fill.setColor(0xFFFFF7E6);   // the shell, cream
        edge.setColor(0xFFE8D9B8); edge.setStyle(Paint.Style.STROKE); edge.setStrokeWidth(3f);
        edge.setStrokeJoin(Paint.Join.ROUND); edge.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(0xFF8A6D3B); line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(4f);
        line.setStrokeJoin(Paint.Join.ROUND); line.setStrokeCap(Paint.Cap.ROUND);
        Drawable d = c.getDrawable(R.drawable.ic_banana_happy);
        emu = d != null ? d.mutate() : null;
        if (emu != null) emu.setTint(0xFF6A5CFF);
        crackT = target = shownCrack;
    }

    /** The setup starts again (a fresh install, the app's data cleared, the setup done): the egg whole */
    static void reset() { shownCrack = 0; endStart = 0; endFrom = 0; }

    private static boolean moves() { return Motion.on() && ValueAnimator.areAnimatorsEnabled(); }

    /** The end begins now, from a seam this far along, unless it began already: its clock */
    private static void end(float from) {
        if (endStart == 0) { endStart = SystemClock.uptimeMillis(); endFrom = from; }
    }

    /** How long the end still runs (the emu out); 0 before it began */
    static long endLeft() { return endStart == 0 ? 0 : Math.max(0, endStart + endMs() - SystemClock.uptimeMillis()); }

    /** How long the end runs from its start: the seam's rest, the opening, the shell's flight and the emu's pop; a short pause without motion */
    static long endMs() {
        return moves() ? DELAY_MS + (long) (SEAM_MS * (1 - endFrom)) + SHELL_MS + EMU_MS : STILL_END_MS;
    }

    /** The tile it stands on is this large now (pixels): the egg drawn to fill it, the view's size unchanged */
    void disc(int px) {
        if (px == disc) return;
        disc = px;
        invalidate();
    }

    /** This screen's egg: crack how far the seam runs (0 to 1), open the end. The seam runs on from where it stands; nothing moves when nothing changed */
    void to(float crack, boolean open) {
        if (open) {
            if (this.open) return;
            this.open = true;
            end(crackT);   // the clock from the seam as it stands now, attached or not yet
            shownCrack = 1;
            if (isAttachedToWindow()) playEnd();
            return;
        }
        this.open = false;
        shownCrack = crack;   // what an egg made again starts from (the welcome's reset may have cleared it meanwhile)
        if (crack == target) return;
        target = crack;
        if (isAttachedToWindow()) seam();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (open) playEnd();   // Home built its box again during the end: on from the clock
        else if (crackT != target) seam();
    }

    /** The seam runs on to this step's length; back a step, a step left for later or no motion: as it stands */
    private void seam() {
        stop();
        shownCrack = target;
        if (!moves() || target <= crackT) { crackT = target; invalidate(); return; }
        anim = ValueAnimator.ofFloat(crackT, target);
        anim.setDuration((long) (SEAM_MS * Math.max(0.35f, (target - crackT) * SetupSteps.COUNTED.size())));   // a step's part of the seam in SEAM_MS
        anim.setStartDelay(180);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(v -> { crackT = (float) v.getAnimatedValue(); invalidate(); });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { if (isAttachedToWindow()) Haptics.play(SetupEgg.this, Haptics.Word.CLICK); }
        });
        anim.start();
    }

    /** The end, from where its clock stands: the seam runs through, the top half springs off, and the emu pops out of the shell */
    private void playEnd() {
        stop();
        end(crackT);
        shownCrack = 1;
        long total = endMs();
        long gone = SystemClock.uptimeMillis() - endStart;
        if (!moves() || gone >= total) { at(total); return; }
        anim = ValueAnimator.ofFloat(gone, total);
        anim.setDuration(total - gone);
        anim.setInterpolator(new LinearInterpolator());
        final boolean[] felt = {gone > DELAY_MS + SEAM_MS * (1 - endFrom) + SHELL_MS};
        anim.addUpdateListener(v -> {
            at((float) v.getAnimatedValue());
            if (emuT > 0 && !felt[0]) { felt[0] = true; Haptics.play(this, Haptics.Word.DONE); }
        });
        anim.start();
    }

    /** The end's picture at ms after its start */
    private void at(float ms) {
        if (!moves()) { crackT = 1; shellT = 1; emuT = 1; invalidate(); return; }   // as it stands: open, the emu out
        float seam = SEAM_MS * (1 - endFrom);
        float t0 = ms - DELAY_MS;
        crackT = seam <= 0 ? 1 : Math.min(1f, Math.max(endFrom, endFrom + (1 - endFrom) * t0 / seam));
        float t1 = t0 - seam;   // the shell first
        shellT = Math.min(1f, Math.max(0f, t1 / SHELL_MS));
        float t2 = t1 - SHELL_MS;   // the emu after it
        emuT = Math.min(1f, Math.max(0f, t2 / EMU_MS));
        invalidate();
    }

    private void stop() { if (anim != null) { anim.removeAllListeners(); anim.removeAllUpdateListeners(); anim.cancel(); anim = null; } }

    @Override protected void onDetachedFromWindow() {
        stop();   // where it stands is kept: attached again (Home's box built again), it goes on from there
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas c) {
        float s = (disc > 0 ? disc : Math.min(getWidth(), getHeight()) / ROOM) / 220f;
        c.save();
        c.translate(getWidth() / 2f - 100 * s, getHeight() / 2f - 110 * s);
        c.scale(s, s);
        if (shellT <= 0) {
            c.drawPath(egg, fill);
            c.drawPath(egg, edge);
            if (crackT > 0) drawCrack(c);
        } else {
            drawEmu(c);
            c.drawPath(cup, fill);
            c.drawPath(cup, edge);
            drawShell(c);
        }
        c.restore();
    }

    /** The seam, as far as it has run, clipped to the shell */
    private void drawCrack(Canvas c) {
        float total = 0;
        for (int i = 2; i < SEAM.length; i += 2) total += dist(SEAM[i - 2], SEAM[i - 1], SEAM[i], SEAM[i + 1]);
        float want = total * crackT, done = 0;
        crack.rewind();
        crack.moveTo(SEAM[0], SEAM[1]);
        for (int i = 2; i < SEAM.length; i += 2) {
            float seg = dist(SEAM[i - 2], SEAM[i - 1], SEAM[i], SEAM[i + 1]);
            if (done + seg <= want) { crack.lineTo(SEAM[i], SEAM[i + 1]); done += seg; continue; }
            float f = seg > 0 ? (want - done) / seg : 0;
            crack.lineTo(SEAM[i - 2] + (SEAM[i] - SEAM[i - 2]) * f, SEAM[i - 1] + (SEAM[i + 1] - SEAM[i - 1]) * f);
            break;
        }
        c.save();
        c.clipPath(egg);
        c.drawPath(crack, line);
        c.restore();
    }

    private static float dist(float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** The emu, half of it above the shell it hatched from, popping out of it with a bounce */
    private void drawEmu(Canvas c) {
        if (emu == null || emuT <= 0) return;
        float s = EMU_W / (EMU_X1 - EMU_X0);
        float base = EMU_TOP + (EMU_Y1 - EMU_Y0) * s;   // the emu's foot, where it sits in the shell
        float pop = overshoot(emuT);
        emu.setAlpha((int) (255 * Math.min(1f, emuT * 2)));
        c.save();
        c.translate(100, base);
        c.scale(pop, pop);
        c.translate(-100, -base);
        c.translate(100 - EMU_W / 2 - EMU_X0 * s, EMU_TOP - EMU_Y0 * s);
        c.scale(s, s);
        emu.setBounds(0, 0, 108, 108);
        emu.draw(c);
        c.restore();
        emu.setAlpha(255);
    }

    /** An overshoot ease (as OvershootInterpolator, tension 2): 0 at the start, past 1 in the middle, 1 at the end */
    private static float overshoot(float t) {
        float u = t - 1;
        return u * u * (3 * u + 2) + 1;
    }

    /** The top half on its way off: up and turning, fading as it goes */
    private void drawShell(Canvas c) {
        if (shellT >= 1) return;
        int a = (int) (255 * (1 - shellT));
        fill.setAlpha(a);
        edge.setAlpha(a);
        c.save();
        c.translate(0, -72 * shellT * shellT);
        c.rotate(-24 * shellT, 100, 120);
        c.drawPath(shell, fill);
        c.drawPath(shell, edge);
        c.restore();
        fill.setAlpha(255);
        edge.setAlpha(255);
    }
}
