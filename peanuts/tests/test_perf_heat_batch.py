"""Perf/heat batch (EMU NATIVE): Gradle cache in CI, waits-audit backoff, gentle
shader preparation (prewarm throttling) as a Settings > Graphics > Performance switch, on by
default. Auto-driver per game was declined by the owner and is not here."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"


class GradleCache(unittest.TestCase):
    def test_workflow_caches_gradle(self):
        wf = (REPO / ".github/workflows/emunative-apk.yml").read_text()
        self.assertIn("Restore the Gradle cache", wf)
        self.assertIn("~/.gradle/caches", wf)
        self.assertIn("hashFiles('android/app/build.gradle'", wf)
        self.assertLess(wf.index("Restore the Gradle cache"), wf.index("Build the APK"))


class WaitsAudit(unittest.TestCase):
    def test_background_depth_poll_backs_off(self):
        pso = (REPO / "dm/gfx/vk_android/vka_pso.c").read_text()
        self.assertIn("static void as_depth_pause(int *backoff_us)", pso)
        self.assertIn("if (*backoff_us < 16000) *backoff_us *= 2;", pso)
        self.assertNotIn("usleep(2000)", pso)   # no fixed 500 Hz poll left


class GentlePrewarm(unittest.TestCase):
    def test_switch_default_on_in_picture(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('static boolean gentlePrewarm(Context c) { return of(c).getBoolean("gentle_prewarm", true); }', prefs)
        self.assertNotIn('gameKey("gentle_prewarm"', prefs)   # global only
        self.assertIn('"Gentle shader preparation"', (JAVA / "dev/nxnative/android/MainActivity.java").read_text())
        ui = JAVA / "dev/peanuts/ui"
        self.assertIn('r("Gentle shader preparation", "temp")', (ui / "SettingsSections.java").read_text())
        help_text = (ui / "SettingsHelp.java").read_text()
        line = [l for l in help_text.splitlines() if '"Gentle shader preparation"' in l][0]
        self.assertNotIn("frame rate", line)
        ga = (JAVA / "dev/nxnative/android/GameActivity.java").read_text()
        self.assertIn('if (cold || Prefs.gentlePrewarm(this)) env.add("DM_PREWARM_THROTTLE=1");', ga)

    def test_native_rest_only_while_hot(self):
        pso = (REPO / "dm/gfx/vk_android/vka_pso.c").read_text()
        self.assertIn("static void pw_throttle_rest(void)", pso)
        self.assertIn("th >= 3 ? 500 : th == 2 ? 200 : th == 1 && pw_charging() ? 100 : 0", pso)
        self.assertGreaterEqual(pso.count("pw_throttle_rest();"), 3)   # prewarm, optimizer, compute warm-up
        perf = (REPO / "dm/gfx/vk_android/vka_perf.c").read_text()
        self.assertIn('getenv("DM_PREWARM_THROTTLE")', perf)   # thermal read armed by this switch too
        tsv = (REPO / "peanuts-docs/reference/env_switches.tsv").read_text()
        self.assertIn("DM_PREWARM_THROTTLE\tswitch\t", tsv)


if __name__ == "__main__":
    unittest.main()
