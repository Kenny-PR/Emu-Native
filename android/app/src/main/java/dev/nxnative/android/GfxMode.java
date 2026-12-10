package dev.nxnative.android;
// PEANUTS: new file. Graphics mode: one tap sets the resolution scale, the upscaler and the background pipelines together — Speed (light, less heat), Normal (today's
// defaults) and Quality (sharper, heavier). The mode is a preset over settings that already exist (ResScale, GameUpscaler, Prefs.psoAsync); it adds no host switch
// and touches no game profile. The current mode is inferred from the four effective values (own, then recommended, then the main screen's default, then the
// built-in one), so a hand-tuned setting reads as Custom. Applying a mode writes the four settings (v1: the earlier hand-tuned values are lost); only the upscaler
// applies at once, the scale and the pipelines at the next start.

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

final class GfxMode {
    private GfxMode() {}

    static final String KEY = "gfx_mode";   // int: the mode's index; absent: no choice stored (the game's own key: Prefs.gameKey)
    static final int SPEED = 0, NORMAL = 1, QUALITY = 2, CUSTOM = -1;
    static final String[] NAMES = {"Speed", "Normal", "Quality"};
    private static final String[] SHORT = {"0.5x · Bilinear", "1x · SGSR 1", "1.5x · SGSR 1"};
    /** Each mode's four values, by index: the resolution scale in quarters (ResScale), the upscaler's index (GameUpscaler.MODES), the FSR sharpness, the background pipelines */
    static final int[] QUARTERS = {2, 4, 6};
    static final int[] UPSCALER = {1, GameUpscaler.MODE_DEFAULT, GameUpscaler.MODE_DEFAULT};   // 1 Bilinear (no named constant); SGSR 1 is the default
    static final float[] SHARP = {0.25f, 0.25f, 0.25f};   // AMD's default; only FSR 1 reads it
    static final boolean[] PSO = {true, true, false};
    static final String NOTE = "One tap sets the resolution scale, the upscaler and the background pipelines together. Only the upscaler applies at once; the scale and the pipelines apply at the next start.";
    static final String RESTART_NOTE = "Restart the game to apply the resolution scale and the background pipelines.";

    /** The mode four effective values make, or Custom when they match no mode */
    static int match(int quarters, int upscaler, float sharp, boolean pso) {
        for (int m = 0; m < NAMES.length; m++)
            if (QUARTERS[m] == quarters && UPSCALER[m] == upscaler && SHARP[m] == sharp && PSO[m] == pso) return m;
        return CUSTOM;
    }

    static String name(int mode) { return mode == CUSTOM ? "Custom" : NAMES[mode]; }

    /** A game without the row: its profile has a render_cfg row (its own Resolution and Upscaling quality), like ResScale */
    static boolean hidden(String id) { return ResScale.hidden(id); }

    static boolean own(Context c, String id) { return Prefs.of(c).contains(Prefs.gameKey(KEY, id)); }

    /** The mode a game runs with, or Custom */
    static int infer(Context c, String id) { return match(ResScale.quarters(c, id), GameUpscaler.mode(c, id), GameUpscaler.sharp(c, id), Prefs.psoAsync(c, id)); }

    /** The mode the main screen's defaults make, or Custom */
    static int inferGlobal(Context c) { return match(ResScale.global(c), GameUpscaler.mode(c), GameUpscaler.sharp(c), Prefs.psoAsync(c)); }

    /** Apply a mode to a game: writes the four settings (and the mode's own key, so the row knows the game has its own choice) */
    static void apply(Context c, String id, int mode) {
        ResScale.set(c, id, QUARTERS[mode]);
        GameUpscaler.mode(c, id, UPSCALER[mode]);
        GameUpscaler.sharp(c, id, SHARP[mode]);
        Prefs.psoAsync(c, id, PSO[mode]);
        Prefs.of(c).edit().putInt(Prefs.gameKey(KEY, id), mode).commit();
    }

