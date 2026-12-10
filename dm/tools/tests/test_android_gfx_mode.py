"""The launcher's Graphics mode (GfxMode.java: Speed / Normal / Quality over the resolution scale, the upscaler and the background pipelines), with
android/app/src/jvmtest's GfxModeJvmTest: the mode tables and the inference, and that the settings, the game page and the in-game panel are wired to it.
javac compiles GfxMode.java with stand-ins for Android's Context, SharedPreferences, Color, View and widgets and for Prefs, ResScale, GameUpscaler, Ui,
PadFocus, MainActivity and Game. Skipped without a JDK."""
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[3]
SRC = REPO / 'android/app/src/main/java/dev/nxnative/android'
TEST = REPO / 'android/app/src/jvmtest/java/dev/nxnative/android/GfxModeJvmTest.java'

STUBS = {
    'android/content/Context.java': 'package android.content;\npublic class Context {}\n',
    'android/content/SharedPreferences.java': (
        'package android.content;\n'
        'public interface SharedPreferences {\n'
        '  int getInt(String k, int d);\n'
        '  boolean getBoolean(String k, boolean d);\n'
        '  float getFloat(String k, float d);\n'
        '  boolean contains(String k);\n'
        '  Editor edit();\n'
        '  interface Editor {\n'
        '    Editor remove(String k);\n'
        '    Editor putInt(String k, int v);\n'
        '    Editor putBoolean(String k, boolean v);\n'
        '    Editor putFloat(String k, float v);\n'
        '    void commit();\n'
        '  }\n'
        '}\n'),
    'android/graphics/Color.java': 'package android.graphics;\npublic final class Color { public static final int LTGRAY = 0; }\n',
    'android/view/View.java': (
        'package android.view;\n'
        'public class View {\n'
        '  public interface OnClickListener { void onClick(View v); }\n'
        '}\n'),
    'android/widget/LinearLayout.java': (
        'package android.widget;\n'
        'public class LinearLayout extends android.view.View {\n'
        '  public LinearLayout(android.content.Context c) {}\n'
        '  public void addView(android.view.View v) {}\n'
        '}\n'),
    'android/widget/RadioGroup.java': (
        'package android.widget;\n'
        'public class RadioGroup extends LinearLayout {\n'
        '  public RadioGroup(android.content.Context c) { super(c); }\n'
        '  public void setOnCheckedChangeListener(OnCheckedChangeListener l) {}\n'
        '  public interface OnCheckedChangeListener { void onCheckedChanged(RadioGroup g, int id); }\n'
        '}\n'),
    'android/widget/RadioButton.java': (
        'package android.widget;\n'
        'public class RadioButton extends android.view.View {\n'
        '  public RadioButton(android.content.Context c) {}\n'
        '  public void setText(CharSequence t) {}\n'
        '  public void setId(int id) {}\n'
        '  public void setChecked(boolean c) {}\n'
        '}\n'),
    'android/widget/TextView.java': (
        'package android.widget;\n'
        'public class TextView extends android.view.View {\n'
        '  public TextView(android.content.Context c) {}\n'
        '  public void setText(CharSequence t) {}\n'
        '  public void setPadding(int a, int b, int c, int d) {}\n'
        '  public void setTextSize(float s) {}\n'
        '  public void setTextColor(int c) {}\n'
        '}\n'),
    'dev/nxnative/android/Prefs.java': (
        'package dev.nxnative.android;\n'
        'final class Prefs {\n'
        '  static android.content.SharedPreferences of(android.content.Context c) { return null; }\n'
        '  static String gameKey(String k, String id) { return k + "@" + id; }\n'
        '  static boolean psoAsync(android.content.Context c) { return true; }\n'
        '  static void psoAsync(android.content.Context c, boolean on) {}\n'
        '  static boolean psoAsync(android.content.Context c, String id) { return true; }\n'
        '  static void psoAsync(android.content.Context c, String id, boolean on) {}\n'
        '}\n'),
    'dev/nxnative/android/ResScale.java': (
        'package dev.nxnative.android;\n'
        'final class ResScale {\n'
        '  static final String KEY = "res_scale";\n'
        '  static final int ONE = 4;\n'
        '  static int quarters(android.content.Context c, String id) { return ONE; }\n'
        '  static int global(android.content.Context c) { return ONE; }\n'
        '  static void global(android.content.Context c, int q) {}\n'
        '  static void set(android.content.Context c, String id, Integer q) {}\n'
        '  static boolean hidden(String id) { return false; }\n'
        '}\n'),
    'dev/nxnative/android/GameUpscaler.java': (
        'package dev.nxnative.android;\n'
        'final class GameUpscaler {\n'
        '  static final int MODE_DEFAULT = 4;\n'
        '  static int mode(android.content.Context c) { return MODE_DEFAULT; }\n'
        '  static int mode(android.content.Context c, String id) { return MODE_DEFAULT; }\n'
        '  static void mode(android.content.Context c, String id, Integer m) {}\n'
        '  static void modeDefault(android.content.Context c, int m) {}\n'
        '  static float sharp(android.content.Context c) { return 0.25f; }\n'
        '  static float sharp(android.content.Context c, String id) { return 0.25f; }\n'
        '  static void sharp(android.content.Context c, String id, Float s) {}\n'
        '  static void sharpDefault(android.content.Context c, float s) {}\n'
        '}\n'),
    'dev/nxnative/android/Ui.java': (
        'package dev.nxnative.android;\n'
        'final class Ui {\n'
        '  static final class Setting {\n'
        '    final android.widget.LinearLayout view;\n'
        '    Setting(android.content.Context c, String e, String t, android.view.View.OnClickListener l) { view = new android.widget.LinearLayout(c); }\n'
        '    Setting value(CharSequence s) { return this; }\n'
        '    Setting note(CharSequence s) { return this; }\n'
        '    Setting chevron(android.content.Context c) { return this; }\n'
        '  }\n'
        '}\n'),
    'dev/nxnative/android/PadFocus.java': (
        'package dev.nxnative.android;\n'
        'final class PadFocus {\n'
        '  interface Dialog { void dismiss(); }\n'
        '  interface OnClickListener { void onClick(Dialog d, int w); }\n'
        '  static final class Builder {\n'
        '    Builder(android.content.Context c) {}\n'
        '    Builder setTitle(CharSequence t) { return this; }\n'
        '    Builder setSingleChoiceItems(CharSequence[] items, int checked, OnClickListener l) { return this; }\n'
        '    Builder setNegativeButton(CharSequence t, OnClickListener l) { return this; }\n'
        '    void show() {}\n'
        '  }\n'
        '}\n'),
    'dev/nxnative/android/MainActivity.java': 'package dev.nxnative.android;\nclass MainActivity extends android.content.Context {}\n',
    'dev/nxnative/android/Game.java': 'package dev.nxnative.android;\nfinal class Game { String titleId; String name; }\n',
}


