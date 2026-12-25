"""EMU NATIVE clean glass (approved mockup 2026-12-25): the dock's gliding pill and morphing
search, the game card with its information on top, and heat-aware glass (plain frost when the
phone is strained; the dock and card read nothing behind them)."""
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

    def test_game_card_information_on_top(self):
        page = (UI / 'GamePage.java').read_text(encoding='utf-8')
        self.assertIn('card.setBackground(PUi.glass(a, 30));', page, 'the phone card: strong frosted glass, big corners')
        self.assertIn('side.setBackground(PUi.glass(a, 30));', page, 'the wide panel is the same card at the left')
        self.assertIn('"Ready \\u00b7 Cold \\u00b7 30 fps"', page, 'the status line says Cold plainly')
        top = page[page.index('private static void phoneTop'):page.index('private static View primaryButton')]
        self.assertLess(top.index('card.addView(head);'), top.index('PUi.add(card, b, 14,'),
                        'cover, name and facts on top, the action under them')

    def test_glass_is_heat_aware(self):
        glass = (UI / 'Glass.java').read_text(encoding='utf-8')
        self.assertIn('Haptics.strained(ctx)', glass,
                      'battery saver, severe heat or a screen reader: plain frost, no background read or blur')
        dock = (UI / 'HomeDock.java').read_text(encoding='utf-8')
        self.assertIn('nothing behind it is read or blurred (heat)', dock,
                      'the dock capsule is a plain shape: zero blur cost')


if __name__ == '__main__':
    unittest.main()
