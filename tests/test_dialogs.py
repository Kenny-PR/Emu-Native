"""Every dialog of the app is one component (dev.peanuts.ui.Sheet): the same panel, the same spacing, the same controller handling.

Sheet extends Android's AlertDialog.Builder, so a dialog keeps every behaviour of it (its list, its buttons, getButton before show); it lays the
dialog out by fixed rules: one side edge for the title, the text, the rows, a list's items and the buttons' words; the title as the panel's own
heading; the message and the dialog's own view as one column that scrolls; a gap between groups, a smaller one under a heading and over a helper
text; rows of a list without a gap. The source checks say that no dialog is built any other way, that the shared helpers (Ui and PUi's sheet,
explain and confirmDanger) and the slider dialogs go through it, and that a title or message that changes while the dialog shows changes in
Sheet's own views."""
import re
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
SRC = REPO / 'app/src'
JAVA = SRC / 'main/java'
UI = JAVA / 'dev/peanuts/ui'
NX = JAVA / 'dev/peanuts/app'


def read(p):
    return Path(p).read_text(encoding='utf-8')


def sources():
    return {p: read(p) for p in SRC.glob('*/java/**/*.java')}   # every source set: main, ondevice, the tests


class OneComponent(unittest.TestCase):
    def test_no_other_builder(self):
        for p, s in sources().items():
            if p.name in ('Sheet.java', 'PlayersTab.java'):   # the in-game Players tab compiles on its own (test_local_players), without the app's resources that Sheet uses
                continue
            if p.name == 'GfxMode.java':   # the fork's graphics-modes dialog still uses PadFocus.Builder (shipped in v0.0.7; migrating it to Sheet is an upstream UI change)
                continue
            for bad in ('new AlertDialog.Builder(', 'new android.app.AlertDialog.Builder(', 'new PadFocus.Builder('):
                self.assertNotIn(bad, s, f'{p.relative_to(SRC)}: a dialog built without Sheet ({bad})')

    def test_a_controller_starts_with_the_focus(self):
        """Android 13 and newer open a dialog's window in touch mode, which refuses requestFocus: every dialog leaves it once it shows"""
        made = read(UI / 'Sheet.java').split('public AlertDialog create()')[1].split('public AlertDialog show()')[0]
        self.assertIn('if (Feel.pad(c)) w.getDecorView().post(() -> focus(d));', made, 'in create(): many dialogs are shown without Sheet.show')
        self.assertIn('root.requestFocusFromTouch();', made)
        self.assertIn('yes.setFocusedByDefault(true);   // Hide, not Stop', read(UI / 'KitsUi.java'))

    def test_padfocus_builder_gone(self):
        pf = read(NX / 'PadFocus.java')
        self.assertNotIn('class Builder', pf, "the controller handling is Sheet's now")
        self.assertIn('public static Drawable frame(Context c)', pf, "Sheet puts the focus frame on a choice list")

    def test_controller(self):
        s = read(UI / 'Sheet.java')
        self.assertIn('public class Sheet extends AlertDialog.Builder', s)
        self.assertIn('k != KeyEvent.KEYCODE_BUTTON_B', s, 'B is Back')
        self.assertIn('d.onBackPressed();   // as Back: a dialog that is not cancelable stays', s)
        self.assertIn('dev.peanuts.app.PadFocus.watch(w)', s, 'the focus frame shows')
        self.assertIn('l.setSelector(dev.peanuts.app.PadFocus.frame(d.getContext()))', s, 'a choice list shows its selection')
        self.assertIn('Feel.dialog(d);', s, 'a choice picked in the list clicks')
        self.assertIn('super.setPositiveButton(s, Feel.confirm(l))', s, 'a confirm button clicks')
        self.assertIn('own != null && own.onKey(di, k, e)', s, "a key listener set on the builder still runs first")


