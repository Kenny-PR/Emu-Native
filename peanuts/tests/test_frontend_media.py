"""A frontend's pictures (Settings › Library › Frontend pictures): each game takes its cover and banner from what ES-DE or Cocoon scraped, and
Game options › Pictures stays the choice on top of it.

The pure half runs on the JVM (android/app/src/jvmtest/java/dev/peanuts/folders/FrontendMediaJvmTest.java: Cocoon's and ES-DE's layouts, the folder
picked at any level, names by title ID, update and DLC ID, file name and title, the order of types); it is skipped without a JDK. The source checks say
that the folder kind, the scan, Game options and the settings search keep to it, and that nothing is downloaded."""
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
APP = REPO / 'android/app/src'
JAVA = APP / 'main/java/dev/peanuts'
MEDIA = JAVA / 'folders/FrontendMedia.java'
TEST = APP / 'jvmtest/java/dev/peanuts/folders/FrontendMediaJvmTest.java'


def read(p):
    return Path(p).read_text(encoding='utf-8')


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class MediaJvm(unittest.TestCase):
    def test_layouts(self):
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d, str(MEDIA), str(TEST)], capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.peanuts.folders.FrontendMediaJvmTest', d], capture_output=True, text=True, timeout=120)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class NlibJvm(unittest.TestCase):
    def test_banner_parse(self):
        art = JAVA / 'ui/NlibArt.java'
        test = APP / 'jvmtest/java/dev/peanuts/ui/NlibArtJvmTest.java'
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d, str(art), str(test)], capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.peanuts.ui.NlibArtJvmTest'], capture_output=True, text=True, timeout=120)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')


class Wiring(unittest.TestCase):
    def test_no_android_and_no_network_in_the_matcher(self):
        src = read(MEDIA)
        self.assertNotIn('import android', src)
        for word in ('java.net', 'http', 'URL('):
            self.assertNotIn(word, src)

    def test_pictures_never_downloaded(self):
        src = read(JAVA / 'ui/GamePictures.java')
        for word in ('java.net', 'HttpURLConnection', 'URL('):
            self.assertNotIn(word, src)

    def test_folder_kind(self):
        kinds = read(JAVA / 'folders/FolderKinds.java')
        self.assertRegex(kinds, r'new FolderKind\("media", "Frontend pictures", "Frontend pictures", "picture",')
        self.assertIn('Arrays.asList(GAMES, ADDONS, BUILDS, SAVES, MEDIA, FRONTEND)', kinds)
        self.assertIn('PeanutsPrefs.mediaDirs(c)', kinds)
        lib = read(JAVA / 'ui/LibrarySettings.java')
        # a kind's request code may be past 70: the kinds are asked before the 60 to 70 range check
        self.assertLess(lib.index('FolderKinds.ofRequest(request)'), lib.index('if (request < REQ_KEYS || request > REQ_MOD_ZIP) return false;'))

    def test_scan_syncs_after_the_games_own_covers(self):
        lib = read(JAVA / 'ui/Library.java')
        scan = lib[lib.index('private void scan()'):lib.index('private void staleCheck()')]
        self.assertLess(scan.index('LibraryScanner.icon(a, x)'), scan.index('GamePictures.sync(a, t, list);'))

    def test_a_stand_in_is_never_kept_beside_a_nup(self):
        self.assertIn('NupIcon.keep(t.base.file, GamePictures.gameIcon(c, t.titleId))', read(JAVA / 'ui/LibraryScanner.java'))

    def test_game_options(self):
        src = read(JAVA / 'ui/GamePictures.java')
        self.assertIn('"Fetch from the frontend again"', src)
        self.assertIn('"From " + cf', src)
        # the player's own picture, "From the game" and "Remove" each stop the frontend's from replacing it
        self.assertRegex(src, r'setBanner\(a, id, in\);\s*mark\(from\(a, id, request == REQ_COVER \? "cover" : "banner"\), "own"\);')
        self.assertIn('mark(from(c, id, "cover"), "game");', src)
        self.assertIn('mark(from(a, id, "banner"), "none");', src)

    def test_settings_row_and_help(self):
        self.assertIn('r("Frontend pictures", "picture")', read(JAVA / 'ui/SettingsSections.java'))
        self.assertIn('put(m, "Frontend pictures",', read(JAVA / 'ui/SettingsHelp.java'))

    def test_nlib_banner_is_fetched_not_taken(self):
        """Nlib's banner (Settings › App › Fetch banner art): the only download in the pictures flow, gated so it never replaces the player's own
        picture, the frontend's, or a removal, and never overwritten by the frontend's sync."""
        pics = read(JAVA / 'ui/GamePictures.java')
        art = read(JAVA / 'ui/NlibArt.java')
        self.assertNotIn('import android', art, 'the fetch and the parse are plain Java, for the JVM test')
        self.assertIn('api.nlib.cc', art)
        self.assertIn('"EmuNative"', art, 'the fetch says who it is')
        self.assertIn('h.setConnectTimeout(CONNECT_MS);', art)
        self.assertIn('h.setReadTimeout(READ_MS);', art)
        # the gate: the switch, a banner already there, and every marker that is not Nlib's own
        self.assertIn('PeanutsPrefs.nlibBanners(c)', pics)
        self.assertIn('if (banner(c, idU).isFile()) return;', pics)
        self.assertIn('m.startsWith(NLIB_MARK)', pics)
        self.assertIn('"unknownAt_" + idU', pics, 'Nlib does not know this game yet: not asked again for two weeks')
        self.assertIn('"failedAt_" + idU', pics, 'a failed fetch waits ten minutes')
        self.assertIn('NLIB_FETCHING.add(idU)', pics, 'the same game is never fetched twice at once')
        self.assertIn('mark(from(c, id, "banner"), NLIB_MARK + System.currentTimeMillis());', pics)
        self.assertIn('Library.bannerChanged(id);', pics, 'a banner that lands refreshes the hero showing that game')
        # the frontend's sync never touches an Nlib banner: its condition only takes a missing marker or the frontend's own
        sync = pics[pics.index('static void sync('):pics.index('\n    }\n', pics.index('static void sync('))]
        self.assertNotIn('nlib', sync)
        self.assertIn('if (m == null ? !banner(c, id).isFile() : m.startsWith(FRONTEND)) frontend(c, id, t.name, names, false, m, banners);', sync)
        # the scan fetches after the frontend's sync, and the hero fetches lazily when it has no banner
        lib = read(JAVA / 'ui/Library.java')
        scan = lib[lib.index('private void scan()'):lib.index('private void staleCheck()')]
        self.assertLess(scan.index('GamePictures.sync(a, t, list);'), scan.index('GamePictures.maybeFetchBanners(a, t, list);'))
        self.assertIn('GamePictures.maybeFetchBanner(a, k.r.id());', lib)
        # the row says where the banner came from, and the switch lives next to the beta-updates toggle, on by default
        self.assertIn('"From Nlib"', pics)
        self.assertIn('public static boolean nlibBanners(Context c) { return of(c).getBoolean("nlib_banners", true); }', read(JAVA / 'PeanutsPrefs.java'))
        settings = read(JAVA / 'ui/LibrarySettings.java')
        self.assertIn('"Fetch banner art"', settings)
        self.assertIn('PeanutsPrefs.nlibBanners(a)', settings)
        self.assertLess(settings.index('Beta updates'), settings.index('Fetch banner art'))
        self.assertIn('put(m, "Fetch banner art",', read(JAVA / 'ui/SettingsHelp.java'))


if __name__ == '__main__':
    unittest.main()
