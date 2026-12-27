package dev.peanuts.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.TypedArray;
import android.database.Cursor;
import android.database.DataSetObserver;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AbsListView;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.SpinnerAdapter;
import android.widget.TextView;

import dev.peanuts.app.R;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntConsumer;

/**
 * Every dialog of the app: one panel with the same spacing everywhere. A dialog is built as with Android's AlertDialog.Builder (title, message, a view, a list,
 * up to three buttons) and keeps every behaviour of it; this builder lays it out by fixed rules and makes it work with a controller.
 * <ul>
 * <li>One edge: the title, the text, the rows, a list's items and the buttons' words all start {@link #SIDE} in from the panel's edge.</li>
 * <li>The title at the top ({@link #TOP}), 24 sp, light on the dark glass panel in every theme, {@link #TITLE_GAP} above what follows. Its icon stands before it ({@link #icon}): the one
 *     its row has in Settings, or one the dialog names. {@link #closes} puts a close button at the end of that line, for a dialog without a buttons' row.</li>
 * <li>The message and the dialog's own view are one column that scrolls (a short screen, the folded phone, landscape). A {@link Body} spaces its parts: a
 *     group of controls {@link #GROUP} from the next, a control {@link #LABEL} under its heading, a helper text {@link #NOTE} under what it explains.</li>
 * <li>The blocks a dialog is built from: {@link #tabs} (a segmented choice), {@link #slider} (its name with the value beside it, the track, the words under
 *     its two ends), {@link Body#note} (helper text), {@link #heading}, and rows (a check box or a switch, 48 dp high, added as one group).</li>
 * <li>The buttons in a row at the bottom right, {@link #BOTTOM} under the column, their words on the same edge as the title.</li>
 * </ul>
 * The panel is one package with its text: this builder paints it opaque from the theme's own card colours (light frost on a console
 * screen, whatever the phone theme) and colours everything straight on it — title, message, body, choice-list items, buttons — from
 * the same tokens, so a light theme never gets dark text on a dark panel or the page bleeding through. Over the game the game's own
 * dark dialog theme keeps its panel; only the spacing and the list-item colours are this builder's there.
 * <p>
 * With a controller (the launcher's PadFocus): B cancels, the focus frame shows, a choice list shows its selection, a picked choice and a confirm button click
 * (Feel).
 */
