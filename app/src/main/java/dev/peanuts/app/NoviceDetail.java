package dev.peanuts.app;

import dev.peanuts.app.R;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** Novice detail pages for long settings: control first, plain bullets, one recommendation. */
final class NoviceDetail {
    private NoviceDetail() {}

    interface BoolConsumer { void accept(boolean on); }

    private static LinearLayout card(Activity a) {
        LinearLayout c = Ui.card(a);
        c.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        return c;
    }

    private static void bullets(Activity a, dev.peanuts.ui.Sheet.Body box, String[] lines, String recommended) {
        LinearLayout c = card(a);
        for (int i = 0; i < lines.length; i++) {
            TextView t = Ui.body(a, "•  " + lines[i]);
            t.setLineSpacing(0, 1.15f);
            if (i > 0) {
                LinearLayout.LayoutParams lp = Ui.fill();
                lp.topMargin = Ui.dp(a, 12);
                c.addView(t, lp);
            } else c.addView(t);
        }
        box.group(c);
        if (recommended != null) {
            // the mockup's Recommended pill: white pill, violet words, always readable
            TextView t = Ui.body(a, "Recommended: " + recommended);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.WHITE);
            bg.setCornerRadius(Ui.dp(a, 999));
            t.setBackground(bg);
            t.setTextColor(Color.rgb(91, 33, 182));
            t.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, 800, false));
            t.setTextSize(12);
            t.setPadding(Ui.dp(a, 12), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
            LinearLayout row = Ui.row(a);
            row.addView(t);
            box.group(row);
        }
    }

    private static dev.peanuts.ui.Sheet.Body body(Activity a, String[] lines, String recommended) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(a);
        bullets(a, box, lines, recommended);
        return box;
    }

    static void toggle(Activity a, String title, String emoji, String headline, boolean on,
                       BoolConsumer set, String[] lines, String recommended, Runnable done) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(a);
        Ui.Setting row = new Ui.Setting(a, emoji, headline, null)
                .toggle(a, on, (b, v) -> set.accept(v))
                .says("On", "Off");
        LinearLayout top = card(a);
        top.addView(row.view);
        // the exact welcome-tour demo images in Settings, as approved: Cold heat meter,
        // Adaptive Cold steps, EmuFlow ghosting becoming clean
        int demo = title.equals("Cold phone mode") ? 1
                : title.equals("Adaptive Cold") ? 2
                : title.equals("EmuFlow ghosting") ? 4 : -1;
        if (demo >= 0) {
            View d = dev.peanuts.ui.WelcomeTour.demo(a, demo);
            LinearLayout.LayoutParams dlp = Ui.fill();
            dlp.topMargin = Ui.dp(a, 12);
            top.addView(d, dlp);
        }
        box.group(top);
        bullets(a, box, lines, recommended);
        Ui.sheet(a, title, box).setPositiveButton("Done", null)
                .setOnDismissListener(d -> { if (done != null) done.run(); }).show();
    }

    static void choice(Activity a, String title, String[] labels, String[] descriptions, int selected,
                       IntConsumer set, String[] lines, String recommended, Runnable done) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(a);
        if (labels.length <= 3 && selected >= 0) {
            box.group(dev.peanuts.ui.Sheet.tabs(a, labels, Math.max(0, selected), set));
            if (descriptions != null) {
                LinearLayout descs = new LinearLayout(a);
                descs.setOrientation(LinearLayout.HORIZONTAL);
                for (String d : descriptions) {
                    TextView t = Ui.small(a, d);
                    t.setGravity(Gravity.CENTER);
                    descs.addView(t, Ui.weight());
                }
                box.under(descs);
            }
        } else {
            RadioGroup g = new RadioGroup(a);
            g.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < labels.length; i++) {
                RadioButton b = new RadioButton(a);
                b.setId(7100 + i);
                b.setText(labels[i] + (descriptions != null && i < descriptions.length ? "\n" + descriptions[i] : ""));
                b.setTextSize(16);
                b.setButtonDrawable(null);   // radio choice as a glass pill, never a bare circle
                b.setBackgroundResource(R.drawable.pn_choice_pill);
                b.setTextColor(android.graphics.Color.WHITE);
                b.setPadding(Ui.dp(a, 20), Ui.dp(a, 14), Ui.dp(a, 20), Ui.dp(a, 14));
                if (i == selected) b.setChecked(true);
                LinearLayout.LayoutParams lp = Ui.fill();
                if (i > 0) lp.topMargin = Ui.dp(a, 8);
                g.addView(b, lp);
            }
            g.setOnCheckedChangeListener((gr, id) -> set.accept(id - 7100));
            box.group(g);
        }
        bullets(a, box, lines, recommended);
        Ui.sheet(a, title, box).setPositiveButton("Done", null)
                .setOnDismissListener(d -> { if (done != null) done.run(); }).show();
    }

    /** Visual scale selector like the mockup: Recommended badge, slider, big value, plain bullets. */
    static void slider(Activity a, String title, String[] names, int index, String left, String right,
                       String recommendedBadge, IntConsumer set, String[] lines, String recommended, Runnable done) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(a);
        LinearLayout top = card(a);
        if (recommendedBadge != null) {
            TextView badge = Ui.chip(a, recommendedBadge);
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER);
            row.addView(badge);
            top.addView(row);
        }
        TextView big = Ui.text(a, names[index], 34, R.color.pn_text, 700);
        big.setTextColor(Color.WHITE);   // readable on the dark glass card, every theme
        big.setGravity(Gravity.CENTER);
        dev.peanuts.ui.Sheet.Slider slider = dev.peanuts.ui.Sheet.slider(a, null, names, index, left, right, v -> {
            big.setText(names[v]);
            set.accept(v);
        });
        top.addView(slider);
        LinearLayout.LayoutParams lp = Ui.fill();
        lp.topMargin = Ui.dp(a, 10);
        top.addView(big, lp);
        box.group(top);
        bullets(a, box, lines, recommended);
        Ui.sheet(a, title, box).setPositiveButton("Done", null)
                .setOnDismissListener(d -> { if (done != null) done.run(); }).show();
    }

    /** Detail page whose control is built by the caller (Frame generation, GPU driver). */
    static void custom(Activity a, String title, View control, String[] lines, String recommended, Runnable done) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(a);
        if (control != null) box.group(control);
        bullets(a, box, lines, recommended);
        Ui.sheet(a, title, box).setPositiveButton("Done", null)
                .setOnDismissListener(d -> { if (done != null) done.run(); }).show();
    }
}
