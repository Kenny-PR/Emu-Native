"""Cold phone mode steady stack candidate (EMU NATIVE Option A): no new switches."""
import unittest
from pathlib import Path
REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
UI = REPO / 'android/app/src/main/java/dev/peanuts/ui'
def read(p): return Path(p).read_text(encoding='utf-8', errors='ignore')
class ColdSteadyCandidate(unittest.TestCase):
    def test_no_new_switches(self):
        self.assertFalse((NX/'EncoderCold.java').exists())
        self.assertFalse((NX/'SteadyClocks.java').exists())
        main = read(NX/'MainActivity.java')
        self.assertNotIn('"Encoder cold"', main)
        self.assertNotIn('"Steady clocks (test)"', main)
        self.assertIn('"Cold phone mode"', main)
    def test_cold_sends_stack(self):
        ga = read(NX/'GameActivity.java')
        self.assertIn('if (cold) {   // Cold phone mode\'s steady stack', ga)
        for env in ['DM_STEADY_CLOCKS=1','DM_VK_ENC_SPIN=200','DM_VK_ENC_SPIN_CONS=0','DM_VK_ENC_BATCH=32768','DM_VK_GPU_FLOOR=0','DM_VK_GPU_FLOOR_AUTO=0']:
            self.assertIn(env, ga)
    def test_native_steady_and_work_guard(self):
        perf = read(REPO/'dm/gfx/vk_android/vka_perf.c')
        self.assertIn('APerformanceHint_setPreferPowerEfficiency', perf)
        self.assertIn('ASessionCreationConfig_setPreferPowerEfficiency', perf)
        self.assertIn('steady() && period_s >= 0.025 ? 33333333', perf)
        self.assertIn('steady() && period_ns >= 25000000 ? 33333333', perf)
        self.assertIn('counter_delta(uint64_t cur, uint64_t prev)', perf)
        self.assertIn('clamp_work_ns', perf)
        self.assertIn('if (!enc0) enc0 = enc;', perf)
        self.assertIn('counter_delta(cpu, P.cpu0) + counter_delta(enc, enc0)', perf)
        self.assertNotIn('(cpu - P.cpu0) + (enc - enc0)', perf)
        self.assertIn('if (steady() && nice < 0) nice = 0;', perf)
        self.assertIn('steady: adpf_eff=%d target_ms=%.1f work_cpu_ms=%.2f', perf)
    def test_encoder_split_counters(self):
        enc = read(REPO/'dm/gfx/vk_android/vka_enc.c')
        self.assertIn('g_spin_cons_ns', enc)
        self.assertIn('spin_over(t0, &g_spin_cons_ns)', enc)
        self.assertIn('spin_over(t0_, &g_spin_ns)', enc)
        self.assertIn('enc-measure encoder spin', enc)
        self.assertIn('vka_enc_busy_ns', enc)
        self.assertIn('DM_VK_ENC_SPIN_CONS', read(REPO/'dm/gfx/vk_android/vka_ctl.c'))
    def test_docs(self):
        env = read(REPO/'peanuts-docs/reference/env_switches.tsv')
        self.assertIn('DM_STEADY_CLOCKS', env)
        self.assertIn('Cold phone mode sends 0', env)
        self.assertIn('DM_STEADY_CLOCKS', read(REPO/'peanuts-docs/reference/advanced_settings.tsv'))
        self.assertIn('Heat protections turn on automatically', read(UI/'SettingsHelp.java'))
if __name__ == '__main__': unittest.main()
