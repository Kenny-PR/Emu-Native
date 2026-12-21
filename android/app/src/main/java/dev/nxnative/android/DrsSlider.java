package dev.nxnative.android;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.view.Gravity;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The dynamic resolution as a slider: the lowest render size from 30 % (left) to Off (right, the native size), in Prefs.DRS's steps (index 0 Off .. the last, 20 %).
 * The in-game panel applies each step at once; Settings and Game settings pick it in a dialog (Game settings with "Default (Settings: ...)")
 */
final class DrsSlider {
    private DrsSlider() {}

    private static int pos(int index) { return Prefs.DRS.length - 1 - index; }   // slider position: 0 = the smallest size
    /** The title with the range appended: "Dynamic resolution: 40% to 100%", "Dynamic resolution: Off (native size)" */
    static String title(int index) { return "Dynamic resolution: " + Prefs.DRS_NAMES[index] + (index == 0 ? " (native size)" : " to 100%"); }

    /** A slider set to index; title(i) goes to setTitle at each step, onChange(index) at each step the user makes */
    static LinearLayout view(Context c, int index, Consumer<String> setTitle, IntConsumer onChange) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        setTitle.accept(title(index));
        SeekBar sb = new SeekBar(c);
        sb.setMax(Prefs.DRS.length - 1);
        sb.setProgress(pos(index));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int v, boolean user) { int i = pos(v); setTitle.accept(title(i)); if (user) onChange.accept(i); }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        box.addView(sb);
        return box;
    }

    /** A dialog with the slider; with dfltLabel non-null a switch of that label first ("Default (Settings: 40%)", "Recommended (50%)"; on: set.accept(null)). done after OK */
    static void dialog(Context c, String suffix, int index, String dfltLabel, boolean own, Consumer<Integer> set, Runnable done) {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(c);
        String[] steps = new String[Prefs.DRS.length];   // in the slider's order: the smallest size first
        for (int v = 0; v < steps.length; v++) steps[v] = Prefs.DRS_NAMES[pos(v)];
        int[] cur = {index};
        AlertDialog[] dlg = new AlertDialog[1];
        TextView big = Ui.text(c, Prefs.DRS_NAMES[index], 34, R.color.bn_text, 700);
        big.setGravity(Gravity.CENTER);
        LinearLayout slider = dev.peanuts.ui.Sheet.slider(c, null, steps, pos(index), "20%", "Off", v -> {
            cur[0] = pos(v);
            big.setText(Prefs.DRS_NAMES[cur[0]]);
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
        box.group(Ui.small(c, "💡 Recommended: leave it as it is unless a game stutters.\n• The game lowers its own resolution in heavy scenes so frame rate holds.\n• The percentage is the lowest it can go.\n• This is different from Adaptive resolution, where the app decides."));
        CheckBox d = dflt;
        dlg[0] = new dev.peanuts.ui.Sheet(c).setTitle(title(index) + suffix).setView(box)
                .setPositiveButton("OK", (x, w) -> { set.accept(d != null && d.isChecked() ? null : cur[0]); done.run(); })
                .setNegativeButton("Cancel", null).show();
    }
}
