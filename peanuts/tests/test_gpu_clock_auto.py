"""GPU clock auto (EMU NATIVE).

The GPU clock floor was fixed at the highest clock on GMU devices, so a
30 fps cap with frame generation heated like native 60 (the floor, not
EmuFlow, held the voltage up). Settings > Graphics > Performance > GPU clock: Auto (the
default) lets the existing floor_auto follow the frame when the start is
capped at 30 or below, Battery saver is on, or a Power budget is set;
Always auto at any cap; Full pins the highest clock (the old behaviour)
for A/B. Auto at a 60 start writes no env, so devices whose floor already
follows by default (host-DCVS) keep it.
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
    def test_pref_default_auto_global_only(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('of(c).getInt("gpu_clock", GPU_CLOCK_AUTO)', prefs)
        self.assertIn('{"Auto", "Always auto", "Full"}', prefs)
        self.assertNotIn('gameKey("gpu_clock"', prefs)   # global only

    def test_engages_table(self):
        # Auto: cap 30 or below, Battery saver, or a Power budget
        self.assertTrue(engages(0, False, False, 30, 60, 0))    # BOTW cap 30
        self.assertTrue(engages(0, False, False, 0, 30, 0))     # target cap 30
        self.assertTrue(engages(0, False, False, 20, 60, 0))
        self.assertTrue(engages(0, True, False, 0, 60, 0))      # Battery saver
        self.assertTrue(engages(0, False, False, 0, 60, 35))    # Power budget 3.5 W
        self.assertFalse(engages(0, False, False, 0, 60, 0))    # Ori 60 native: unchanged
        self.assertFalse(engages(0, True, True, 0, 60, 0))      # game-owned keeps its timing
        self.assertFalse(engages(0, False, False, 45, 60, 0))
        # Always auto: any cap, Ori 60 included
        self.assertTrue(engages(1, False, False, 0, 60, 0))
        # Full: never, the A/B pin at the highest clock
        self.assertFalse(engages(2, True, False, 30, 30, 35))

    def test_registries_and_env(self):
        self.assertIn('"GPU clock"', (JAVA / "dev/nxnative/android/MainActivity.java").read_text())
        ui = JAVA / "dev/peanuts/ui"
        self.assertIn('r("GPU clock", "temp")', (ui / "SettingsSections.java").read_text())
        help_text = (ui / "SettingsHelp.java").read_text()
        line = [l for l in help_text.splitlines() if '"GPU clock"' in l][0]
        self.assertNotIn("frame rate", line)   # search expectation must not move
        self.assertNotIn("generated", line)
        self.assertIn("### GPU clock", (REPO / "peanuts-docs/players/Settings-Performance.md").read_text())
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn("Prefs.gpuClockAutoEngages(gpuClock, saver, gameOwnedAtStart, fpsModeAtStart, cap, Prefs.powerBudget(this, id))", ga)
        self.assertIn('env.add("DM_VK_GPU_FLOOR_AUTO=1"); env.add("DM_VK_GPU_FLOOR_LOG=1");', ga)
        self.assertIn('env.add("DM_VK_GPU_FLOOR_AUTO=0"); env.add("DM_VK_GPU_FLOOR=100");', ga)
        tsv = (REPO / "peanuts-docs/reference/env_switches.tsv").read_text()
        self.assertIn("Settings > Graphics > Performance > GPU clock Auto", tsv)

    def test_native_floor_follows_and_recovers(self):
        dev = (REPO / "dm/gfx/vk_android/vka_dev.c").read_text()
        self.assertIn("static int floor_auto(int top, uint64_t f)", dev)
        self.assertIn("p90 > per - 0.5) cur = top;", dev)   # back to highest at once
        self.assertIn("cur - step < 0 ? 0 : cur - step", dev)   # steps of 25 down
        perf = (REPO / "dm/gfx/vk_android/vka_perf.c").read_text()
        self.assertIn("GPU clock floor %s;", perf)   # pace line shows the floor %


if __name__ == "__main__":
    unittest.main()
