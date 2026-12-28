package dev.peanuts.ui;

import dev.peanuts.app.R;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/**
 * a verbatim copy of dev.peanuts.app.Ui (package-private upstream) on the same resources, so Peanuts screens look the same without an upstream edit.
 * Check against upstream: diff Ui.java PUi.java | grep -v "^[<>] *\(package\|import dev\|public\)".
 * The launcher's building blocks, in code like the rest of the launcher (no layouts, no AndroidX), in the banana palette (res/values/colors.xml, values-night for dark
 * mode; themes.xml's Theme.Peanuts). One small design system so every screen looks the same:
 * <ul>
 * <li>Type: page title 24 sp heavy, heading 18 sp bold, body 15 sp, small 13 sp, section label 12 sp caps; buttons 15 sp semibold, one line.</li>
 * <li>Shapes: cards 20 dp corners with a hairline edge; buttons and icon buttons 14 dp corners (a card's big action 16 dp).</li>
 * <li>Spacing: every page has the same gutter (20 dp, 16 dp on a narrow screen), the same header (Ui.header: 56 dp, 8 dp under the status bar); cards 18 dp inside,
 * 12 dp between cards, 24 dp before a section label.</li>
 * <li>Button and header icons are vector drawables (res/drawable/ic_*.xml) tinted from the palette, so they look the same on every phone; list rows keep their
 * emoji tiles.</li>
 * </ul>
 */
public final class PUi {
    /** Ui.page's scroll carries this tag while a page (the Switch menu) bleeds to all four screen edges: no gutter, no max width, no top scrim, whatever the window insets say */
    public static final String FULL_BLEED_TAG = "emunative.full.bleed";
    private PUi() {}

    public enum Kind { PRIMARY, TONAL, SOFT, DANGER, QUIET, GLASS }   // SOFT: an outlined button for use on a tinted surface; GLASS: frosted glass, white at 12 % with a white 28 % hairline

    public static final int GAP = 12, SECTION_GAP = 24;

    public static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** A console screen (AYN Portal and other handhelds, DeX, a TV): wider than high, at least 600 dp across (HomeViews.switchOnly's geometry).
     *  There home is the Switch menu on light frost, so Settings and its rows take the same light frost and dark ink, never the phone's
     *  violet panel, which read dark and saturated on the Portal (Kenjiro, 2026-12-26) */
    public static boolean console(Context c) {
        android.content.res.Configuration cfg = c.getResources().getConfiguration();
        return cfg.screenWidthDp > cfg.screenHeightDp && cfg.screenWidthDp >= 600;
    }

    /** The Switch menu's ink on light frost, whatever the chosen theme's text colour is */
    public static final int CONSOLE_INK = 0xFF17203A, CONSOLE_SUB = 0xFF33406E;
    public static int col(Context c, int res) { return c.getColor(res); }

    public static GradientDrawable round(int fill, float radiusPx, int stroke, int strokePx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        if (strokePx > 0) g.setStroke(strokePx, stroke);
        return g;
    }

    /** Live glass: the background behind it, strongly blurred and saturated, under a violet tint with a lit rim (Glass.Slab), for the dock, the
     *  game card, the header buttons and the pills. EMU NATIVE, pretty first: full live blur always, battery saver and heat never take it away;
     *  only a screen reader gets plain frost. Where there is no background to read (in game) it falls back to translucent frost of the same colour */
    public static Drawable glass(Context c, float radiusDp) {
        return new Glass.Slab(c, 0x2E8B7CFF, dp(c, radiusDp), 0.34f);
    }

    /** The mockup's settings panel (Kenjiro 2026-12-26, exact look): a 36 dp live-glass panel, violet
     *  gradient tint over strong blur, thin lit rim. Settings and dialogs sit on this, not a dark slab */
    public static Drawable glassPanel(Context c) {
        if (console(c)) {   // console: the Switch menu's light frost, the same gradient, so Settings matches home
            GradientDrawable frost = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {0xFFF4F7FF, 0xFFE3E9FB, 0xFFDBEAFE});
            frost.setColors(new int[] {0xFFF4F7FF, 0xFFE3E9FB, 0xFFDBEAFE}, new float[] {0f, 0.55f, 1f});
            frost.setCornerRadius(dp(c, 28));
            frost.setStroke(Math.max(1, dp(c, 1)), 0x1A17203A);
            return frost;
        }
        return new Glass.Slab(c, 0x667B5CFF, dp(c, 36), 0.42f);
    }

