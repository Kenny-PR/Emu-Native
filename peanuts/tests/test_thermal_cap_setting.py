"""The thermal cap user setting: on by default, per-game override, and the launcher passing
DM_THERMAL_CAP=1 when the setting or the profile (thermal_cap 1) asks for it. The mechanism
itself (hle_nvn.c thermal_capped) is upstream's and unchanged."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java/dev/nxnative/android"


class ThermalCapSetting(unittest.TestCase):
    def test_prefs_default_on_with_per_game_override(self):
        prefs = (JAVA / "Prefs.java").read_text()
        self.assertIn('static boolean thermalCap(Context c) { return of(c).getBoolean("thermal_cap", true); }', prefs)
        self.assertIn('getBoolean(gameKey("thermal_cap", titleId), thermalCap(c))', prefs)
        self.assertIn('"thermal_cap", "adaptive_res", "frame_pacing", "decouple"', prefs)   # reset-to-defaults clears the per-game choice

    def test_launcher_passes_env_for_setting_or_profile(self):
        ga = (JAVA / "GameActivity.java").read_text()
        self.assertIn('if (saver || (prof != null && prof.thermalCap) || Prefs.thermalCap(this, id)) env.add("DM_THERMAL_CAP=1");', ga)

    def test_settings_rows_exist(self):
        self.assertIn('"Thermal cap"', (JAVA / "MainActivity.java").read_text())
        self.assertIn('"Thermal cap"', (JAVA / "GameSettings.java").read_text())


if __name__ == "__main__":
    unittest.main()
