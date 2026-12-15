"""Frame pacing: DM_VK_FG_GRID (live, default off; the Frame pacing setting or a profile's fg_grid on) puts frame
generation's generated frames and the game frame after them on the panel's measured refresh
grid in vka_present.c present_one, and the pacing-error counters reach the session report
(Bridge.pacing -> Session). User switch in Settings (default off) with a per-game override,
so testing never needs env.txt."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"


class FgGrid(unittest.TestCase):
    def test_native_grid_path_default_off(self):
        src = (REPO / "dm/gfx/vk_android/vka_present.c").read_text()
        self.assertIn('int fg_grid = g_fg_on && VKA_ENV("DM_VK_FG_GRID", 0);', src)
        self.assertIn("if (g_panel.period && (fg_grid || (!g_fg_on && it->ticket", src)
        # the frame-limit clamp belongs to the game frame's period, never to a generated hold
        self.assertIn("if (!g_fg_on && lim > 0", src)

    def test_generated_frames_have_own_present_ids_and_holds(self):
        src = (REPO / "dm/gfx/vk_android/vka_present.c").read_text()
        self.assertIn("0x80000000u | (++gen_seq & 0x7fffffffu)", src)
        self.assertIn("pace_note(present_id, vkpanel_hold(period,", src)
        self.assertIn("vkpace_classify(actual - g_pace_prev_actual, ref, g_pace_prev_hold)", src)
        panel = (REPO / "dm/gfx/vk_android/vka_panel.h").read_text()
        self.assertIn("vkpace_classify", panel)

    def test_profile_row_wiring(self):
        gradle = (REPO / "android/app/build.gradle").read_text()
        self.assertIn("tsvRows(g, 'fg_grid').any { it.size() > 1 && it[1].trim() == 'on' }", gradle)
        profile = (JAVA / "dev/nxnative/android/Profile.java").read_text()
        self.assertIn('p.fgGrid = c.length > 57 && c[57].equals("1");', profile)
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn('if (cold || (prof != null && prof.fgGrid) || Prefs.framePacing(this, id)) env.add("DM_VK_FG_GRID=1");', ga)

    def test_settings_switch_default_off_with_per_game_override(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('static boolean framePacing(Context c) { return of(c).getBoolean("frame_pacing", false); }', prefs)
        self.assertIn('getBoolean(gameKey("frame_pacing", titleId), framePacing(c))', prefs)
        self.assertIn('"thermal_cap", "adaptive_res", "frame_pacing", "decouple"', prefs)   # reset-to-defaults clears the per-game choice
        self.assertIn('"Frame pacing"', (JAVA / "dev/nxnative/android/MainActivity.java").read_text())
        self.assertIn('"Frame pacing"', (JAVA / "dev/nxnative/android/GameSettings.java").read_text())
        ui = JAVA / "dev/peanuts/ui"
        self.assertIn('r("Frame pacing", "clock")', (ui / "SettingsSections.java").read_text())
        self.assertIn('"Frame pacing", "clock"', (ui / "GameAreas.java").read_text())
        self.assertIn('"Frame pacing"', (ui / "SettingsHelp.java").read_text())
        self.assertIn('"Frame pacing"', (ui / "GameHelp.java").read_text())

    def test_session_report_line(self):
        bridge = (JAVA / "dev/peanuts/Bridge.java").read_text()
        self.assertIn("public static native String pacing();", bridge)
        session = (JAVA / "dev/peanuts/ingame/Session.java").read_text()
        self.assertIn('"Pacing: %.1f%% even holds, %.1f%% short, %.1f%% long, %.1f shown fps%n"', session)
        self.assertIn('pacing_even_pct', session)
        jni = (REPO / "dm/peanuts/peanuts_frametime.c").read_text()
        self.assertIn("Java_dev_peanuts_Bridge_pacing", jni)

    def test_env_switch_documented(self):
        tsv = (REPO / "peanuts-docs/reference/env_switches.tsv").read_text()
        self.assertTrue(any(line.startswith("DM_VK_FG_GRID\t") for line in tsv.splitlines()))


if __name__ == "__main__":
    unittest.main()
