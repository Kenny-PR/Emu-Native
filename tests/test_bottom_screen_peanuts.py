"""The launcher's background peanuts pop when tapped, and count.

Upstream's BananaBackgroundView draws the peanuts under the launcher's pages; a tap pops the peanut under it. The tap test (dev.peanuts.ui.BackgroundTap: a press on the background that moves no more than the slop and
lifts before a long press, as MainActivity.bananaTaps) runs on the JVM; javac compiles it with app/src/jvmtest's BackgroundTapJvmTest. Skipped
without a JDK. The pop is counted through MainActivity's own counter (Prefs.addBananaPopped and Settings' line), with upstream's pop animation and counter left as they are. The second display's panel (dev.peanuts.ui.BottomPanel) is gone, so the counting lives only in MainActivity's setOnPop lambda."""
The launcher's page on the second display (dev.peanuts.ui.BottomPanel) draws upstream's PeanutBackgroundView under its pages, but nothing routed a tap to
its popAt: tapping the peanuts there did nothing. The tap test (dev.peanuts.ui.BackgroundTap: a press on the background that moves no more than the slop and
lifts before a long press, as MainActivity.peanutTaps) runs on the JVM; javac compiles it with app/src/jvmtest's BackgroundTapJvmTest. Skipped
without a JDK. The rest reads the sources: the panel feeds every touch to it without taking any, pops the peanut under a tap, and the pop is counted through
MainActivity's own counter (Prefs.addBananaPopped and Settings' line), with upstream's pop animation and counter left as they are."""
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
UI = REPO / 'app/src/main/java/dev/peanuts/ui'
MAIN = REPO / 'app/src/main/java/dev/peanuts/app'
TEST = REPO / 'app/src/jvmtest/java/dev/peanuts/ui/BackgroundTapJvmTest.java'


def read(p):
    return p.read_text(encoding='utf-8')


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class Tap(unittest.TestCase):
    def test_jvm(self):
        with tempfile.TemporaryDirectory(prefix='bgtap_') as t:
            subprocess.run(['javac', '-encoding', 'UTF-8', '-Xlint:all', '-Werror', '-d', t, str(UI / 'BackgroundTap.java'), str(TEST)], check=True)
            r = subprocess.run(['java', '-cp', t, 'dev.peanuts.ui.BackgroundTapJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')


class Panel(unittest.TestCase):
    def test_main_activity_counts_as_on_top(self):
        src = read(MAIN / 'MainActivity.java')
        m = re.search(r'bananas\.setOnPop\(\(\) -> \{(.*?)\}\);', src, re.S)
        self.assertIsNotNone(m, 'MainActivity does not count a popped peanut')
        body = m.group(1)
        self.assertIn('Prefs.addBananaPopped(this)', body)
        self.assertIn('CLOCK_TICK', body)
        self.assertIn('poppedText.setText(poppedLine(n))', body)
        hook = [l for l in src.splitlines() if 'dev.peanuts.ui.BottomScreen.onPop(' in l]
        self.assertEqual(len(hook), 1, 'one hook line')
        self.assertIn('Prefs.addBananaPopped(this)', hook[0])
        self.assertIn('poppedText.setText(poppedLine(n))', hook[0])

    def test_upstream_pop_unchanged(self):
        # package 2 replaces the pop and the counter: this fix leaves both as upstream has them
        view = read(MAIN / 'PeanutBackgroundView.java')
        self.assertIn('private static final long POP_MS = 260, RESPAWN_MS = 5000, GROW_MS = 380;', view)
        self.assertIn('static long addBananaPopped(Context c)', read(MAIN / 'Prefs.java'))
        self.assertIn('"Eggs cracked: "', read(MAIN / 'MainActivity.java'))   # the pop line says what the fork's About counter says ("Eggs cracked")


if __name__ == '__main__':
    unittest.main()
