"""Power budget Tier 1 (EMU NATIVE).

A watt ceiling for the whole phone (Settings > Picture slider, Off or
3.0-10.0 W, default off, per-game override): the Battery target loop steps
the cap every 30 s with the budget typed in, inside the chosen cap /
Battery saver 30 / thermal 30 ceiling, floor 20 fps, pauses while
charging, and is exclusive with the play-time goal. The in-game panel
adjusts it live (slider and -/+) and syncs the game's pref; the overlay
shows it only while holding."""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
JAVA = REPO / "android/app/src/main/java"


class PowerBudget(unittest.TestCase):
    def test_pref_default_off_global_and_per_game(self):
        prefs = (JAVA / "dev/nxnative/android/Prefs.java").read_text()
        self.assertIn('static int powerBudget(Context c) { return powerBudgetNorm(of(c).getInt("power_budget", 0)); }', prefs)
        self.assertIn('gameKey("power_budget", titleId)', prefs)
        self.assertIn("Math.max(30, Math.min(100", prefs)   # 3.0-10.0 W

    def test_registries(self):
        self.assertIn('"Power budget"', (JAVA / "dev/nxnative/android/MainActivity.java").read_text())
        self.assertIn('"Power budget"', (JAVA / "dev/nxnative/android/GameSettings.java").read_text())
        ui = JAVA / "dev/peanuts/ui"
        self.assertIn('r("Power budget", "battery")', (ui / "SettingsSections.java").read_text())
        self.assertIn('"Power budget", "battery"', (ui / "GameAreas.java").read_text())
        help_text = (ui / "SettingsHelp.java").read_text()
        line = [l for l in help_text.splitlines() if '"Power budget"' in l][0]
        self.assertNotIn("frame rate", line)   # search expectation must not move
        game_help = (ui / "GameHelp.java").read_text()
        gline = [l for l in game_help.splitlines() if '"Power budget"' in l][0]
        self.assertLessEqual(len(gline.split('"')[3]), 170)
        self.assertIn("### Power budget", (REPO / "peanuts-docs/players/Settings-Performance.md").read_text())

    def test_loop_reuse_exclusive_charging_thermal(self):
        power = (JAVA / "dev/peanuts/ingame/Power.java").read_text()
        self.assertIn("PowerPlan.stepBudget(r, cur, Session.average(true, SAMPLES), budget / 10.0)", power)
        self.assertIn("if (minutes > 0) budget = 0;", power)      # goal clears budget
        self.assertIn("if (deci > 0) goal = 0;", power)           # budget clears goal
        self.assertIn("Session.charging()) return;", power)       # charging pause, cap holds
        self.assertIn("caps.thermalHeld()) ceiling", power)       # thermal wins
        self.assertIn("saverCeiling", power)                      # inside Battery saver's range
        self.assertIn("still above budget", power)                # floor honesty
        plan = (JAVA / "dev/peanuts/ingame/PowerPlan.java").read_text()
        self.assertIn("watts > budget * 1.05", plan)              # hysteresis kept
        # recovery: step-up prediction against the same 105 %, not 95 % over
        # whole-phone watts grown linearly (trapped the cap at 20 on device)
        self.assertIn("watts * rate(r[at + 1]) / rate(cur) < budget * 1.05", plan)
        self.assertNotIn("budget * 0.95", plan)
        # hold 30 first: crossing below 30 only when the predicted draw there
        # can meet the budget (3 W cannot be met at 20 either on a 6 W draw)
        self.assertIn("rate(cur) >= 30 && rate(next) < 30", plan)
        self.assertIn("watts * rate(next) / rate(cur) > budget * 1.05", plan)

    def test_raising_or_turning_off_recovers_promptly(self):
        power = (JAVA / "dev/peanuts/ingame/Power.java").read_text()
        self.assertIn("PROMPT_MS = 2_000", power)                 # judged promptly, not next half minute
        self.assertIn("UI.postDelayed(TICK, PROMPT_MS)", power)
        self.assertIn("if (deci == 0 && budget > 0) restoreCap();", power)  # off gives the chosen cap back
        self.assertIn("caps.set(top, false)", power)

    def test_panel_live_control_syncs_pref(self):
        tab = (JAVA / "dev/peanuts/ingame/PeanutsTab.java").read_text()
        self.assertIn('"Power budget"', tab)
        self.assertIn("h.powerBudget(Power.BUDGETS[v]);", tab)
        self.assertIn("minus.setOnClickListener", tab)
        self.assertIn("plus.setOnClickListener", tab)
        host = (JAVA / "dev/nxnative/android/InGamePeanuts.java").read_text()
        self.assertIn("Prefs.powerBudget(a, id, deci)", host)
        self.assertIn("Prefs.powerBudget(a, id), Prefs.batterySaver(a) ? 30 : 0", host)

    def test_overlay_only_while_holding(self):
        self.assertIn("Power.holding()", (JAVA / "dev/nxnative/android/Overlay.java").read_text())
        self.assertIn("Power.holding()", (JAVA / "dev/peanuts/overlay/Hud.java").read_text())


if __name__ == "__main__":
    unittest.main()
