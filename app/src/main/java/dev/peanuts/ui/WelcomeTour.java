package dev.peanuts.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import dev.peanuts.PeanutsPrefs;
import dev.peanuts.app.R;

/**
 * EMU NATIVE welcome tour (Kenjiro, 2026-12-26): shown once on the first open of this update, no setup and no
 * questions. It explains what Emu Native is and how it differs: Cold phone mode, Adaptive Cold, Power budget,
 * EmuFlow, signed build kits, and the clean glass look with Liquid frost as the new default. Skip is always
 * there; finishing or skipping marks it seen and blooms into the library. It never shows over the first-run
 * setup: a new install sees it on the first open after setup is done.
 */
public final class WelcomeTour {
    private WelcomeTour() {}

    /** The tour's version: raise it when the tour itself changes, and it shows once again on the next
     *  open. Version 1 was text only; version 2 is the exact mockup with the animated demo cards; version 3 is the
     *  v0.1.3 release greeting, so everyone who installs that update is greeted exactly once */
    static final int TOUR_VERSION = 3;

    private static final String[][] PAGES = {
            {"Welcome", "Welcome to\nEmu Native",
                    "Your Switch games, rebuilt as native apps \u2014 right on your phone. This quick tour shows what makes Emu Native different: steady, cool, and clean on a normal phone.",
                    "Native apps", "Your saves stay", "Nothing to set up"},
            {"1 | Cold phone mode", "Steady pace.\nSteady temperature.",
                    "Cold holds a calm 30 fps with frame generation and acts before your phone heats up \u2014 not after it is already hot. The goal is simple: play well, stay comfortable.",
                    "Acts before it heats up", "No cooler needed"},
            {"2 | Adaptive Cold", "When it gets warm,\nit adapts gently.",
                    "Turn on Adaptive Cold and Emu Native watches the trend. If heat keeps rising, it eases resolution a step first, then frame generation quality \u2014 and recovers when things cool down.",
                    "Small steps first", "Never jumps"},
            {"3 | Power budget", "You pick the watts.\nWe respect them.",
                    "Set a hard power ceiling, like 4 W. Emu Native will not raise it on its own. If 30 fps cannot hold inside your budget, it caps lower and tells you plainly.",
                    "Hard ceiling", "Honest warning"},
            {"4 | EmuFlow", "Smooth motion,\nmade to stay cool.",
                    "EmuFlow is our frame generation, built into Emu Native and measured for phones. Quality MAX cleans up ghosting when you want the prettiest motion.",
                    "Cold default", "Quality MAX", "No extra file"},
            {"5 | New default look", "Liquid Frost,\nnow the default.",
                    "This update opens in Liquid Frost: clean glass, calm motion, information on top. Game fixes can also arrive as small signed Build kits, without waiting for a new app version.",
                    "Pretty by default", "Change anytime"},
    };

    /** Whether the tour still waits: this version not seen yet, and the first-run setup is not in the way */
    public static boolean needed(Activity a) {
        return PeanutsPrefs.welcomeTourSeenVersion(a) < TOUR_VERSION && !SetupPage.needed(a);
    }

    /** Settings > Help > Welcome tour: forget it was seen, so it can be watched again any time */
    public static void reset(Activity a) { PeanutsPrefs.welcomeTourSeenVersion(a, 0); }

    /** Back while the tour shows: one page back, or finish from the first page. True when it handled Back */
    public static boolean onBack(Activity a) {
        State s = current;
        if (s == null || s.a != a || s.done) return false;
        if (s.page > 0) s.show(s.page - 1);
        else s.finish();
        return true;
    }

    /** The page the tour stands on (-1: no tour), so a rotation rebuilds it where the player left it */
    public static int pageOf(Activity a) {
        State s = current;
        return s == null || s.a != a || s.done ? -1 : s.page;
    }

    /** The rebuilt tour (rotation) back on its page */
    public static void showPage(Activity a, int page) {
        State s = current;
        if (s != null && s.a == a && !s.done) s.show(page);
    }

    /** The controller's A button while the tour shows: the next page (MainActivity traps it, wherever the focus stands) */
    public static boolean advance(Activity a) {
        State s = current;
        if (s == null || s.a != a || s.done) return false;
        s.advance();
        return true;
    }

    private static State current;   // the tour on screen, for Back (MainActivity)