class Spacing(unittest.TestCase):
    def test_rules(self):
        s = read(UI / 'Sheet.java')
        self.assertIn('public static final int SIDE = 24, TOP = 24, TITLE_GAP = 12, GROUP = 20, LABEL = 6, NOTE = 6, BOTTOM = 8, BOTTOM_ALONE = 24;', s)
        self.assertIn('t.setPadding(dp(c, SIDE), dp(c, TOP), dp(c, SIDE)', s, 'the title on the side edge, the top room above it')
        self.assertIn('body.setPadding(dp(c, SIDE), dp(c, hasTitle ? 4 : TOP), dp(c, SIDE), dp(c, buttons ? BOTTOM : BOTTOM_ALONE))', s,
                      'the column on the same edge, the room under it for the buttons or the panel')
        self.assertIn('setPadding(dp(c, SIDE - 8), dp(c, 4), dp(c, SIDE - 8), dp(c, 12))', s, "the buttons' words on the edge (8 dp inside each button)")
        self.assertIn('public <V extends View> V group(V v) { return add(v, GROUP); }', s)
        self.assertIn('public <V extends View> V under(V v) { return add(v, LABEL); }', s)
        self.assertIn('return add(t, NOTE);', s, 'a helper text under what it explains')
        self.assertIn('return add(v, list ? 0 : GROUP);', s, 'rows of a list follow each other without a gap')
        self.assertIn('lp.leftMargin = -v.getPaddingLeft();', s, "a row's inner room reaches into the panel's side room")

    def test_message_in_the_column(self):
        s = read(UI / 'Sheet.java')
        self.assertIn('if (message != null) laid[1] = body.text(message);', s, 'a message is the first paragraph of the column')
        self.assertIn('if (message != null && (list || scrolls)) super.setMessage(message);', s, "with a list Android's message stays (the list does not show)")

    def test_slider(self):
        s = read(UI / 'Sheet.java')
        self.assertIn('lp.leftMargin = -bar.getPaddingLeft();', s, "the track's ends on the text's edges")
        self.assertIn('value.setTextColor(panelAccent(c));', s, 'the step in the panel accent at the end of the line, from the panel tokens')
        self.assertIn('bar.setStateDescription(names[index]);', s, 'TalkBack says the step')
        self.assertIn('setClipChildren(false);', s, "the thumb is not cut at the track's ends")

    def test_theme_colours(self):
        # Build 242: Display and Frame rate cap were dark violet with dark unreadable options and the page
        # bleeding through. The panel is one package: opaque, painted from the theme's card colours (light
        # frost on a console), and title, message, body, choice items and buttons take the matching ink.
        s = read(UI / 'Sheet.java')
        self.assertIn('static int panelBg(Context c) { return PUi.console(c) ? 0xFFF4F7FF : opaque(PUi.col(c, R.color.pn_card)); }', s,
                      'panel from the theme card, light frost on console')
        self.assertIn('contrast(t, panelBg(c)) >= 4.5', s, 'panel ink readable on the panel, with a fallback')
        self.assertIn('win.setBackgroundDrawable(new InsetDrawable(panel,', s, 'Sheet paints the opaque panel itself')
        self.assertIn('msg.setTextColor(ink(c));', s, "Android's own message takes the panel ink")
        self.assertIn('l.setAdapter(new PanelAdapter(a));', s, 'choice items recolored: they carried the activity theme dark text')
        self.assertIn('setCheckMarkTintList', s, 'the checked radio in the accent')
        self.assertIn('BUTTON_POSITIVE ? accent(c) : ink2(c)', s, 'Done and Cancel readable on the panel')
        self.assertNotIn('PANEL_TEXT', s, 'no fixed light-on-violet tokens left')
        for name in ('pn_dialog_bg.xml', 'pn_parts_dialog.xml'):
            xml = read(REPO / 'app/src/main/res/drawable' / name)
            self.assertIn('android:startColor="?attr/pnCard"', xml, name + ': opaque theme panel, no bleed-through')
            self.assertNotIn('#F04A34A0', xml, name + ': never the violet glass')


class Helpers(unittest.TestCase):
    def test_sheet_explain(self):
        for p, pre in ((NX / 'Ui.java', 'dev.peanuts.ui.'), (UI / 'PUi.java', '')):
            s = read(p)
            self.assertIn(f'return new {pre}Sheet(a).setTitle(title).setView(content);', s, p.name)
            self.assertIn("if (content instanceof ViewGroup) content.setPadding(0, 0, 0, 0);", s, f"{p.name}: the column's room is the sheet's, a lone field keeps its own")
            self.assertIn(f'box.add(details(a, detail), {pre}Sheet.LABEL);', s, p.name)
            self.assertNotIn('new ScrollView(a)', s.split('// ---- Dialogs ----')[1], f'{p.name}: the scroll is the sheet\'s')

    def test_sliders(self):
        for name in ('StepSlider.java', 'DrsSlider.java'):
            s = read(NX / name)
            self.assertIn('dev.peanuts.ui.Sheet.slider(c, null, ', s, name)
            self.assertIn('dev.peanuts.ui.Sheet.title(dlg[0], ', s, f'{name}: the title says the step as before')
            self.assertNotIn('box.setPadding(', s, name)

    def test_live_title_and_message(self):
        self.assertIn('Sheet.title(d, on ? "Downloading build kits" : ', read(UI / 'KitsUi.java'))
        self.assertIn('Sheet.message(d, no + " Press another button, or Back to cancel.");', read(UI / 'QuickButton.java'))
        for p, s in sources().items():
            if p.name == 'Sheet.java':
                continue
            for m in re.finditer(r'\b(d|dialog|dlg\[0\])\.set(Title|Message)\(', s):
                self.fail(f'{p.relative_to(SRC)}: {m.group(0)} changes a view Sheet hid; use Sheet.title / Sheet.message')


if __name__ == '__main__':
    unittest.main()
