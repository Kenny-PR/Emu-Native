"""Peanuts Local on Home's game card (canvas board T2): a ready game whose main imports nn::ldn gets a Play together button on its card on the bottom screen,
the game page's sheet (PlayTogether.open), with the line who it is for and the rooms of its game nearby from a short browse while the card shows. Y stays
Game page (decided 2026-11-30: the controller's only way from Home to a game's page, which has Play together too; the bottom screen takes no key focus,
so the button has no key). On the JVM (PlayTogetherCardJvmTest) the two lines; from the sources the wiring and when the browse runs. The JVM part is
skipped without a JDK."""
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
APP = REPO / 'android/app/src'
UI = APP / 'main/java/dev/peanuts/ui'
LOCAL = APP / 'main/java/dev/peanuts/local'
TEST = APP / 'jvmtest/java/dev/peanuts/ui/PlayTogetherCardJvmTest.java'


def read(p):
    return p.read_text(encoding='utf-8')


def body(src, sig):
    i = src.index(sig)
    return src[i:src.index('\n    }\n', i)]


class Wiring(unittest.TestCase):
    def test_counts_as_the_sheet_does(self):
        cr = read(UI / 'CardRooms.java')
        # the card counts with the sheet's own rule (RoomBrowser.nearby: this title's protocol-1 rooms, whatever their version, mods or players)
        self.assertIn('int n = RoomBrowser.nearby(rooms, id);', cr)
        rb = read(LOCAL / 'RoomBrowser.java')
        near = rb[rb.index('public static int nearby('):]
        self.assertIn('f.txt.version == RoomTxt.VERSION && f.txt.titleId != null && f.txt.titleId.equalsIgnoreCase(titleId)', near[:400])
        # the first room's name for "1 room nearby: <name>'s room" is picked with the same rule
        self.assertIn('Predicate<RoomBrowser.Found> ours = f -> f.txt.version == RoomTxt.VERSION && f.txt.titleId != null && f.txt.titleId.equalsIgnoreCase(id);', cr)

    def test_texts(self):
        for f in (UI / 'PlayTogetherCard.java', UI / 'CardRooms.java'):
            for s in re.findall(r'"((?:[^"\\]|\\.)*)"', read(f)):
                for bad in ('—', '–', '·', ' • ', '...', '…', '!'):
                    self.assertNotIn(bad, s, f'{f.name}: "{s}" (UI-RULES.md)')


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class Jvm(unittest.TestCase):
    def test_play_together_card(self):
        srcs = [UI / 'PlayTogetherCard.java', TEST]
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d] + [str(s) for s in srcs], capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.peanuts.ui.PlayTogetherCardJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')


if __name__ == '__main__':
    unittest.main()
