package dev.peanuts.ingame;

import java.util.Arrays;

/**
 * Cold adaptativo Phase 0 state machine: shadow only. It receives one sample every two seconds and decides the state and
 * lever it would have used; it has no Android, env, ctl, cap or preference access and therefore cannot act.
 *
 * Anti-flapping rules from the 2026-12-19 BOTW log (50 changes in 55 readings): a 120 s gameplay grace, sustained
 * streaks instead of single readings, exit hysteresis, and at least 30 s between state/lever changes. Entering
 * HOT_HOLD is the one exception to the dwell: thermal status 3 or headroom at least 1.0 is real critical heat.
 */
public final class ColdAdaptiveShadow {
    static final long SAMPLE_MS = 2_000;
    static final long GRACE_MS = 120_000;
    static final long MIN_CHANGE_MS = 30_000;
    static final long MAX_SAMPLE_GAP_MS = 6_000;
    static final int MIN_FRESH_FRAMES = 30; // at least about 15 game fps in a two-second sample; pauses/menus do not decide

    static final double RECOVER_PACING_BELOW = 98.0;
    static final double RECOVER_SEVERE_BELOW = 95.0;
    static final double RECOVER_EXIT_AT_LEAST = 99.0;
    static final int RECOVER_SAMPLES = 5;        // 10 s below 98
    static final int RECOVER_SEVERE_SAMPLES = 3; // 6 s below 95
    static final int RECOVER_EXIT_SAMPLES = 8;   // 16 s at or above 99, plus the 30 s dwell

    static final float WARMING_HEADROOM_AT_LEAST = 0.88f;
    static final float WARMING_EXIT_HEADROOM_AT_MOST = 0.84f;
    static final int WARMING_HEADROOM_SAMPLES = 15; // 30 s
    static final int WARMING_SLOPE_SAMPLES = 8;     // 16 s, on top of the smoothed minute slope
    static final int WARMING_EXIT_SAMPLES = 8;
    static final int WARMING_SLOPE_AT_LEAST = 4;    // smoothed SoC degrees over about a minute
    static final int WARMING_EXIT_SLOPE_AT_MOST = 1;

    static final float SHED_HEADROOM_AT_LEAST = 0.95f;
    static final float SHED_EXIT_HEADROOM_BELOW = 0.90f;
    static final int SHED_SAMPLES = 3;       // 6 s of thermal 2+, headroom 0.95+, or watts over budget
    static final int SHED_EXIT_SAMPLES = 8;  // 16 s cool, plus the 30 s dwell
    static final int HOT_EXIT_SAMPLES = 8;

    private String state = "STEADY", lever = "none", reason = "start";
    private int changes;
    private long gameplayMs, lastSampleMs, stateSinceMs, lastChangeMs;
    private int pacingBad, pacingSevere, pacingGood;
    private int headroomWarm, headroomCool, slopeWarm, slopeCool;
    private int shedHeat, shedCool, hotCool;

    public void reset(long now) {
        state = "STEADY"; lever = "none"; reason = "start"; changes = 0;
        gameplayMs = 0; lastSampleMs = 0; stateSinceMs = now; lastChangeMs = now;
        resetStreaks();
    }

    private void resetStreaks() {
        pacingBad = pacingSevere = pacingGood = 0;
        headroomWarm = headroomCool = slopeWarm = slopeCool = 0;
        shedHeat = shedCool = hotCool = 0;
    }

    public String state() { return state; }
    public String lever() { return lever; }
    public String reason() { return reason; }
    public int changes() { return changes; }
    public long gameplayMs() { return gameplayMs; }
    public boolean graceDone() { return gameplayMs > GRACE_MS; }

