"""Settings on the second display (dev.peanuts.ui.SettingsPage, BottomScreen.explain, BottomPanel's explanation page): the help table on the JVM
(android/app/src/jvmtest's SettingsHelpJvmTest; skipped without a JDK), and the wiring: what the focus is on is explained, the page leaves when Settings
does, a switch flips from the second display, and PUi.Segmented is upstream's Ui.Segmented without its haptic hook."""
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
APP = REPO / 'android/app/src'
UI = APP / 'main/java/dev/peanuts/ui'


def body(text, start):
    """The block that starts at `start` (its braces balanced)"""
    i = text.index(start)
    j = text.index('{', i)
    depth = 0
    for k in range(j, len(text)):
        depth += {'{': 1, '}': -1}.get(text[k], 0)
        if depth == 0:
            return text[i:k + 1]
    raise AssertionError(start)


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class Jvm(unittest.TestCase):
    def test_jvm(self):
        with tempfile.TemporaryDirectory(prefix='settingshelp_') as t:
            subprocess.run(['javac', '-encoding', 'UTF-8', '-Xlint:all', '-Werror', '-d', t, str(UI / 'SettingsSections.java'), str(UI / 'DeviceScreens.java'), str(UI / 'SettingsHelp.java'),
                            str(APP / 'jvmtest/java/dev/peanuts/ui/SettingsHelpJvmTest.java')], check=True)
            r = subprocess.run(['java', '-cp', t, 'dev.peanuts.ui.SettingsHelpJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')


class Wiring(unittest.TestCase):
    def test_segmented_is_upstreams(self):
        up = body((APP / 'main/java/dev/nxnative/android/Ui.java').read_text(encoding='utf-8'), 'static final class Segmented')
        ours = body((UI / 'PUi.java').read_text(encoding='utf-8'), 'public static final class Segmented')
        up = up.replace('dev.peanuts.ui.Feel.picked(v); ', '').replace('   // PEANUTS: Feel.picked, the choice\'s haptic', '')
        norm = lambda s: re.sub(r'\bpublic ', '', s)
        self.assertEqual(norm(ours), norm(up))


if __name__ == '__main__':
    unittest.main()
