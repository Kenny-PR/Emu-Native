"""The Performance group (EMU NATIVE): the heat/battery options built 2026-12-13 sit in their own
group under Graphics, after Picture, in Settings (SettingsSections) and in a game's Graphics area
(GameAreas, the rows a game can have of its own). Grouping only: no row is renamed, so search
(SettingsPage puts the group in a hit's text and its "where" line) and the control interface's
find("performance") pick it up from the tables."""
import re
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
UI = REPO / 'android/app/src/main/java/dev/peanuts/ui'

PERFORMANCE = ["Cold phone mode", "Adaptive Cold", "Thermal cap", "Adaptive resolution", "Frame pacing",
               "Power budget", "EmuFlow ghosting", "Gentle shader preparation", "Descriptor dirty (test)"]
PER_GAME = ["Thermal cap", "Adaptive resolution", "Frame pacing", "Power budget"]


def group_rows(src, group):
    """The row titles of one SettingsSections group, in table order"""
    i = src.index(f'new Group("{group}"')
    j = src.find('new Group("', i + 1)
    body = src[i:j if j > 0 else len(src)]
    return re.findall(r'\br\("([^"]+)",', body)


class PerformanceSubmenu(unittest.TestCase):
    def test_settings_performance_group(self):
        src = (UI / 'SettingsSections.java').read_text(encoding='utf-8')
        self.assertEqual(PERFORMANCE, group_rows(src, 'Performance'))
        picture = group_rows(src, 'Picture')
        for title in PERFORMANCE:
            self.assertNotIn(title, picture)
        # Performance sits after Picture and before Speed in the Graphics section
        self.assertLess(src.index('new Group("Picture"'), src.index('new Group("Performance"'))
        self.assertLess(src.index('new Group("Performance"'), src.index('new Group("Speed"'))

    def test_game_performance_group(self):
        src = (UI / 'GameAreas.java').read_text(encoding='utf-8')
        i = src.index('group(GRAPHICS, "Performance"')
        body = src[i:src.index(');', i)]
        self.assertEqual(PER_GAME, re.findall(r'"([^"]+)", "(?:temp|dynamic|clock|battery)"', body))
        j = src.index('group(GRAPHICS, "Picture"')
        picture = src[j:src.index(');', j)]
        for title in PER_GAME:
            self.assertNotIn(f'"{title}"', picture)


if __name__ == '__main__':
    unittest.main()
