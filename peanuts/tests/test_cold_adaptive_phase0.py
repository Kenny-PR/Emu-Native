"""Cold adaptativo Phase 0: schema 2 + shadow log only, no behaviour change."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
PEANUTS = REPO / 'android/app/src/main/java/dev/peanuts'
APP = REPO / 'android/app/src'


class ColdAdaptivePhase0(unittest.TestCase):
    def test_switch_registries_default_off(self):
        prefs = (NX / 'Prefs.java').read_text(encoding='utf-8')
        self.assertIn('getBoolean("cold_adaptive_shadow", false)', prefs)
        self.assertIn('"Cold adaptativo (test)"', (NX / 'MainActivity.java').read_text(encoding='utf-8'))
        self.assertIn('r("Cold adaptativo (test)", "temp")',
                      (PEANUTS / 'ui/SettingsSections.java').read_text(encoding='utf-8'))
        self.assertIn('put(m, "Cold adaptativo (test)"',
                      (PEANUTS / 'ui/SettingsHelp.java').read_text(encoding='utf-8'))

    def test_schema2_fields_and_files(self):
        session = (PEANUTS / 'ingame/Session.java').read_text(encoding='utf-8')
        for field in ('\\"schema\\":2', 'config_hash', 'battery_start_pct', 'battery_end_pct',
                      'charging_fraction', 'thermal_max', 'headroom_max', 'end_state',
                      'cold_adaptive_shadow', 'sessions', 'last-'):
            self.assertIn(field, session)
        ingame = (NX / 'InGamePeanuts.java').read_text(encoding='utf-8')
        for field in ('cold_phone', 'cap_current', 'resolution_choice', 'upscaler',
                      'emuflow_max', 'driver_choice', 'power_budget_deciw',
                      'adaptive_resolution', 'thermal_cap', 'display_hz', 'dex_detected'):
            self.assertIn(field, ingame)

    def test_anti_flapping_rules(self):
        machine = (PEANUTS / 'ingame/ColdAdaptiveShadow.java').read_text(encoding='utf-8')
        for rule in ('GRACE_MS = 120_000', 'MIN_CHANGE_MS = 30_000',
                     'RECOVER_PACING_BELOW = 98.0', 'RECOVER_SAMPLES = 5',
                     'WARMING_HEADROOM_AT_LEAST = 0.88f', 'WARMING_HEADROOM_SAMPLES = 15',
                     'WARMING_EXIT_HEADROOM_AT_MOST = 0.84f', 'WARMING_SLOPE_AT_LEAST = 4',
                     'smoothedSlope', 'median'):
            self.assertIn(rule, machine)
        session = (PEANUTS / 'ingame/Session.java').read_text(encoding='utf-8')
        self.assertIn('ColdAdaptiveShadow.smoothedSlope', session)
        self.assertIn('shown >= 40', session)

    def test_shadow_never_acts(self):
        session = (PEANUTS / 'ingame/Session.java').read_text(encoding='utf-8')
        machine = (PEANUTS / 'ingame/ColdAdaptiveShadow.java').read_text(encoding='utf-8')
        self.assertIn('cold-adaptive shadow: state=%s would=%s', session)
        for state in ('STEADY', 'WARMING', 'SHED', 'RECOVER', 'HOT_HOLD'):
            self.assertIn(state, machine)
        # Phase 0 must not write live control, env or caps from the shadow path.
        for forbidden in ('ctl.txt', 'DM_VK_GPU_FLOOR', 'fpsCapSet', 'fpsLimitSet',
                          'frameGenQualitySet', 'Prefs.coldPhone(', 'powerBudget('):
            self.assertNotIn(forbidden, session)
            self.assertNotIn(forbidden, machine)


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class AntiFlappingJvm(unittest.TestCase):
    def test_sequences(self):
        with tempfile.TemporaryDirectory(prefix='coldadaptive_') as t:
            subprocess.run(['javac', '-encoding', 'UTF-8', '-Xlint:all', '-Werror', '-d', t,
                            str(PEANUTS / 'ingame/ColdAdaptiveShadow.java'),
                            str(APP / 'jvmtest/java/dev/peanuts/ingame/ColdAdaptiveShadowJvmTest.java')], check=True)
            r = subprocess.run(['java', '-cp', t, 'dev.peanuts.ingame.ColdAdaptiveShadowJvmTest'],
                               capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')


if __name__ == '__main__':
    unittest.main()
