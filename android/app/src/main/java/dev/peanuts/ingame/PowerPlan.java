package dev.peanuts.ingame;

import java.util.ArrayList;
import java.util.List;

/**
 * Power's rules without Android (PowerPlanJvmTest): which frame rate caps a profile may use, the cap a profile starts at, and one step of the play-time
 * goal. Caps are frame rates, ascending, 0 = the game's own rate (always last).
 */
final class PowerPlan {
    private PowerPlan() {}

    static final int BATTERY = 0, BALANCED = 1, MAX = 2;

    /** The caps a profile may use, from the ones the game takes now: Battery 20 to 30, Balanced 20 to 40, Max every cap up to 60 and the game's own rate */
    static int[] range(int[] live, int profile) {
        List<Integer> out = new ArrayList<>();
        for (int v : live) {
            if (v == 0) continue;
            if (v < 20 || v > 60) continue;   // under 20 is no game; over 60 stays Performance's own (marked experimental there)
            if (profile == BATTERY && v > 30) continue;
            if (profile == BALANCED && v > 40) continue;
            out.add(v);
        }
        java.util.Collections.sort(out);
        if (profile == MAX) for (int v : live) if (v == 0) { out.add(0); break; }
        int[] r = new int[out.size()];
        for (int i = 0; i < r.length; i++) r[i] = out.get(i);
        return r;
    }

    /** The cap a profile is set to when picked: Battery its lowest, Balanced the nearest to 30, Max its highest (the game's own rate if it takes that); -1 none */
    static int start(int[] r, int profile) {
        if (r.length == 0) return -1;
        return profile == MAX ? r[r.length - 1] : profile == BATTERY ? r[0] : near(r, 30);
    }

    static int near(int[] r, int want) {
        int best = -1;
        for (int v : r) if (v != 0 && (best < 0 || Math.abs(v - want) < Math.abs(best - want))) best = v;
        return best < 0 ? r[0] : best;
    }

    /**
     * One step of the goal: the cap to set now, or -1 to leave it. The budget is the energy left spread over the goal's time left. A session drawing more than
     * 5 % over it goes one cap down; one cap up only when the power predicted at the next cap would stay under that same 105 % (so the cap does not swing
     * between two steps). The prediction grows only the draw above the phone's base (screen and idle, about 1.2 W) with the frame rate: growing whole-phone
     * watts linearly trapped a raised budget at the floor on device (2.4 W actual at 20 fps under a 3.5 W budget predicted 3.6 W at 30 and stayed, and the
     * 20-second average behind it was staler still), when the screen's share does not grow with the cap at all.
     * The game's own rate counts as 60 for that. A cap outside the range goes to the one nearest 30 first. Nothing with under a
     * minute of the goal left, or without a reading.
     */
    static int step(int[] r, int cur, float watts, double whLeft, long leftMs) {
        if (Double.isNaN(whLeft) || whLeft <= 0 || leftMs <= 60_000) return -1;
        return stepBudget(r, cur, watts, whLeft / (leftMs / 3_600_000.0), false);
    }

    /** The draw predicted at another cap: the base (screen and idle) stays, only the rest grows or shrinks with the frame rate */
    static double predicted(float watts, int from, int to) {
        double base = Math.min(1.2, watts * 0.6);
        return base + (watts - base) * rate(to) / rate(from);
    }

    /** The caps at or under a ceiling (the chosen cap, Battery saver's 30, the thermal cap's 30 while hot; 0 = the game's own rate, counted 60):
     *  a power budget only ever steps below what the player chose, never above it */
    static int[] capRange(int[] r, int ceiling) {
        if (ceiling <= 0) return r;
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int v : r) if (rate(v) <= ceiling) out.add(v);
        int[] o = new int[out.size()];
        for (int i = 0; i < o.length; i++) o[i] = out.get(i);
        return o;
    }

    /** One step against a watt budget typed in (Power budget, EMU NATIVE): the goal's rules with the budget given, not derived, and 30 fps held first */
    static int stepBudget(int[] r, int cur, float watts, double budget) { return stepBudget(r, cur, watts, budget, true); }

    private static int stepBudget(int[] r, int cur, float watts, double budget, boolean hold30) {
        if (r.length == 0 || Float.isNaN(watts) || watts <= 0 || Double.isNaN(budget) || budget <= 0) return -1;
        int at = -1;
        for (int i = 0; i < r.length; i++) if (r[i] == cur) at = i;
        if (at < 0) return near(r, 30);
        if (watts > budget * 1.05) {
            if (at == 0) return -1;
            int next = r[at - 1];
            // Crossing below 30 only when the draw is well over the budget and the predicted draw there can meet it (EMU NATIVE, device
            // screenshots: a 3.5 W budget dropped to 20 fps, then sat there drawing 2.4 W): a draw merely close to the budget holds 30 and
            // says so (Power.line), and at a 3 W budget a phone drawing 6 W at 30 would still draw about 4.4 W at 20, so dropping only
            // loses smoothness without meeting the budget either way
            if (hold30 && rate(cur) >= 30 && rate(next) < 30
                    && (watts <= budget * 1.25 || predicted(watts, cur, next) > budget * 1.05)) return -1;
            return next;
        }
        if (at < r.length - 1 && predicted(watts, cur, r[at + 1]) < budget * 1.05) return r[at + 1];
        return -1;
    }

    private static double rate(int cap) { return cap == 0 ? 60 : cap; }
}
