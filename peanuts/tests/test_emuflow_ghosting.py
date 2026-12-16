"""EmuFlow ghosting package (EMU NATIVE).

Comparative read (2026-12-13): Lemon FG's generate (GPL-3.0-or-later)
samples the motion field continuously between block centres and drops a
still source from the mix; afmf-linux's interpolate (MIT) leans on the
current frame's own unmoved pixel where the two warps disagree and keeps
still HUD pixels; FSR 3 inpaints low-confidence gaps instead of blending
them. Our old generate was constant per 16x16 block, binary still, and
faded bad matches to a plain crossfade: a double image exactly where
ghosting shows. The package (DM_FG_GHOST, Settings > Graphics > Performance > EmuFlow
ghosting, on by default; off = old generate for A/B) takes those small
pieces, credited in fg_generate.comp. No whole project imported.
"""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"
FG = REPO / "dm/gfx/vk_android/fg"


class Ghosting(unittest.TestCase):
    def test_shader_package_and_credit(self):
        comp = (FG / "fg_generate.comp").read_text()
        self.assertIn("pc.ghost", comp)
        self.assertIn("afmf-linux", comp)
        self.assertIn("Lemon FG", comp)
        self.assertIn("smoothstep(0.15, 0.6, disagreement)", comp)
        self.assertIn("((vec2(p) + 0.5) / float(pc.blockPx))", comp)  # continuous field (16px blocks Cold, 8px Quality MAX)
        self.assertIn("2.0 / 255.0", comp)  # still-pixel HUD keep
        # old behaviour kept behind the switch
        self.assertIn("confidence = 1.0 - smoothstep(pc.sadLo, pc.sadHi", comp)

    def test_chain_push_and_env(self):
        chain = (FG / "fg_chain.c").read_text()
        self.assertIn("float t, sad_lo, sad_hi, ghost", chain)
        self.assertIn('getenv("DM_FG_GHOST")', chain)
        self.assertIn("fg_ghost(),", chain)

    def test_settings_switch_default_on(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('getBoolean("fg_ghost", true)', prefs)
        main = (JAVA / "dev/nxnative/android/MainActivity.java").read_text()
        self.assertIn('"EmuFlow ghosting"', main)
        game = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn('env.add("DM_FG_GHOST="', game)
        sections = (JAVA / "dev/peanuts/ui/SettingsSections.java").read_text()
        self.assertIn('r("EmuFlow ghosting"', sections)
        help_ = (JAVA / "dev/peanuts/ui/SettingsHelp.java").read_text()
        self.assertIn('put(m, "EmuFlow ghosting"', help_)


if __name__ == "__main__":
    unittest.main()