    /**
     * One two-second sample. Returns true only when the shadow state or lever actually changed.
     * even is pacing percent (NaN without a reading); budget is deciwatts, 0 off.
     */
    public boolean update(long now, int fresh, double even, int thermal, float headroom, int socSlope,
                          float watts30, boolean charging, int budgetDeciW, boolean emuFlowMax) {
        if (fresh < MIN_FRESH_FRAMES) { resetStreaks(); lastSampleMs = now; return false; }
        if (lastSampleMs > 0 && now - lastSampleMs > MAX_SAMPLE_GAP_MS) {
            // A pause/background gap: the first sample back proves nothing about the stretch before it.
            resetStreaks(); lastSampleMs = now; return false;
        }
        lastSampleMs = now;
        gameplayMs += SAMPLE_MS;
        if (gameplayMs <= GRACE_MS) { resetStreaks(); return false; }

        boolean wattsOver = !charging && budgetDeciW > 0 && !Float.isNaN(watts30) && watts30 > budgetDeciW / 10f * 1.05f;
        pacingBad = !Double.isNaN(even) && even < RECOVER_PACING_BELOW ? pacingBad + 1 : 0;
        pacingSevere = !Double.isNaN(even) && even < RECOVER_SEVERE_BELOW ? pacingSevere + 1 : 0;
        pacingGood = !Double.isNaN(even) && even >= RECOVER_EXIT_AT_LEAST ? pacingGood + 1 : 0;
        headroomWarm = !Float.isNaN(headroom) && headroom >= WARMING_HEADROOM_AT_LEAST ? headroomWarm + 1 : 0;
        headroomCool = Float.isNaN(headroom) || headroom <= WARMING_EXIT_HEADROOM_AT_MOST ? headroomCool + 1 : 0;
        slopeWarm = socSlope >= WARMING_SLOPE_AT_LEAST ? slopeWarm + 1 : 0;
        slopeCool = socSlope <= WARMING_EXIT_SLOPE_AT_MOST ? slopeCool + 1 : 0;
        shedHeat = thermal >= 2 || (!Float.isNaN(headroom) && headroom >= SHED_HEADROOM_AT_LEAST) || wattsOver ? shedHeat + 1 : 0;
        shedCool = thermal <= 1 && (Float.isNaN(headroom) || headroom < SHED_EXIT_HEADROOM_BELOW) && !wattsOver ? shedCool + 1 : 0;
        hotCool = thermal <= 1 && (Float.isNaN(headroom) || headroom < SHED_HEADROOM_AT_LEAST) ? hotCool + 1 : 0;

        String next, nextLever, nextReason;
        if (thermal >= 3 || (!Float.isNaN(headroom) && headroom >= 1.0f)) {
            next = "HOT_HOLD"; nextLever = emuFlowMax ? "emuflow_max_to_cold+prewarm_pause" : "prewarm_pause"; nextReason = "thermal_critical";
        } else if ("HOT_HOLD".equals(state) && hotCool < HOT_EXIT_SAMPLES) {
            next = state; nextLever = lever; nextReason = reason;
        } else if (pacingSevere >= RECOVER_SEVERE_SAMPLES || pacingBad >= RECOVER_SAMPLES) {
            next = "RECOVER"; nextLever = "revert_last_then_floor_auto_25_50"; nextReason = "pacing";
        } else if ("RECOVER".equals(state) && pacingGood < RECOVER_EXIT_SAMPLES) {
            next = state; nextLever = lever; nextReason = reason;
        } else if (shedHeat >= SHED_SAMPLES) {
            boolean longShed = "SHED".equals(state) && now - stateSinceMs >= 60_000;
            next = "SHED"; nextLever = longShed && emuFlowMax ? "emuflow_max_to_cold" : "resolution_quarter_step";
            nextReason = thermal >= 2 ? "thermal" : !Float.isNaN(headroom) && headroom >= SHED_HEADROOM_AT_LEAST ? "headroom" : "power_budget";
        } else if ("SHED".equals(state) && shedCool < SHED_EXIT_SAMPLES) {
            next = state; nextLever = lever; nextReason = reason;
        } else if (headroomWarm >= WARMING_HEADROOM_SAMPLES || slopeWarm >= WARMING_SLOPE_SAMPLES) {
            next = "WARMING"; nextLever = "prepare_resolution_quarter_step";
            nextReason = slopeWarm >= WARMING_SLOPE_SAMPLES ? "soc_slope" : "headroom";
        } else if ("WARMING".equals(state) && (headroomCool < WARMING_EXIT_SAMPLES || slopeCool < WARMING_EXIT_SAMPLES)) {
            next = state; nextLever = lever; nextReason = reason;
        } else {
            next = "STEADY"; nextLever = "none"; nextReason = "within_budget";
        }

        if (next.equals(state) && nextLever.equals(lever)) return false;
        if (!"HOT_HOLD".equals(next) && now - lastChangeMs < MIN_CHANGE_MS) return false;
        state = next; lever = nextLever; reason = nextReason; changes++;
        stateSinceMs = now; lastChangeMs = now;
        return true;
    }

    /** Smoothed SoC slope: median of the newest five qualified samples minus median of the oldest five in the ring. */
    public static int smoothedSlope(int[] ring, int count, int none) {
        if (ring == null || count < ring.length) return 0;
        int first = median(ring, 0, 5, none), last = median(ring, ring.length - 5, 5, none);
        return first == none || last == none ? 0 : last - first;
    }

    private static int median(int[] ring, int from, int length, int none) {
        int[] valid = new int[length];
        int n = 0;
        for (int i = from; i < from + length; i++) if (ring[i] != none) valid[n++] = ring[i];
        if (n < 3) return none;
        Arrays.sort(valid, 0, n);
        return valid[n / 2];
    }
}
