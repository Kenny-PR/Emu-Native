"""Android/Samsung Game Mode test (EMU NATIVE): Battery adds Cold for one session only."""
import unittest
from pathlib import Path
REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
UI = REPO / 'android/app/src/main/java/dev/peanuts/ui'
def read(p): return Path(p).read_text(encoding='utf-8', errors='ignore')
class GameMode(unittest.TestCase):
    def test_manifest_and_config(self):
        man = read(REPO/'android/app/src/main/AndroidManifest.xml')
        self.assertIn('android:appCategory="game"', man)
        self.assertIn('android:name="android.game_mode_config"', man)
        self.assertIn('android:resource="@xml/game_mode_config"', man)
        xml = read(REPO/'android/app/src/main/res/xml/game_mode_config.xml')
        for a in ['supportsBatteryGameMode="true"','supportsPerformanceGameMode="true"','allowGameDownscaling="false"','allowGameFpsOverride="false"']:
            self.assertIn(a, xml)
    def test_helper_safe_and_semantics(self):
        h = read(NX/'GameMode.java')
        self.assertIn('Build.VERSION.SDK_INT < 31', h)
        self.assertIn('getSystemService(GameManager.class)', h)
        self.assertIn('gm == null ? UNAVAILABLE', h)
        self.assertIn('RuntimeException | LinkageError', h)
        for n in ['"unavailable"','"unsupported"','"standard"','"performance"','"battery"','"custom"','"unknown:"']:
            self.assertIn(n, h)
        self.assertIn('return coldPref || (follow && !ignored && mode == 3)', h)  # Battery only; Performance never turns Cold off
        self.assertIn('ignored=env', h); self.assertIn('ignored=switch', h); self.assertIn('cold+battery', h)
        self.assertIn('DM_GAME_MODE=', h)
    def test_game_activity_cold_session(self):
        ga = read(NX/'GameActivity.java')
        self.assertIn('boolean coldPref = Prefs.coldPhone(this);', ga)
        self.assertIn('boolean cold = GameMode.coldSession(gameMode, coldPref, followGameMode, gameModeIgnored)', ga)
        self.assertIn('boolean saver = cold;', ga)
        self.assertIn('if (cold) {   // Cold phone mode\'s steady stack', ga)
        self.assertIn('if (saver && !gameOwnedAtStart)', ga)
        self.assertNotIn('Prefs.coldPhone(this,', ga)  # saved switch never rewritten
        self.assertIn('game mode changed:', ga); self.assertIn('applies next game start', ga)
        self.assertIn('settingsEnv(id, pack, genv, userLines)', ga)
        self.assertIn('settingsEnv(id, pack, env, user)', ga)
    def test_switch_help_sections_docs(self):
        self.assertIn('follow_game_mode", true', read(NX/'Prefs.java'))
        self.assertIn('"Follow phone Game Mode (test)"', read(NX/'MainActivity.java'))
        self.assertIn('Performance does not turn Cold off', read(UI/'SettingsHelp.java'))
        self.assertIn('r("Follow phone Game Mode (test)", "battery")', read(UI/'SettingsSections.java'))
        self.assertIn('DM_GAME_MODE', read(REPO/'peanuts-docs/reference/env_switches.tsv'))
        self.assertIn('DM_GAME_MODE', read(REPO/'peanuts-docs/reference/advanced_settings.tsv'))
if __name__ == '__main__': unittest.main()
