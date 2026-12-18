"""Steady clocks test switch (EMU NATIVE): options 1+2 only."""
import unittest
from pathlib import Path
REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
UI = REPO / 'android/app/src/main/java/dev/peanuts/ui'
def read(p): return Path(p).read_text(encoding='utf-8', errors='ignore')
class SteadyClocks(unittest.TestCase):
    def test_switch_default_off(self):
        self.assertIn('getBoolean("steady_clocks", false)', read(NX/'SteadyClocks.java'))
        self.assertIn('"Steady clocks (test)"', read(NX/'MainActivity.java'))
        self.assertIn('SteadyClocks.set(this, on)', read(NX/'MainActivity.java'))
        self.assertIn('r("Steady clocks (test)", "temp")', read(UI/'SettingsSections.java'))
        self.assertIn('"Steady clocks (test)"', read(UI/'SettingsHelp.java'))
    def test_env_only_when_on_and_floor_top_0(self):
        ga = read(NX/'GameActivity.java')
        self.assertIn('if (steady) { env.add("DM_STEADY_CLOCKS=1")', ga)
        self.assertIn('env.add("DM_VK_GPU_FLOOR=0"); env.add("DM_VK_GPU_FLOOR_AUTO=0")', ga)
        self.assertIn('EncoderCold.on(this)', ga)  # separate switch untouched
    def test_adpf_eff_target_nice_log(self):
        perf = read(REPO/'dm/gfx/vk_android/vka_perf.c')
        self.assertIn('APerformanceHint_setPreferPowerEfficiency', perf)
        self.assertIn('ASessionCreationConfig_setPreferPowerEfficiency', perf)
        self.assertIn('steady() ? 33333333', perf)
        self.assertIn('work_cpu', perf)
        self.assertIn('if (steady() && nice < 0) nice = 0;', perf)
        self.assertIn('steady: adpf_eff=%d target_ms=%.1f work_cpu_ms=%.2f gpu_ms=%.2f floor_top=%d nice=%d caps=%s headroom=%.2f thermal=%d watts=%.2f budget=%.1f lever=%d', perf)
        self.assertIn('DM_STEADY_CLOCKS', read(REPO/'dm/gfx/vk_android/vka_exec.c'))
        self.assertIn('vka_enc_busy_ns', read(REPO/'dm/gfx/vk_android/vka_enc.c'))
    def test_docs_and_workflow(self):
        self.assertIn('DM_STEADY_CLOCKS', read(REPO/'peanuts-docs/reference/env_switches.tsv'))
        self.assertIn('DM_STEADY_CLOCKS', read(REPO/'peanuts-docs/reference/advanced_settings.tsv'))
        yml = read(REPO/'.github/workflows/emunative-apk.yml')
        self.assertRegex(yml, r'branches: \[emunative-rebrand(, encoder-cold-test)?\]')
if __name__ == '__main__': unittest.main()