    /** The mockup's settings row: white at 7 % on the panel, 24 dp corners, hairline rim, separated
     *  from the next row (the row's own bottom margin), never rows packed in one dark card */
    public static Drawable glassRow(Context c) {
        if (console(c)) return new Glass.Frost(c, 0x9EFFFFFF, dp(c, 24), 0x1A17203A, dp(c, 1), true);   // white glass on light frost, a dark hairline
        return new Glass.Frost(c, 0x12FFFFFF, dp(c, 24), 0x1FFFFFFF, dp(c, 1), true);
    }

    /** The mockup's row icon tile: white at 10 %, 15 dp corners, 44 dp square */
    public static Drawable glassTile(Context c) {
        if (console(c)) return new Glass.Frost(c, 0xD9E4F2FF, dp(c, 15), 0x1A17203A, dp(c, 1), true);
        return new Glass.Frost(c, 0x1AFFFFFF, dp(c, 15), 0x1FFFFFFF, dp(c, 1), true);
    }

    /** The same live glass with more of the brand violet in it: the dock's gliding pill, Back to the game */
    public static Drawable glassTint(Context c, float radiusDp) {
        return new Glass.Slab(c, 0x458B7CFF, dp(c, radiusDp), 0.52f);
    }

    /** The same live glass with the danger colour in it, for the Stop the game pill */
    public static Drawable glassDanger(Context c, float radiusDp) {
        return new Glass.Slab(c, (col(c, R.color.pn_danger) & 0x00FFFFFF) | 0x33000000, dp(c, radiusDp), 0.52f);
    }

    /** A sheet over the live game: the sheet's own dark fill at 90 % with the glass hairline, so the game and its touch controls do not show through (a plain drawable cannot blur what is behind it, so the strong fill is the frost; Home and Settings keep the light glass, they sit over the dark gradient, not the game) */
    public static GradientDrawable glassSheet(Context c, float radiusDp) {
        return round(0xE6202124, dp(c, radiusDp), 0x59FFFFFF, dp(c, 1));
    }

    /** A touch ripple in peel brown over a shape (the shape is its mask) */
    public static Drawable ripple(Context c, GradientDrawable shape) {
        GradientDrawable mask = new GradientDrawable();   // an opaque copy of the shape: a transparent button (QUIET) still shows its ripple
        mask.setColor(Color.BLACK);
        mask.setCornerRadius(shape.getCornerRadius());
        return new RippleDrawable(ColorStateList.valueOf(0x336B4423), shape, mask);
    }

    public static Typeface face(int weight) { return Typeface.create(Typeface.SANS_SERIF, weight, false); }

    /** A vector icon (res/drawable/ic_*.xml) tinted with a palette color */
    public static Drawable icon(Context c, int drawable, int colorRes) {
        Drawable d = c.getDrawable(drawable).mutate();
        d.setTint(col(c, colorRes));
        return d;
    }

    // ---- Text ----

