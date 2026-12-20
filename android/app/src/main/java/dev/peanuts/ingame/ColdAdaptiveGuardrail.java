package dev.peanuts.ingame;

import java.util.ArrayList;
import java.util.List;

/**
 * Cold adaptativo Phase 2 lever staging: pure decisions, no Android/env/ctl access.
 * Session executes the returned "lever:on/off" actions. Levers are temporary session state only:
 * resolution quarter-step, EmuFlow MAX to Cold, prewarm pause, and RECOVER's GPU floor auto.
 * It never decides frame rate, power budget or driver.
 */
public final class ColdAdaptiveGuardrail {
    static final long LEVER_MS = 30_000;
    static final long MAX_AFTER_SHED_MS = 60_000;
    static final long MAX_RESTORE_STEADY_MS = 300_000;

    private boolean res, maxCold, prewarm, floor;
    private String state = "STEADY";
    private long stateSince, lastLeverMs = -LEVER_MS;
    private int actions;

    public void reset(long now) {
        res = maxCold = prewarm = floor = false;
        state = "STEADY"; stateSince = now; lastLeverMs = now - LEVER_MS; actions = 0;
    }

    public int actions() { return actions; }
    /** Pause restore: levers off and staging fresh, but the session action count stays for the report. */
    public void pauseReset(long now) { int kept = actions; reset(now); actions = kept; }
    public String applied() {
        StringBuilder s = new StringBuilder();
        if (res) s.append("res");
        if (maxCold) s.append(s.length() > 0 ? "+" : "").append("max_cold");
        if (prewarm) s.append(s.length() > 0 ? "+" : "").append("prewarm_pause");
        if (floor) s.append(s.length() > 0 ? "+" : "").append("floor_auto");
        return s.length() == 0 ? "none" : s.toString();
    }

    private void add(List<String> out, String lever, boolean on) {
        out.add(lever + ":" + (on ? "on" : "off"));
        actions++;
        if ("res".equals(lever)) res = on;
        else if ("max_cold".equals(lever)) maxCold = on;
        else if ("prewarm_pause".equals(lever)) prewarm = on;
        else if ("floor_auto".equals(lever)) floor = on;
    }

    /** Restore every temporary lever now (pause, exit, switch off, rollback). */
    public List<String> restoreAll() {
        List<String> out = new ArrayList<>();
        if (prewarm) add(out, "prewarm_pause", false);
        if (maxCold) add(out, "max_cold", false);
        if (res) add(out, "res", false);
        if (floor) add(out, "floor_auto", false);
        return out;
    }

    /**
     * One sample after ColdAdaptiveShadow.update. Eligibility is decided by the launcher config:
     * DRS/preset games and user env overrides keep their lever out of the guardrail.
     */
    public List<String> update(long now, String nextState, boolean maxOn, boolean resEligible,
                               boolean maxEligible, boolean prewarmEligible, boolean floorEligible) {
        List<String> out = new ArrayList<>();
        if (!nextState.equals(state)) { state = nextState; stateSince = now; }
        long inState = now - stateSince;

        if ("HOT_HOLD".equals(state)) {
            // Critical heat bypasses staging; every eligible shed lever holds.
            if (floor) add(out, "floor_auto", false);
            if (resEligible && !res) add(out, "res", true);
            if (maxOn && maxEligible && !maxCold) add(out, "max_cold", true);
            if (prewarmEligible && !prewarm) add(out, "prewarm_pause", true);
            if (!out.isEmpty()) lastLeverMs = now;
            return out;
        }

        if ("RECOVER".equals(state)) {
            // Pacing wins: undo shed levers at once, then give the floor a chance if pacing stays bad.
            if (prewarm) add(out, "prewarm_pause", false);
            if (maxCold) add(out, "max_cold", false);
            if (res) add(out, "res", false);
            if (!out.isEmpty()) { lastLeverMs = now; return out; }
            if (floorEligible && !floor && inState >= LEVER_MS && now - lastLeverMs >= LEVER_MS) {
                add(out, "floor_auto", true); lastLeverMs = now;
            }
            return out;
        }

        if ("SHED".equals(state)) {
            if (floor) { add(out, "floor_auto", false); lastLeverMs = now; return out; }
            if (prewarm) { add(out, "prewarm_pause", false); lastLeverMs = now; return out; }
            if (now - lastLeverMs < LEVER_MS) return out;
            if (resEligible && !res) { add(out, "res", true); lastLeverMs = now; return out; }
            if (inState >= MAX_AFTER_SHED_MS && maxOn && maxEligible && !maxCold) {
                add(out, "max_cold", true); lastLeverMs = now;
            }
            return out;
        }

        // STEADY or WARMING: release heat/floor levers; MAX returns only after five calm minutes
        // (RECOVER, pause and exit restore it sooner), so it does not flap around the SHED edge.
        if (prewarm) add(out, "prewarm_pause", false);
        if (res) add(out, "res", false);
        if (floor) add(out, "floor_auto", false);
        if (maxCold && inState >= MAX_RESTORE_STEADY_MS) add(out, "max_cold", false);
        if (!out.isEmpty()) lastLeverMs = now;
        return out;
    }
}
