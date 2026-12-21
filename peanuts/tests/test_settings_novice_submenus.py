"""Novice settings detail pages: Adaptive Cold rename, short rows, visual selectors."""
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
NX = ROOT / 'android/app/src/main/java/dev/nxnative/android'
UI = ROOT / 'android/app/src/main/java/dev/peanuts/ui'


class NoviceSubmenus(unittest.TestCase):
    def test_adaptive_cold_name_and_default(self):
        main = (NX / 'MainActivity.java').read_text()
        self.assertIn('"Adaptive Cold"', main)
        self.assertNotIn('Cold adaptativo', main)
        self.assertIn('r("Adaptive Cold", "temp")', (UI / 'SettingsSections.java').read_text())
        self.assertIn('put(m, "Adaptive Cold"', (UI / 'SettingsHelp.java').read_text())

    def test_detail_pages_and_visual_selectors(self):
        detail = (NX / 'NoviceDetail.java').read_text()
        self.assertIn('Recommended:', detail)
        self.assertIn('static void slider', detail)
        self.assertIn('NoviceDetail.slider', (NX / 'ResScale.java').read_text())
        self.assertIn('10.0 W', (NX / 'PowerBudgetSlider.java').read_text())
        self.assertIn('Recommended: Off for most people', (NX / 'PowerBudgetSlider.java').read_text())
        for name in ('Adaptive Cold', 'Cold phone mode', 'Thermal cap', 'Adaptive resolution',
                     'Frame pacing', 'EmuFlow ghosting', 'Gentle shader preparation', 'Use fast cores'):
            self.assertIn(name, (NX / 'MainActivity.java').read_text())


if __name__ == '__main__':
    unittest.main()
