package dev.peanuts.ingame;

/** Cold adaptativo Phase 0 anti-flapping sequences, including the shape of the 2026-12-19 BOTW log. */
public final class ColdAdaptiveShadowJvmTest {
    private static int checks;
    private static long now;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    private static ColdAdaptiveShadow ready() {
        ColdAdaptiveShadow m = new ColdAdaptiveShadow();
        now = 0;
        m.reset(now);
        for (int i = 0; i < 60; i++) feed(m, 100, 0, 0.80f, 0);
        check(!m.graceDone() && m.changes() == 0, "120 s grace");
        return m;
    }

    private static boolean feed(ColdAdaptiveShadow m, double even, int thermal, float headroom, int slope) {
        now += 2_000;
        return m.update(now, 60, even, thermal, headroom, slope, Float.NaN, false, 0, true);
    }

    private static void feed(ColdAdaptiveShadow m, int count, double even, int thermal, float headroom, int slope) {
        for (int i = 0; i < count; i++) feed(m, even, thermal, headroom, slope);
    }

    public static void main(String[] args) {
        // The evidence log: pacing 98.3/100, headroom 0.85, noisy slope. Eight minutes must stay STEADY.
        ColdAdaptiveShadow log = ready();
        for (int i = 0; i < 240; i++)
            feed(log, i % 2 == 0 ? 98.3 : 100.0, 1, 0.85f, i % 17 == 0 ? 7 : 1);
        check("STEADY".equals(log.state()) && log.changes() == 0, "log flapping stays steady");

        // RECOVER needs sustained pacing below 98, then good pacing plus dwell to leave.
        ColdAdaptiveShadow pacing = ready();
        feed(pacing, 4, 97.5, 0, 0.80f, 0);
        check("STEADY".equals(pacing.state()), "four bad pacing samples do not recover");
        feed(pacing, 97.5, 0, 0.80f, 0);
        check("RECOVER".equals(pacing.state()) && pacing.changes() == 1, "five bad pacing samples recover");
        feed(pacing, 14, 100, 0, 0.80f, 0);
        check("RECOVER".equals(pacing.state()), "recover dwell holds");
        feed(pacing, 100, 0, 0.80f, 0);
        check("STEADY".equals(pacing.state()) && pacing.changes() == 2, "recover exits after dwell");

        // WARMING headroom: 0.88 for 30 s, exit only at 0.84 sustained plus dwell.
        ColdAdaptiveShadow warm = ready();
        feed(warm, 14, 100, 1, 0.88f, 0);
        check("STEADY".equals(warm.state()), "14 warming samples do not warm");
        feed(warm, 100, 1, 0.88f, 0);
        check("WARMING".equals(warm.state()), "15 warming samples warm");
        feed(warm, 20, 100, 1, 0.86f, 0);
        check("WARMING".equals(warm.state()), "warming hysteresis holds at 0.86");
        feed(warm, 7, 100, 1, 0.84f, 0);
        check("WARMING".equals(warm.state()), "warming exit dwell holds");
        feed(warm, 100, 1, 0.84f, 0);
        check("STEADY".equals(warm.state()), "warming exits cool");

        // Smoothed slope: noisy medians stay below the conservative threshold; a real rise crosses it.
        int[] noisy = new int[31];
        java.util.Arrays.fill(noisy, 51);
        noisy[0] = 50; noisy[1] = 58; noisy[2] = 43; noisy[3] = 51; noisy[4] = 50;
        noisy[26] = 52; noisy[27] = 45; noisy[28] = 56; noisy[29] = 51; noisy[30] = 52;
        check(ColdAdaptiveShadow.smoothedSlope(noisy, 31, -999) == 2, "median slope rejects noise");
        int[] rising = new int[31];
        java.util.Arrays.fill(rising, 50);
        for (int i = 26; i < 31; i++) rising[i] = 55;
        check(ColdAdaptiveShadow.smoothedSlope(rising, 31, -999) == 5, "median slope sees sustained rise");
        ColdAdaptiveShadow slope = ready();
        feed(slope, 7, 100, 0, 0.80f, 4);
        check("STEADY".equals(slope.state()), "seven slope samples do not warm");
        feed(slope, 100, 0, 0.80f, 4);
        check("WARMING".equals(slope.state()) && "soc_slope".equals(slope.reason()), "eight slope samples warm");

        // SHED keeps real heat, with sustained entry and cool exit.
        ColdAdaptiveShadow shed = ready();
        feed(shed, 2, 100, 2, 0.90f, 0);
        check("STEADY".equals(shed.state()), "two shed samples do not shed");
        feed(shed, 100, 2, 0.90f, 0);
        check("SHED".equals(shed.state()), "three shed samples shed");
        feed(shed, 14, 100, 1, 0.89f, 0);
        check("SHED".equals(shed.state()), "shed dwell holds");
        feed(shed, 100, 1, 0.89f, 0);
        check("WARMING".equals(shed.state()), "shed exits to warming");

        // HOT_HOLD bypasses dwell on entry, not hysteresis on exit.
        ColdAdaptiveShadow hot = ready();
        feed(hot, 15, 100, 1, 0.88f, 0);
        check("WARMING".equals(hot.state()), "hot test starts warming");
        feed(hot, 100, 3, 1.0f, 0);
        check("HOT_HOLD".equals(hot.state()), "critical heat bypasses dwell");
        feed(hot, 14, 100, 1, 0.94f, 0);
        check("HOT_HOLD".equals(hot.state()), "hot dwell holds");
        feed(hot, 100, 1, 0.94f, 0);
        check("WARMING".equals(hot.state()), "hot exits to warming");

        // Pause gaps and unqualified samples reset streaks.
        ColdAdaptiveShadow gap = ready();
        feed(gap, 4, 97.5, 0, 0.80f, 0);
        now += 10_000;
        gap.update(now, 60, 97.5, 0, 0.80f, 0, Float.NaN, false, 0, true);
        feed(gap, 4, 97.5, 0, 0.80f, 0);
        check("STEADY".equals(gap.state()), "pause gap resets pacing streak");
        feed(gap, 97.5, 0, 0.80f, 0);
        check("RECOVER".equals(gap.state()), "streak rebuilds after gap");

        System.out.println("ok " + checks);
    }
}
