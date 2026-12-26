package dev.peanuts.app;

import dev.peanuts.app.R;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;

import java.util.function.Consumer;

/**
 * The power budget as a slider (EMU NATIVE): Off, then 3.0 to 10.0 W in 0.5 W steps (deciwatts in Prefs). Settings and Game settings pick it
 * in a dialog (Game settings with "Default (Settings: ...)"); the in-game panel has its own live slider and +/- (PeanutsTab).
 */
final class PowerBudgetSlider {
    private PowerBudgetSlider() {}

    /** The steps in deciwatts: 0 Off, then 30..100 */
    static final int[] STEPS = {0, 30, 35, 40, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90, 95, 100};

    static int index(int deci) {
        for (int i = 0; i < STEPS.length; i++) if (STEPS[i] == Prefs.powerBudgetNorm(deci)) return i;
        return 0;
    }

    static String title(int deci) { return "Power budget: " + Prefs.powerBudgetLabel(deci) + (deci <= 0 ? "" : " for the whole phone"); }

    /** A dialog with the slider; with dfltLabel non-null a switch of that label first (on: set.accept(null)). done after OK */
    static void dialog(Context c, String suffix, int deci, String dfltLabel, boolean own, Consumer<Integer> set, Runnable done) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(c);
        String[] steps = new String[STEPS.length];
        for (int i = 0; i < steps.length; i++) steps[i] = Prefs.powerBudgetLabel(STEPS[i]);
        int[] cur = {deci};
        AlertDialog[] dlg = new AlertDialog[1];
        TextView big = Ui.text(c, Prefs.powerBudgetLabel(deci), 34, R.color.pn_text, 700);
        big.setTextColor(android.graphics.Color.WHITE);   // readable on the dark glass panel, every theme
        big.setGravity(Gravity.CENTER);
        LinearLayout slider = dev.peanuts.ui.Sheet.slider(c, null, steps, index(deci), "Off", "10.0 W", v -> {
            cur[0] = STEPS[v];
            big.setText(Prefs.powerBudgetLabel(cur[0]));
            if (dlg[0] != null) dev.peanuts.ui.Sheet.title(dlg[0], title(cur[0]) + suffix);
        });
        CheckBox dflt = null;
        if (dfltLabel != null) {
            dflt = new CheckBox(c);
            dflt.setText(dfltLabel);
            dflt.setChecked(!own);
            slider.setAlpha(own ? 1f : 0.4f);
            dflt.setOnCheckedChangeListener((b, on) -> slider.setAlpha(on ? 0.4f : 1f));
            box.group(dflt);
        }
        box.group(slider);
        box.group(big);
        box.group(Ui.small(c, "💡 Recommended: Off for most people.\n• Limits total power used by the whole phone, screen included.\n• Lower watts = cooler phone, but the game may drop to 20 fps if too low.\n• Pauses while charging.\n• Try a lower budget only if your phone gets very hot."));
        CheckBox d = dflt;
        dlg[0] = new dev.peanuts.ui.Sheet(c).setTitle(title(deci) + suffix).setView(box)
                .setPositiveButton("OK", (x, w) -> { set.accept(d != null && d.isChecked() ? null : cur[0]); done.run(); })
                .setNegativeButton("Cancel", null).show();
    }
}