    private static final class State {
        final Activity a;
        final FrameLayout root;
        final LinearLayout card;
        final ScrollView scroll;
        final TextView kicker, title, body;
        final LinearLayout chips, dots;
        final DemoView demo;
        ValueAnimator demoAnim;
        final Button back, next;
        final Runnable onDone;
        int page;
        boolean done;

        State(Activity a, FrameLayout root, LinearLayout card, ScrollView scroll, TextView kicker, TextView title, TextView body,
              LinearLayout chips, LinearLayout dots, DemoView demo, Button back, Button next, Runnable onDone) {
            this.a = a; this.root = root; this.card = card; this.scroll = scroll; this.kicker = kicker; this.title = title; this.body = body;
            this.chips = chips; this.dots = dots; this.demo = demo; this.back = back; this.next = next; this.onDone = onDone;
        }

        void show(int i) {
            page = Math.max(0, Math.min(PAGES.length - 1, i));
            String[] p = PAGES[page];
            kicker.setText(p[0].toUpperCase(java.util.Locale.ROOT));
            title.setText(p[1]);
            body.setText(p[2]);
            demo.page = page;
            if (demoAnim != null) demoAnim.cancel();
            if (Motion.on()) {
                demo.progress = 0f;
                demoAnim = ValueAnimator.ofFloat(0f, 1f);
                demoAnim.setDuration(2800);
                demoAnim.setStartDelay(320);
                demoAnim.setInterpolator(Motion.BLOOM);
                demoAnim.addUpdateListener(v -> { demo.progress = (float) v.getAnimatedValue(); demo.invalidate(); });
                demoAnim.start();
            } else { demo.progress = 1f; demo.invalidate(); }
            chips.removeAllViews();
            for (int c = 3; c < p.length; c++) {
                TextView chip = PUi.text(a, p[c], 12, android.R.color.white, 700);
                chip.setBackground(PUi.round(0x2EFFFFFF, PUi.dp(a, 999), 0x40FFFFFF, PUi.dp(a, 1)));
                chip.setPadding(PUi.dp(a, 12), PUi.dp(a, 6), PUi.dp(a, 12), PUi.dp(a, 6));
                LinearLayout.LayoutParams lp = PUi.wrap();
                if (c > 3) lp.leftMargin = PUi.dp(a, 8);
                chips.addView(chip, lp);
            }
            dots.removeAllViews();
            for (int d = 0; d < PAGES.length; d++) {
                View dot = new View(a);
                boolean on = d == page;
                dot.setBackground(PUi.round(on ? 0xFFFFFFFF : 0x55FFFFFF, PUi.dp(a, 999), 0, 0));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(PUi.dp(a, on ? 26 : 8), PUi.dp(a, 8));
                if (d > 0) lp.leftMargin = PUi.dp(a, 6);
                dots.addView(dot, lp);
            }
            back.setVisibility(page == 0 ? View.INVISIBLE : View.VISIBLE);
            next.setText(page == PAGES.length - 1 ? "Start exploring" : "Next");   // one clear Next on every page but the last
            card.setContentDescription(p[1] + ". " + p[2]);
            scroll.scrollTo(0, 0);   // every page starts at its title, never scrolled into the blank under the chips
            // The card rests fully visible, and its visibility is never an animation's to take away: the bloom
            // is scale only, alpha stays 1. The alpha bloom left every portrait page blank — logo, dots and
            // buttons over empty blue, all six pages the same (Kenjiro, build 242), as it had on the Portal
            // in build 231. A cancelled or never-run animator must not be able to hide the words.
            card.animate().cancel();
            card.setAlpha(1f);
            card.setScaleX(Motion.on() && card.isAttachedToWindow() ? 0.94f : 1f);
            card.setScaleY(card.getScaleX());
            if (Motion.on() && card.isAttachedToWindow())
                card.animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(Motion.BLOOM).start();
        }

        /** The Next button, and the controller's A button: the next page, or finish from the last */
        void advance() { if (!done) { if (page < PAGES.length - 1) show(page + 1); else finish(); } }

        void finish() {
            if (done) return;
            done = true;
            if (demoAnim != null) demoAnim.cancel();
            PeanutsPrefs.welcomeTourSeenVersion(a, TOUR_VERSION);
            root.animate().cancel();
            if (!Motion.fades()) { leave(); return; }
            root.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(320)
                    .setInterpolator(Motion.BLOOM).withEndAction(this::leave).start();
        }

