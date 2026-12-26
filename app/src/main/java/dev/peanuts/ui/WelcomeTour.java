package dev.peanuts.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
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

    private static final String[][] PAGES = {
            {"Welcome", "Welcome to Emu Native",
                    "Your Switch games, rebuilt as native apps, right on your phone. Emu Native is built on Peanuts Native and tuned for normal phones: stability over unnecessary features. No setup here, and your saves and built games stay as they are.",
                    "Native apps", "No setup", "Saves stay"},
            {"Cold phone mode", "Steady, not hot",
                    "Cold is what makes Emu Native different. It holds a steady 30 fps with frame generation and acts before your phone heats up, not after. The goal is playing well on a normal phone, with no cooler and no fan.",
                    "Cold", "30 fps", "No cooler"},
            {"Adaptive Cold and Power budget", "You set the ceiling",
                    "Adaptive Cold protects you in heavy scenes: it lowers resolution first, then eases frame generation, and recovers when there is room again. Power budget is your hard watt ceiling. The app never raises watts by itself; if 30 fps cannot hold inside your budget, it caps lower and tells you plainly.",
                    "Adaptive Cold", "Power budget", "Your watts"},
            {"EmuFlow", "Smooth without the heat",
                    "EmuFlow is Emu Native's built-in frame generation, made to be light enough for Cold. Quality MAX is there when you want the cleanest motion. It needs no extra file, and ZeroFG and Lossless remain choices for players who prefer them.",
                    "EmuFlow", "Quality MAX", "Built in"},
            {"Build kits", "Game fixes, without waiting",
                    "One game can now get a fix or new support through a small signed build kit. Download the kit, update that game, and keep playing. No new app version needed, and a kit never contains game data or keys.",
                    "Signed kits", "One game", "No waiting"},
            {"Clean glass", "Pretty, calm, yours",
                    "Liquid frost is the new default look, with clean glass everywhere. Settings morph out of the gear, the library blooms when you choose a game, and the important information is always on top. Change the theme any time in Settings.",
                    "Liquid frost", "Morph from Gear", "Glass Bloom"},
    };

    /** Whether the tour still waits: not seen yet, and the first-run setup is not in the way */
    public static boolean needed(Activity a) {
        return !PeanutsPrefs.welcomeTourSeen(a) && !SetupPage.needed(a);
    }

    /** Back while the tour shows: one page back, or finish from the first page. True when it handled Back */
    public static boolean onBack(Activity a) {
        State s = current;
        if (s == null || s.a != a || s.done) return false;
        if (s.page > 0) s.show(s.page - 1);
        else s.finish();
        return true;
    }

    private static State current;   // the tour on screen, for Back (MainActivity)

    private static final class State {
        final Activity a;
        final FrameLayout root;
        final LinearLayout card;
        final TextView kicker, title, body;
        final LinearLayout chips, dots;
        final Button back, next;
        final Runnable onDone;
        int page;
        boolean done;

        State(Activity a, FrameLayout root, LinearLayout card, TextView kicker, TextView title, TextView body,
              LinearLayout chips, LinearLayout dots, Button back, Button next, Runnable onDone) {
            this.a = a; this.root = root; this.card = card; this.kicker = kicker; this.title = title; this.body = body;
            this.chips = chips; this.dots = dots; this.back = back; this.next = next; this.onDone = onDone;
        }

        void show(int i) {
            page = Math.max(0, Math.min(PAGES.length - 1, i));
            String[] p = PAGES[page];
            kicker.setText(p[0].toUpperCase(java.util.Locale.ROOT));
            title.setText(p[1]);
            body.setText(p[2]);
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
            next.setText(page == PAGES.length - 1 ? "Start exploring" : "Continue");
            card.setContentDescription(p[1] + ". " + p[2]);
            Motion.bloomIn(card, 0, 0.94f);   // Glass Bloom between pages: calm, tiny overshoot, no bounce
        }

        void finish() {
            if (done) return;
            done = true;
            PeanutsPrefs.welcomeTourSeen(a, true);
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

    /** The tour over Home, in the frame MainActivity owns. Returns the overlay so a rebuild can keep it on top */
    public static View show(Activity a, FrameLayout frame, Runnable onDone) {
        Motion.refresh(a);
        FrameLayout root = new FrameLayout(a);
        root.setClickable(true);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF123A7A, 0xFF3B2A7A, 0xFF0E5A63}));
        root.setPadding(PUi.dp(a, 20), PUi.dp(a, 28), PUi.dp(a, 20), PUi.dp(a, 28));

        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        int width = Math.min(PUi.dp(a, 560), a.getResources().getDisplayMetrics().widthPixels - PUi.dp(a, 40));
        root.addView(column, new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // The emu on its blue-to-purple disc, gently bobbing: alive, calm, never cartoonish
        FrameLayout disc = new FrameLayout(a);
        disc.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF2E7CF6, 0xFF6A5CFF, 0xFFA855F7}) {{ setCornerRadius(PUi.dp(a, 999)); }});
        disc.setElevation(PUi.dp(a, 10));
        ImageView emu = new ImageView(a);
        emu.setImageResource(R.drawable.ic_banana_happy);   // the overlay's white emu silhouette
        emu.setScaleType(ImageView.ScaleType.FIT_CENTER);
        emu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        disc.addView(emu, new FrameLayout.LayoutParams(PUi.dp(a, 84), PUi.dp(a, 84), Gravity.CENTER));
        column.addView(disc, new LinearLayout.LayoutParams(PUi.dp(a, 112), PUi.dp(a, 112)));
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
        Motion.bloomIn(disc, 0, 0.82f);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(PUi.round(0x33FFFFFF, PUi.dp(a, 36), 0x40FFFFFF, PUi.dp(a, 1)));
        card.setPadding(PUi.dp(a, 26), PUi.dp(a, 24), PUi.dp(a, 26), PUi.dp(a, 24));
        LinearLayout.LayoutParams cardLp = PUi.fill();
        cardLp.topMargin = PUi.dp(a, 26);
        column.addView(card, cardLp);

        TextView kicker = PUi.text(a, "", 12, android.R.color.white, 800);
        kicker.setLetterSpacing(0.18f);
        kicker.setAlpha(0.75f);
        card.addView(kicker, PUi.fill());
        TextView title = PUi.text(a, "", 30, android.R.color.white, 800);
        LinearLayout.LayoutParams titleLp = PUi.fill();
        titleLp.topMargin = PUi.dp(a, 8);
        card.addView(title, titleLp);
        TextView body = PUi.text(a, "", 16, android.R.color.white, 400);
        body.setAlpha(0.92f);
        body.setLineSpacing(0, 1.25f);
        LinearLayout.LayoutParams bodyLp = PUi.fill();
        bodyLp.topMargin = PUi.dp(a, 12);
        card.addView(body, bodyLp);
        LinearLayout chips = PUi.row(a);
        LinearLayout.LayoutParams chipsLp = PUi.fill();
        chipsLp.topMargin = PUi.dp(a, 18);
        card.addView(chips, chipsLp);

        LinearLayout dots = PUi.row(a);
        dots.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dotsLp = PUi.fill();
        dotsLp.topMargin = PUi.dp(a, 22);
        column.addView(dots, dotsLp);

        LinearLayout buttons = PUi.row(a);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams buttonsLp = PUi.fill();
        buttonsLp.topMargin = PUi.dp(a, 18);
        column.addView(buttons, buttonsLp);
        Button back = PUi.button(a, "Back", PUi.Kind.GLASS, null);
        back.setTextColor(Color.WHITE);
        Button skip = PUi.button(a, "Skip", PUi.Kind.QUIET, null);
        skip.setTextColor(Color.WHITE);
        Button next = PUi.button(a, "Continue", PUi.Kind.PRIMARY, null);
        buttons.addView(back, PUi.wrap());
        buttons.addView(PUi.spacer(a), PUi.weight());
        buttons.addView(skip, PUi.wrap());
        LinearLayout.LayoutParams nextLp = PUi.wrap();
        nextLp.leftMargin = PUi.dp(a, 8);
        buttons.addView(next, nextLp);

        TextView footer = PUi.text(a, "Shown once after updating. Nothing to set up.", 12, android.R.color.white, 400);
        footer.setGravity(Gravity.CENTER);
        footer.setAlpha(0.7f);
        LinearLayout.LayoutParams footerLp = PUi.fill();
        footerLp.topMargin = PUi.dp(a, 14);
        column.addView(footer, footerLp);

        State state = new State(a, root, card, kicker, title, body, chips, dots, back, next, onDone);
        current = state;   // Back finds the tour here
        back.setOnClickListener(v -> state.show(state.page - 1));
        skip.setOnClickListener(v -> state.finish());
        next.setOnClickListener(v -> { if (state.page < PAGES.length - 1) state.show(state.page + 1); else state.finish(); });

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
}
