package dev.nxnative.android;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.TreeSet;

import dev.peanuts.ingame.PeanutsTab;
import dev.peanuts.ingame.Power;
import dev.peanuts.ingame.Session;
import dev.peanuts.shaders.ShaderWatch;

/**
 * The game's side of the quick menu's Peanuts tab (dev.peanuts.ingame.PeanutsTab): this session measured from the start (Session), Battery target over the
 * running game's frame rate cap as Performance sets it ({@link FpsCaps}) and Save guard (SaveGuard). A Peanuts file in the launcher's package, as InGamePanel,
 * for the package-private parts of GameActivity, Prefs, Native and the saves. Called from InGamePanel (attach) and ModsPanel (the tab's rows).
 */
final class InGamePeanuts {
    private InGamePeanuts() {}

    static final String TAB = "Emu Native";
    private static FpsCaps caps;

    /** InGamePanel.attach (each time the game's screen is made): measuring starts, the goal and Save guard go on where they were left on */
    static void attach(Activity a) {
        String id = titleId(a);
        Session.start(a, id, a.getIntent().getStringExtra("name"), android.os.SystemClock.elapsedRealtime());
        Session.settings(() -> settings(a, id));
        Session.config(() -> config(a, id));
        Session.shadow(() -> Prefs.coldAdaptiveShadow(a), Native::note);
        Session.adaptive((lever, on) -> GameActivity.coldAdaptiveApply(a, lever, on)); // Phase 2 temporary levers only
        caps = new FpsCaps(a, id);
        Power.attach(a, id, caps, Prefs.powerBudget(a, id), Prefs.coldPhone(a) ? 30 : 0);   // EMU NATIVE: Power budget (Settings > Graphics > Performance) inside Cold phone mode's range
        SaveGuard.start(a);
        a.registerActivityLifecycleCallbacks(new android.app.Application.ActivityLifecycleCallbacks() {   // the game leaves the screen: the report as it is now
            @Override public void onActivityPaused(Activity x) { if (x == a) { Session.restoreAdaptive("pause"); Session.save(); } }
            @Override public void onActivityCreated(Activity x, android.os.Bundle b) {}
            @Override public void onActivityStarted(Activity x) {}
            @Override public void onActivityResumed(Activity x) {}
            @Override public void onActivityStopped(Activity x) {}
            @Override public void onActivitySaveInstanceState(Activity x, android.os.Bundle b) {}
            @Override public void onActivityDestroyed(Activity x) { if (x == a) { a.getApplication().unregisterActivityLifecycleCallbacks(this); Session.finish("normal"); SaveGuard.stop(a); } }
        });
    }

    private static String titleId(Activity a) { return String.valueOf(a.getIntent().getStringExtra("title_id")); }

    /** ModsPanel.build: the Peanuts tab's rows into box (true when the tab shown is the Peanuts tab) */
    static boolean build(Activity a, LinearLayout box, String name) {
        if (!TAB.equals(name)) return false;
        String id = titleId(a);
        PeanutsTab.fill(a, box, new PeanutsTab.Host() {
            @Override public String titleId() { return id; }
            @Override public boolean guardOn() { return SaveGuard.on(a, id); }
            @Override public void guard(boolean on) { SaveGuard.on(a, id, on); }
            @Override public int guardCount() { return SaveGuard.thisSession(); }
            @Override public long guardLast() { return SaveGuard.lastAt(); }
            @Override public void guardListen(Runnable r) { SaveGuard.listen(r); }
            @Override public String guardNote() { return SaveGuard.problem(); }
            @Override public int powerBudget() { return Prefs.powerBudget(a, id); }
            @Override public void powerBudget(int deci) { Prefs.powerBudget(a, id, deci); }   // EMU NATIVE: the panel syncs this game's pref
        });
        return true;
    }

