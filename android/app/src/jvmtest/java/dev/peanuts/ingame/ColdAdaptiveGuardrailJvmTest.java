package dev.peanuts.ingame;

import java.util.List;

/** Cold adaptativo Phase 2 staging: SHED order, RECOVER undo/floor, HOT_HOLD, restore. */
public final class ColdAdaptiveGuardrailJvmTest {
    private static int checks;
    private static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }
    private static boolean has(List<String> a, String v) { return a.contains(v); }

    public static void main(String[] args) {
        ColdAdaptiveGuardrail g = new ColdAdaptiveGuardrail();
        g.reset(0);
        check(g.update(0, "STEADY", true, true, true, true, true).isEmpty(), "steady no lever");
        check(has(g.update(1_000, "SHED", true, true, true, true, true), "res:on"), "shed resolution first");
        check(g.update(31_000, "SHED", true, true, true, true, true).isEmpty(), "max waits shed 60 s");
        check(has(g.update(62_000, "SHED", true, true, true, true, true), "max_cold:on"), "shed max second");
        List<String> recover = g.update(63_000, "RECOVER", true, true, true, true, true);
        check(has(recover, "max_cold:off") && has(recover, "res:off"), "recover undoes shed levers");
        check(g.update(92_000, "RECOVER", true, true, true, true, true).isEmpty(), "floor waits 30 s");
        check(has(g.update(94_000, "RECOVER", true, true, true, true, true), "floor_auto:on"), "recover floor auto");
        check(has(g.update(95_000, "STEADY", true, true, true, true, true), "floor_auto:off"), "steady floor off");

        ColdAdaptiveGuardrail hot = new ColdAdaptiveGuardrail();
        hot.reset(0);
        List<String> hold = hot.update(1_000, "HOT_HOLD", true, true, true, true, true);
        check(has(hold, "res:on") && has(hold, "max_cold:on") && has(hold, "prewarm_pause:on"), "hot holds all shed levers");
        List<String> warm = hot.update(40_000, "WARMING", true, true, true, true, true);
        check(has(warm, "prewarm_pause:off") && has(warm, "res:off") && !has(warm, "max_cold:off"), "max held after hot");
        check(has(hot.update(341_000, "WARMING", true, true, true, true, true), "max_cold:off"), "max restores after five calm minutes");

        ColdAdaptiveGuardrail ineligible = new ColdAdaptiveGuardrail();
        ineligible.reset(0);
        check(ineligible.update(1_000, "SHED", false, false, false, false, false).isEmpty(), "ineligible shed no lever");
        check(ineligible.update(100_000, "HOT_HOLD", false, false, false, false, false).isEmpty(), "ineligible hot no lever");

        ColdAdaptiveGuardrail restore = new ColdAdaptiveGuardrail();
        restore.reset(0);
        restore.update(1_000, "HOT_HOLD", true, true, true, true, true);
        List<String> all = restore.restoreAll();
        check(has(all, "prewarm_pause:off") && has(all, "max_cold:off") && has(all, "res:off"), "restore all");
        check("none".equals(restore.applied()), "restore applied none");
        System.out.println("ok " + checks);
    }
}