public class Sheet extends AlertDialog.Builder {
    /** The panel and its text as one package: the panel is opaque and painted from the theme's card colours (on a console screen the
     *  Switch menu's light frost, whatever the phone theme), and every word straight on it takes the matching ink. The old panel was
     *  dark violet glass in every theme while choice-list items kept the activity theme's dark text: unreadable, with the page
     *  bleeding through the translucent glass (Kenjiro, build 242). Text inside a card of its own keeps the theme's colours. */
    static int panelBg(Context c) { return PUi.console(c) ? 0xFFF4F7FF : opaque(PUi.col(c, R.color.pn_card)); }
    static int panelBg2(Context c) { return PUi.console(c) ? 0xFFDBEAFE : blend(panelBg(c), opaque(PUi.col(c, R.color.pn_bg)), 0.45f); }
    static int panelStroke(Context c) { return PUi.console(c) ? 0x3317203A : opaque(PUi.col(c, R.color.pn_card_stroke)); }
    static int panelText(Context c) {
        if (PUi.console(c)) return PUi.CONSOLE_INK;
        int t = opaque(PUi.col(c, R.color.pn_text));
        return contrast(t, panelBg(c)) >= 4.5 ? t : (lum(panelBg(c)) > 0.35 ? 0xFF13202D : 0xFFFFFFFF);
    }
    static int panelText2(Context c) {
        if (PUi.console(c)) return PUi.CONSOLE_SUB;
        int t = opaque(PUi.col(c, R.color.pn_text_2));
        return contrast(t, panelBg(c)) >= 3.5 ? t : blend(panelText(c), panelBg(c), 0.32f);
    }
    static int panelAccent(Context c) {
        int t = PUi.console(c) ? 0xFF2563EB : opaque(PUi.col(c, R.color.pn_accent));
        return contrast(t, panelBg(c)) >= 3.0 ? t : panelText(c);
    }
    private static int opaque(int c) { return c | 0xFF000000; }
    private static int blend(int a, int b, float f) {   // a toward b by f, opaque: the panel's far end, a quieter ink
        return 0xFF000000 | (Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * f) << 16)
                | (Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * f) << 8)
                | Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * f);
    }
    /** The spacing, in dp */
    public static final int SIDE = 24, TOP = 24, TITLE_GAP = 12, GROUP = 20, LABEL = 6, NOTE = 6, BOTTOM = 8, BOTTOM_ALONE = 24;

    private static final Map<AlertDialog, TextView[]> PARTS = new WeakHashMap<>();   // a dialog's title and message, for title() and message()

    private CharSequence title, message;
    private View view, content;
    private TextView[] laid;   // the title and the message as laid out, once create() ran
    private boolean list, buttons, closes;
    private Drawable icon;
    private View foot;   // stays under what scrolls (foot)
    private View head;   // the title's line: the title alone, or with its icon and the close button
    private AlertDialog made;
    private final int themeRes;   // the dialog theme named by the caller (the in-game Pop names the game's own dark one)
    private DialogInterface.OnKeyListener keys;

    public Sheet(Context c) { super(c); themeRes = 0; }

    public Sheet(Context c, int theme) { super(c, theme); themeRes = theme; }

    /** A dialog over the game: its own dark panel stays, and its ink is the menu's light one */
    private boolean overGame() { return themeRes == R.style.Theme_Peanuts_Dialog_Game; }
    private int ink(Context c) { return overGame() ? 0xFFE8EAED : panelText(c); }
    private int ink2(Context c) { return overGame() ? 0xFFB0B3B8 : panelText2(c); }
    private int accent(Context c) { return overGame() ? 0xFFB79CFF : panelAccent(c); }

    // ---- What the builder keeps for its own layout

    /** The icon before the title (pi_<name>, in the theme's colours); without one a dialog named after a row of Settings takes that row's */
    public Sheet icon(String name) { return icon(Icons.get(getContext(), name, Icons.Ink.NORMAL)); }
    public Sheet icon(Drawable d) { icon = d; return this; }
    /** A close button at the end of the title's line (a touch; a controller has B) */
    public Sheet closes() { closes = true; return this; }

    /** What scrolls in the dialog made last, null for none */
    public ScrollView scrolling() {
        View v = content instanceof LinearLayout && foot != null ? ((LinearLayout) content).getChildAt(0) : content;
        return v instanceof ScrollView ? (ScrollView) v : null;
    }

    /** A line that stays in sight under the scrolling content (the in-game dialogs' buttons) */
    public Sheet foot(View v) { foot = v; return this; }

    @Override public Sheet setTitle(CharSequence t) { title = t; return this; }
    @Override public Sheet setTitle(int res) { return setTitle(getContext().getText(res)); }
    @Override public Sheet setMessage(CharSequence m) { message = m; return this; }
    @Override public Sheet setMessage(int res) { return setMessage(getContext().getText(res)); }
    @Override public Sheet setView(View v) { view = v; return this; }
    @Override public Sheet setOnKeyListener(DialogInterface.OnKeyListener l) { keys = l; return this; }

    @Override public Sheet setPositiveButton(CharSequence s, DialogInterface.OnClickListener l) { buttons = true; super.setPositiveButton(s, Feel.confirm(l)); return this; }
    @Override public Sheet setPositiveButton(int res, DialogInterface.OnClickListener l) { return setPositiveButton(getContext().getText(res), l); }
    @Override public Sheet setNegativeButton(CharSequence s, DialogInterface.OnClickListener l) { buttons = true; super.setNegativeButton(s, l); return this; }
    @Override public Sheet setNegativeButton(int res, DialogInterface.OnClickListener l) { return setNegativeButton(getContext().getText(res), l); }
    @Override public Sheet setNeutralButton(CharSequence s, DialogInterface.OnClickListener l) { buttons = true; super.setNeutralButton(s, l); return this; }
    @Override public Sheet setNeutralButton(int res, DialogInterface.OnClickListener l) { return setNeutralButton(getContext().getText(res), l); }

    @Override public Sheet setItems(CharSequence[] items, DialogInterface.OnClickListener l) { list = true; super.setItems(items, l); return this; }
    @Override public Sheet setItems(int res, DialogInterface.OnClickListener l) { list = true; super.setItems(res, l); return this; }
    @Override public Sheet setAdapter(ListAdapter a, DialogInterface.OnClickListener l) { list = true; super.setAdapter(a, l); return this; }
    @Override public Sheet setCursor(Cursor c, DialogInterface.OnClickListener l, String label) { list = true; super.setCursor(c, l, label); return this; }
    @Override public Sheet setSingleChoiceItems(CharSequence[] items, int checked, DialogInterface.OnClickListener l) { list = true; super.setSingleChoiceItems(items, checked, l); return this; }
    @Override public Sheet setSingleChoiceItems(int res, int checked, DialogInterface.OnClickListener l) { list = true; super.setSingleChoiceItems(res, checked, l); return this; }
    @Override public Sheet setSingleChoiceItems(ListAdapter a, int checked, DialogInterface.OnClickListener l) { list = true; super.setSingleChoiceItems(a, checked, l); return this; }
    @Override public Sheet setSingleChoiceItems(Cursor c, int checked, String label, DialogInterface.OnClickListener l) { list = true; super.setSingleChoiceItems(c, checked, label, l); return this; }
    @Override public Sheet setMultiChoiceItems(CharSequence[] items, boolean[] checked, DialogInterface.OnMultiChoiceClickListener l) { list = true; super.setMultiChoiceItems(items, checked, l); return this; }
    @Override public Sheet setMultiChoiceItems(int res, boolean[] checked, DialogInterface.OnMultiChoiceClickListener l) { list = true; super.setMultiChoiceItems(res, checked, l); return this; }
    @Override public Sheet setMultiChoiceItems(Cursor c, String checked, String label, DialogInterface.OnMultiChoiceClickListener l) { list = true; super.setMultiChoiceItems(c, checked, label, l); return this; }

    // the rest returns this builder too, so a chain keeps going as a Sheet
    @Override public Sheet setCancelable(boolean on) { super.setCancelable(on); return this; }
    @Override public Sheet setOnCancelListener(DialogInterface.OnCancelListener l) { super.setOnCancelListener(l); return this; }
    @Override public Sheet setOnDismissListener(DialogInterface.OnDismissListener l) { super.setOnDismissListener(l); return this; }

    /**
     * The dialog, laid out: the title as the panel's own heading, the message and the view as one scrolling column, the buttons' row. Made at once (its
     * views exist), so getButton and getListView work before show
     */
    @Override public AlertDialog create() {
        Context c = getContext();
        boolean hasTitle = title != null && title.length() > 0;
        if (laid == null) {   // once: a builder made into a dialog again keeps the same views
            laid = new TextView[2];
            if (hasTitle) super.setCustomTitle(head = titleLine(c, laid[0] = titleView(c, title, list, ink(c))));
            boolean scrolls = view instanceof ScrollView || view instanceof AbsListView;   // a view that scrolls itself is not put in a second scroll
            if (message != null && (list || scrolls)) super.setMessage(message);   // with a list Android shows the message alone, as it always did
            else if (message != null || view != null) {
                Body body = view instanceof Body && message == null ? (Body) view : new Body(c);
                if (message != null) laid[1] = body.text(message);
                if (view != null && view != body) body.group(view);
                view = body;
            }
            if (view != null) {
                content = scrolls ? padded(view, hasTitle) : scroll(c, (Body) view, hasTitle);
                if (foot != null) {
                    LinearLayout all = new LinearLayout(c);
                    all.setOrientation(LinearLayout.VERTICAL);
                    all.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));   // it gives way, the foot does not
                    all.addView(foot, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    content = all;
                }
                super.setView(content);
            }
        }
        for (View v : new View[] {head, content}) if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        AlertDialog d = made = super.create();
        if (hasTitle) d.setTitle(title);   // the window's title, for TalkBack; Android's own title view stays hidden under the custom one
        PARTS.put(d, laid);
        d.create();
        Window win = d.getWindow();
        if (win != null && !overGame()) {   // the panel, opaque, from the same tokens as its ink: the page behind never bleeds through
            GradientDrawable panel = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {panelBg(c), panelBg2(c)});
            panel.setCornerRadius(dp(c, 36));
            panel.setStroke(Math.max(1, dp(c, 1)), panelStroke(c));
            win.setBackgroundDrawable(new InsetDrawable(panel, dp(c, 14), dp(c, 24), dp(c, 14), dp(c, 24)));
            win.setDimAmount(0.62f);
        }
        TextView msg = d.findViewById(android.R.id.message);   // Android's own message (with a list): the panel's ink, not the dialog theme's white
        if (msg != null) msg.setTextColor(ink(c));
        int bg = overGame() ? 0xFF2D2E31 : panelBg(c);
        if (content != null) fixContrast(content, content, bg, ink(c), ink2(c));
        buttonRow(d);
        Feel.dialog(d);   // a choice picked in the list clicks
        DialogInterface.OnKeyListener own = keys;
        d.setOnKeyListener((di, k, e) -> {
            if (own != null && own.onKey(di, k, e)) return true;
            if (k != KeyEvent.KEYCODE_BUTTON_B) return false;
            if (e.getAction() == KeyEvent.ACTION_UP) d.onBackPressed();   // as Back: a dialog that is not cancelable stays
            return true;
        });
        Window w = d.getWindow();
        if (w != null) {
            dev.peanuts.app.PadFocus.watch(w);
            if (Feel.pad(c)) w.getDecorView().post(() -> focus(d));   // once it shows
        }
        ListView l = d.getListView();
        if (l != null) {
            l.setSelector(dev.peanuts.app.PadFocus.frame(d.getContext()));
            // A choice list's items are built with the caller's context, so they carried the activity theme's dark text onto the
            // panel (Display, Frame rate cap: unreadable). Wrap the adapter so every item takes the panel's ink, the checked
            // one's radio the accent, a disabled one the quieter ink; the checked positions survive the swap.
            ListAdapter a = l.getAdapter();
            if (a != null && !(a instanceof PanelAdapter)) {
                android.util.SparseBooleanArray checked = l.getCheckedItemPositions() == null ? null : l.getCheckedItemPositions().clone();
                int sel = l.getSelectedItemPosition();
                l.setAdapter(new PanelAdapter(a));
                if (checked != null) for (int i = 0; i < checked.size(); i++) if (checked.valueAt(i)) l.setItemChecked(checked.keyAt(i), true);
                if (sel >= 0) l.setSelection(sel);
            }
            l.setDivider(null);
            l.setPadding(0, 0, 0, l.getPaddingBottom());
        }
        return d;
    }

    /**
     * A dialog a controller opened starts with the focus. Android 13 and newer open its window in touch mode, where it takes none and refuses every requestFocus
     * until the next key: out of it, onto the view the caller chose (setFocusedByDefault), else the first; a text that does not scroll leaves it to the buttons
     */
    private static void focus(AlertDialog d) {
        if (d.getWindow() == null || d.getCurrentFocus() != null) return;
        View root = d.getWindow().getDecorView();
        root.requestFocusFromTouch();
        root.restoreDefaultFocus();
        View f = d.getCurrentFocus();
        if (!(f instanceof ScrollView) || f.canScrollVertically(1)) return;
        for (int b : new int[] {AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEUTRAL}) {
            Button x = d.getButton(b);
            if (x != null && x.isShown() && x.requestFocus()) return;
        }
    }

    @Override public AlertDialog show() {
        AlertDialog d = create();
        d.show();
        View f = d.getCurrentFocus();
        if (f != null && !f.isInTouchMode()) f.requestFocus();   // the frame shows on what the dialog focused first
        return d;
    }

    /** A dialog's title changes while it shows (a slider's value in it, a download that starts) */
    public static void title(AlertDialog d, CharSequence t) {
        TextView[] p = PARTS.get(d);
        if (p != null && p[0] != null) p[0].setText(t);
        d.setTitle(t);
    }

    /** A dialog's message changes while it shows */
    public static void message(AlertDialog d, CharSequence m) {
        TextView[] p = PARTS.get(d);
        if (p != null && p[1] != null) p[1].setText(m);
        else d.setMessage(m);
    }

    // ---- The panel's parts

    private static TextView titleView(Context c, CharSequence s, boolean list, int ink) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(24);   // mockup panel title
        t.setTypeface(PUi.face(700));
        t.setTextColor(ink);   // the panel's own ink, from the same tokens that paint the panel
        t.setLineSpacing(0, 1.1f);
        t.setMaxLines(3);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setAccessibilityHeading(true);
        t.setPadding(dp(c, SIDE), dp(c, TOP), dp(c, SIDE), dp(c, list ? TITLE_GAP / 2 : TITLE_GAP));   // a list's items bring their own room
        return t;
    }

    /** The title's line: its icon, the title and the close button. A title without either is the line itself */
    private View titleLine(Context c, TextView t) {
        if (icon == null) icon = Icons.get(c, rowIcon(title), Icons.Ink.NORMAL);
        if (icon == null && !closes) return t;
        LinearLayout row = PUi.row(c);
        row.setPadding(t.getPaddingLeft(), t.getPaddingTop(), dp(c, closes ? 12 : SIDE), t.getPaddingBottom());
        t.setPadding(0, 0, 0, 0);
        if (icon != null) {
            ImageView i = new ImageView(c);
            i.setImageDrawable(icon);
            i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(c, 24), dp(c, 24));
            il.rightMargin = dp(c, 12);
            row.addView(i, il);
        }
        row.addView(t, PUi.weight());
        if (closes) {
            ImageView x = new ImageView(c);
            Drawable d = c.getDrawable(R.drawable.ic_close);
            if (d != null) { d = d.mutate(); d.setTint(ink2(c)); x.setImageDrawable(d); }
            x.setScaleType(ImageView.ScaleType.CENTER);
            x.setContentDescription("Close");
            x.setOnClickListener(v -> { if (made != null) made.cancel(); });
            x.setFocusable(false);
            LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44));
            xl.topMargin = xl.bottomMargin = -dp(c, 8);   // a full touch target in a line of the title's height
            row.addView(x, xl);
        }
        return row;
    }

    /** The icon of the row in Settings this title names ("CRT filter", "Dynamic resolution: 40% to 100%"), null for none */
    static String rowIcon(CharSequence title) {
        String s = String.valueOf(title);
        for (String end : new String[] {null, ": "}) {   // the name alone, or before its value
            int i = end == null ? s.length() : s.indexOf(end);
            String icon = i < 0 ? null : SettingsSections.place(s.substring(0, i), null).icon;
            if (icon != null) return icon;
        }
        return null;
    }

    /** The column in a scroll: the panel's side edge on both sides, room under it for the buttons (or the panel's bottom when there are none) */
    private ScrollView scroll(Context c, Body body, boolean hasTitle) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        body.setPadding(dp(c, SIDE), dp(c, hasTitle ? 4 : TOP), dp(c, SIDE), dp(c, buttons ? BOTTOM : BOTTOM_ALONE));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    /** A view that scrolls itself: the same edges, inside it */
    private View padded(View v, boolean hasTitle) {
        Context c = v.getContext();
        v.setPadding(dp(c, SIDE), dp(c, hasTitle ? 4 : TOP), dp(c, SIDE), dp(c, buttons ? BOTTOM : BOTTOM_ALONE));
        if (v instanceof ViewGroup) ((ViewGroup) v).setClipToPadding(false);
        return v;
    }

    /** The buttons' row: their words on the title's edge, a little room above, the panel's room under them */
    private void buttonRow(AlertDialog d) {
        Context c = d.getContext();
        Button any = null;
        for (int w : new int[] {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            Button b = d.getButton(w);
            if (b == null) continue;
            b.setTextColor(w == AlertDialog.BUTTON_POSITIVE ? accent(c) : ink2(c));   // Done in the accent, Cancel quieter, both readable on the panel
            b.setMinHeight(dp(c, 48));
            b.setMinimumHeight(dp(c, 48));
            b.setPadding(dp(c, 8), 0, dp(c, 8), 0);
            if (b.getVisibility() == View.VISIBLE) any = b;
        }
        if (any != null && any.getParent() instanceof ViewGroup) ((ViewGroup) any.getParent()).setPadding(dp(c, SIDE - 8), dp(c, 4), dp(c, SIDE - 8), dp(c, 12));
        ListView l = d.getListView();
        if (l != null && any == null) { l.setPadding(0, 0, 0, dp(c, 12)); l.setClipToPadding(false); }
    }

    // ---- The blocks

    /**
     * A dialog's column: its parts top to bottom, each group of controls {@link #GROUP} from the next. A Body given to setView is the column itself (a message
     * goes first in it)
     */
    public static class Body extends LinearLayout {
        private View lastRow;

        public Body(Context c) {
            super(c);
            setOrientation(VERTICAL);
            setClipChildren(false);   // a slider's thumb reaches into the panel's side room
            setClipToPadding(false);  // and a row's press and its focus frame
        }

        /** A group (a text, the tabs, a slider, a list of rows), {@link #GROUP} under the one before */
        public <V extends View> V group(V v) { return add(v, GROUP); }

        /** A control under its heading, {@link #LABEL} under it */
        public <V extends View> V under(V v) { return add(v, LABEL); }

        /** A paragraph of the dialog's text, as a group */
        public TextView text(CharSequence s) {
            TextView t = PUi.text(getContext(), s, 15, R.color.pn_text, 400);
            t.setTextColor(panelText(getContext()));   // the panel's ink (Sheet recolours over the game)
            return group(t);
        }

        /** A helper text: quieter and smaller, {@link #NOTE} under what it explains */
        public TextView note(CharSequence s) {
            TextView t = PUi.text(getContext(), s, 13, R.color.pn_text_2, 400);
            t.setTextColor(panelText2(getContext()));   // the panel's quieter ink
            return add(t, NOTE);
        }

        /**
         * A row of a list (a Setting row, a pressable line with an icon): rows follow each other without a gap, as one group. A row keeps its own inner room,
         * so it reaches that far into the panel's side room: its press covers the line, its icon and words stay on the panel's edge
         */
        public <V extends View> V row(V v) {
            boolean list = lastRow != null && getChildCount() > 0 && getChildAt(getChildCount() - 1) == lastRow;
            LinearLayout.LayoutParams lp = params(v);
            lp.leftMargin = -v.getPaddingLeft();
            lp.rightMargin = -v.getPaddingRight();
            lastRow = v;
            return add(v, list ? 0 : GROUP);
        }

        /** v with this gap (dp) above it, none for the first part */
        public <V extends View> V add(V v, int gapDp) {
            LinearLayout.LayoutParams lp = params(v);
            lp.topMargin = getChildCount() > 0 ? dp(getContext(), gapDp) : 0;
            addView(v, lp);
            return v;
        }

        private static LinearLayout.LayoutParams params(View v) {
            if (!(v.getLayoutParams() instanceof LinearLayout.LayoutParams)) v.setLayoutParams(PUi.fill());
            return (LinearLayout.LayoutParams) v.getLayoutParams();
        }
    }

    /** A heading inside a dialog, over the control it names */
    public static TextView heading(Context c, CharSequence s) {
        TextView t = PUi.text(c, s, 15, R.color.pn_text, 600);
        t.setTextColor(panelText(c));   // the panel's ink
        t.setAccessibilityHeading(true);
        return t;
    }

    /** A segmented choice (Landscape / Portrait), the app's own; pick(index) on a change */
    public static PUi.Segmented tabs(Context c, String[] labels, int selected, IntConsumer pick) { return new PUi.Segmented(c, labels, selected, pick); }

    /**
     * A slider over named steps: its name at the start and the step's name at the end of one line, the track under them, the words for its two ends (or null)
     * under the track's ends. label null: no line over the track (a dialog whose title says the step). onChange(index) at each step the user makes
     */
    public static Slider slider(Context c, CharSequence label, String[] names, int index, String left, String right, IntConsumer onChange) {
        return new Slider(c, label, names, index, left, right, onChange);
    }

    public static final class Slider extends LinearLayout {
        public final TextView name, value;
        public final SeekBar bar;
        private final String[] names;

        Slider(Context c, CharSequence label, String[] names, int index, String left, String right, IntConsumer onChange) {
            super(c);
            this.names = names;
            setOrientation(VERTICAL);
            setClipChildren(false);   // the thumb reaches past the track's ends
            LinearLayout top = PUi.row(c);
            name = heading(c, label == null ? "" : label);
            value = PUi.text(c, names[index], 15, R.color.pn_accent, 700);
            value.setTextColor(panelAccent(c));   // the panel's accent
            value.setGravity(Gravity.END);
            top.addView(name, PUi.weight());
            top.addView(value, PUi.wrap());
            top.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);   // the bar says its name and its step
            if (label != null) addView(top, PUi.fill());
            bar = new SeekBar(c);
            tourBar(c, bar, names);
            bar.setMax(names.length - 1);
            bar.setProgress(index);
            if (label != null) bar.setContentDescription(label);
            bar.setStateDescription(names[index]);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar b, int v, boolean user) { set(v); if (user) onChange.accept(v); }
                @Override public void onStartTrackingTouch(SeekBar b) {}
                @Override public void onStopTrackingTouch(SeekBar b) {}
            });
            // the track's ends on the text's edges: the thumb's room, which the bar keeps as padding, goes outside them
            LinearLayout.LayoutParams lp = PUi.fill();
            lp.leftMargin = -bar.getPaddingLeft();
            lp.rightMargin = -bar.getPaddingRight();
            lp.topMargin = label == null ? 0 : dp(c, LABEL);
            addView(bar, lp);
            if (left != null || right != null) {
                LinearLayout ends = PUi.row(c);
                TextView l = PUi.text(c, left == null ? "" : left, 13, R.color.pn_text_2, 400), r = PUi.text(c, right == null ? "" : right, 13, R.color.pn_text_2, 400);
                l.setTextColor(panelText2(c));   // the panel's quieter ink
                r.setTextColor(panelText2(c));
                r.setGravity(Gravity.END);
                ends.addView(l, PUi.weight());
                ends.addView(r, PUi.weight());
                ends.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // the bar says its step
                LinearLayout.LayoutParams el = PUi.fill();
                el.topMargin = dp(c, 2);
                addView(ends, el);
            }
        }

        /** Shows this step (the bar and the value), without telling onChange */
        public void set(int index) {
            if (bar.getProgress() != index) bar.setProgress(index);
            value.setText(names[index]);
            bar.setStateDescription(names[index]);
        }
    }

    /** The welcome-tour slider bar, exact mockup: an 8 dp gradient bar (teal, sky, lilac, pink)
     *  with a 30 dp white round handle carrying the unit (W, x) in violet. Power budget and
     *  Resolution wear it, and so does every other named-step slider. */
    private static void tourBar(Context c, SeekBar bar, String[] names) {
        String unit = "";
        for (String n : names) {
            if (n.contains(" W")) unit = "W";
            else if (n.contains("x")) unit = "\u00d7";
        }
        final String u = unit;
        final float dens = c.getResources().getDisplayMetrics().density;
        Drawable track = new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas canvas) {
                Rect b = getBounds();
                float h = 8 * dens, y = b.centerY() - h / 2;
                paint.setShader(new android.graphics.LinearGradient(b.left, 0, b.right, 0,
                        new int[] {0xFF2DD4BF, 0xFF7DD3FC, 0xFFC4B5FD, 0xFFF9A8D4},
                        new float[] {0f, 0.45f, 0.75f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(b.left, y, b.right, y + h, h / 2, h / 2, paint);
                paint.setShader(null);
            }
            @Override public void setAlpha(int a) { paint.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
        Drawable thumb = new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas canvas) {
                Rect b = getBounds();
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x40000000);
                canvas.drawCircle(b.centerX(), b.centerY() + 2 * dens, 15 * dens, paint);
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(b.centerX(), b.centerY(), 15 * dens, paint);
                if (!u.isEmpty()) {
                    paint.setColor(0xFF6D28D9);
                    paint.setTextSize(10 * dens);
                    paint.setFakeBoldText(true);
                    paint.setTextAlign(Paint.Align.CENTER);
                    Paint.FontMetrics fm = paint.getFontMetrics();
                    canvas.drawText(u, b.centerX(), b.centerY() - (fm.ascent + fm.descent) / 2, paint);
                }
            }
            @Override public int getIntrinsicWidth() { return (int) (30 * dens); }
            @Override public int getIntrinsicHeight() { return (int) (30 * dens); }
            @Override public void setAlpha(int a) { paint.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
        bar.setProgressDrawable(track);
        bar.setThumb(thumb);
        bar.setSplitTrack(false);
        bar.setMinHeight((int) (36 * dens));
    }

    /** A choice list's adapter with the panel's ink on every item (see create) */
    private final class PanelAdapter implements ListAdapter, SpinnerAdapter {
        private final ListAdapter inner;
        PanelAdapter(ListAdapter inner) { this.inner = inner; }
        @Override public View getView(int pos, View convert, ViewGroup parent) { return paint(inner.getView(pos, convert, parent), pos); }
        @Override public View getDropDownView(int pos, View convert, ViewGroup parent) {
            View v = inner instanceof SpinnerAdapter
                    ? ((SpinnerAdapter) inner).getDropDownView(pos, convert, parent)
                    : inner.getView(pos, convert, parent);
            return paint(v, pos);
        }
        private View paint(View v, int pos) {
            Context c = getContext();
            boolean on = isEnabled(pos);
            if (v.getMinimumHeight() < dp(c, 48)) v.setMinimumHeight(dp(c, 48));   // a whole touch target
            if (v.getPaddingLeft() < dp(c, SIDE)) v.setPadding(dp(c, SIDE), v.getPaddingTop(), Math.max(v.getPaddingRight(), dp(c, SIDE)), v.getPaddingBottom());
            paintText(v, on ? ink(c) : ink2(c), accent(c));
            if (!on && v.getAlpha() < 0.55f) v.setAlpha(0.55f);   // disabled reads disabled, never invisible
            return v;
        }
        private void paintText(View v, int ink, int accent) {
            if (v instanceof TextView) {
                TextView t = (TextView) v;
                t.setTextColor(ink);
                boolean checked = t instanceof CheckedTextView && ((CheckedTextView) t).isChecked()
                        || t instanceof CompoundButton && ((CompoundButton) t).isChecked();
                t.setTypeface(PUi.face(checked ? 700 : 400));   // the picked choice reads picked, not only by its radio
                if (t instanceof CheckedTextView) ((CheckedTextView) t).setCheckMarkTintList(android.content.res.ColorStateList.valueOf(accent));
                if (t instanceof CompoundButton) ((CompoundButton) t).setButtonTintList(android.content.res.ColorStateList.valueOf(accent));
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) paintText(g.getChildAt(i), ink, accent);
            }
        }
        @Override public void registerDataSetObserver(DataSetObserver o) { inner.registerDataSetObserver(o); }
        @Override public void unregisterDataSetObserver(DataSetObserver o) { inner.unregisterDataSetObserver(o); }
        @Override public int getCount() { return inner.getCount(); }
        @Override public Object getItem(int pos) { return inner.getItem(pos); }
        @Override public long getItemId(int pos) { return inner.getItemId(pos); }
        @Override public boolean hasStableIds() { return inner.hasStableIds(); }
        @Override public int getItemViewType(int pos) { return inner.getItemViewType(pos); }
        @Override public int getViewTypeCount() { return inner.getViewTypeCount(); }
        @Override public boolean isEmpty() { return inner.isEmpty(); }
        @Override public boolean areAllItemsEnabled() { return inner.areAllItemsEnabled(); }
        @Override public boolean isEnabled(int pos) { return inner.isEnabled(pos); }
    }

    // ---- Helpers

    static int dp(Context c, float v) { return PUi.dp(c, v); }

    /** Words straight on the panel take the panel's ink when theirs would not read on it; words in a card of their own keep the theme's, fixed the same way */
    private static void fixContrast(View v, View root, int bg, int fg, int fg2) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) fixContrast(g.getChildAt(i), root, bg, fg, fg2);
            return;
        }
        if (!(v instanceof TextView)) return;
        boolean compound = v instanceof android.widget.CompoundButton;
        boolean edit = v instanceof android.widget.EditText;
        if (v instanceof Button && !compound) return;
        if (!compound && !edit && v.getBackground() != null) return;
        TextView tv = (TextView) v;
        boolean inCard = false;
        for (View p = (View) v.getParent(); p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) {
            if (p.getBackground() != null) { inCard = true; break; }   // a card/row of its own: its text keeps the theme's colours
            if (p == root) break;
        }
        if (!inCard) {
            // straight on the panel: the panel's ink whenever the words would not read on the panel's own colour
            if (contrast(tv.getCurrentTextColor(), bg) < 3.0) tv.setTextColor(fg);
            if (edit && contrast(tv.getCurrentHintTextColor(), bg) < 3.0) tv.setHintTextColor(fg2);
            if (tv.getText() instanceof android.text.Spanned) {   // coloured spans (a radio's subtitle) keep their colour past setTextColor: recolour the unreadable ones
                android.text.Spannable sp = new android.text.SpannableString(tv.getText());
                for (android.text.style.ForegroundColorSpan f : sp.getSpans(0, sp.length(), android.text.style.ForegroundColorSpan.class))
                    if (contrast(f.getForegroundColor(), bg) < 3.0) {
                        int st = sp.getSpanStart(f), en = sp.getSpanEnd(f), fl = sp.getSpanFlags(f);
                        sp.removeSpan(f);
                        sp.setSpan(new android.text.style.ForegroundColorSpan(fg2), st, en, fl);
                    }
                tv.setText(sp);
            }
            return;
        }
        if (contrast(tv.getCurrentTextColor(), bg) < 3.0 && contrast(fg, bg) > contrast(tv.getCurrentTextColor(), bg)) tv.setTextColor(fg);
        if (edit && contrast(tv.getCurrentHintTextColor(), bg) < 2.2) tv.setHintTextColor(fg2);
    }

    private static double contrast(int a, int b) {
        double la = lum(a), lb = lum(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double lum(int c) {
        return 0.2126 * lin(((c >> 16) & 0xFF) / 255.0) + 0.7152 * lin(((c >> 8) & 0xFF) / 255.0) + 0.0722 * lin((c & 0xFF) / 255.0);
    }

    private static double lin(double x) { return x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); }

    /** A colour of the dialog's theme (its text colours, its accent) */
    static int attr(Context c, int attr) {
        TypedArray a = c.obtainStyledAttributes(new int[] {attr});
        try { return a.getColor(0, 0xFF808080); } finally { a.recycle(); }
    }
}
