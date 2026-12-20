"""Cold adaptativo Phase 2: reversible guardrail levers, rollback, no fps/power/driver."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
PEANUTS = REPO / 'android/app/src/main/java/dev/peanuts'
APP = REPO / 'android/app/src'


class ColdAdaptivePhase2(unittest.TestCase):
    def test_switch_default_off_and_rollback(self):
        self.assertIn('getBoolean("cold_adaptive_shadow", false)', (NX / 'Prefs.java').read_text(encoding='utf-8'))
        game = (NX / 'GameActivity.java').read_text(encoding='utf-8')
        self.assertIn('DM_COLD_ADAPT=1', game)
        self.assertIn('coldAdaptRollback', game)
        self.assertIn('"off"', game)
        session = (PEANUTS / 'ingame/Session.java').read_text(encoding='utf-8')
        self.assertIn('cold_adaptive_rollback', session)
        self.assertIn('game_owned', session)
        self.assertIn('restoreAdaptive("pause")', (NX / 'InGamePeanuts.java').read_text(encoding='utf-8'))
        self.assertIn('restoreAdaptive("exit")', session)
        self.assertIn('restoreAdaptive("switch_off")', session)

    def test_levers_live_and_never_fps_power_driver(self):
        ingame = (NX / 'GameActivity.java').read_text(encoding='utf-8')
        for lever in ('DM_COLD_ADAPT_RES=', 'DM_COLD_ADAPT_PREWARM=', 'DM_VK_GPU_FLOOR=',
                      'DM_VK_GPU_FLOOR_AUTO=', 'frameGenQualitySet'):
            self.assertIn(lever, ingame)
        guardrail = (PEANUTS / 'ingame/ColdAdaptiveGuardrail.java').read_text(encoding='utf-8')
        for forbidden in ('fps', 'powerBudget', 'driver', 'Prefs'):
            self.assertNotIn(forbidden, guardrail.replace('frame rate, power budget or driver', ''))
        ctl = (REPO / 'dm/gfx/vk_android/vka_ctl.c').read_text(encoding='utf-8')
        for key in ('DM_COLD_ADAPT_RES', 'DM_COLD_ADAPT_PREWARM', 'DM_VK_GPU_FLOOR_AUTO'):
            self.assertIn(key, ctl)
        self.assertIn('VKA_ENV("DM_COLD_ADAPT_RES", 0)',
                      (REPO / 'dm/gfx/vk_android/vka_resscale.inc').read_text(encoding='utf-8'))
        self.assertIn('force < 0', (REPO / 'dm/gfx/vk_android/vka_resscale.h').read_text(encoding='utf-8'))
        self.assertIn('VKA_ENV("DM_COLD_ADAPT_PREWARM", 0)',
                      (REPO / 'dm/gfx/vk_android/vka_pso.c').read_text(encoding='utf-8'))
        session = (PEANUTS / 'ingame/Session.java').read_text(encoding='utf-8')
        self.assertIn('cold-adaptive action: state=%s lever=%s', session)
        self.assertIn('cold_adaptive\\":{\\"enabled\\"', session)


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class GuardrailJvm(unittest.TestCase):
    def test_sequences(self):
        with tempfile.TemporaryDirectory(prefix='coldadaptive2_') as t:
            subprocess.run(['javac', '-encoding', 'UTF-8', '-Xlint:all', '-Werror', '-d', t,
                            str(PEANUTS / 'ingame/ColdAdaptiveGuardrail.java'),
                            str(APP / 'jvmtest/java/dev/peanuts/ingame/ColdAdaptiveGuardrailJvmTest.java')], check=True)
            r = subprocess.run(['java', '-cp', t, 'dev.peanuts.ingame.ColdAdaptiveGuardrailJvmTest'],
                               capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')


if __name__ == '__main__':
    unittest.main()
