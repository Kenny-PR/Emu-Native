"""Cold phone mode (EMU NATIVE test): the phone-first default for phones without a cooler.
Switch in Settings > Graphics > Performance, on by default for the A/B; on, every start is
capped at 30 with frame generation and the thermal cap, adaptive resolution (early, on the
headroom forecast), frame pacing, ghosting and gentle preparation are automatic; off is
exactly as before, the individual switches untouched."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / 'android/app/src/main/java'
NX = JAVA / 'dev/nxnative/android'


class ColdPhone(unittest.TestCase):
    def test_switch(self):
        prefs = (NX / 'Prefs.java').read_text(encoding='utf-8')
        self.assertIn('static boolean coldPhone(Context c) { return of(c).getBoolean("cold_phone", true); }', prefs)
        self.assertNotIn('gameKey("cold_phone"', prefs)   # global only
        self.assertIn('"Cold phone mode"', (NX / 'MainActivity.java').read_text(encoding='utf-8'))
        self.assertIn('r("Cold phone mode", "temp")',
                      (JAVA / 'dev/peanuts/ui/SettingsSections.java').read_text(encoding='utf-8'))
        help_text = (JAVA / 'dev/peanuts/ui/SettingsHelp.java').read_text(encoding='utf-8')
        line = [l for l in help_text.splitlines() if '"Cold phone mode"' in l][0]
        self.assertNotIn('frame rate', line)   # stays out of the frame rate search
        self.assertNotIn('generated', line)

    def test_launch_env(self):
        ga = (NX / 'GameActivity.java').read_text(encoding='utf-8')
        self.assertIn('boolean saver = cold || Prefs.batterySaver(this);', ga)   # cap 30 + frame generation + thermal + adaptive
        self.assertIn('if (cold || (prof != null && prof.fgGrid)', ga)          # frame pacing automatic
        self.assertIn('cold || Prefs.fgGhost(this)', ga)                          # ghosting automatic
        self.assertIn('if (cold || Prefs.gentlePrewarm(this))', ga)               # gentle preparation automatic
        self.assertIn('env.add("DM_ADAPTIVE_EARLY=1")', ga)

    def test_early_trigger(self):
        h = (REPO / 'dm/gfx/nvn/hle_nvn.c').read_text(encoding='utf-8')
        self.assertIn('DM_ADAPTIVE_EARLY', h)
        self.assertIn('hr >= 1.0f', h)
        v = (REPO / 'dm/gfx/vk_android/vka_perf.c').read_text(encoding='utf-8')
        self.assertIn('float dm_thermal_headroom(void)', v)
        self.assertIn('th_hr(th_mgr, 10)', v)   # 10 s forecast

    def test_named_test_apk(self):
        wf = (REPO / '.github/workflows/emunative-apk.yml').read_text(encoding='utf-8')
        self.assertIn('emunative-${{ github.ref_name }}.apk', wf)
        self.assertIn('NX_TEST_LABEL', (NX / 'Prefs.java').read_text(encoding='utf-8'))


if __name__ == '__main__':
    unittest.main()
