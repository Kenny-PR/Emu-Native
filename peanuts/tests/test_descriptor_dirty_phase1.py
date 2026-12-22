"""Descriptor dirty Phase 1 (EMU NATIVE test): Settings switch off by default, DM_DESC_DIRTY only when on,
native reuse only for pure bindings on the push path, counters on the pace line, named test artifact."""
import unittest
from pathlib import Path
REPO = Path(__file__).resolve().parents[2]
NX = REPO / 'android/app/src/main/java/dev/nxnative/android'
UI = REPO / 'android/app/src/main/java/dev/peanuts/ui'
VK = REPO / 'dm/gfx/vk_android'
def read(p): return Path(p).read_text(encoding='utf-8', errors='ignore')

class DescriptorDirtyPhase1(unittest.TestCase):
    def test_switch_off_by_default_and_env_only_when_on(self):
        prefs = read(NX / 'Prefs.java')
        self.assertIn('getBoolean("descriptor_dirty", false)', prefs)
        ga = read(NX / 'GameActivity.java')
        self.assertIn('if (Prefs.descriptorDirty(this)) env.add("DM_DESC_DIRTY=1")', ga)
        self.assertNotIn('DM_DESC_DIRTY=0")', ga)   # off sends nothing: exactly as before; env.txt=0 is the rollback

    def test_settings_row_detail_help_search(self):
        main = read(NX / 'MainActivity.java')
        self.assertIn('noviceToggle("🧪", "Descriptor dirty (test)", "Test: reuse unchanged graphics bindings"', main)
        self.assertIn('title.equals("Descriptor dirty (test)") ? Prefs.descriptorDirty(this)', main)
        self.assertIn('descDirtyRow.value((Prefs.descriptorDirty(this) ? "On" : "Off")', main)
        self.assertIn('r("Descriptor dirty (test)", "gauge")', read(UI / 'SettingsSections.java'))
        self.assertIn('put(m, "Descriptor dirty (test)"', read(UI / 'SettingsHelp.java'))
        self.assertIn('find("descriptor")', read(REPO / 'android/app/src/jvmtest/java/dev/peanuts/ui/SettingsSearchJvmTest.java'))

    def test_native_guards(self):
        draw = read(VK / 'vka_draw.c')
        self.assertIn('g_desc_dirty = VKA_ENV("DM_DESC_DIRTY", 0) != 0', draw)
        self.assertIn('if (g_sets_dry || !lay->push || ctx.total < 0 || ctx.total > VKDD_MAX)', draw)   # dry/non-push excluded
        self.assertIn('vkdd_ctx_eq(&g_dd_prev[bp_i].ctx, &ctx)', draw)                                  # same context as previous draw
        self.assertIn('dd_invalidate_all()', draw)                                                      # new cb/submission/part forgets snapshots
        self.assertIn('push_same compares every write, reused or fresh (double protection)', draw)
        # pure kinds only, each marked at its resolving branch
        for kind in ('VKDD_C1', 'VKDD_SUPPORT', 'VKDD_COMBINED', 'VKDD_SAMPLED', 'VKDD_SAMPLER'):
            self.assertIn(f'dd_pure = {kind}', draw)
        # write/store and dynamic-array bindings are never pure; nulls are dropped
        self.assertIn('DMSH_VK_BF_RW | DMSH_VK_BF_ATOMIC | VKA_RF_DYN', draw)
        # generation checks go through the memo-valid probes, never a fresh resolve
        for probe in ('vka_tex_img_samp_memo_valid', 'vka_tex_view_memo_valid', 'vka_samp_memo_valid'):
            self.assertIn(probe, draw)
            self.assertIn(probe, read(VK / 'vka_tex.c'))
            self.assertIn(probe, read(VK / 'vka.h'))
        # buffers/driver/gmem/storage/texel branches never mark pure: the marks above are the only ones
        self.assertEqual(draw.count('dd_pure = VKDD_'), 6)   # the five kinds plus the VKDD_NONE start
        # counters on the pace line
        self.assertIn('vkdd_pace(ddb, sizeof ddb, &dd)', draw)
        self.assertIn('"desc-dirty eligible %llu reused %llu excluded %llu invalid %llu ctx-miss %llu"', read(VK / 'vka_descdirty.h'))
        self.assertIn('"DM_DESC_DIRTY"', read(VK / 'vka_ctl.c'))   # live rollback/A-B

    def test_named_test_artifact(self):
        # The workflow cannot be pushed through the connector, so this branch is built by
        # workflow_dispatch; the naming step already names any non-official branch's
        # artifact/APK after the branch (emunative-descriptor-dirty-phase1-test).
        wf = read(REPO / '.github/workflows/emunative-apk.yml')
        self.assertIn('workflow_dispatch:', wf)
        self.assertIn('if [ "${{ github.ref_name }}" = "emunative-rebrand" ]', wf)
        self.assertIn('emunative-${{ github.ref_name }}.apk', wf)
        self.assertIn('name=emunative-${{ github.ref_name }}', wf)

    def test_unit_test_registered(self):
        self.assertTrue((REPO / 'dm/host/tests/t_android_descdirty.c').exists())
        self.assertIn('$(B)/t_android_descdirty', read(REPO / 'dm/host/tests/Makefile'))

if __name__ == '__main__':
    unittest.main()
