package dev.peanuts.ingame;

import java.util.Arrays;

import dev.peanuts.ui.GameStats;

/** The quick menu's Peanuts tab on the JVM (no argument; prints "ok" or throws): Battery target's caps and steps (PowerPlan), the session's 1% low */
public final class PeanutsTabJvmTest {
    private static void eq(Object got, Object want, String what) {
        if (got == null ? want != null : !got.equals(want)) throw new AssertionError(what + ": got " + got + ", want " + want);
    }

    private static String s(int[] v) { return Arrays.toString(v); }

    public static void main(String[] args) {
        int[] other = {0, 15, 20, 30, 40, 45, 60, 90, 120};   // a game without a frame limit, on a 120 Hz screen
        eq(s(PowerPlan.range(other, PowerPlan.BATTERY)), "[20, 30]", "Battery: 20 to 30");
        eq(s(PowerPlan.range(other, PowerPlan.BALANCED)), "[20, 30, 40]", "Balanced: 20 to 40");
        eq(s(PowerPlan.range(other, PowerPlan.MAX)), "[20, 30, 40, 45, 60, 0]", "Max: up to 60, the game's own rate last, never the experimental rates");
        eq(PowerPlan.start(PowerPlan.range(other, PowerPlan.BATTERY), PowerPlan.BATTERY), 20, "Battery starts at its lowest");
        eq(PowerPlan.start(PowerPlan.range(other, PowerPlan.BALANCED), PowerPlan.BALANCED), 30, "Balanced starts nearest 30");
        eq(PowerPlan.start(PowerPlan.range(other, PowerPlan.MAX), PowerPlan.MAX), 0, "Max lets the game run at its own rate");

        int[] limited = {60, 30, 20};   // a game with a frame limit that started limited: no own rate, unsorted as offered
        eq(s(PowerPlan.range(limited, PowerPlan.MAX)), "[20, 30, 60]", "a limited game's Max is 60");
        eq(PowerPlan.start(PowerPlan.range(limited, PowerPlan.MAX), PowerPlan.MAX), 60, "a limited game's Max");
        eq(PowerPlan.start(PowerPlan.range(new int[0], PowerPlan.BALANCED), PowerPlan.BALANCED), -1, "a game that takes no cap now");
        eq(s(PowerPlan.range(new int[] {0}, PowerPlan.BATTERY)), "[]", "a game that runs only at its own rate has nothing for Battery");

        int[] r = PowerPlan.range(other, PowerPlan.BALANCED);   // [20, 30, 40]
        long twoHours = 2 * 3_600_000L;
        // 20 Wh left for 2 h: a budget of 10 W
        eq(PowerPlan.step(r, 30, 12f, 20.0, twoHours), 20, "over the budget: a cap down");
        eq(PowerPlan.step(r, 30, 10.4f, 20.0, twoHours), -1, "within 5 % over: left alone");
        eq(PowerPlan.step(r, 30, 7.0f, 20.0, twoHours), 40, "far enough under that 40 fps still fits (7 W at 30 is about 9.3 W at 40): a cap up");
        eq(PowerPlan.step(r, 30, 9.0f, 20.0, twoHours), -1, "under, but 40 fps would draw about 11.6 W (base does not grow): no swing up and back");
        eq(PowerPlan.step(r, 40, 5f, 20.0, twoHours), -1, "the top of the range stays");
        eq(PowerPlan.step(r, 20, 15f, 20.0, twoHours), -1, "the bottom of the range stays");
        eq(PowerPlan.step(r, 60, 9f, 20.0, twoHours), 30, "a cap outside the range goes to the one nearest 30 first");
        int[] max = PowerPlan.range(other, PowerPlan.MAX);
        eq(PowerPlan.step(max, 60, 5f, 20.0, twoHours), 0, "the game's own rate counts as 60: up from 60 when it fits");
        eq(PowerPlan.step(max, 0, 12f, 20.0, twoHours), 60, "down from the game's own rate");
        eq(PowerPlan.step(r, 30, Float.NaN, 20.0, twoHours), -1, "no power reading");
        eq(PowerPlan.step(r, 30, 12f, Double.NaN, twoHours), -1, "no battery reading");
        eq(PowerPlan.step(r, 30, 12f, 20.0, 50_000), -1, "under a minute of the goal left");
        eq(PowerPlan.step(new int[0], 30, 12f, 20.0, twoHours), -1, "nothing to move");

        // Power budget (EMU NATIVE): the same step against watts typed in, inside a ceiling. The budget is a hard ceiling: over it steps
        // down even below 30 fps, and the panel/overlay say the watts are not enough for 30 and to raise them (Power.line/holding)
        eq(PowerPlan.stepBudget(r, 30, 6f, 5.0), 20, "budget: 6 W on a 5 W budget cannot sustain 30: a cap down, no hold-30 band");
        eq(PowerPlan.stepBudget(r, 30, 7f, 5.0), 20, "budget: well over 5 W: a cap down");
        eq(PowerPlan.stepBudget(r, 30, 5.2f, 5.0), -1, "budget: within 5 % over (hysteresis, so the cap does not swing): left alone");
        eq(PowerPlan.stepBudget(r, 20, 9f, 5.0), -1, "budget: the 20 fps floor stays even when unmeetable");
        eq(s(PowerPlan.capRange(max, 30)), "[20, 30]", "budget: never above the chosen cap / saver / thermal ceiling");
        eq(s(PowerPlan.capRange(max, 60)), "[20, 30, 40, 45, 60, 0]", "budget: own rate counts as 60 under a 60 ceiling");
        eq(PowerPlan.stepBudget(PowerPlan.capRange(max, 30), 30, 2f, 5.0), -1, "budget: no step up past the ceiling however cool");
        // Recovery (device report: 3 W dropped to 20 and raising the watts never brought 30 back): the step-up prediction uses the same 105 %
        // as the step down, not 95 % on top of whole-phone watts grown linearly, which trapped the cap at the floor
        eq(PowerPlan.stepBudget(r, 20, 4f, 6.0), 30, "budget raised to 6 W, 4 W at 20 predicts 5.4 W at 30 (base does not grow): a cap up");
        eq(PowerPlan.stepBudget(r, 20, 4f, 5.0), -1, "budget 5 W, 30 fps predicts 5.4 W, outside 105 %: stays");
        // Device screenshots: 3.5 W budget sat at 20 fps drawing 2.4 W, then 4.0 W drawing 2.6 W; linear prediction (3.6/3.9 W, on a stale
        // average higher still) trapped recovery. Base-aware prediction steps back up at once
        eq(PowerPlan.stepBudget(r, 20, 2.4f, 3.5), 30, "screenshot: 2.4 W actual under a 3.5 W budget predicts 3.0 W at 30: a cap up");
        eq(PowerPlan.stepBudget(r, 20, 2.6f, 4.0), 30, "screenshot: 2.6 W actual under a 4.0 W budget: a cap up");
        eq(PowerPlan.stepBudget(r, 20, 3.0f, 4.0), 30, "stale 3.0 W average at 20 under 4.0 W predicts 3.9 W at 30, not linear 4.5 W: a cap up");
        // Hard ceiling (device ask): 3 W that cannot sustain 30 caps at 20 and says so; the player raises to 3.5, and if that sustains 30 it stays
        eq(PowerPlan.stepBudget(r, 30, 4.0f, 3.0), 20, "3 W budget, 4.0 W at 30: not enough for 30, capped 20 hard");
        eq(PowerPlan.stepBudget(r, 20, 2.8f, 3.0), -1, "3 W budget, 2.8 W at 20 predicts 3.6 W at 30: stays capped, panel says raise watts");
        eq(PowerPlan.stepBudget(r, 20, 2.6f, 3.5), 30, "raised to 3.5 W, 2.6 W at 20 predicts 3.3 W at 30: back up promptly, and stays");
        eq(PowerPlan.stepBudget(r, 30, 3.4f, 3.5), -1, "3.5 W budget sustaining 30 at 3.4 W: left alone");
        eq(PowerPlan.stepBudget(r, 30, 6f, 3.0), 20, "3 W budget, 6 W at 30: capped 20 even though 20 fps still draws over 3 W (floor honesty line)");
        eq(PowerPlan.stepBudget(r, 30, 4.0f, 3.5), 20, "3.5 W budget, 4.0 W at 30 is over the hard ceiling: a cap down, no near-budget band");
        eq(PowerPlan.stepBudget(r, 40, 9f, 3.0), 30, "above 30 the steps down walk toward the budget one cap at a time");

        // The session's 1% low from its frame times by 0.25 ms (Session's histogram)
        long[] h = new long[401];
        eq(Float.isNaN(GameStats.low1(h, 0.25f)), true, "no frame");
        h[66] = 990;   // 16.5 to 16.75 ms
        h[132] = 10;   // 33 to 33.25 ms: exactly 1 % of 1000
        eq(GameStats.low1(h, 0.25f), 1000f / 33.25f, "the slowest 1 %, by the upper edge of its bucket");
        h[132] = 9;
        eq(GameStats.low1(h, 0.25f), 1000f / 16.75f, "9 slow frames of 999 are under 1 %: the 1 % reaches the 60 fps frames");
        h[400] = 20;   // 100 ms and over
        eq(GameStats.low1(h, 0.25f), 1000f / 100.25f, "the last bucket holds every slower frame");
        System.out.println("ok");
    }
}