    /** What the session report names as its settings: the cap in effect, Battery target's profile and goal, the Peanuts tab's switches */
    private static String settings(Activity a, String id) {
        StringBuilder s = new StringBuilder();
        int cap = caps == null ? -1 : caps.current();
        if (cap == 0) s.append("the game's own frame rate"); else if (cap > 0) s.append(cap).append(" fps cap");
        int p = Power.profile(a), g = Power.goal();
        if (p >= 0) s.append(s.length() > 0 ? ", " : "").append(Power.NAMES[p]);
        if (g > 0) s.append(s.length() > 0 ? ", " : "").append("play for ").append(dev.peanuts.ui.GameStats.duration(g));
        if (Prefs.fgQuality(a)) s.append(s.length() > 0 ? ", " : "").append("EmuFlow Quality");
        if (Power.budget() > 0) s.append(s.length() > 0 ? ", " : "").append("power budget ").append(Prefs.powerBudgetLabel(Power.budget()));
        if (ShaderWatch.on(a, id)) s.append(s.length() > 0 ? ", " : "").append("learning shaders");
        if (SaveGuard.on(a, id)) s.append(s.length() > 0 ? ", " : "").append("save guard");
        return s.toString();
    }


    /** Schema 2 structured config, canonical key order so Session's config_hash is stable. Values are the chosen/effective start config. */
    private static String config(Activity a, String id) {
        int capCurrent = caps == null ? -1 : caps.current();
        int capChosen = caps == null ? -1 : caps.chosen();
        int uiMode = -1;
        try {
            android.app.UiModeManager um = (android.app.UiModeManager) a.getSystemService(android.content.Context.UI_MODE_SERVICE);
            if (um != null) uiMode = um.getCurrentModeType();
        } catch (RuntimeException ignored) {}
        boolean dex = uiMode == android.content.res.Configuration.UI_MODE_TYPE_DESK;
        return "{"
                + "\"cold_phone\":" + Prefs.coldPhone(a)
                + ",\"cold_adaptive_shadow\":" + Prefs.coldAdaptiveShadow(a)
                + ",\"cold_adaptive\":" + Prefs.coldAdaptiveShadow(a)
                + ",\"cold_adaptive_rollback\":" + coldRollback(a, id)
                + ",\"game_owned\":" + (a instanceof GameActivity && ((GameActivity) a).gameOwnedAtStart())
                + ",\"cold_adaptive_res_eligible\":" + resEligible(a, id)
                + ",\"cold_adaptive_max_eligible\":" + (userValue(a, id, "DM_FG_QUALITY") == null)
                + ",\"cold_adaptive_prewarm_eligible\":" + !"0".equals(userValue(a, id, "DM_PREWARM_THROTTLE"))
                + ",\"cold_adaptive_floor_eligible\":" + (userValue(a, id, "DM_VK_GPU_FLOOR") == null && userValue(a, id, "DM_VK_GPU_FLOOR_AUTO") == null)
                + ",\"cap_chosen\":" + capChosen
                + ",\"cap_current\":" + capCurrent
                + ",\"window\":\"" + esc(Prefs.gameWindow(a, id)) + "\""
                + ",\"resolution_choice\":\"" + esc(Prefs.resolutionChoice(a, id)) + "\""
                + ",\"upscaler\":\"" + esc(GameUpscaler.MODES[GameUpscaler.mode(a, id)]) + "\""
                + ",\"emuflow_max\":" + Prefs.fgQuality(a)
                + ",\"driver_choice\":\"" + esc(String.valueOf(Prefs.driverChoice(a, id))) + "\""
                + ",\"power_budget_deciw\":" + Prefs.powerBudget(a, id)
                + ",\"adaptive_resolution\":" + Prefs.adaptiveRes(a, id)
                + ",\"thermal_cap\":" + Prefs.thermalCap(a, id)
                + ",\"frame_pacing\":" + Prefs.framePacing(a, id)
                + ",\"display_hz\":" + Prefs.displayMaxHz(a)
                + ",\"dex_detected\":" + dex
                + ",\"ui_mode_type\":" + uiMode
                + "}";
    }

    private static String userValue(Activity a, String id, String key) {
        return a instanceof GameActivity ? ((GameActivity) a).coldAdaptUserValue(id, key) : null;
    }
    private static boolean coldRollback(Activity a, String id) {
        return a instanceof GameActivity && ((GameActivity) a).coldAdaptRollback(id);
    }
    private static boolean resEligible(Activity a, String id) {
        String adaptive = userValue(a, id, "DM_ADAPTIVE_RES");
        return !Prefs.drsGame(id) && ResPresets.presets(Profile.of(id)).isEmpty()
                && !"0".equals(adaptive) && userValue(a, id, "DM_ADAPTIVE_RES_FORCE") == null;
    }

