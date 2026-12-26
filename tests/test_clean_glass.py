"""EMU NATIVE clean glass (approved mockup 2026-12-25): the dock's gliding pill and morphing
search, the game card with its information on top, and full live blur, pretty first: battery
saver and heat never take the blur away, only a screen reader gets plain frost."""
import pathlib
import unittest

REPO = pathlib.Path(__file__).resolve().parent.parent
UI = REPO / 'app/src/main/java/dev/peanuts/ui'


class CleanGlass(unittest.TestCase):
    def test_dock_pill_glides_and_search_morphs(self):
        dock = (UI / 'HomeDock.java').read_text(encoding='utf-8')
        self.assertIn('pill.setBackground(PUi.glassTint(c, 999));', dock, 'the selected tool rests on a glass pill')
        self.assertIn('onInterceptTouchEvent', dock, 'a finger down glides the pill without eating the press')
        self.assertIn('ObjectAnimator.ofFloat(pill, View.SCALE_X, 1f, 1.22f, 1f)', dock, 'the pill stretches a little as it travels')
        self.assertIn('setDuration(420)', dock, 'one calm glide, no jump')
        self.assertNotIn('HomeBar.lines(bar', dock, 'no divider lines: clean glass')
        self.assertIn('the dock morphs into the search field', dock)
        self.assertIn('and morphs back', dock)
        self.assertIn('picked = 0;', dock, 'Find is home when the dock morphs back')
        # The huge purple slab (build 214 on the phone): a MATCH_PARENT pill inside the
        # wrap-content capsule makes Android measure the capsule at the full height offered
        self.assertNotIn('PUi.dp(c, 56), ViewGroup.LayoutParams.MATCH_PARENT', dock,
                         'the pill never match-parents the wrap-content capsule')
        self.assertIn('new FrameLayout.LayoutParams(PUi.dp(c, 56), PUi.dp(c, 56), Gravity.START | Gravity.TOP)', dock,
                      'the pill starts at a fixed size, invisible until placed')
        self.assertIn('lp.height = Math.max(0, row.getHeight() - PUi.dp(getContext(), 8));', dock,
                      'the pill is sized from the tools row, never from the capsule it sits in')
        self.assertNotIn('bar.getHeight() - PUi.dp(getContext(), 8)', dock,
                         'no feedback from capsule height into pill height')
        self.assertIn('bar.setClipChildren(true);', dock, 'the pill and its stretch stay inside the capsule')
        self.assertIn('bar.setClipToOutline(true);', dock, 'and inside its rounded corners')
        glass = (UI / 'Glass.java').read_text(encoding='utf-8')
        self.assertIn('c.clipRect(b);', glass, 'a glass slab never draws outside its own bounds')

    def test_game_card_information_on_top(self):
        page = (UI / 'GamePage.java').read_text(encoding='utf-8')
        self.assertIn('card.setBackground(PUi.glass(a, 30));', page, 'the phone card: strong frosted glass, big corners')
        self.assertIn('side.setBackground(PUi.glass(a, 30));', page, 'the wide panel is the same card at the left')
        self.assertIn('PUi.joined("Ready", "Cold", "30 fps")', page, 'the status line says Cold plainly, joined not middle-dotted')
        top = page[page.index('private static void phoneTop'):page.index('private static View primaryButton')]
        self.assertLess(top.index('card.addView(head);'), top.index('PUi.add(card, b, 14,'),
                        'cover, name and facts on top, the action under them')

    def test_glass_is_full_live_blur_pretty_first(self):
        glass = (UI / 'Glass.java').read_text(encoding='utf-8')
        self.assertIn('Haptics.screenReader(ctx)', glass,
                      'only a screen reader gets plain frost, so its words stay readable')
        self.assertNotIn('Haptics.strained', glass,
                         'battery saver and heat never take the live blur away (forget the heat, pretty first)')
        self.assertIn('16f * d', glass, 'strong live blur under the bend')
        self.assertIn('20f * d', glass, 'strong live blur on Android 12 too')
        self.assertIn('mix(float3(lum), col, 1.35)', glass, 'saturated: colours bleed through the glass')
        pui = (UI / 'PUi.java').read_text(encoding='utf-8')
        self.assertIn('return new Glass.Slab(c, 0x2E8B7CFF, dp(c, radiusDp), 0.34f);', pui,
                      'the dock and game card are live glass, not plain shapes')
        self.assertIn('return new Glass.Slab(c, 0x458B7CFF, dp(c, radiusDp), 0.52f);', pui,
                      'the gliding pill is stronger violet live glass')
        dock = (UI / 'HomeDock.java').read_text(encoding='utf-8')
        self.assertIn('live glass capsule', dock, 'the dock capsule blurs the field behind it')
        parts = (UI / 'ThemeParts.java').read_text(encoding='utf-8')
        self.assertIn('static final Look FROSTED = Look.of(Material.GLASS,', parts,
                      'Classic, the default theme, is live glass out of the box')
        backdrop = (UI / 'Backdrop.java').read_text(encoding='utf-8')
        self.assertIn('case Themes.CLASSIC: classic(c, ctx,', backdrop,
                      'glass can read Classic\'s emu field, so the default theme really blurs')
        haptics = (UI / 'Haptics.java').read_text(encoding='utf-8')
        self.assertIn('static boolean screenReader(Context c)', haptics,
                      'the accessibility check stands alone, apart from battery saver and heat')

if __name__ == '__main__':
    unittest.main()
