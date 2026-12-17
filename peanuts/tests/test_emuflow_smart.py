"""EmuFlow smart savings switch in the in-game menu (EMU NATIVE test).

Still pause, movie pause and autoflow, adapted from Banana Native's LSFG
controls via 3decker-NX to EmuFlow: still is read from EmuFlow's own still
mask (delayed readback, no stall), movie from the host's dm_movie_playing
signal, and autoflow drops EmuFlow one flow tier (Quality MAX half -> Cold
quarter -> eighth) under sustained GPU busy and restores it after a long
calm. On by default in this test; off is the A/B. The decision math is pure
(fg_smart.h) and is compiled and checked here without a GPU.
"""
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"

C_CHECK = r"""
#include <assert.h>
#include <stdio.h>
#include "fg_smart.h"
int main(void) {
    fg_smart s = {0};
    // Still entry waits: 11 still readbacks are not enough, the 12th pauses
    // (about 0.4 s at 30 fps; the 2026-12-17 BOTW log flapped 73 times with
    // a 3-readback entry and an instant resume)
    for (int i = 0; i < 11; i++) assert(!fg_smart_still(&s, 1.0));
    assert(fg_smart_still(&s, 1.0) && s.still_paused);
    // Hysteresis: small menu motion at 98.8% / 98.5% still never resumes
    for (int i = 0; i < 30; i++) assert(!fg_smart_still(&s, i % 2 ? 0.988 : 0.985) && s.still_paused);
    // Clear movement must hold 3 readbacks to resume; a dip resets
    assert(!fg_smart_still(&s, 0.90) && s.still_paused);
    assert(!fg_smart_still(&s, 0.99) && s.still_paused);
    assert(!fg_smart_still(&s, 0.90) && !fg_smart_still(&s, 0.97) && s.still_paused);
    assert(fg_smart_still(&s, 0.90) && !s.still_paused);
    // A menu with an animated background never pauses, and brief still
    // crossings between moving readbacks never build the entry streak
    for (int i = 0; i < 30; i++) assert(!fg_smart_still(&s, 0.98));
    for (int i = 0; i < 30; i++) { assert(!fg_smart_still(&s, 1.0)); assert(!fg_smart_still(&s, 0.98)); }
    assert(!s.still_paused);
    // Autoflow: busy must hold 2 s to drop, calm must hold 10 s to restore,
    // and a brief spike or dip changes nothing (no chain-rebuild flapping)
    assert(!fg_smart_autoflow(&s, 0.50, 100.0));
    assert(!fg_smart_autoflow(&s, 0.50, 101.0));
    assert(!fg_smart_autoflow(&s, 0.10, 101.5));   // spike over: timer resets
    assert(!fg_smart_autoflow(&s, 0.50, 102.0));
    assert(fg_smart_autoflow(&s, 0.50, 104.0) && s.flow_low);
    assert(!fg_smart_autoflow(&s, 0.10, 105.0));
    assert(!fg_smart_autoflow(&s, 0.30, 114.0));   // not calm enough: resets
    assert(!fg_smart_autoflow(&s, 0.10, 115.0));
    assert(fg_smart_autoflow(&s, 0.10, 125.0) && !s.flow_low);
    assert(!fg_smart_autoflow(&s, -1.0, 200.0));   // no measurement: no change
    // Tiers: MAX half -> Cold quarter -> eighth, and back
    assert(fg_smart_tier(1, 0) == 1 && fg_smart_tier(1, 1) == 0);
    assert(fg_smart_tier(0, 0) == 0 && fg_smart_tier(0, 1) == 2);
    puts("fg_smart ok");
    return 0;
}
"""


class EmuFlowSmart(unittest.TestCase):
    def test_decision_math(self):
        with tempfile.TemporaryDirectory() as d:
            src = Path(d) / "check.c"
            src.write_text(C_CHECK)
            exe = Path(d) / "check"
            fg = REPO / "dm/gfx/vk_android/fg"
            subprocess.run(["cc", "-std=c11", "-Wall", "-Wextra", "-Werror",
                            "-I", str(fg), str(src), "-o", str(exe)], check=True)
            out = subprocess.run([str(exe)], check=True, capture_output=True, text=True)
            self.assertIn("fg_smart ok", out.stdout)

    def test_pref_default_on_in_test(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('static boolean fgSmart(Context c) { return of(c).getBoolean("fg_smart", true); }', prefs)

    def test_in_game_switch_live(self):
        rows = (JAVA / "dev/nxnative/android/Lsfg.java").read_text()
        self.assertIn('"Smart savings (still, movie, auto flow)"', rows)
        self.assertIn("Prefs.fgSmart(c, v)", rows)
        self.assertIn("Native.frameGenSmartSet(v)", rows)

    def test_launch_env_and_native_chain(self):
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn('env.add("DM_FG_SMART=" + (Prefs.fgSmart(this) ? 1 : 0));', ga)
        fg = (REPO / "dm/gfx/vk_android/vka_framegen.c").read_text()
        self.assertIn("nxhost_framegen_smart_set", fg)
        self.assertIn('getenv("DM_FG_SMART")', fg)
        # Still from the delayed mask readback, movie from the host signal,
        # autoflow from total GPU busy; every pause logs for the session log
        self.assertIn("smart_rb_read", fg)
        self.assertIn("dm_movie_playing()", fg)
        self.assertIn("smart_gpu_frac", fg)
        self.assertIn("smart savings still", fg)
        self.assertIn("smart savings movie", fg)
        self.assertIn("smart savings autoflow", fg)
        self.assertIn("still diagnostic: max", fg)
        chain = (REPO / "dm/gfx/vk_android/fg/fg_chain.c").read_text()
        # The eighth tier: eighth-resolution pyramid, 32px blocks, 8px steps
        self.assertIn("(ext.width + 7) >> 3", chain)
        self.assertIn("c->quality == 2 ? 32 : 16", chain)
        # Still-only shared: luma level 0 + still mask, no search
        self.assertIn("still_only ? 1 : FG_LEVELS", chain)
        self.assertIn("!still_only && l >= 0", chain)


if __name__ == "__main__":
    unittest.main()
