"""Encoder cold test switch (EMU NATIVE): Settings > Graphics > Performance.

On: the command encoder thread sleeps on its futex at once when it catches up
(DM_VK_ENC_SPIN_CONS=0), the replay thread keeps its 200 us WFE wait. Off by
default and exactly as before (200/200 us). The switch applies live through
ctl.txt and at the next start (GameActivity env); env.txt wins. The pace line
splits spin/futex counters by thread and prints both caps, and wait_tail
counts the replay waits that end well.
"""
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
UI = REPO / 'android/app/src/main/java/dev/peanuts/ui'


def read(p):
    return Path(p).read_text(encoding='utf-8', errors='ignore')


class EncoderCold(unittest.TestCase):
    def test_switch_default_off_and_live(self):
        src = read(NX / 'EncoderCold.java')
        self.assertIn('getBoolean("encoder_cold", false)', src)
        self.assertIn('"env DM_VK_ENC_SPIN_CONS=" + (on ? 0 : 200)', src)
        self.assertIn('"ctl.txt"', src)
        main = read(NX / 'MainActivity.java')
        self.assertIn('"Encoder cold"', main)
        self.assertIn('EncoderCold.set(this, on)', main)
        self.assertIn('r("Encoder cold", "temp")', read(UI / 'SettingsSections.java'))
        self.assertIn('"Encoder cold"', read(UI / 'SettingsHelp.java'))

    def test_start_env_off_is_today(self):
        ga = read(NX / 'GameActivity.java')
        self.assertIn('env.add("DM_VK_ENC_SPIN=200"); env.add("DM_VK_ENC_SPIN_CONS=" + (EncoderCold.on(this) ? 0 : 200));', ga)

    def test_separate_caps_and_counters(self):
        enc = read(REPO / 'dm/gfx/vk_android/vka_enc.c')
        self.assertIn('g_spin_cons_ns', enc)
        self.assertIn('spin_over(t0, &g_spin_cons_ns)', enc)      # encoder wait
        self.assertIn('spin_over(t0_, &g_spin_ns)', enc)          # replay wait, unchanged cap
        self.assertIn('VKA_ENV("DM_VK_ENC_SPIN_CONS", us)', enc)  # defaults to the replay cap
        for name in ('g_enc_spin_total_ns', 'g_enc_futex_total_ns',
                     'g_rep_spin_total_ns', 'g_rep_futex_total_ns'):
            self.assertIn(name, enc)
        self.assertNotIn('g_spin_total_ns,', enc.replace('g_enc_spin_total_ns,', '').replace('g_rep_spin_total_ns,', ''))
        # wait_tail counts a wait that ends well before returning
        self.assertIn('if (t >= want) { atomic_fetch_add_explicit(&g_rep_spin_total_ns', enc)
        # pace line: per-thread counters and both caps, so a log proves the switch state
        self.assertIn('enc-measure encoder spin', enc)
        self.assertIn('replay spin', enc)
        self.assertIn('spin caps encoder %llu us replay %llu us', enc)
        # batch size unchanged
        self.assertIn('static uint32_t g_batch = 4096;', enc)

    def test_ctl_live_table_and_docs(self):
        self.assertIn('"DM_VK_ENC_SPIN_CONS"', read(REPO / 'dm/gfx/vk_android/vka_ctl.c'))
        self.assertIn('DM_VK_ENC_SPIN_CONS', read(REPO / 'peanuts-docs/reference/env_switches.tsv'))
        self.assertIn('DM_VK_ENC_SPIN_CONS', read(REPO / 'peanuts-docs/reference/advanced_settings.tsv'))

    def test_workflow_trigger_is_branch_only(self):
        # The connector cannot push workflow files, so the test build is a manual
        # workflow_dispatch on this branch; accept that or a branch-only trigger.
        yml = read(REPO / '.github/workflows/emunative-apk.yml')
        self.assertRegex(yml, r'branches: \[emunative-rebrand(, encoder-cold-test)?\]')


if __name__ == '__main__':
    unittest.main()
