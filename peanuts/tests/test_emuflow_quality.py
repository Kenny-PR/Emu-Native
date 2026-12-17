"""EmuFlow Quality MAX switch in the in-game menu (EMU NATIVE test).

Off is Cold, the default: quarter-resolution luma, the cheap predictor
motion search with early-outs. On is Quality MAX, the most motion quality
the chain can do: half-resolution luma (8x8 blocks), exhaustive coarse
search, full +-2 neighbourhoods, a refine pass with neighbourhood median
and zero/smoothness penalties, a 3x3 median filter, and subpixel vectors.
The pyramid size is baked into the chain, so toggling rebuilds it. The
switch lives with the other EmuFlow choices in the Frame generation rows
(Lsfg.rows: the in-game panel and Settings), applies live through
Native.frameGenQualitySet, and is kept for the next starts (DM_FG_QUALITY
at launch; env.txt wins).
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
        rows = (JAVA / "dev/nxnative/android/Lsfg.java").read_text()
        self.assertIn('"Quality MAX (least ghosting, most GPU)"', rows)
        self.assertIn("Prefs.fgQuality(c, v)", rows)
        self.assertIn("Native.frameGenQualitySet(v)", rows)
        # With the other EmuFlow choices: only shown for the EmuFlow engine, and gone from the Emu Native tab
        self.assertIn("emuflowOnly.setVisibility(on(c, titleId) && engine(c) == 1", rows)
        tab = (JAVA / "dev/peanuts/ingame/PeanutsTab.java").read_text()
        self.assertNotIn("Quality MAX", tab)

    def test_launch_env_and_native_chain(self):
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn('env.add("DM_FG_QUALITY=" + (Prefs.fgQuality(this) ? 1 : 0));', ga)
        fg = (REPO / "dm/gfx/vk_android/vka_framegen.c").read_text()
        self.assertIn("nxhost_framegen_quality_set", fg)
        self.assertIn('getenv("DM_FG_QUALITY")', fg)
        chain = (REPO / "dm/gfx/vk_android/fg/fg_chain.c").read_text()
        # Quality MAX: no early-outs, exhaustive +-6, zero bias; Cold unchanged
        self.assertIn("quality ? 0.0f : FG_STILL_SAD, quality ? 0.0f : 0.01f,", chain)
        self.assertIn("quality ? 6 : 0, quality ? 0.016f : 0.0f", chain)
        # Half-resolution pyramid in Quality, quarter in Cold; generate scale follows
        self.assertIn("(ext.width + 1) >> 1", chain)
        self.assertIn("(ext.width + 3) >> 2", chain)
        self.assertIn("c->quality == 1 ? 8 : c->quality == 2 ? 32 : 16", chain)   # smart savings autoflow low is the eighth tier below Cold
        # Refine + median passes exist and dispatch only in Quality
        self.assertIn("fg_refine_spv.h", chain)
        self.assertIn("fg_median_spv.h", chain)
        # Toggling rebuilds the chain (pyramid size is baked into its images)
        self.assertIn("F.quality != fg_smart_tier(atomic_load(&g_quality) > 0", fg)
        self.assertIn("fg_chain_new(e, imgs, F.out_view, quality)", fg)


if __name__ == "__main__":
    unittest.main()
