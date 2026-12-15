"""EmuFlow Quality switch in the in-game menu (EMU NATIVE test).

Off is Cold, the default: the cheap motion search with predictor early-outs.
On is Quality: every candidate scored, half the still threshold, more GPU,
less ghosting. The switch lives in the in-game menu's Emu Native tab, applies
live through Native.frameGenQualitySet, and is kept for the next starts
(DM_FG_QUALITY at launch; env.txt wins).
"""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"


class EmuFlowQuality(unittest.TestCase):
    def test_pref_default_cold(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('static boolean fgQuality(Context c) { return of(c).getBoolean("fg_quality", false); }', prefs)

    def test_in_game_switch_live(self):
        tab = (JAVA / "dev/peanuts/ingame/PeanutsTab.java").read_text()
        self.assertIn('"Quality (less ghosting, more GPU)"', tab)
        self.assertIn("quality.setOnCheckedChangeListener((b, on) -> h.fgQuality(on));", tab)
        host = (JAVA / "dev/nxnative/android/InGamePeanuts.java").read_text()
        self.assertIn("Native.frameGenQualitySet(on)", host)
        self.assertIn("Prefs.fgQuality(a, on)", host)

    def test_launch_env_and_native_chain(self):
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn('env.add("DM_FG_QUALITY=" + (Prefs.fgQuality(this) ? 1 : 0));', ga)
        fg = (REPO / "dm/gfx/vk_android/vka_framegen.c").read_text()
        self.assertIn("nxhost_framegen_quality_set", fg)
        self.assertIn('getenv("DM_FG_QUALITY")', fg)
        chain = (REPO / "dm/gfx/vk_android/fg/fg_chain.c").read_text()
        self.assertIn("quality ? FG_STILL_SAD * 0.5f : FG_STILL_SAD, quality ? 0.0f : 0.01f", chain)


if __name__ == "__main__":
    unittest.main()
