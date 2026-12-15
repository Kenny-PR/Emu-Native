"""GPU clock auto (EMU NATIVE).

The GPU clock floor was fixed at the highest clock on GMU devices, so a
30 fps cap with frame generation heated like native 60 (the floor, not
EmuFlow, held the voltage up). No Settings row (owner 2026-12-13: it would
confuse people): Auto always, so the existing floor_auto follows the frame
when the start is capped at 30 or below, Cold phone mode is on, or a Power
budget is set. Auto at a 60 start writes no env, so devices whose floor
already follows by default (host-DCVS) keep it.
"""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"


def engages(mode, saver, game_owned, fps_mode, cap, budget_deci):
    # mirror of Prefs.gpuClockAutoEngages (0 Auto, 1 Always auto, 2 Full)
    if mode == 1:
        return True
    if mode != 0:
        return False
    return (saver and not game_owned) or budget_deci > 0 \
        or 1 <= fps_mode <= 30 or 1 <= cap <= 30


class GpuClockAuto(unittest.TestCase):
    def test_always_auto_no_row(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('static int gpuClockMode(Context c) { return GPU_CLOCK_AUTO; }', prefs)
        self.assertNotIn('GPU_CLOCK_NAMES', prefs)   # no row, no choices
        self.assertNotIn('gameKey("gpu_clock"', prefs)

    def test_engages_table(self):
        # Auto: cap 30 or below, Cold phone mode, or a Power budget
        self.assertTrue(engages(0, False, False, 30, 60, 0))    # BOTW cap 30
        self.assertTrue(engages(0, False, False, 0, 30, 0))     # target cap 30
        self.assertTrue(engages(0, False, False, 20, 60, 0))
        self.assertTrue(engages(0, True, False, 0, 60, 0))      # Cold phone mode
        self.assertTrue(engages(0, False, False, 0, 60, 35))    # Power budget 3.5 W
        self.assertFalse(engages(0, False, False, 0, 60, 0))    # Ori 60 native: unchanged
        self.assertFalse(engages(0, True, True, 0, 60, 0))      # game-owned keeps its timing
        self.assertFalse(engages(0, False, False, 45, 60, 0))
        # Always auto: any cap, Ori 60 included
        self.assertTrue(engages(1, False, False, 0, 60, 0))
        # Full: never, the A/B pin at the highest clock
        self.assertFalse(engages(2, True, False, 30, 30, 35))

    def test_no_registries_env_stays(self):
        self.assertNotIn('"GPU clock"', (JAVA / "dev/nxnative/android/MainActivity.java").read_text())
        ui = JAVA / "dev/peanuts/ui"
        self.assertNotIn('r("GPU clock"', (ui / "SettingsSections.java").read_text())
        self.assertNotIn('"GPU clock"', (ui / "SettingsHelp.java").read_text())
        self.assertIn("### GPU clock", (REPO / "peanuts-docs/players/Settings-Performance.md").read_text())
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn("Prefs.gpuClockAutoEngages(gpuClock, saver, gameOwnedAtStart, fpsModeAtStart, cap, Prefs.powerBudget(this, id))", ga)
        self.assertIn('env.add("DM_VK_GPU_FLOOR_AUTO=1"); env.add("DM_VK_GPU_FLOOR_LOG=1");', ga)
        self.assertIn('env.add("DM_VK_GPU_FLOOR_AUTO=0"); env.add("DM_VK_GPU_FLOOR=100");', ga)
        tsv = (REPO / "peanuts-docs/reference/env_switches.tsv").read_text()
        self.assertIn("automatically, no Settings row", tsv)

    def test_native_floor_follows_and_recovers(self):
        dev = (REPO / "dm/gfx/vk_android/vka_dev.c").read_text()
        self.assertIn("static int floor_auto(int top, uint64_t f)", dev)
        self.assertIn("p90 > per - 0.5) cur = top;", dev)   # back to highest at once
        self.assertIn("cur - step < 0 ? 0 : cur - step", dev)   # steps of 25 down
        perf = (REPO / "dm/gfx/vk_android/vka_perf.c").read_text()
        self.assertIn("GPU clock floor %s;", perf)   # pace line shows the floor %


if __name__ == "__main__":
    unittest.main()