        private void leave() {
            if (current == this) current = null;
            if (root.getParent() instanceof ViewGroup) ((ViewGroup) root.getParent()).removeView(root);
            if (onDone != null) onDone.run();   // bloom into the library
        }
    }

    /**
     * The tour over Home, in the frame MainActivity owns. Returns the overlay so a rebuild can keep it on top.
     * Console screens first (an AYN Portal is about 640x360 dp): the column fills the window's height, the
     * card takes what is left and scrolls inside itself, and the buttons sit in a footer under the card, so
     * the clear Next button is always on screen and reachable and no text or demo image is cut in half.
     * On a short landscape screen the emu disc joins the title row inside the card instead of standing over
     * it, the dots join the footer, and the demo card shrinks to fit (DemoView scales its drawing).
     */
    public static View show(Activity a, FrameLayout frame, Runnable onDone) {
        Motion.refresh(a);
        android.content.res.Configuration cf = a.getResources().getConfiguration();
        boolean compact = cf.screenHeightDp < 600;                       // a console handheld, a phone on its side
        boolean landscape = cf.screenWidthDp > cf.screenHeightDp;
        FrameLayout root = new FrameLayout(a);
        root.setClickable(true);
        root.setFocusable(true);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF123A7A, 0xFF3B2A7A, 0xFF0E5A63}));
        root.setPadding(PUi.dp(a, compact ? 16 : 20), PUi.dp(a, compact ? 10 : 28),
                PUi.dp(a, compact ? 16 : 20), PUi.dp(a, compact ? 10 : 28));

        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        int width = Math.min(PUi.dp(a, landscape ? 880 : 560),
                a.getResources().getDisplayMetrics().widthPixels - PUi.dp(a, compact ? 32 : 40));
        root.addView(column, new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP));   // top, never vertically centred: the footer belongs at the bottom

        // The emu on its blue-to-purple disc, gently bobbing: alive, calm, never cartoonish
        int discDp = compact ? 52 : 112;
        FrameLayout disc = new FrameLayout(a);
        disc.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF2E7CF6, 0xFF6A5CFF, 0xFFA855F7}) {{ setCornerRadius(PUi.dp(a, 999)); }});
        disc.setElevation(PUi.dp(a, 10));
        ImageView emu = new ImageView(a);
        emu.setImageResource(R.drawable.ic_banana_happy);   // the overlay's white emu silhouette
        emu.setScaleType(ImageView.ScaleType.FIT_CENTER);
        emu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        disc.addView(emu, new FrameLayout.LayoutParams(PUi.dp(a, compact ? 40 : 84), PUi.dp(a, compact ? 40 : 84), Gravity.CENTER));
        if (!compact) column.addView(disc, new LinearLayout.LayoutParams(PUi.dp(a, discDp), PUi.dp(a, discDp)));
        if (Motion.on()) {
            emu.animate().translationY(-PUi.dp(a, 5)).setDuration(900)
                    .setInterpolator(Motion.BLOOM).withEndAction(new Runnable() {
                        boolean up = true;
                        @Override public void run() {
                            if (!emu.isAttachedToWindow()) return;
                            up = !up;
                            emu.animate().translationY(up ? -PUi.dp(a, 5) : 0).setDuration(900)
                                    .setInterpolator(Motion.BLOOM).withEndAction(this).start();
                        }
                    }).start();
        }
        disc.setAlpha(1f);   // scale only, as the card: an animator never owns whether the tour shows

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(PUi.round(0x33FFFFFF, PUi.dp(a, 36), 0x40FFFFFF, PUi.dp(a, 1)));
        card.setPadding(PUi.dp(a, compact ? 18 : 26), PUi.dp(a, compact ? 14 : 24),
                PUi.dp(a, compact ? 18 : 26), PUi.dp(a, compact ? 14 : 24));
        // On a console the card gets an explicit height (window less the root padding, the footer and its
        // margin), not a weight: on Kenjiro's Portal the weighted card collapsed and the footer floated at
        // mid-screen over blank blue (build 231). Explicit height fills the screen either way the column
        // is measured, and the words scroll inside the card
        // Portrait too, an explicit height, not a weight: the weighted card collapsed on Kenjiro's Fold and
        // every page stood blank between the dots and the buttons (build 242). The column's pieces are known
        // (root padding 56, disc 112, card margin 26, dots 30, buttons 70, footer 32), so the card takes
        // exactly what is left and the footer stands on screen under the buttons.
        LinearLayout.LayoutParams cardLp = compact
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, PUi.dp(a, Math.max(140, cf.screenHeightDp - 82)))
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, PUi.dp(a, Math.max(240, cf.screenHeightDp - 326)));
        if (!compact) cardLp.topMargin = PUi.dp(a, 26);
        column.addView(card, cardLp);

        // The card's words and demo scroll inside the card on a short screen; the footer never moves
        ScrollView cardScroll = new ScrollView(a);
        cardScroll.setFillViewport(true);
        cardScroll.setClipToPadding(false);
        cardScroll.setFocusable(true);   // a controller can scroll the card; the focus never leaves the tour
        cardScroll.setDefaultFocusHighlightEnabled(false);
        boolean twoCol = compact && landscape;   // a console handheld: words left, demo right, everything in sight without scrolling the card
        LinearLayout inner = new LinearLayout(a);
        inner.setOrientation(twoCol ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        LinearLayout words = inner;
        if (twoCol) {
            words = new LinearLayout(a);
            words.setOrientation(LinearLayout.VERTICAL);
            inner.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f));
        }
        cardScroll.addView(inner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(cardScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView kicker = PUi.text(a, "", 12, android.R.color.white, 800);
        kicker.setLetterSpacing(0.18f);
        kicker.setAlpha(0.75f);
        TextView title = PUi.text(a, "", compact ? 24 : 30, android.R.color.white, 800);
        if (compact) {   // the disc beside the title: the card keeps its height for the words and the demo
            LinearLayout head = PUi.row(a);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(disc, new LinearLayout.LayoutParams(PUi.dp(a, discDp), PUi.dp(a, discDp)));
            LinearLayout headWords = new LinearLayout(a);
            headWords.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams hwLp = PUi.weight();
            hwLp.leftMargin = PUi.dp(a, 14);
            headWords.addView(kicker, PUi.fill());
            LinearLayout.LayoutParams titleLp = PUi.fill();
            titleLp.topMargin = PUi.dp(a, 2);
            headWords.addView(title, titleLp);
            head.addView(headWords, hwLp);
            words.addView(head, PUi.fill());
        } else {
            words.addView(kicker, PUi.fill());
            LinearLayout.LayoutParams titleLp = PUi.fill();
            titleLp.topMargin = PUi.dp(a, 8);
            words.addView(title, titleLp);
        }
        TextView body = PUi.text(a, "", compact ? 14 : 16, android.R.color.white, 400);
        body.setAlpha(0.92f);
        body.setLineSpacing(0, 1.25f);
        LinearLayout.LayoutParams bodyLp = PUi.fill();
        bodyLp.topMargin = PUi.dp(a, compact ? 8 : 12);
        words.addView(body, bodyLp);
        DemoView demo = new DemoView(a);
        demo.setBackground(PUi.round(0x2EFFFFFF, PUi.dp(a, 26), 0x61FFFFFF, PUi.dp(a, 1)));
        LinearLayout.LayoutParams demoLp = twoCol
                ? new LinearLayout.LayoutParams(0, PUi.dp(a, Math.max(140, cf.screenHeightDp - 110)), 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, PUi.dp(a, compact ? 140 : 196));
        if (twoCol) demoLp.leftMargin = PUi.dp(a, 14); else demoLp.topMargin = PUi.dp(a, compact ? 10 : 18);
        inner.addView(demo, demoLp);
        LinearLayout chips = PUi.row(a);
        HorizontalScrollView chipsScroll = new HorizontalScrollView(a);   // chips never cut: they scroll sideways on a narrow screen
        chipsScroll.setHorizontalScrollBarEnabled(false);
        chipsScroll.setFocusable(false);
        chipsScroll.addView(chips, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams chipsLp = PUi.fill();
        chipsLp.topMargin = PUi.dp(a, compact ? 10 : 18);
        words.addView(chipsScroll, chipsLp);

        LinearLayout dots = PUi.row(a);
        dots.setGravity(Gravity.CENTER);
        if (!compact) {
            LinearLayout.LayoutParams dotsLp = PUi.fill();
            dotsLp.topMargin = PUi.dp(a, 22);
            column.addView(dots, dotsLp);
        }

        // The footer, always on screen under the card: Back, Skip tour, and the clear Next button
        LinearLayout buttons = PUi.row(a);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams buttonsLp = PUi.fill();
        buttonsLp.topMargin = PUi.dp(a, compact ? 10 : 18);
        column.addView(buttons, buttonsLp);
        Button back = PUi.button(a, "Back", PUi.Kind.GLASS, null);
        back.setTextColor(Color.WHITE);
        Button skip = PUi.button(a, "Skip tour", PUi.Kind.QUIET, null);
        skip.setTextColor(Color.WHITE);
        Button next = PUi.button(a, "Next", PUi.Kind.PRIMARY, null);
        for (Button b : new Button[] {back, skip, next}) b.setMinHeight(PUi.dp(a, 52));
        next.setMinWidth(PUi.dp(a, 160));
        next.setMinimumWidth(PUi.dp(a, 160));
        next.setFocusedByDefault(true);
        buttons.addView(back, PUi.wrap());
        if (compact) {
            LinearLayout.LayoutParams dotsLp = PUi.wrap();
            dotsLp.leftMargin = PUi.dp(a, 14);
            buttons.addView(dots, dotsLp);
            TextView hint = PUi.text(a, "A Next | B Back", 12, android.R.color.white, 700);
            hint.setAlpha(0.8f);
            LinearLayout.LayoutParams hintLp = PUi.wrap();
            hintLp.leftMargin = PUi.dp(a, 14);
            buttons.addView(hint, hintLp);
        }
        buttons.addView(PUi.spacer(a), PUi.weight());
        buttons.addView(skip, PUi.wrap());
        LinearLayout.LayoutParams nextLp = PUi.wrap();
        nextLp.leftMargin = PUi.dp(a, 8);
        buttons.addView(next, nextLp);

        if (!compact) {
            TextView footer = PUi.text(a, "A Next | B Back | Shown once after updating | nothing to set up", 12, android.R.color.white, 400);
            footer.setGravity(Gravity.CENTER);
            footer.setAlpha(0.7f);
            LinearLayout.LayoutParams footerLp = PUi.fill();
            footerLp.topMargin = PUi.dp(a, 14);
            column.addView(footer, footerLp);
        }

        // The focus stays in the tour: D-pad cycles Back, Skip tour, Next and the card, never the games behind
        back.setId(View.generateViewId());
        skip.setId(View.generateViewId());
        next.setId(View.generateViewId());
        cardScroll.setId(View.generateViewId());
        back.setNextFocusLeftId(next.getId());
        back.setNextFocusRightId(skip.getId());
        skip.setNextFocusLeftId(back.getId());
        skip.setNextFocusRightId(next.getId());
        next.setNextFocusLeftId(skip.getId());
        next.setNextFocusRightId(back.getId());
        for (Button b : new Button[] {back, skip, next}) {
            b.setNextFocusUpId(cardScroll.getId());
            b.setNextFocusDownId(b.getId());
        }
        cardScroll.setNextFocusDownId(next.getId());
        cardScroll.setNextFocusUpId(cardScroll.getId());
        cardScroll.setNextFocusLeftId(cardScroll.getId());
        cardScroll.setNextFocusRightId(cardScroll.getId());

        State state = new State(a, root, card, cardScroll, kicker, title, body, chips, dots, demo, back, next, onDone);
        current = state;   // Back finds the tour here
        back.setOnClickListener(v -> state.show(state.page - 1));
        skip.setOnClickListener(v -> state.finish());
        next.setOnClickListener(v -> state.advance());

        // Swipe between pages, as the mockup: a calm flick, never a drag that fights the card
        float[] downX = {0};
        root.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downX[0] = e.getX();
            else if (e.getAction() == MotionEvent.ACTION_UP) {
                float dx = e.getX() - downX[0];
                if (dx < -PUi.dp(a, 56) && state.page < PAGES.length - 1) state.show(state.page + 1);
                else if (dx > PUi.dp(a, 56) && state.page > 0) state.show(state.page - 1);
            }
            return false;   // buttons still take their taps
        });

        frame.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        state.show(0);
        next.requestFocus();
        return root;
    }

    /** The same demo card for a Settings detail page (Cold 1, Adaptive Cold 2, EmuFlow 4):
     *  the exact approved images, animated once, reduced motion shows the end state. */
    public static View demo(Activity a, int page) {
        DemoView d = new DemoView(a);
        d.page = page;
        d.setBackground(PUi.round(0x2EFFFFFF, PUi.dp(a, 26), 0x61FFFFFF, PUi.dp(a, 1)));
        d.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, PUi.dp(a, 196)));
        if (Motion.on()) {
            d.progress = 0f;
            android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(2800);
            anim.setInterpolator(Motion.BLOOM);
            anim.addUpdateListener(v -> { d.progress = (Float) v.getAnimatedValue(); d.invalidate(); });
            anim.start();
        }
        return d;
    }

    /**
     * The mockup's animated demo card, drawn exactly as approved: gradient switch, heat meter
     * easing down, step cards, watts slider with sliding handle, ghosting frames becoming clean,
     * and the Liquid Frost theme card. Progress runs once per page; reduced motion shows the end.
     */
    static final class DemoView extends View {
        int page;
        float progress = 1f;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        DemoView(Activity a) { super(a); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

        private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
        private float ease(float t) { t = Math.max(0f, Math.min(1f, t)); return 1f - (1f - t) * (1f - t) * (1f - t); }
        private void rr(Canvas c, float x, float y, float w, float h, float rad, int color) {
            paint.setStyle(Paint.Style.FILL); paint.setColor(color);
            r.set(x, y, x + w, y + h); c.drawRoundRect(r, rad, rad, paint);
        }
        private void txt(Canvas c, String s, float x, float y, float sp, int color, boolean bold) {
            paint.setStyle(Paint.Style.FILL); paint.setColor(color);
            paint.setTextSize(dp(sp)); paint.setFakeBoldText(bold);
            paint.setTextAlign(Paint.Align.LEFT); c.drawText(s, x, y, paint);
        }
        private void txtC(Canvas c, String s, float cx, float y, float sp, int color, boolean bold) {
            paint.setStyle(Paint.Style.FILL); paint.setColor(color);
            paint.setTextSize(dp(sp)); paint.setFakeBoldText(bold);
            paint.setTextAlign(Paint.Align.CENTER); c.drawText(s, cx, y, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        private void switchOn(Canvas c, float x, float y) {   // gradient track, white handle, as the mockup
            paint.setShader(new android.graphics.LinearGradient(x, y, x + dp(52), y,
                    0xFF38BDF8, 0xFFA855F7, android.graphics.Shader.TileMode.CLAMP));
            r.set(x, y, x + dp(52), y + dp(31));
            paint.setStyle(Paint.Style.FILL); c.drawRoundRect(r, dp(16), dp(16), paint);
            paint.setShader(null);
            paint.setColor(Color.WHITE); c.drawCircle(x + dp(52) - dp(15.5f), y + dp(15.5f), dp(12.5f), paint);
        }
        private void header(Canvas c, String title, String small, float w) {
            txt(c, title, dp(18), dp(36), 15.5f, Color.WHITE, true);
            txt(c, small, dp(18), dp(56), 12.5f, 0xC7FFFFFF, false);
            switchOn(c, w - dp(70), dp(18));
        }
        private void meter(Canvas c, float w, float frac) {   // heat bar: teal to sky to violet fill
            rr(c, dp(18), dp(82), w - dp(36), dp(10), dp(5), 0x2EFFFFFF);
            paint.setShader(new android.graphics.LinearGradient(dp(18), 0, w - dp(18), 0,
                    new int[] {0xFF2DD4BF, 0xFF7DD3FC, 0xFFC4B5FD}, null, android.graphics.Shader.TileMode.CLAMP));
            r.set(dp(18), dp(82), dp(18) + (w - dp(36)) * frac, dp(92));
            paint.setStyle(Paint.Style.FILL); c.drawRoundRect(r, dp(5), dp(5), paint);
            paint.setShader(null);
        }
        private void steps(Canvas c, float w, float y, String[] labels, int hot, boolean stagger) {
            float gap = dp(8), sw = (w - dp(36) - gap * 2) / 3f;
            for (int i = 0; i < 3; i++) {
                float a = stagger ? ease((progress - 0.15f - i * 0.22f) / 0.3f) : 1f;
                int alpha = (int) (255 * a);
                float dy = (1f - a) * dp(12);
                rr(c, dp(18) + i * (sw + gap), y + dy, sw, dp(46), dp(16),
                        Color.argb(alpha / 4, 255, 255, 255));
                if (i == hot) rr(c, dp(18) + i * (sw + gap), y + dy, sw, dp(46), dp(16),
                        Color.argb(alpha / 3, 244, 114, 182));
                String[] words = labels[i].split(" ");
                if (words.length > 1) {
                    txtC(c, words[0], dp(18) + i * (sw + gap) + sw / 2, y + dy + dp(20), 11.5f,
                            Color.argb(alpha, 255, 255, 255), true);
                    txtC(c, labels[i].substring(words[0].length() + 1),
                            dp(18) + i * (sw + gap) + sw / 2, y + dy + dp(36), 11.5f,
                            Color.argb(alpha, 255, 255, 255), true);
                } else txtC(c, labels[i], dp(18) + i * (sw + gap) + sw / 2, y + dy + dp(28), 11.5f,
                        Color.argb(alpha, 255, 255, 255), true);
            }
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            // The drawing is made for 508x196 dp: on a smaller card (a console screen) it scales down whole,
            // centered, so no part of the demo image is cut off
            float scale = Math.min(1f, Math.min(getWidth() / dp(508), getHeight() / dp(196)));
            if (scale < 1f) {
                c.translate((getWidth() - dp(508) * scale) / 2f, (getHeight() - dp(196) * scale) / 2f);
                c.scale(scale, scale);
            }
            float w = scale < 1f ? dp(508) : getWidth(), t = ease(progress);
            switch (page) {
                case 0:
                    header(c, "Built for phones", "Stability over unnecessary features.", w);
                    txt(c, "No cooler, no fan, no setup.", dp(18), dp(74), 12.5f, 0xC7FFFFFF, false);
                    steps(c, w, dp(104), new String[] {"Cold", "Adaptive", "Power"}, -1, true);
                    break;
                case 1:
                    header(c, "Cold phone mode", "On by default | 30 fps + frame generation", w);
                    meter(c, w, 0.92f + (0.58f - 0.92f) * t);
                    txt(c, "Heat load", dp(18), dp(112), 11.5f, 0xD9FFFFFF, true);
                    txtC(c, "Acting early", w / 2, dp(112), 11.5f, 0xD9FFFFFF, true);
                    txt(c, "Steady", w - dp(62), dp(112), 11.5f, 0xD9FFFFFF, true);
                    steps(c, w, dp(128), new String[] {"Calm 30 fps", "Frame generation", "Comfortable"}, -1, true);
                    break;
                case 2: {
                    header(c, "Adaptive Cold", "Optional | reversible | you stay in control", w);
                    float f = progress < 0.45f ? 0.88f : 0.88f + (0.54f - 0.88f) * ease((progress - 0.45f) / 0.55f);
                    meter(c, w, f);
                    steps(c, w, dp(112), new String[] {"Getting warm", "Resolution eases", "Recovers"}, 0, true);
                    break;
                }
                case 3: {
                    txt(c, "Power budget", dp(18), dp(36), 15.5f, Color.WHITE, true);
                    txt(c, "Your ceiling, never raised for you", dp(18), dp(56), 12.5f, 0xC7FFFFFF, false);
                    txt(c, "4.0 W", w - dp(66), dp(38), 15.5f, Color.WHITE, true);
                    // watts slider: gradient bar, sliding white handle with W
                    paint.setShader(new android.graphics.LinearGradient(dp(18), 0, w - dp(18), 0,
                            new int[] {0xFF2DD4BF, 0xFF7DD3FC, 0xFFC4B5FD, 0xFFF9A8D4},
                            new float[] {0f, 0.45f, 0.75f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                    r.set(dp(18), dp(84), w - dp(18), dp(92));
                    paint.setStyle(Paint.Style.FILL); c.drawRoundRect(r, dp(4), dp(4), paint);
                    paint.setShader(null);
                    float frac = 0.72f + (0.34f - 0.72f) * ease(progress / 0.6f);
                    float hx = dp(18) + (w - dp(36)) * frac;
                    paint.setColor(Color.WHITE); c.drawCircle(hx, dp(88), dp(15), paint);
                    txtC(c, "W", hx, dp(92), 11f, 0xFF6D28D9, true);
                    txt(c, "Off", dp(18), dp(118), 11.5f, 0xD9FFFFFF, true);
                    txtC(c, "3 W", dp(18) + (w - dp(36)) * 0.3f, dp(118), 11.5f, 0xD9FFFFFF, true);
                    txtC(c, "6 W", dp(18) + (w - dp(36)) * 0.6f, dp(118), 11.5f, 0xD9FFFFFF, true);
                    txt(c, "10 W", w - dp(52), dp(118), 11.5f, 0xD9FFFFFF, true);
                    rr(c, dp(18), dp(130), w - dp(36), dp(50), dp(16), 0x2EFBBF24);
                    txt(c, "If 30 fps cannot hold at your watts,", dp(32), dp(152), 12.5f, Color.WHITE, false);
                    txt(c, "Emu Native caps at 20 fps with a clear warning.", dp(32), dp(170), 12.5f, Color.WHITE, false);
                    break;
                }
                case 4: {
                    header(c, "EmuFlow Quality MAX", "Built in | no extra file needed", w);
                    float fw = (w - dp(36) - dp(34)) / 2f, fy = dp(76), fh = dp(74);
                    // ghosting frame: sun with trailing copies
                    paint.setShader(new android.graphics.LinearGradient(dp(18), fy, dp(18) + fw, fy + fh,
                            0xFF164E63, 0xFF7C3AED, android.graphics.Shader.TileMode.CLAMP));
                    r.set(dp(18), fy, dp(18) + fw, fy + fh);
                    paint.setStyle(Paint.Style.FILL); c.drawRoundRect(r, dp(18), dp(18), paint);
                    paint.setShader(null);
                    c.save(); c.clipRect(r);
                    paint.setColor(0x29FDE68A); c.drawCircle(dp(18) + dp(67), fy + dp(37), dp(17), paint);
                    paint.setColor(0x59FDE68A); c.drawCircle(dp(18) + dp(49), fy + dp(37), dp(17), paint);
                    paint.setColor(0xFFFDE68A); c.drawCircle(dp(18) + dp(31), fy + dp(37), dp(17), paint);
                    c.restore();
                    txtC(c, "\u2192", w / 2, fy + dp(44), 20f, Color.WHITE, true);
                    // cleaner motion frame: one sun gliding, soft glow, no ghosts
                    float gx = dp(18) + fw + dp(34);
                    paint.setShader(new android.graphics.LinearGradient(gx, fy, gx + fw, fy + fh,
                            0xFF164E63, 0xFF7C3AED, android.graphics.Shader.TileMode.CLAMP));
                    r.set(gx, fy, gx + fw, fy + fh);
                    paint.setStyle(Paint.Style.FILL); c.drawRoundRect(r, dp(18), dp(18), paint);
                    paint.setShader(null);
                    c.save(); c.clipRect(r);
                    float sunX = gx + dp(31) + dp(38) * ease(progress / 0.75f);
                    paint.setColor(0x40FDE68A); c.drawCircle(sunX, fy + dp(37), dp(26), paint);
                    paint.setColor(0xFFFDE68A); c.drawCircle(sunX, fy + dp(37), dp(17), paint);
                    c.restore();
                    txt(c, "Ghosting", dp(18), dp(170), 11.5f, 0xD9FFFFFF, true);
                    txt(c, "Cleaner motion", w - dp(118), dp(170), 11.5f, 0xD9FFFFFF, true);
                    break;
                }
                default: {
                    rr(c, dp(18), dp(16), dp(104), dp(24), dp(12), Color.WHITE);
                    txtC(c, "NEW DEFAULT", dp(70), dp(32), 10.5f, 0xFF5B21B6, true);
                    float ty = dp(52), th = dp(82);
                    paint.setShader(new android.graphics.LinearGradient(dp(18), ty, w - dp(18), ty + th,
                            new int[] {0xFF38BDF8, 0xFF4C1D95, 0xFF2DD4BF}, null,
                            android.graphics.Shader.TileMode.CLAMP));
                    r.set(dp(18), ty, w - dp(18), ty + th);
                    paint.setStyle(Paint.Style.FILL); c.drawRoundRect(r, dp(22), dp(22), paint);
                    paint.setShader(null);
                    txt(c, "Liquid Frost", dp(34), ty + dp(30), 15.5f, Color.WHITE, true);
                    txt(c, "Glass library | Morph from Gear | Glass Bloom", dp(34), ty + dp(50), 11.5f, 0xE6FFFFFF, false);
                    float mw = (w - dp(36) - dp(32) - dp(16)) / 3f;
                    for (int i = 0; i < 3; i++)
                        rr(c, dp(34) + i * (mw + dp(8)), ty + dp(58), mw, dp(16), dp(8), 0x2EFFFFFF);
                    steps(c, w, dp(146), new String[] {"Clean glass", "Calm motion", "Signed kits"}, -1, true);
                    break;
                }
            }
        }
    }
}