    public static TextView text(Context c, CharSequence s, float sp, int colorRes, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col(c, colorRes));
        t.setTypeface(face(weight));
        t.setLineSpacing(0, 1.1f);
        return t;
    }

    public static TextView title(Context c, CharSequence s) {
        TextView t = text(c, s, 24, R.color.pn_text, 800);
        t.setLetterSpacing(-0.01f);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }
    public static TextView heading(Context c, CharSequence s) { return text(c, s, 18, R.color.pn_text, 700); }
    public static TextView body(Context c, CharSequence s) { return text(c, s, 15, R.color.pn_text, 400); }
    public static TextView small(Context c, CharSequence s) { return text(c, s, 13, R.color.pn_text_2, 400); }

    /** A rounded little label (the build tag, a step) */
    public static TextView chip(Context c, CharSequence s) {
        TextView t = text(c, s, 12, R.color.pn_text_2, 600);
        t.setBackground(ThemeParts.surface(c, ThemeParts.Part.PILL, col(c, R.color.pn_tint), dp(c, 999), 0, 0));
        t.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        return t;
    }

    /** Text parts with a faint thin bar between them, instead of a "·" */
    public static CharSequence joined(CharSequence... parts) {
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == null || parts[i].length() == 0) continue;   // an optional part that is not there
            if (s.length() > 0) {
                int at = s.length();
                s.append(' ');   // read as a pause
                s.setSpan(new Bar(), at, at + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            s.append(parts[i]);
        }
        return s;
    }

    /** Cap height, 35 % of the text colour, scales with the text */
    private static final class Bar extends android.text.style.ReplacementSpan {
        @Override public int getSize(android.graphics.Paint p, CharSequence t, int start, int end, android.graphics.Paint.FontMetricsInt fm) {
            return Math.round(p.getTextSize() * 0.9f + width(p));
        }

        @Override public void draw(android.graphics.Canvas c, CharSequence t, int start, int end, float x, int top, int y, int bottom, android.graphics.Paint p) {
            float w = width(p), h = p.getTextSize() * 0.7f, gap = p.getTextSize() * 0.45f;
            android.graphics.Paint.FontMetrics m = p.getFontMetrics();
            float mid = y + (m.ascent + m.descent) / 2f;
            int was = p.getColor();
            android.graphics.Paint.Style style = p.getStyle();
            p.setColor((Math.round(Color.alpha(was) * 0.35f) << 24) | (was & 0xFFFFFF));
            p.setStyle(android.graphics.Paint.Style.FILL);
            c.drawRoundRect(x + gap, mid - h / 2, x + gap + w, mid + h / 2, w / 2, w / 2, p);
            p.setColor(was);
            p.setStyle(style);
        }

        private static float width(android.graphics.Paint p) { return Math.max(1f, p.getTextSize() / 12f); }
    }

    /** A group's label above its card (the settings page, a sheet) */
    public static TextView section(Context c, CharSequence s) {
        TextView t = text(c, s, 12, R.color.pn_text_2, 700);
        t.setAllCaps(true);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(c, 4), 0, 0, 0);
        t.setAccessibilityHeading(true);
        return t;
    }

    /** A short state: a colored dot and a word (Ready, Shaders needed, …) */
    public static TextView status(Context c, CharSequence s, int colorRes) {
        TextView t = text(c, "", 13, colorRes, 600);
        status(t, s, colorRes);
        return t;
    }

    public static void status(TextView t, CharSequence s, int colorRes) {
        t.setText(TextUtils.concat("●  ", s));   // keeps spans (PUi.joined)
        t.setContentDescription(s);   // the dot is decoration: a screen reader says the state only
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);   // the state changes while the screen shows (Checking… → Ready): said when it does
        t.setTextColor(col(t.getContext(), colorRes));
    }

    /**
     * Details, closed by default: a "Details" text button that opens the technical part of a message (file paths, a tool's last error line, build IDs, the logs'
     * folder) as selectable text with Copy, so the main text stays short and plain and the rest can still be read, copied and sent with a report. set("") hides it all
     */
    public static final class Details extends LinearLayout {
        public final Button toggle;
        public final TextView text;
        public final Button copy;

        public Details(Context c) {
            super(c);
            setOrientation(VERTICAL);
            toggle = button(c, "Details", Kind.QUIET, v -> open(!isOpen()));
            toggle.setPadding(dp(c, 4), 0, dp(c, 4), 0);
            addView(toggle, wrap());
            text = small(c, "");
            text.setTextIsSelectable(true);
            text.setVisibility(GONE);
            addView(text, fill());
            copy = button(c, "Copy details", Kind.QUIET, v -> {
                android.content.ClipboardManager cm = c.getSystemService(android.content.ClipboardManager.class);
                if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("Emu Native details", text.getText()));   // PEANUTS: rebrand
                android.widget.Toast.makeText(c, "Details copied", android.widget.Toast.LENGTH_SHORT).show();
            });
            copy.setPadding(dp(c, 4), 0, dp(c, 4), 0);
            copy.setVisibility(GONE);
            addView(copy, wrap());
            open(false);
        }

        public boolean isOpen() { return text.getVisibility() == VISIBLE; }

        public void open(boolean on) {
            text.setVisibility(on ? VISIBLE : GONE);
            copy.setVisibility(on ? VISIBLE : GONE);
            toggle.setText(on ? "Hide details" : "Details");
            toggle.setContentDescription(on ? "Hide details" : "Show details");
        }

        /** The details to show (the view hides when there are none); an open view stays open */
        public Details set(CharSequence s) {
            boolean none = s == null || s.length() == 0;
            if (!none && !s.toString().contentEquals(text.getText())) text.setText(s);
            setVisibility(none ? GONE : VISIBLE);
            return this;
        }
    }

    public static Details details(Context c, CharSequence s) { return new Details(c).set(s); }

    /**
     * A message with its details apart: the plain text (what happened, what to do) and Details below it (closed). The caller adds the buttons; with none it gets OK
     */
    public static Sheet explain(Activity a, CharSequence title, CharSequence message, CharSequence detail) {
        Sheet.Body box = new Sheet.Body(a);
        box.text(message);
        if (detail != null && detail.length() > 0) box.add(details(a, detail), Sheet.LABEL);
        return new Sheet(a).setTitle(title).setView(box);
    }

    /** A small warning chip ("! Pack from other tools") whose tap shows the whole sentence in a small dialog */
    public static TextView warnChip(Activity a, CharSequence s, CharSequence title, CharSequence message) {
        TextView t = text(a, "!  " + s, 12, R.color.pn_text, 600);
        t.setBackground(ThemeParts.pressable(a, ThemeParts.Part.PILL, col(a, R.color.pn_warn_tint), dp(a, 999), 0, 0));
        t.setPadding(dp(a, 10), dp(a, 5), dp(a, 12), dp(a, 5));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setContentDescription(s + ": tap for details");
        t.setOnClickListener(v -> new Sheet(a).setTitle(title).setMessage(message).setPositiveButton("OK", null).show());
        return t;
    }

    /** A game's tile: the first letter of its name on banana yellow, rounded */
    public static TextView tile(Context c, String name, int sizeDp) {
        String n = name == null ? "" : name.trim();
        TextView t = text(c, n.isEmpty() ? "?" : n.substring(0, n.offsetByCodePoints(0, 1)).toUpperCase(java.util.Locale.ROOT), sizeDp * 0.4f, R.color.pn_on_primary, 800);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setBackground(ThemeParts.cover(c, round(col(c, R.color.pn_primary), ThemeParts.radius(c, ThemeParts.Part.COVER, dp(c, 16)), 0, 0), dp(c, 16)));
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return t;
    }

    /** Shows a picture (the game's icon) in a tile made by tile(), in place of its letter and with the same rounded corners. Pass null to get the letter back */
    public static void tileIcon(TextView t, android.graphics.Bitmap b) {
        Context c = t.getContext();
        if (b == null) { t.setTextColor(col(c, R.color.pn_on_primary)); t.setBackground(ThemeParts.cover(c, round(col(c, R.color.pn_primary), ThemeParts.radius(c, ThemeParts.Part.COVER, dp(c, 16)), 0, 0), dp(c, 16))); return; }
        android.graphics.drawable.Drawable d = new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
        t.setBackground(ThemeParts.cover(c, d, dp(c, 16)));
        t.setTextColor(android.graphics.Color.TRANSPARENT);   // only hidden, so the letter is still there if the tile is reused for another game
        t.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), ThemeParts.radius(c, ThemeParts.Part.COVER, dp(c, 16))); }
        });
        t.setClipToOutline(true);
    }

    // ---- Containers ----

    /** A card: rounded, a hairline peel edge, vertical, 18 dp inside */
    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(glass(c, 24));   // EMU NATIVE mockup look: live glass card, 24 dp corners, thin lit rim
        int p = dp(c, 18);
        l.setPadding(p, p, p, p);
        return l;
    }

    /** A card for list rows (settings, the Readiness check): the rows reach close to its edges */
    public static LinearLayout listCard(Context c) {
        LinearLayout l = card(c);
        l.setPadding(dp(c, 6), dp(c, 6), dp(c, 6), dp(c, 6));
        return l;
    }

    /** A card inside a card: the tint color, no edge */
    public static LinearLayout inner(Context c, int fillRes) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(ThemeParts.surface(c, ThemeParts.Part.INNER, col(c, fillRes), dp(c, 16), 0, 0));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    public static LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    public static LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    public static LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1); }

    /** Adds v to a vertical parent with a gap above it (none for the first child) */
    public static <V extends View> V add(LinearLayout parent, V v, int gapDp) { return add(parent, v, gapDp, fill()); }
    public static <V extends View> V add(LinearLayout parent, V v, int gapDp, LinearLayout.LayoutParams lp) {
        if (parent.getChildCount() > 0) lp.topMargin = dp(parent.getContext(), gapDp);
        parent.addView(v, lp);
        return v;
    }

    public static View spacer(Context c) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1)); return v; }

    /** A thin line between a sheet's groups */
    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(col(c, R.color.pn_card_stroke));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    // ---- Pages ----

    /**
     * A page's scrolling column, added to a frame: the same gutter and top spacing on every screen, clear of the status bar, the navigation bar and a cutout (edge
     * to edge, targetSdk 35), at a readable width centered on a wide window, with a cream scrim under the status bar so scrolled cards never run under the clock.
     * Returns the column to fill.
     */
    public static LinearLayout page(Activity a, FrameLayout frame, int maxWidthDp) {
        // Edge to edge on every Android: from Android 15 targetSdk 35 makes it so, but before it the window keeps its content clear of the bars itself and
        // consumes the insets, so the listener below never ran and the column had no gutter and no width limit (cards from edge to edge on Android 13)
        a.getWindow().setDecorFitsSystemWindows(false);
        View scrim = new View(a);
        scrim.setTag("page-scrim");   // told apart from a Settings sidebar beside the page (MainActivity's closing morph)
        ThemeParts.paint(scrim, ThemeParts.Part.TOPBAR, (col(a, R.color.pn_bg) & 0x00FFFFFF) | 0xEE000000);
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        // set fallback centered padding immediately and re-request insets on attach so recreate/theme switch never leaves zero margins
        int w0 = a.getResources().getDisplayMetrics().widthPixels;
        int gutter0 = dp(a, a.getResources().getConfiguration().screenWidthDp < 360 ? 16 : 20);
        int side0 = Math.max(gutter0, (w0 - dp(a, maxWidthDp)) / 2);
        scroll.setPadding(side0, dp(a, 8), side0, dp(a, 24));
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int w = a.getResources().getDisplayMetrics().widthPixels;
            int gutter = dp(a, a.getResources().getConfiguration().screenWidthDp < 360 ? 16 : 20);
            int side = Math.max(gutter, (w - i.left - i.right - dp(a, maxWidthDp)) / 2);
            v.setPadding(side + i.left, i.top + dp(a, 8), side + i.right, i.bottom + dp(a, 24));
            scrim.getLayoutParams().height = i.top;
            scrim.requestLayout();
            return in;
        });
        if (frame.isAttachedToWindow()) frame.requestApplyInsets();   // a page built after the first layout gets the insets again (else it starts under the status bar)
        else frame.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { v.removeOnAttachStateChangeListener(this); v.requestApplyInsets(); }
            @Override public void onViewDetachedFromWindow(View v) {}
        });
        return content;
    }

    /** A page's header, the same on every screen: 56 dp high; a leading view (the banana badge, or a back button), the title, and an optional trailing button */
    public static LinearLayout header(Context c, View leading, CharSequence title, View trailing) { return header(c, leading, title, null, trailing); }

    /** The same, with a small line under the title in the accent yellow (Home: the build identifier, Prefs.buildId), or none when null */
    public static LinearLayout header(Context c, View leading, CharSequence title, CharSequence subtitle, View trailing) {
        LinearLayout h = row(c);
        h.setMinimumHeight(dp(c, 56));
        if (leading != null) h.addView(leading);
        TextView t = title(c, title);
        t.setAccessibilityHeading(true);
        int pad = dp(c, leading != null ? 14 : 4);
        if (subtitle == null) {
            t.setPadding(pad, 0, dp(c, 8), 0);
            h.addView(t, weight());
        } else {
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(pad, 0, dp(c, 8), 0);
            col.addView(t);
            TextView s = text(c, subtitle, 11, R.color.pn_accent, 600);
            s.setSingleLine(true);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setTextIsSelectable(true);
            col.addView(s);
            h.addView(col, weight());
        }
        if (trailing != null) h.addView(trailing);
        return h;
    }

    /** The back button of a page's header */
    public static ImageView back(Context c, View.OnClickListener l) { return iconButton(c, R.drawable.ic_back, "Back", Kind.TONAL, l); }

    // ---- Buttons ----

    private static void style(Context c, View b, Kind k, float radiusDp) {
        int fill, stroke = 0;
        switch (k) {
            case PRIMARY: fill = col(c, R.color.pn_primary); break;
            case TONAL: fill = col(c, R.color.pn_tint); break;
            case SOFT: fill = Color.TRANSPARENT; stroke = col(c, R.color.pn_card_stroke); break;
            case DANGER: fill = col(c, R.color.pn_danger_tint); break;
            case GLASS: fill = 0x1FFFFFFF; stroke = 0x47FFFFFF; break;
            default: fill = Color.TRANSPARENT; break;
        }
        b.setBackground(ThemeParts.pressable(c, k == Kind.PRIMARY ? ThemeParts.Part.PRIMARY : ThemeParts.Part.BUTTON, fill, dp(c, radiusDp), stroke, stroke != 0 ? dp(c, 1.5f) : 0));
    }

    private static int textColor(Kind k) {
        switch (k) {
            case PRIMARY: return R.color.pn_on_primary;
            case DANGER: return R.color.pn_danger;
            case QUIET: return R.color.pn_accent;
            default: return R.color.pn_text;
        }
    }

    /**
     * A button: 48 dp high, 14 dp corners, one line (labels are kept short; the button grows to fit its label, and a half-width one ellipsizes rather than wraps).
     * PRIMARY banana yellow, TONAL the soft tint, SOFT an outline, DANGER red-orange on its tint, QUIET text only in the accent. Disabled ones fade
     */
    public static Button button(Context c, CharSequence s, Kind k, View.OnClickListener l) {
        Button b = new Button(c) {
            @Override public void setEnabled(boolean on) { super.setEnabled(on); setAlpha(on ? 1f : 0.42f); }
        };
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(face(k == Kind.PRIMARY ? 700 : 600));
        b.setLetterSpacing(0f);
        b.setStateListAnimator(null);
        b.setMinWidth(dp(c, 64));
        b.setMinimumWidth(dp(c, 64));
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        int h = dp(c, k == Kind.QUIET ? 12 : 18);
        b.setPadding(h, 0, h, 0);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setTextColor(col(c, textColor(k)));
        style(c, b, k, 14);
        b.setOnClickListener(l);
        return b;
    }

    /** A card's big action (Play, Prepare, Add game): an icon and a label centered, 56 dp high; setText changes the label, setIcon the icon */
    public static final class Action extends LinearLayout {
        public final ImageView icon;
        public final TextView label;
        public final Kind kind;

        public Action(Context c, int drawable, CharSequence s, Kind k, View.OnClickListener l) {
            super(c);
            kind = k;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            setMinimumHeight(dp(c, 56));
            setPadding(dp(c, 20), 0, dp(c, 20), 0);
            style(c, this, k, 16);
            setClickable(true);
            setFocusable(true);
            icon = new ImageView(c);
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(icon, new LinearLayout.LayoutParams(dp(c, 22), dp(c, 22)));
            label = text(c, s, 17, textColor(k), 700);
            label.setSingleLine(true);
            label.setIncludeFontPadding(false);
            LinearLayout.LayoutParams lp = wrap();
            lp.leftMargin = dp(c, 10);
            addView(label, lp);
            setIcon(drawable);
            setContentDescription(s);
            setOnClickListener(l);
        }

        public void setText(CharSequence s) { label.setText(s); setContentDescription(s); }

        public void setIcon(int drawable) {
            icon.setImageDrawable(drawable == 0 ? null : PUi.icon(getContext(), drawable, textColor(kind)));
            icon.setVisibility(drawable == 0 ? GONE : VISIBLE);
        }

        @Override public void setEnabled(boolean on) { super.setEnabled(on); setAlpha(on ? 1f : 0.42f); }
        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
    }

    public static Action action(Context c, int drawable, CharSequence s, Kind k, View.OnClickListener l) { return new Action(c, drawable, s, k, l); }

    /** A square icon button, 44 dp, 14 dp corners (a page's back and settings buttons, a card's ⋯) */
    public static ImageView iconButton(Context c, int drawable, String description, Kind k, View.OnClickListener l) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(icon(c, drawable, R.color.pn_text));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setBackground(glass(c, 999));   // EMU NATIVE mockup look: a glass circle (back, gear, close)
        v.setContentDescription(description);
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(l);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        return v;
    }

    /** A card's ⋯ (Manage): borderless */
    public static ImageView more(Context c, String description, View.OnClickListener l) { return iconButton(c, R.drawable.ic_more, description, Kind.QUIET, l); }

    /** Two buttons side by side, each half the width */
    public static LinearLayout pair(Context c, View a, View b) {
        LinearLayout r = row(c);
        r.addView(a, weight());
        if (b != null) {
            LinearLayout.LayoutParams lp = weight();
            lp.leftMargin = dp(c, 10);
            r.addView(b, lp);
        }
        return r;
    }

    /** The banana with a face in a leaf-green circle (Home's header) */
    public static ImageView badge(Context c, int sizeDp) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(new android.graphics.drawable.InsetDrawable(c.getDrawable(R.drawable.ic_peanut_happy), -0.16f));   // the banana fills more of the circle
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFF1E5B3A);
        v.setBackground(g);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    /** The welcome-tour switch, exact mockup: 52x31, sky-to-violet gradient track when on,
     *  white at 25 % when off, white round handle. Every Settings switch wears it. */
    public static void tourSwitch(Switch sw) {
        Context c = sw.getContext();
        GradientDrawable on = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {0xFF38BDF8, 0xFFA855F7});
        on.setCornerRadius(dp(c, 16));
        on.setSize(dp(c, 52), dp(c, 31));
        GradientDrawable off = new GradientDrawable();
        off.setColor(console(c) ? 0x3317203A : 0x40FFFFFF);   // console rows are white glass: a white off track was invisible there
        if (console(c)) off.setStroke(Math.max(1, dp(c, 1)), 0x4017203A);
        off.setCornerRadius(dp(c, 16));
        off.setSize(dp(c, 52), dp(c, 31));
        StateListDrawable track = new StateListDrawable();
        track.addState(new int[] {android.R.attr.state_checked}, on);
        track.addState(new int[] {}, off);
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(Color.WHITE);
        if (console(c)) thumb.setStroke(Math.max(1, dp(c, 1)), 0x3317203A);
        thumb.setSize(dp(c, 25), dp(c, 25));
        sw.setTrackDrawable(track);
        sw.setThumbDrawable(thumb);
        sw.setSwitchMinWidth(dp(c, 52));
        sw.setThumbTextPadding(0);
        sw.setShowText(false);
    }

    public static ProgressBar progress(Context c) {
        ProgressBar bar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(col(c, R.color.pn_primary_deep)));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(col(c, R.color.pn_card_stroke)));
        bar.setScaleY(1.6f);
        return bar;
    }

    // ---- List rows ----

    /** One row of a list card or a sheet: an emoji tile, a title over its current value, and a chevron (or a switch); the whole row is the touch target */
    public static final class Setting {
        public final LinearLayout view;
        public final TextView value;
        public Switch toggle;

        public Setting(Context c, String emoji, String title, View.OnClickListener l) {
            view = row(c);
            view.setPadding(dp(c, 14), dp(c, 15), dp(c, 14), dp(c, 15));
            view.setMinimumHeight(dp(c, 74));
            view.setBackground(glassRow(c));   // EMU NATIVE mockup look: separated glass row, 24 dp corners
            LinearLayout.LayoutParams rowLp = fill();
            rowLp.bottomMargin = dp(c, 11);
            view.setLayoutParams(rowLp);
            view.setOnClickListener(l);
            view.setDefaultFocusHighlightEnabled(false);   // the ring is the focus; Android's grey square never over a pill row
            TextView tile = text(c, emoji, 18, R.color.pn_text, 400);
            if (console(c)) tile.setTextColor(CONSOLE_INK);
            tile.setGravity(Gravity.CENTER);
            tile.setIncludeFontPadding(false);
            tile.setBackground(glassTile(c));
            tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            view.addView(tile, new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(c, 13), 0, dp(c, 8), 0);
            TextView t = text(c, title, 16, R.color.pn_text, 600);
            if (console(c)) t.setTextColor(CONSOLE_INK);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(t);
            value = small(c, "");
            if (console(c)) value.setTextColor(CONSOLE_SUB);
            value.setMaxLines(2);
            value.setEllipsize(TextUtils.TruncateAt.END);
            value.setVisibility(View.GONE);   // shown by value(…) when there is one
            col.addView(value);
            view.addView(col, weight());
        }

        public Setting chevron(Context c) {
            ImageView ch = new ImageView(c);
            ch.setImageDrawable(icon(c, R.drawable.ic_chevron, R.color.pn_text_2));
            if (console(c)) ch.setColorFilter(CONSOLE_SUB);   // dark themes' pn_text_2 vanishes on the white console row
            ch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            view.addView(ch, new LinearLayout.LayoutParams(dp(c, 20), dp(c, 20)));
            return this;
        }

        public Setting toggle(Context c, boolean on, android.widget.CompoundButton.OnCheckedChangeListener l) {
            toggle = new Switch(c);
            tourSwitch(toggle);
            toggle.setChecked(on);
            toggle.setOnCheckedChangeListener(l);
            toggle.setFocusable(false);
            toggle.setClickable(false);
            if (!view.hasOnClickListeners()) {
                view.setClickable(true);
                view.setFocusable(true);
                view.setOnClickListener(v -> { if (toggle.isEnabled()) toggle.toggle(); });
            }
            view.addView(toggle);
            return this;
        }

        public Setting value(CharSequence s) { value.setText(s); value.setVisibility(s == null || s.length() == 0 ? View.GONE : View.VISIBLE); return this; }
    }

    /** A choice of a few words side by side in one rounded track (Recommended | Custom): the picked one on banana yellow. pick gets the index when the player picks another */
    public static final class Segmented extends LinearLayout {
        private final TextView[] items;
        private int selected;

        public Segmented(Context c, String[] labels, int sel, java.util.function.IntConsumer pick) {
            super(c);
            setOrientation(HORIZONTAL);
            setBackground(dev.peanuts.ui.PUi.glassRow(c));   // mockup choice track: glass pill, choices breathe inside it
            int p = dp(c, 3);
            setPadding(p, p, p, p);
            items = new TextView[labels.length];
            for (int k = 0; k < labels.length; k++) {
                int i = k;
                TextView t = text(c, labels[k], 14, R.color.pn_text, 700);
                t.setGravity(Gravity.CENTER);
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setMinHeight(dp(c, 40));
                t.setPadding(dp(c, 10), 0, dp(c, 10), 0);
                t.setClickable(true);
                t.setFocusable(true);
                t.setOnClickListener(v -> { if (i != selected) { select(i); ThemeParts.picked(v); pick.accept(i); } });
                items[k] = t;
                LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                if (k > 0) itemLp.leftMargin = dp(c, 8);   // spaced pills, never touching (frame generation dialog)
                addView(t, itemLp);
            }
            select(sel);
        }

        public void select(int k) {
            selected = k;
            Context c = getContext();
            for (int i = 0; i < items.length; i++) {
                boolean on = i == k;
                items[i].setBackground(on && !ThemeParts.slides(c) ? ThemeParts.surface(c, ThemeParts.Part.PRIMARY, col(c, R.color.pn_primary), dp(c, 11), 0, 0) : ThemeParts.pressable(c, ThemeParts.Part.ROW, Color.TRANSPARENT, dp(c, 11), 0, 0));
                items[i].setTextColor(on ? col(c, R.color.pn_on_primary) : dev.peanuts.ui.PUi.console(c) ? dev.peanuts.ui.PUi.CONSOLE_SUB : col(c, R.color.pn_text_2));
                items[i].setSelected(on);
            }
            ThemeParts.slide(this, items[k], ThemeParts.Part.PRIMARY, col(c, R.color.pn_primary), dp(c, 11));
        }
    }

    // ---- Dialogs ----

    /** A dialog with this view as its column (Sheet: it scrolls, on the panel's edges, with its spacing): every custom dialog view goes through here */
    public static Sheet sheet(Activity a, CharSequence title, View content) {
        if (content instanceof ViewGroup) content.setPadding(0, 0, 0, 0);   // the column's room is the sheet's (a lone field keeps its own inner room)
        return new Sheet(a).setTitle(title).setView(content);
    }

    /**
     * Asks before something is deleted or forgotten: what goes and what stays, in the message; the yes button in the danger color, Cancel the default.
     */
    public static void confirmDanger(Activity a, String title, CharSequence message, String yes, Runnable r) {
        AlertDialog d = new Sheet(a).setTitle(title).setMessage(message)
                .setPositiveButton(yes, (x, w) -> r.run()).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(x -> {
            Button b = d.getButton(AlertDialog.BUTTON_POSITIVE);
            if (b != null) b.setTextColor(col(a, R.color.pn_danger));
            Button n = d.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (n != null) n.requestFocus();
        });
        d.show();
    }
}
