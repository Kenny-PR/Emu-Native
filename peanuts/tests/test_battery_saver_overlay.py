"""Battery saver preset + overlay heat/resolution indicator (EMU NATIVE).

Battery saver is a global Settings > Graphics > Performance switch, off by default: at a game's
start it forces the thermal cap and adaptive resolution on, caps at 30 and turns
frame generation on, without mutating the individual switches or the chosen cap.
The overlay shows a discreet line only while the thermal cap holds 30 or
adaptive resolution is stepped down (nxhost_fps out[7] / out[6])."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"


class BatterySaver(unittest.TestCase):
    def test_global_switch_default_off_in_picture(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('static boolean batterySaver(Context c) { return of(c).getBoolean("battery_saver", false); }', prefs)
        self.assertNotIn('gameKey("battery_saver"', prefs)   # global only, no per-game row
        self.assertIn('"Battery saver"', (JAVA / "dev/nxnative/android/MainActivity.java").read_text())
        ui = JAVA / "dev/peanuts/ui"
        self.assertIn('r("Battery saver", "battery")', (ui / "SettingsSections.java").read_text())
        help_text = (ui / "SettingsHelp.java").read_text()
        self.assertIn('"Battery saver"', help_text)
        line = [l for l in help_text.splitlines() if '"Battery saver"' in l][0]
        self.assertNotIn("frame rate", line)   # search expectation must not move

    def test_launch_forces_preset_without_mutating_prefs(self):
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn("boolean saver = cold || Prefs.batterySaver(this);", ga)   # Cold phone mode is the same preset as the default
        self.assertIn('if (saver || (prof != null && prof.thermalCap) || Prefs.thermalCap(this, id)) env.add("DM_THERMAL_CAP=1");', ga)
        self.assertIn('if ((saver || Prefs.adaptiveRes(this, id)) && !Prefs.drsGame(id)', ga)
        self.assertIn('env.add("DM_FPS_TARGET=30"); env.add("DM_FPS_LIMIT=30"); env.add("DM_LSFG=1");', ga)
        # the preset never writes the individual switches back
        self.assertNotIn("Prefs.thermalCap(this, true)", ga)
        self.assertNotIn("Prefs.adaptiveRes(this, true)", ga)


class OverlayIndicator(unittest.TestCase):
    def test_native_state_reaches_overlay(self):
        fps = (REPO / "dm/gfx/vk_android/vka_fps.c").read_text()
        self.assertIn("v[6] = vka_rs_adaptive && vka_rs_q < vka_rs_chosen_q ? vka_rs_q / 4.0f : 0;", fps)
        self.assertIn("v[7] = dm_thermal_capped() ? 1 : 0;", fps)
        jni = (REPO / "android/app/src/main/cpp/nxlaunch.c").read_text()
        self.assertIn("float v[8]", jni)
        overlay = (JAVA / "dev/nxnative/android/Overlay.java").read_text()
        self.assertIn('{"saver", "Heat / resolution state (only while active)"}', overlay)
        self.assertIn('rate[7] == 1) line(s, "🌡️ 30 fps (hot)")', overlay)
        self.assertIn("rate[6] > 0", overlay)
        hud = (JAVA / "dev/peanuts/overlay/Hud.java").read_text()
        self.assertIn('rate[7] == 1) rows.add(row(1, "Heat", "30 fps"', hud)
        self.assertIn('rate[6] > 0) rows.add(row(1, "Res"', hud)


if __name__ == "__main__":
    unittest.main()
