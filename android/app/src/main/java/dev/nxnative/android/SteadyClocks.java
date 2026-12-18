package dev.nxnative.android;

import android.content.Context;

/**
 * Steady clocks (Settings > Graphics > Performance, global only, EMU NATIVE test): asks the phone to
 * prefer steady, lower clocks at 30 fps instead of boosting. On, GameActivity sends DM_STEADY_CLOCKS=1,
 * DM_VK_GPU_FLOOR=0 and DM_VK_GPU_FLOOR_AUTO=0 (GPU floor top 0, governor decides); the host turns on
 * ADPF power-efficiency, reports real CPU work against an honest 33.3 ms target, and runs frame threads
 * at nice 0 instead of -8. Encoder cold stays its own switch. Off by default and exactly as before.
 * Applies at the next game start (thread priority cannot reliably go back down live); env.txt wins.
 */
final class SteadyClocks {
    private SteadyClocks() {}

    static boolean on(Context c) { return Prefs.of(c).getBoolean("steady_clocks", false); }

    static void set(Context c, boolean on) {
        Prefs.of(c).edit().putBoolean("steady_clocks", on).commit();
    }
}
