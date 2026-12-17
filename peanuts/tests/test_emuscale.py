"""EmuScale phase 1 (EMU NATIVE, test only): this fork's own spatial upscaler as a new Upscaler choice appended
last (stored choices keep their meaning), one fused fragment pass at the present (fast bicubic in four bilinear
taps + halo-clamped luma sharpening toward a centre bilinear sample, mediump), DM_VK_PRESENT_EMUSCALE live,
the existing sharpness stops, SGSR 1 as the fallback (a game's internal network, and the present where
EmuScale's pipeline cannot be made). No merge to the official branch is implied by this test."""
import re
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java/dev/nxnative/android"


def read(p):
    return (REPO / p).read_text(encoding="utf-8")


class EmuScale(unittest.TestCase):
    def test_choice_appended_last_default_unchanged(self):
        gu = (JAVA / "GameUpscaler.java").read_text(encoding="utf-8")
        modes = re.findall(r'"([^"]*)"', re.search(r"MODES = \{([^}]*)\}", gu).group(1))
        self.assertEqual([m.split(" (")[0] for m in modes],
                         ["Nearest neighbor", "Bilinear", "FSR 1", "Native", "SGSR 1", "EmuScale"])
        self.assertIn("static final int[] NDSR = {3, 1, 2, 0, 4, 4};", gu)   # internal network: SGSR 1 fallback
        self.assertIn("MODE_DEFAULT = 4", gu)   # SGSR 1 stays the default
        self.assertIn("MODE_EMUSCALE = 5", gu)
        self.assertIn('"DM_VK_PRESENT_EMUSCALE=" + (m == MODE_EMUSCALE ? 1 : 0)', gu)
        self.assertIn('"DM_VK_PRESENT_SGSR=" + (m == MODE_SGSR ? 1 : 0)', gu)   # by choice, not by NDSR value
        self.assertIn("static boolean showsSharp(int m) { return m == MODE_FSR || m == MODE_EMUSCALE; }", gu)
        # the word lists that must agree index for index
        self.assertIn('"nearest", "bilinear", "fsr1", "native", "sgsr1", "emuscale"', (JAVA / "Recommend.java").read_text(encoding="utf-8"))
        self.assertIn("'nearest', 'bilinear', 'fsr1', 'native', 'sgsr1', 'emuscale'", read("android/app/build.gradle"))
        self.assertIn("'nearest', 'bilinear', 'fsr1', 'native', 'sgsr1', 'emuscale'", read("dm/tools/recommend.py"))
        self.assertIn('"nearest", "bilinear", "fsr1", "native", "sgsr1", "emuscale"',
                      (REPO / "android/app/src/main/java/dev/peanuts/ctl/Settings.java").read_text(encoding="utf-8"))
        dl = (JAVA / "DlssTune.java").read_text(encoding="utf-8")
        self.assertIn("UPSCALER_COUNT = 6, UPSCALER_DEFAULT = 4", dl)
        self.assertIn("case 5: return PRESENT_EMUSCALE;", dl)
        self.assertIn('"DM_VK_PRESENT_EMUSCALE=" + (p == PRESENT_EMUSCALE ? 1 : 0)', dl)

    def test_present_pass_and_fallback(self):
        src = read("dm/gfx/vk_android/vka_present.c")
        self.assertIn('#include "vka_present_emuscale.h"', src)
        self.assertIn('static int emuscale_wanted(void) { return VKA_ENV("DM_VK_PRESENT_EMUSCALE", 0) != 0; }', src)
        self.assertIn('"EmuScale: no pipeline: SGSR 1 instead"', src)
        self.assertIn('"EmuScale upscale on (own, phase 1 test:', src)
        self.assertIn('"EmuScale wanted but not used:', src)
        # order in the chain: CRT, then EmuScale, then SGSR 1 (its fallback), then FSR 1
        chain = src[src.index("if (crt && crt_ready"):]
        self.assertLess(chain.index("emuscale_copy"), chain.index("sgsr_copy"))
        self.assertLess(chain.index("sgsr_copy"), chain.index("fsr_copy"))
        # SGSR 1 stays eligible under EmuScale, so a failed EmuScale falls through to it in the same frame
        self.assertIn("int sgsr = !crt && (sgsr_wanted() || emuscale_wanted())", src)
        # the existing sharpness stops drive it, live; Off is the pure bicubic
        self.assertIn('float stops = (float)VKA_ENVF("DM_VK_FSR_SHARP", 0.25);', src)
        self.assertIn("float sharp = stops < 0 ? 0.0f : 1.85f * exp2f(-stops);", src)
        # live through the control file, like the other present switches
        self.assertIn('"DM_VK_PRESENT_EMUSCALE"', read("dm/gfx/vk_android/vka_ctl.c"))

    def test_shader_is_one_fused_mediump_pass(self):
        frag = read("dm/gfx/vk_android/emuscale/emuscale_present.frag")
        self.assertIn("precision mediump float;", frag)
        self.assertIn("uniform mediump sampler2D tex;", frag)
        self.assertEqual(frag.count("textureLod(tex,"), 5)   # four bicubic taps + the centre bilinear sample
        self.assertNotIn("textureGather", frag)
        self.assertIn("vec3 lo = min(min(s00, s10), min(s01, s11));", frag)   # the halo clamp
        self.assertIn("clamp(bicubic + detail, lo, hi)", frag)
        self.assertIn("dot(centre - bicubic, vec3(0.299, 0.587, 0.114))", frag)   # luma detail only
        header = read("dm/gfx/vk_android/vka_present_emuscale.h")
        self.assertIn("vka_emuscale_present_frag", header)
        self.assertIn("0x07230203", header)   # SPIR-V magic, generated from the .frag beside it

    def test_env_switch_documented(self):
        for tsv in ("peanuts-docs/reference/env_switches.tsv", "peanuts-docs/reference/advanced_settings.tsv"):
            self.assertTrue(any(line.startswith("DM_VK_PRESENT_EMUSCALE\t") for line in read(tsv).splitlines()), tsv)

    def test_workflow_trigger_is_branch_only(self):
        yml = read(".github/workflows/emunative-apk.yml")
        self.assertIn("branches: [emunative-rebrand, emuscale-phase1-test]", yml)
        self.assertIn("revert before any merge", yml)


if __name__ == "__main__":
    unittest.main()
