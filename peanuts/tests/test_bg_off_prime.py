"""Background off fast cores (EMU NATIVE test): the background compile threads stay off the
phone's fastest cores while the game runs. Switch in Settings > Graphics > Performance, on by
default for the A/B; off leaves placement to Android. Placement is by thread name in
nxlaunch.c, checked every few seconds from GameActivity's pin loop; the preparing step before
the game starts (vk-psoprep) and the upload helpers a frame waits for (vk-upload) are not placed."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / 'android/app/src/main/java'
NX = JAVA / 'dev/nxnative/android'


class BgOffPrime(unittest.TestCase):
    def test_switch(self):
        prefs = (NX / 'Prefs.java').read_text(encoding='utf-8')
        self.assertIn('static boolean bgOffPrime(Context c) { return of(c).getBoolean("bg_off_prime", true); }', prefs)
        self.assertNotIn('gameKey("bg_off_prime"', prefs)   # global only
        self.assertIn('"Background off fast cores"', (NX / 'MainActivity.java').read_text(encoding='utf-8'))
        self.assertIn('r("Background off fast cores", "cores")',
                      (JAVA / 'dev/peanuts/ui/SettingsSections.java').read_text(encoding='utf-8'))
        help_text = (JAVA / 'dev/peanuts/ui/SettingsHelp.java').read_text(encoding='utf-8')
        line = [l for l in help_text.splitlines() if '"Background off fast cores"' in l][0]
        self.assertNotIn('frame rate', line)   # stays out of the frame rate search
        self.assertNotIn('generated', line)

    def test_placement(self):
        ga = (NX / 'GameActivity.java').read_text(encoding='utf-8')
        self.assertIn('Native.placeBackgroundThreads()', ga)
        self.assertIn('Native.unplaceBackgroundThreads()', ga)
        native = (NX / 'Native.java').read_text(encoding='utf-8')
        self.assertIn('static native int placeBackgroundThreads();', native)
        c = (REPO / 'android/app/src/main/cpp/nxlaunch.c').read_text(encoding='utf-8')
        for name in ('vk-prewarm', 'vk-psopt', 'vk-cswarm', 'vk-psoasync', 'vk-psopre', 'vk-cslane', 'vk-pcache'):
            self.assertIn(f'"{name}"', c)
        names = [l for l in c.splitlines() if 'static const char *const names[]' in l][0]
        self.assertNotIn('vk-psoprep', names)   # the preparing step the player waits for
        self.assertNotIn('vk-upload', names)     # a frame waits for its helpers
        self.assertIn('background threads off the fast cores', c)   # the log line

    def test_named_test_apk(self):
        wf = (REPO / '.github/workflows/emunative-apk.yml').read_text(encoding='utf-8')
        self.assertIn('emunative-${{ github.ref_name }}.apk', wf)
        self.assertIn('NX_TEST_LABEL', (NX / 'Prefs.java').read_text(encoding='utf-8'))


if __name__ == '__main__':
    unittest.main()