    private static String esc(String v) { return v == null ? "" : v.replace("\\", "\\\\").replace("\"", "\\\""); }

    /**
     * The running game's frame rate cap, as Performance's Frame rate cap sets it (SidePanel.perf): a game with a frame limit (Prefs.limited) takes the limits
     * this screen offers (Prefs.paceOffered) live unless it started at its own rate or the limit needs a restart; another game takes the caps Performance
     * enables (Prefs.offeredCaps), 0 its own rate. Caps are given as frame rates: a limited game's saved 0 is 60.
     */
    static final class FpsCaps implements Power.Caps {
        private final Activity a;
        private final String id;
        private int now = -1, nowSaved;   // the limit set last, and the saved one then: Performance changing it makes the saved one count again

        FpsCaps(Activity a, String id) { this.a = a; this.id = id; }

        private boolean limited() { return Prefs.limited(id); }

        @Override public int[] live() {
            TreeSet<Integer> out = new TreeSet<>();
            if (limited()) {
                GameActivity g = a instanceof GameActivity ? (GameActivity) a : null;
                if (g == null || g.gameOwnedAtStart()) return new int[0];   // started at its own rate: a limit only at the next start
                for (int v : Prefs.paceOffered(a, id)) if (v != FrameRateCaps.GAME_OWNED && !g.fpsRestartRequired(v)) out.add(v <= 0 ? 60 : v);
            } else {
                for (int v : Prefs.offeredCaps(a, id)) if (v >= 0) out.add(v);
            }
            int[] r = new int[out.size()]; int i = 0;
            for (int v : out) r[i++] = v;
            return r;
        }

        @Override public int current() {
            try {
                if (limited()) {   // the limit set last (a goal's step is not saved), else the saved one
                    int v = Prefs.paceCap(a, id);
                    if (now >= 0 && v == nowSaved) return now;
                    return v == FrameRateCaps.GAME_OWNED ? 0 : v <= 0 ? 60 : v;
                }
                if (Prefs.ownRate(a, id)) return 0;
                int live = Integer.parseInt(Native.fpsCapStatus().split(" ")[0]);
                return live >= 0 ? live : Math.max(0, Prefs.fpsCap(a, id));
            } catch (RuntimeException | UnsatisfiedLinkError e) { return -1; }
        }

        @Override public int chosen() {
            try {
                if (limited()) { int v = Prefs.paceCap(a, id); return v == FrameRateCaps.GAME_OWNED ? 0 : v <= 0 ? 60 : v; }
                return Prefs.ownRate(a, id) ? 0 : Math.max(0, Prefs.fpsCap(a, id));
            } catch (RuntimeException e) { return current(); }
        }

        @Override public boolean thermalHeld() {
            try { float[] rate = new float[8]; return Native.fps(rate) && rate[7] == 1; }
            catch (RuntimeException | UnsatisfiedLinkError e) { return false; }
        }

        @Override public void set(int fps, boolean keep) {
            try {
                if (limited()) {
                    int saved = fps == 60 ? 0 : fps, hz = Prefs.displayMaxHz(a);   // a limited game's 60 is saved as 0 (FrameRateCaps.normalize)
                    if (keep) Prefs.fpsCap(a, id, saved);
                    Native.fpsLimitSet(FrameRateCaps.limitRate(saved, hz));
                    Profile p = Profile.of(id);
                    if (p != null && p.usesFpsModeTarget()) Native.fpsCapSet(p.fpsModeTarget(FrameRateCaps.onScreen(saved, hz)));
                } else {
                    if (keep) Prefs.fpsCap(a, id, fps);
                    Native.fpsCapSet(fps);
                }
                now = fps;
                if (limited()) nowSaved = Prefs.paceCap(a, id);
                Native.note("battery target: frame rate cap " + (fps == 0 ? "the game's own" : fps + " fps") + (keep ? "" : " (the goal)"));
            } catch (UnsatisfiedLinkError e) { now = fps; }
        }
    }
}
