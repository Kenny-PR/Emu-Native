package dev.peanuts.ingame;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Battery target (the quick menu's Peanuts tab; igawa6/peanuts-native#477): three profiles and a time to play for, over the one lever that moves the power
 * most and changes nothing else in the picture, the frame rate cap. Max lets the game run up to 60 or at its own rate, Balanced holds 30 (or the next cap the
 * game takes), Battery the lowest cap the game takes from 20 up. A profile is kept per game, its cap as Performance keeps one. With a time to play for
 * ("Play for 2h 30m", this session only) Peanuts compares, every 30 seconds, the power the game draws (Session.average) with the budget the battery's energy
 * left gives for the time left, and moves the cap one step down or up inside the profile's range (PowerPlan); those steps are this session's only. The caps
 * and how they are set are Performance's own (dev.peanuts.app.InGamePeanuts.FpsCaps), so a game that takes a cap only at its next start is left alone.
 */
public final class Power {
    private Power() {}

    /** The frame rate caps this game takes while it runs (0 = the game's own rate), the one in effect (-1 unknown), and setting one (keep: also as the game's
     *  Frame rate cap for its next start, as Performance keeps it; the goal's steps are this session's only) */
    public interface Caps {
        int[] live();
        int current();
        /** The rate the game is held to now, 0 its own: a chosen 120 is 60 on a 60 Hz screen, 45 is 30 in a game that takes whole frames only */
        int running();
        void set(int fps, boolean keep);
        /** The cap the player chose (saved; 0 = the game's own rate): a power budget never steps above it */
        default int chosen() { return current(); }
        /** The thermal cap is holding 30 now: it wins, the budget never raises the cap above 30 while hot */
        default boolean thermalHeld() { return false; }
    }

    public static final int BATTERY = PowerPlan.BATTERY, BALANCED = PowerPlan.BALANCED, MAX = PowerPlan.MAX;
    public static final String[] NAMES = {"Battery", "Balanced", "Max"};
    /** The goal's steps (minutes): off, then 30 minutes to 5 hours */
    public static final int[] GOALS = {0, 30, 45, 60, 90, 120, 150, 180, 240, 300};
    /** The power budget's steps (deciwatts): off, then 3.0 to 10.0 W in 0.5 W steps (EMU NATIVE) */
    public static final int[] BUDGETS = {0, 30, 35, 40, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90, 95, 100};

    static final long EVERY_MS = 30_000;
    /** A budget picked live is judged this soon, not at the next half minute (each -/+ press used to restart the 30 s wait, so raising the watts
     *  looked stuck at the floor, and even 2 s with the 20-second average behind it felt like nothing happened on device) */
    static final long PROMPT_MS = 500;
    /** While the budget holds the cap below the chosen one and the draw is inside it, re-judge this often so recovery is prompt;
     *  over budget it waits the half minute, so a step down is never chased by a stale average into another */
    static final long RECHECK_MS = 5_000;
    /** The power the goal compares: the last 20 seconds (the first 10 after a step still drew at the old cap) */
    static final int SAMPLES = 10;
    /** A live budget change is judged on the last 6 seconds: the 20-second average still carries the old cap's draw and trapped recovery */
    static final int PROMPT_SAMPLES = 3;
    private static boolean prompt;   // the next tick is a live change's prompt judgement
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static Caps caps;
    private static Context app;
    private static String titleId = "";
    private static int goal;        // minutes, 0 none: this session's, so a new start does not hold a time set days ago
    private static long goalFrom;   // when it was set (elapsedRealtime)
    private static int budget;      // deciwatts, 0 off (Power budget, EMU NATIVE): from Settings > Graphics > Performance, a game can have its own
    private static int coldCeiling;   // Cold phone mode's 30 while it is on, 0 none: the budget works inside saver's range

    /** InGamePeanuts.attach: the screen made anew keeps the goal; another game in this process starts without one */
    public static void attach(Context c, String tid, Caps cs) { attach(c, tid, cs, 0, 0); }

    /** attach with the Power budget in effect for this game (deciwatts, 0 off) and Cold phone mode's ceiling (30, 0 none) */
    public static void attach(Context c, String tid, Caps cs, int budgetDeci, int ceiling) {
        app = c.getApplicationContext();
        if (!tid.equals(titleId)) goal = 0;
        titleId = tid;
        caps = cs;
        budget = budgetDeci;
        coldCeiling = ceiling;
        UI.removeCallbacks(TICK);
        if (goal > 0 || budget > 0) UI.postDelayed(TICK, EVERY_MS);
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("peanuts_panel", Context.MODE_PRIVATE); }

    /** The profile picked for this game, -1 none */
    public static int profile(Context c) { return prefs(c).getInt("power_" + titleId, -1); }
    /** The time to play for, in minutes, 0 none */
    public static int goal() { return goal; }
    /** The power budget in deciwatts, 0 off */
    public static int budget() { return budget; }

    /** A profile picked: its cap at once (the goal then works inside its range). Null when it was set, else the line that says why nothing moved */
    public static String profile(Context c, int p) {
        prefs(c).edit().putInt("power_" + titleId, p).apply();
        if (caps == null) return null;
        int[] live = caps.live();
        if (live.length == 0) return "This game changes its frame rate only at its next start, so there is nothing to move now.";
        int v = PowerPlan.start(PowerPlan.range(live, p), p);
        if (v < 0) return "This game runs only at its own frame rate, so there is nothing to move.";
        caps.set(v, true);
        return null;
    }

    /** A time picked (minutes, 0 off): the loop starts or stops. One loop owner: a goal clears the power budget (the tab clears its pref too) */
    public static void goal(int minutes) {
        goal = minutes;
        goalFrom = SystemClock.elapsedRealtime();
        if (minutes > 0) budget = 0;
        prompt = false;
        UI.removeCallbacks(TICK);
        if (minutes > 0 || budget > 0) UI.postDelayed(TICK, EVERY_MS);
    }

    /** A power budget picked live in the panel (deciwatts, 0 off; the tab syncs the game's pref): clears any play-time goal, judged promptly
     *  (PROMPT_MS, not the next half minute), and turning it off gives the chosen cap back at once instead of leaving the floor held */
    public static void budget(int deci) {
        if (deci == 0 && budget > 0) restoreCap();
        budget = deci;
        if (deci > 0) goal = 0;
        UI.removeCallbacks(TICK);
        prompt = budget > 0;
        if (budget > 0) UI.postDelayed(TICK, PROMPT_MS);
        else if (goal > 0) UI.postDelayed(TICK, EVERY_MS);
    }

    /** The budget turned off: back to the top of the range it was working in (the chosen cap, inside saver/thermal), if it was holding below it */
    private static void restoreCap() {
        if (caps == null || app == null) return;
        int[] r = range();
        if (r.length == 0) return;
        int cur = caps.current(), top = r[r.length - 1];
        if (cur >= 0 && rate(cur) < rate(top)) caps.set(top, false);
    }

    private static int rate(int cap) { return cap == 0 ? 60 : cap; }

    /** The goal's time left in ms (0 once it is over); 0 without a goal */
    static long left() { return goal <= 0 ? 0 : Math.max(0, goal * 60_000L - (SystemClock.elapsedRealtime() - goalFrom)); }

    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            boolean p = prompt; prompt = false;
            try { step(p); } catch (RuntimeException | UnsatisfiedLinkError e) { android.util.Log.w("peanuts", "power goal: " + e); }
            long delay = nextDelay();
            prompt = delay == RECHECK_MS;   // a recovery recheck is judged on recent draw too, not the stale 20-second average
            if (budget > 0 || (goal > 0 && left() > 0)) UI.postDelayed(this, delay);
        }
    };

    /** Prompt recovery while held below the chosen cap inside the budget; the half minute otherwise (and for the goal) */
    private static long nextDelay() {
        if (budget <= 0 || caps == null || app == null || Session.charging()) return EVERY_MS;
        int[] r = range();
        int cur = caps.current();
        if (r.length == 0 || cur < 0 || rate(cur) >= rate(r[r.length - 1])) return EVERY_MS;
        return Session.average(true, PROMPT_SAMPLES) <= budget / 10.0 * 1.05 ? RECHECK_MS : EVERY_MS;
    }

    /** The caps the loop may use: the profile's range (the widest with no profile picked for a budget), never above the chosen cap,
     *  Cold phone mode's 30, or the thermal cap's 30 while hot (thermal wins) */
    private static int[] range() {
        int p = profile(app);
        int[] r = PowerPlan.range(caps.live(), p < 0 ? (budget > 0 ? MAX : BALANCED) : p);
        int ceiling = budget > 0 ? (caps.chosen() == 0 ? 60 : caps.chosen()) : 0;
        if (budget > 0 && coldCeiling > 0) ceiling = ceiling <= 0 ? coldCeiling : Math.min(ceiling, coldCeiling);
        if (caps.thermalHeld()) ceiling = ceiling <= 0 ? 30 : Math.min(ceiling, 30);
        return PowerPlan.capRange(r, ceiling);
    }

    private static void step(boolean prompt) {
        if (caps == null || app == null || Session.charging()) return;   // charging: paused, the last cap holds
        if (budget > 0) {
            int[] r = range();
            int cur = caps.current();
            if (caps.thermalHeld() && cur > 30) cur = 30;   // held at 30 whatever the chosen cap says
            int v = PowerPlan.stepBudget(r, cur, Session.average(true, prompt ? PROMPT_SAMPLES : SAMPLES), budget / 10.0);
            if (v >= 0) caps.set(v, false);
            return;
        }
        if (goal <= 0) return;
        int v = PowerPlan.step(range(), caps.current(), Session.average(true, SAMPLES), Session.whLeft(), left());
        if (v >= 0) caps.set(v, false);
    }

    /** The cap the budget may reach: the chosen cap, inside Cold phone mode's 30 when that is on */
    private static int budgetCeiling() {
        int ceiling = caps.chosen() == 0 ? 60 : caps.chosen();
        if (coldCeiling > 0) ceiling = Math.min(ceiling, coldCeiling);
        return ceiling;
    }

    /** The budget is what holds the cap at cur: below what was chosen (the thermal cap holding 30 while hot is not the budget's doing) */
    private static boolean budgetHolding(int cur) {
        if (cur <= 0 || cur >= budgetCeiling()) return false;   // 0 = the game's own rate, the top: not holding
        return !(caps.thermalHeld() && cur >= 30);
    }

    /** The overlay's line, only while the budget is holding the cap below what was chosen (null otherwise: no clutter). Under 30 fps it says
     *  plainly that the watts are not enough for 30 and to raise them: the budget is a hard ceiling, so the player decides to pay more watts */
    public static String holding() {
        if (budget <= 0 || caps == null || Session.charging()) return null;
        int cur = caps.current();
        if (!budgetHolding(cur)) return null;
        if (cur < 30 && budgetCeiling() >= 30)
            return String.format(java.util.Locale.ROOT, "🔋 %.1fW not enough for 30 fps: capped %d, raise watts", budget / 10f, cur);
        return String.format(java.util.Locale.ROOT, "🔋 %.1fW, %d fps", budget / 10f, cur);
    }
    /** The frame rate cap in effect: 0 the game's own rate, -1 unknown */
    static int cap() { return caps == null ? -1 : caps.running(); }

    /** One line for the tab: the power now, the time left, and the cap Peanuts holds */
    public static String line(Context c) {
        float w = Session.watts();
        int left = Session.minutesLeft();
        StringBuilder s = new StringBuilder();
        if (Session.charging()) s.append("Charging.");
        else if (!Float.isNaN(w)) s.append(String.format(java.util.Locale.ROOT, "Now %.1f W", w)).append(left > 0 ? ", about " + dev.peanuts.ui.GameStats.duration(left) + " left." : ".");
        else if (left > 0) s.append("About ").append(dev.peanuts.ui.GameStats.duration(left)).append(" left.");
        int cur = caps == null ? -1 : caps.current();
        String at = cur == 0 ? "the game's own rate" : cur + " fps";
        if (budget > 0 && cur >= 0) {
            String b = String.format(java.util.Locale.ROOT, "%.1f W", budget / 10f);
            if (Session.charging()) s.append(s.length() > 0 ? " " : "").append("Charging: budget paused, holding ").append(at).append('.');
            else if (cur < 30 && budgetCeiling() >= 30 && budgetHolding(cur))   // hard ceiling: the watts cannot sustain 30, say so and how to get it back
                s.append(s.length() > 0 ? " " : "").append("Budget ").append(b).append(" is not enough for 30 fps: capped at ").append(at)
                        .append(". Raise the watts to get 30 fps back.");
            else if (!Float.isNaN(w) && w > budget / 10f * 1.05f)   // over budget at the floor: even 20 fps cannot meet it, say so honestly
                s.append(s.length() > 0 ? " " : "").append("Budget ").append(b).append(": holding ").append(at).append(", still above budget.");
            else s.append(s.length() > 0 ? " " : "").append("Budget ").append(b).append(", holding ").append(at).append('.');
        } else if (goal > 0 && cur >= 0) {
            long l = left();
            if (l <= 0) s.append(s.length() > 0 ? " " : "").append("The time to play for is over; the cap stays at ").append(at).append('.');
            else s.append(s.length() > 0 ? " " : "").append("To last another ").append(dev.peanuts.ui.GameStats.duration((int) Math.ceil(l / 60_000.0))).append(", Emu Native holds ").append(at).append('.');
        } else if (cur >= 0) {
            s.append(s.length() > 0 ? " " : "").append("Frame rate limit: ").append(at).append('.');
        }
        return s.toString();
    }
}
