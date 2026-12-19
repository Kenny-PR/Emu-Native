"""Cold adaptativo Phase 0: schema 2 + shadow log only, no behaviour change."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
PEANUTS = REPO / 'android/app/src/main/java/dev/peanuts'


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

    def test_shadow_never_acts(self):
        session = (PEANUTS / 'ingame/Session.java').read_text(encoding='utf-8')
        self.assertIn('cold-adaptive shadow: state=%s would=%s', session)
        for state in ('STEADY', 'WARMING', 'SHED', 'RECOVER', 'HOT_HOLD'):
            self.assertIn(state, session)
        # Phase 0 must not write live control, env or caps from the shadow path.
        for forbidden in ('ctl.txt', 'DM_VK_GPU_FLOOR', 'fpsCapSet', 'fpsLimitSet',
                          'frameGenQualitySet', 'Prefs.coldPhone(', 'powerBudget('):
            self.assertNotIn(forbidden, session)


if __name__ == '__main__':
    unittest.main()
