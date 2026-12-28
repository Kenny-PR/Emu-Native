"""Cold phone mode preset + overlay heat/resolution indicator (EMU NATIVE).

The old Battery saver switch is removed: Cold phone mode is the one preset
(Settings > Graphics > Performance, on by default in the test): at a game's
start it forces the thermal cap and adaptive resolution on, caps at 30 and
turns frame generation on, without mutating the individual switches or the
chosen cap. The overlay shows a discreet line only while the thermal cap
holds 30 or adaptive resolution is stepped down (nxhost_fps out[7] / out[6]).
"""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
JAVA = REPO / "app/src/main/java"


class BatterySaverRemoved(unittest.TestCase):
    def test_no_battery_saver_switch_anywhere(self):
        prefs = (JAVA / "dev/peanuts/app/Prefs.java").read_text()
        self.assertNotIn("batterySaver", prefs)
        self.assertNotIn('"Battery saver"', (JAVA / "dev/peanuts/app/MainActivity.java").read_text())
        ui = JAVA / "dev/peanuts/ui"
        self.assertNotIn('r("Battery saver"', (ui / "SettingsSections.java").read_text())
        self.assertNotIn('"Battery saver"', (ui / "SettingsHelp.java").read_text())

    def test_cold_phone_is_the_preset_without_mutating_prefs(self):
        ga = (JAVA / "dev/peanuts/app/GameActivity.java").read_text()
        self.assertIn("boolean saver = cold;", ga)
        self.assertIn('if (saver || (prof != null && prof.thermalCap) || Prefs.thermalCap(this, id)) env.add("DM_THERMAL_CAP=1");', ga)
        self.assertIn('if ((saver || Prefs.adaptiveRes(this, id)) && !Prefs.drsGame(id)', ga)
        self.assertIn('env.add("DM_FPS_TARGET=30"); env.add("DM_FPS_LIMIT=30"); env.add("DM_LSFG=1");', ga)
        self.assertNotIn("Prefs.thermalCap(this, true)", ga)
        self.assertNotIn("Prefs.adaptiveRes(this, true)", ga)


class OverlayIndicator(unittest.TestCase):
    def test_native_state_reaches_overlay(self):
        fps = (REPO / "engine/gfx/vk_android/vka_fps.c").read_text()
        self.assertIn("v[6] = vka_rs_adaptive && vka_rs_q < vka_rs_chosen_q ? vka_rs_q / 4.0f : 0;", fps)
        self.assertIn("v[7] = dm_thermal_capped() ? 1 : 0;", fps)
        jni = (REPO / "app/src/main/cpp/nxlaunch.c").read_text()
        self.assertIn("float v[8]", jni)
        overlay = (JAVA / "dev/peanuts/app/Overlay.java").read_text()
        manifest = (JAVA / "dev/peanuts/overlay/HudSettings.java").read_text()
        self.assertIn('{"saver", "Heat / resolution state (only while active)", "temp"}', manifest)
        self.assertIn('rate[7] == 1) line(s, "🌡️ 30 fps (hot)")', overlay)
        self.assertIn("rate[6] > 0", overlay)
        hud = (JAVA / "dev/peanuts/overlay/Hud.java").read_text()
        self.assertIn('rate[7] == 1) rows.add(row(1, "Heat", "30 fps"', hud)
        self.assertIn('rate[6] > 0) rows.add(row(1, "Res"', hud)


if __name__ == "__main__":
    unittest.main()