    /** Apply a mode as the default for every game */
    static void applyGlobal(Context c, int mode) {
        ResScale.global(c, QUARTERS[mode]);
        GameUpscaler.modeDefault(c, UPSCALER[mode]);
        GameUpscaler.sharpDefault(c, SHARP[mode]);
        Prefs.psoAsync(c, PSO[mode]);
        Prefs.of(c).edit().putInt(KEY, mode).commit();
    }

    /** Forget a game's own mode (back to the main screen's default): removes the mode's key and the four settings it wrote */
    static void clear(Context c, String id) {
        SharedPreferences.Editor e = Prefs.of(c).edit();
        e.remove(Prefs.gameKey(KEY, id));
        e.remove(Prefs.gameKey(ResScale.KEY, id));
        e.remove(Prefs.gameKey("ndsr_choice2", id));
        e.remove(Prefs.gameKey("ndsr_sharp", id));
        e.remove(Prefs.gameKey("vk_pso_async", id));
        e.commit();
    }

    /** The game's row in Picture, or null for a game without one */
    static Ui.Setting row(MainActivity a, Game g, Runnable done) {
        String id = g.titleId;
        if (hidden(id)) return null;
        Ui.Setting s = new Ui.Setting(a, "⚡", "Graphics mode", v -> {
            int cur = infer(a, id);
            String[] labels = new String[NAMES.length + 1];
            labels[0] = "Default (Settings: " + name(inferGlobal(a)) + ")";
            for (int i = 0; i < NAMES.length; i++) labels[i + 1] = NAMES[i] + " (" + SHORT[i] + ")";
            new PadFocus.Builder(a).setTitle("Graphics mode · " + g.name).setSingleChoiceItems(labels, own(a, id) ? (cur == CUSTOM ? -1 : cur + 1) : 0, (x, w) -> {
                if (w == 0) clear(a, id); else apply(a, id, w - 1);
                x.dismiss();
                done.run();
            }).setNegativeButton("Cancel", null).show();
        }).value(name(infer(a, id)) + (own(a, id) ? "" : " (default)")).chevron(a);
        return s.note(NOTE);
    }

    /** Settings › Performance and picture */
    static Ui.Setting defaultRow(MainActivity a) {
        Ui.Setting[] s = new Ui.Setting[1];
        s[0] = new Ui.Setting(a, "⚡", "Graphics mode", v -> {
            int cur = inferGlobal(a);
            String[] labels = new String[NAMES.length];
            for (int i = 0; i < NAMES.length; i++) labels[i] = NAMES[i] + " (" + SHORT[i] + ")";
            new PadFocus.Builder(a).setTitle("Graphics mode").setSingleChoiceItems(labels, cur == CUSTOM ? -1 : cur, (d, w) -> {
                applyGlobal(a, w);
                s[0].value(name(inferGlobal(a)));
                d.dismiss();
            }).setNegativeButton("Cancel", null).show();
        }).chevron(a);
        return s[0].value(name(inferGlobal(a))).note(NOTE);
    }

    /** The in-game panel's rows: the mode as radios; only the upscaler applies at once (the note says the rest needs a restart) */
    static void rows(Context c, String titleId, LinearLayout box) {
        TextView head = new TextView(c);
        head.setText("Graphics mode");
        head.setPadding(0, 24, 0, 0);
        box.addView(head);
        RadioGroup g = new RadioGroup(c);
        int cur = infer(c, titleId);
        for (int i = 0; i < NAMES.length; i++) { RadioButton b = new RadioButton(c); b.setText(NAMES[i] + " (" + SHORT[i] + ")"); b.setId(3500 + i); g.addView(b); if (i == cur) b.setChecked(true); }
        box.addView(g);
        TextView n = new TextView(c);
        n.setText(RESTART_NOTE);
        n.setTextSize(12);
        n.setTextColor(Color.LTGRAY);
        box.addView(n);
        g.setOnCheckedChangeListener((gr, id) -> apply(c, titleId, id - 3500));
    }
}