def table(text, name, cast):
    m = re.search(r'static final \w+\[\] ' + name + r' = \{([^}]*)\};', text)
    assert m, name
    return [cast(x.strip()) for x in m.group(1).split(',')]


class Wiring(unittest.TestCase):
    def test_tables(self):
        """The mode tables, read from GfxMode.java: Speed 0.5x + Bilinear + pipelines on, Normal today's defaults, Quality 1.5x + SGSR 1 + pipelines off"""
        g = (SRC / 'GfxMode.java').read_text(encoding='utf-8')
        up = (SRC / 'GameUpscaler.java').read_text(encoding='utf-8')
        default = int(re.search(r'static final int MODE_DEFAULT = (\d+);', up).group(1))
        one = int(re.search(r'static final int ONE = (\d+);', (SRC / 'ResScale.java').read_text(encoding='utf-8')).group(1))
        quarters = table(g, 'QUARTERS', int)
        upscaler = [default if x.strip() == 'GameUpscaler.MODE_DEFAULT' else int(x) for x in re.search(r'static final int\[\] UPSCALER = \{([^}]*)\};', g).group(1).split(',')]
        sharp = table(g, 'SHARP', lambda x: float(x.rstrip('f')))
        pso = table(g, 'PSO', lambda x: x == 'true')
        self.assertEqual(list(zip(quarters, upscaler, sharp, pso)),
                         [(2, 1, 0.25, True), (one, default, 0.25, True), (6, default, 0.25, False)])
        self.assertEqual(quarters[1], one, 'Normal is 1x')
        self.assertEqual(upscaler[0], 1, 'Speed is Bilinear (GameUpscaler.MODES[1])')
        self.assertIn('static int match(int quarters, int upscaler, float sharp, boolean pso)', g, 'the inference takes the four effective values')
        self.assertIn('return CUSTOM;', g, 'no match reads as Custom')

    def test_prefs(self):
        prefs = (SRC / 'Prefs.java').read_text(encoding='utf-8')
        self.assertIn('"gfx_mode"', prefs.split('GAME_SETTINGS')[1].split(';')[0], 'Reset to defaults forgets it')
        self.assertIn('static boolean psoAsync(Context c) { return of(c).getBoolean("vk_pso_async", true); }', prefs, 'the main screen\'s pipelines default')
        self.assertIn('Recommend.bool(rec(c, titleId, Recommend.PSO_ASYNC), psoAsync(c))', prefs,
                      'a game without its own pipelines takes the recommendation, then the main screen\'s default, then on')

    def test_settings_rows(self):
        act = (SRC / 'MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('modeRow = GfxMode.defaultRow(this);', act)
        self.assertIn('modeRow.value(GfxMode.name(GfxMode.inferGlobal(this)));', act, 'the row follows a hand-tuned default')
        self.assertLess(act.index('modeRow = GfxMode.defaultRow(this);'), act.index('ScreenMode.defaultRow(this)'), 'at the start of the Performance card')
        gs = (SRC / 'GameSettings.java').read_text(encoding='utf-8')
        self.assertIn('GfxMode.row(a, g, again)', gs, 'the per-game row in Picture')
        self.assertLess(gs.index('ResScale.row(a, g, again)'), gs.index('GfxMode.row(a, g, again)'), 'right after the resolution scale')
        g = (SRC / 'GfxMode.java').read_text(encoding='utf-8')
        self.assertIn('"Default (Settings: " + name(inferGlobal(a)) + ")"', g, 'the per-game row falls back to the main screen\'s default')
        self.assertIn('if (w == 0) clear(a, id); else apply(a, id, w - 1);', g, 'Default forgets the game\'s own mode and its four settings')

    def test_panel_rows(self):
        side = (SRC / 'SidePanel.java').read_text(encoding='utf-8')
        self.assertIn('GfxMode.rows(act, game(), box);', side, 'the in-game selector')
        self.assertLess(side.index('GfxMode.rows(act, game(), box);'), side.index('Lsfg.rows('), 'next to the Upscaler, before frame generation')
        g = (SRC / 'GfxMode.java').read_text(encoding='utf-8')
        self.assertIn('RESTART_NOTE', g)
        self.assertIn('Restart the game to apply the resolution scale and the background pipelines.', g, 'the restart note is mandatory: only the upscaler applies at once')
        ids = [f for f in SRC.glob('*.java') if 'setId(3500' in f.read_text(encoding='utf-8')]
        self.assertEqual(ids, [SRC / 'GfxMode.java'], 'the panel radios take an id range no other row uses')

    def test_no_host_switch(self):
        """The mode writes through the existing settings (ResScale, GameUpscaler, Prefs.psoAsync): no env line of its own, nothing in the host C code"""
        g = (SRC / 'GfxMode.java').read_text(encoding='utf-8')
        self.assertNotIn('DM_RES_SCALE', g)
        self.assertNotIn('DM_VK_NDSR', g)
        self.assertNotIn('DM_VK_PSO_ASYNC', g)
        self.assertIn('ResScale.set(c, id, QUARTERS[mode]);', g)
        self.assertIn('GameUpscaler.mode(c, id, UPSCALER[mode]);', g)
        self.assertIn('Prefs.psoAsync(c, id, PSO[mode]);', g)


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class GfxModeJvm(unittest.TestCase):
    def test_jvm(self):
        with tempfile.TemporaryDirectory() as t:
            t = Path(t)
            for rel, text in STUBS.items():
                p = t / 'stub' / rel; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(text)
            r = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', str(t / 'classes'),
                                str(SRC / 'GfxMode.java'), str(TEST), *map(str, (t / 'stub').rglob('*.java'))],
                               capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            r = subprocess.run(['java', '-cp', str(t / 'classes'), 'dev.nxnative.android.GfxModeJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')


if __name__ == '__main__':
    unittest.main()
