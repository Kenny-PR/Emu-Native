"""Emu Native branding on the Peanuts 0.2.3 sync: every user-facing Peanuts logo is the emu,
and words that name this app say Emu Native. Upstream names stay only as credits/attribution:
AboutData's maker and license rows, the fork line in MainActivity, and the mod catalog's
"tested in Peanuts Native" (upstream did that testing; claiming it for Emu Native would be false).
Internal names (packages, resource names, style names, the FrontendEntry file marker, the
peanuts-native.dev service domain behind NX_SITE_LINK) are not user-facing branding and stay.
"""
import pathlib
import unittest

REPO = pathlib.Path(__file__).resolve().parent.parent
MAIN = REPO / 'app/src/main'
EMU = REPO / 'app/src/emunative/res/drawable'


class Logos(unittest.TestCase):
    def test_every_peanut_logo_has_an_emu_overlay(self):
        # launcher/adaptive/mono/background/small/solid/theme badges: the overlay wins by name
        names = ['ic_peanut.xml', 'ic_peanut_happy.xml', 'ic_peanut_mono.xml', 'ic_peanut_happy_mono.xml',
                 'ic_banana.xml', 'ic_banana_happy.xml', 'ic_banana_mono.xml', 'ic_banana_happy_mono.xml',
                 'pi_peanut.xml', 'pis_peanut.xml', 'pi_peanuts_local.xml', 'pi_peanuts_online.xml']
        names += sorted(p.name for p in (MAIN / 'res/drawable').glob('pn_icon_*.xml'))
        self.assertGreater(len(names), 20)
        for name in names:
            with self.subTest(name=name):
                overlay = EMU / name
                self.assertTrue(overlay.is_file(), f'{name}: no Emu Native overlay, the peanut would show')
                self.assertIn('emu', overlay.read_text(encoding='utf-8').lower())


class Words(unittest.TestCase):
    def test_no_self_reference_says_peanuts(self):
        banned = ['"Peanuts Native"', 'Peanuts Miis', 'Peanuts session', 'the Peanuts tab of',
                  'Peanuts drifting', 'Pictures, Peanuts', 'share it with Peanuts',
                  'Peanuts Native hosts', 'Peanuts Native uses', '<title>Peanuts</title>']
        # credits/attribution files may name upstream; everywhere else may not
        allowed = {'AboutData.java', 'MainActivity.java', 'ModCatalogUi.java', 'FrontendEntry.java'}
        bad = []
        for p in list((MAIN / 'java').rglob('*.java')) + [MAIN / 'AndroidManifest.xml']:
            if p.name in allowed:
                continue
            text = p.read_text(encoding='utf-8', errors='ignore')
            for word in banned:
                if word in text:
                    bad.append(f'{p.relative_to(REPO)}: {word}')
        self.assertEqual(bad, [])

    def test_credits_stay(self):
        about = (MAIN / 'java/dev/peanuts/ui/AboutData.java').read_text(encoding='utf-8')
        self.assertIn('"igawa6", "Peanuts Native"', about)
        self.assertIn('"moceure", "Banana Native"', about)
        main = (MAIN / 'java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('Emu Native is a fork of Peanuts Native by igawa6', main)


if __name__ == '__main__':
    unittest.main()
