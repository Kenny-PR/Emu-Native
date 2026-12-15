"""The adaptive resolution user setting: off by default, per-game override, and the launcher
passing DM_ADAPTIVE_RES=1 only for a game without its own dynamic resolution or Resolution
presets. The mechanism is vka_resscale.inc vka_rs_frame / vka_resscale.h vkrs_adapt_eval."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java/dev/nxnative/android"
UI = REPO / "android/app/src/main/java/dev/peanuts/ui"


class AdaptiveResSetting(unittest.TestCase):
    def test_prefs_default_off_with_per_game_override(self):
        prefs = (JAVA / "Prefs.java").read_text()
        self.assertIn('static boolean adaptiveRes(Context c) { return of(c).getBoolean("adaptive_res", false); }', prefs)
        self.assertIn('getBoolean(gameKey("adaptive_res", titleId), adaptiveRes(c))', prefs)
        self.assertIn('"thermal_cap", "adaptive_res", "frame_pacing", "decouple"', prefs)   # reset-to-defaults clears the per-game choice

    def test_launcher_passes_env_with_exclusions(self):
        ga = (JAVA / "GameActivity.java").read_text()
        self.assertIn('if ((saver || Prefs.adaptiveRes(this, id)) && !Prefs.drsGame(id) && ResPresets.presets(prof).isEmpty()) env.add("DM_ADAPTIVE_RES=1");', ga)

    def test_heat_trigger_is_critical_only(self):
        # Kenjiro 2026-12-13: severe (~55 C) keeps the chosen resolution; only
        # Android critical (3 on dm_thermal_now's scale) steps it down for heat.
        # The thermal cap keeps its serious/severe (2) threshold.
        nvn = (REPO / "dm/gfx/nvn/hle_nvn.c").read_text()
        # critical-only by default; Cold phone mode's DM_ADAPTIVE_EARLY adds the headroom forecast
        self.assertIn("int adapt_now = th >= 3 || (adapt_early && hr == hr && hr >= 1.0f);", nvn)
        self.assertIn("if (th >= 2) { calm_since = 0;", nvn)
        self.assertIn("int dm_thermal_hot(void) { int hot = thermal_hot_state(1); return (g_thermal_on & 2) && hot; }", nvn)

    def test_settings_rows_and_registries(self):
        self.assertIn('"Adaptive resolution"', (JAVA / "MainActivity.java").read_text())
        self.assertIn('"Adaptive resolution"', (JAVA / "GameSettings.java").read_text())
        self.assertIn('r("Adaptive resolution", "dynamic")', (UI / "SettingsSections.java").read_text())
        self.assertIn('"Adaptive resolution", "dynamic"', (UI / "GameAreas.java").read_text())
        self.assertIn('"Adaptive resolution"', (UI / "SettingsHelp.java").read_text())
        self.assertIn('"Adaptive resolution"', (UI / "GameHelp.java").read_text())


if __name__ == "__main__":
    unittest.main()
