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


class MorphFromGearMockupLook(unittest.TestCase):
    """Kenjiro 2026-12-26: Morph from Gear (choice B) and the mockup's exact look everywhere."""

    def test_settings_morphs_from_gear_and_back(self):
        motion = (UI / 'Motion.java').read_text(encoding='utf-8')
        self.assertIn('new PathInterpolator(0.22f, 1f, 0.36f, 1f)', motion, 'the mockup easing')
        self.assertIn('MORPH_IN = 550, MORPH_OUT = 450', motion, 'the mockup timing')
        self.assertIn('set(panel, 0.08f);', motion, 'the panel starts at the gear, 8 % scale')
        self.assertIn('80L + 60L * n[0]', motion, 'rows stagger in 60 ms apart')
        feel = (UI / 'Feel.java').read_text(encoding='utf-8')
        self.assertIn('settingsMorphIn', feel)
        self.assertIn('settingsMorphOut', feel)
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('v -> openSettings(v)', main, 'the gear tap captures its centre')
        self.assertIn('gear.getLocationOnScreen(at);', main, 'the morph starts at the real gear')
        self.assertIn('Feel.settingsMorphIn(pageRoot(), gearCentreX, gearCentreY)', main)
        self.assertIn('Feel.settingsMorphOut(pageRoot(), home.toArray(new View[0]), gearCentreX, gearCentreY', main,
                      'closing shrinks back into the gear over Home')
        self.assertIn('else if (settingsPage) closeSettings();', main, 'Back morphs too')

    def test_settings_close_morph_library_underneath_no_blank(self):
        # Kenjiro on build 221: closing Settings gave a blank screen of drifting birds, then
        # the main menu appeared. Home was built only after the shrink. Now Home is built
        # first, underneath, and crossfades in while Settings shrinks into the gear.
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        close = main[main.index('private void closeSettings()'):main.index('private void page(boolean settings)')]
        self.assertIn('morphKeep = sidebar != null ? new View[] {settings, sidebar, scrim} : new View[] {settings, scrim};', close,
                      'Settings, its sidebar and its scrim are kept on top as one package')
        self.assertLess(close.index('page(false);'), close.index('settingsMorphOut'),
                        'Home is built underneath before the morph starts, never after it')
        self.assertNotIn('page(false); });', close,
                         'Home is never built in the morph end action (the blank birds screen)')
        self.assertIn('for (View k : keep) if (k != null) frame.removeView(k);', close, 'the whole package leaves only when the morph lands')
        self.assertIn('for (View k : morphKeep) if (k != null) frame.bringChildToFront(k);', main,
                      'build keeps Settings over the Home it just built')
        self.assertIn('for (View k : morphKeep) if (c == k) kept = true;', main,
                      'build removes every page except the morphing Settings')
        self.assertIn('if (settingsMorphing) return;   // Settings is already shrinking', main,
                      'Back during the morph does not exit or restart it')
        feel = (UI / 'Feel.java').read_text(encoding='utf-8')
        self.assertIn('for (int i = g.getChildCount() - 1; i >= 0; i--)', feel,
                      'the morphing panel is the topmost page: Settings over Home, not Home itself')
        self.assertIn('Motion.morphOut(panel, under, p[0], p[1], done);', feel)
        motion = (UI / 'Motion.java').read_text(encoding='utf-8')
        out = motion[motion.index('static void morphOut'):motion.index('static void fadeIn')]
        self.assertIn('underIn(under, MORPH_OUT, MORPH);', out,
                      'Home crossfades in with the same easing and time as Settings fades out')
        self.assertIn('u.setAlpha(0f);', out, 'Home layers start transparent under Settings')
        self.assertIn('u.animate().alpha(1f).setStartDelay(0).setDuration(ms).setInterpolator(easing);', out,
                      'every Home layer (page, scrim, dock) crossfades, none pops in')
        self.assertIn('if (!kept) home.add(c);', close,
                      'the dock and every other Home layer are in the crossfade')
        self.assertIn('panel.animate().alpha(0f).scaleX(0.08f).scaleY(0.08f)', out,
                      'Settings still shrinks into the gear')

    def test_console_settings_morph_one_package_from_disc(self):
        # Kenjiro build 245, console only: closing Settings ghosted. panel() picked the
        # topmost ScrollView, the sidebar, so only it shrank toward a stale phone-gear
        # pivot while the content stood still and Home crossfaded through the glass.
        feel = (UI / 'Feel.java').read_text(encoding='utf-8')
        self.assertIn('consolePanels(root)', feel)
        self.assertIn('"settings-sidebar".equals(v.getTag())', feel, 'the sidebar is told apart from the content panel')
        self.assertIn('Motion.morphOutPackage(panels, under, pivots(panels, gearCentreX, gearCentreY), done);', feel)
        self.assertIn('Motion.morphInPackage(panels, panelColumn(root), pivots(panels, gearCentreX, gearCentreY));', feel)
        self.assertIn('Motion.morphOut(panel, under, p[0], p[1], done);', feel, 'phone keeps its exact single-panel morph')
        motion = (UI / 'Motion.java').read_text(encoding='utf-8')
        out = motion[motion.index('static void morphOutPackage'):motion.index("    /** Home's layers")]
        self.assertIn('underAlpha(under, 1f);', out, 'console Home stands stable, no crossfade double-exposure')
        self.assertIn('float scale = 1f - 0.92f * f;', out, 'panel and sidebar shrink together to 8 %')
        self.assertIn('f < 0.62f ? 1f', out, 'glass stays solid, fading only in the last stretch')
        lib = (UI / 'Library.java').read_text(encoding='utf-8')
        self.assertIn('settingsDiscX = loc[0] + discF.getWidth() / 2f;', lib, 'origin is the actual Switch disc')
        self.assertNotIn('int[] at = new int[2]; discF.getLocationOnScreen(at);', lib,
                         'the disc lambda may not redeclare switchClassic\'s chosen index "at" (build 246 compile failure)')
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('gearCentreX = dev.peanuts.ui.Library.settingsDiscX;', main)
        page = (UI / 'SettingsPage.java').read_text(encoding='utf-8')
        self.assertIn('side.setTag("settings-sidebar");', page)

    def test_exact_mockup_look(self):
        pui = (UI / 'PUi.java').read_text(encoding='utf-8')
        self.assertIn('new Glass.Slab(c, 0x667B5CFF, dp(c, 36), 0.42f)', pui, '36 dp glass panel')
        self.assertIn('new Glass.Frost(c, 0x12FFFFFF, dp(c, 24)', pui, 'row: white 7 %, 24 dp corners')
        self.assertIn('new Glass.Frost(c, 0x1AFFFFFF, dp(c, 15)', pui, 'tile: white 10 %, 15 dp corners')
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('content.setBackground(dev.peanuts.ui.PUi.glassPanel(this));', main,
                      'Settings is the mockup panel, not a dark page')
        self.assertNotIn('return Ui.add(content, Ui.listCard(this), 8);', main,
                         'no packed dark card inside Settings')
        ui = (REPO / 'app/src/main/java/dev/peanuts/app/Ui.java').read_text(encoding='utf-8')
        self.assertIn('view.setPadding(dp(c, 14), dp(c, 15), dp(c, 14), dp(c, 15));', ui, 'mockup row padding')
        self.assertIn('rowLp.bottomMargin = dp(c, 11);', ui, 'rows separated by 11 dp')
        self.assertIn('dp(c, 44), dp(c, 44)', ui, '44 dp icon tile')
        backdrop = (UI / 'Backdrop.java').read_text(encoding='utf-8')
        self.assertIn('0xFF3B2A7A, 0xFF171038, 0xFF0D0A24', backdrop, 'the mockup field gradient')
        # build 218: an inline comment inside the constructor swallowed its last arguments
        self.assertIn('0xFF0D0A24}, new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP)));', backdrop,
                      'the gradient call is whole: no comment inside it')
        field = (REPO / 'app/src/main/java/dev/peanuts/app/PeanutBackgroundView.java').read_text(encoding='utf-8')
        self.assertIn('0xFF0D0A24}, new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);', field,
                      'the background gradient call is whole too')
        for name in ('pn_parts_dialog.xml', 'pn_dialog_bg.xml'):
            xml = (REPO / 'app/src/main/res/drawable' / name).read_text(encoding='utf-8')
            self.assertIn('android:radius="36dp"', xml, name + ': panel corners')
            self.assertIn('android:startColor="?attr/pnCard"', xml, name + ': opaque theme panel, no bleed-through')
            self.assertNotIn('#4D8269FF', xml, name + ': never the translucent gradient')

    def test_dialog_panel_text_readable_in_every_theme(self):
        # Build 242: Display and Frame rate cap dark violet, options dark and unreadable, page bleeding
        # through. Panel and ink are one package from the theme tokens; choice items are recolored too.
        sheet = (UI / 'Sheet.java').read_text(encoding='utf-8')
        self.assertIn('panelText(Context c)', sheet, 'panel ink from the theme tokens')
        self.assertIn('t.setTextColor(ink);', sheet, 'title readable on the panel')
        self.assertIn('BUTTON_POSITIVE ? accent(c) : ink2(c)', sheet, 'Done and Cancel readable')
        self.assertIn('contrast(tv.getCurrentTextColor(), bg) < 3.0', sheet,
                      'plain text straight on the panel takes the panel ink; card text keeps theme colours')
        self.assertIn('new PanelAdapter(a)', sheet, 'choice-list items take the panel ink')
        for rel in ('app/src/main/res/values/themes.xml', 'app/src/main/res/values-night/themes.xml',
                    'app/src/main/res/values/peanuts_parts.xml'):
            xml = (REPO / rel).read_text(encoding='utf-8')
            self.assertIn('<item name="android:textColorPrimary">@color/pn_text</item>', xml, rel + ': dialog text is the theme ink')
            self.assertIn('<item name="android:textColorAlertDialogListItem">@color/pn_text</item>', xml, rel + ': list text is the theme ink')

    def test_welcome_tour_portrait_pages_visible(self):
        # Build 242: every portrait tour page blank, logo/dots/buttons only. The card alpha bloom could
        # leave it invisible and the weighted card collapsed; visibility is never an animation's now.
        tour = (UI / 'WelcomeTour.java').read_text(encoding='utf-8')
        self.assertNotIn('Motion.bloomIn(card', tour, 'no alpha bloom owns the card')
        self.assertIn('card.setAlpha(1f);', tour, 'the card rests fully visible on every page')
        self.assertIn('cf.screenHeightDp - 326', tour, 'portrait card explicit height, never a collapsed weight')
        self.assertEqual(len(__import__('re').findall(r'\{"(?:Welcome|\d \|)', tour)), 6, 'all six pages bound')
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('if (tourPage >= 0 && welcomeView == null)', main, 'a Settings replay rotated comes back')

    def test_settings_exact_mockup_layout_no_empty_panel(self):
        # Kenjiro's DeX screenshot: ten small dark tiles over a tall empty purple panel.
        # The mockup is one inset glass panel wrapping its cards, information on top.
        page = (UI / 'SettingsPage.java').read_text(encoding='utf-8')
        self.assertIn('setFillViewport(false)', page, 'the panel wraps its cards, never stretches empty')
        self.assertIn('overview(a, col);   // phone, tablet and DeX alike', page)
        self.assertIn('int cols = Math.max(2, Math.min(4, avail / 280));', page, 'cards keep mockup size, more across on DeX')
        self.assertNotIn('ThemeParts.Part.CARD, PUi.col(a, R.color.pn_card)', page, 'no dark tiles')
        self.assertIn('t.setBackground(PUi.glassRow(a));   // the mockup card', page)
        self.assertIn('head.addView(chevron(a));', page, 'information on top, chevron at its right')
        self.assertNotIn('PUi.listCard(a)', page, 'rows are separated glass on the panel, no card inside it')
        self.assertIn('TextView title = PUi.title(a, s.label);   // mockup: 24 sp title, its hint under it', page)
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('settingsPage && !advancedOpen ? 1180', main, 'the panel uses a DeX window')
        self.assertIn('lp.leftMargin = lp.rightMargin = -Ui.dp(this, 6);', main, 'mockup inset 14 dp')

    def test_frame_generation_dialog_pills_and_no_false_dll_warning(self):
        lsfg = (REPO / 'app/src/main/java/dev/peanuts/app/Lsfg.java').read_text(encoding='utf-8')
        self.assertNotIn('RadioGroup', lsfg, 'no cramped radio buttons')
        self.assertIn('PUi.Segmented', lsfg, 'choices are spaced glass pills')
        self.assertIn('choice(c, titleId) != FrameGenChoice.LSFG) st.setVisibility(View.GONE);', lsfg,
                      'the Lossless warning only when LSFG is chosen')
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('"EmuFlow is built in and needs no file."', main)
        self.assertIn('Lsfg.choice(this) == FrameGenChoice.LSFG', main,
                      'the DLL status is computed only for LSFG')

    def test_detail_dialogs_opaque_scrim_blur_and_radio_pills(self):
        # Kenjiro's screenshots: settings text bled through detail dialogs; radio choices were bare circles
        for rel in ('app/src/main/res/values/themes.xml', 'app/src/main/res/values-night/themes.xml', 'app/src/main/res/values/peanuts_parts.xml'):
            xml = (REPO / rel).read_text(encoding='utf-8')
            self.assertIn('windowBackgroundBlurRadius">36dp', xml, rel)
            self.assertIn('windowBlurBehindRadius">24dp', xml, rel)
            self.assertIn('backgroundDimAmount">0.62', xml, rel + ': strong scrim')
        novice = (REPO / 'app/src/main/java/dev/peanuts/app/NoviceDetail.java').read_text(encoding='utf-8')
        self.assertIn('b.setButtonDrawable(null);', novice, 'no bare radio circle')
        self.assertIn('R.drawable.pn_choice_pill', novice, 'radio choice is a glass pill')
        pill = (REPO / 'app/src/main/res/drawable/pn_choice_pill.xml').read_text(encoding='utf-8')
        self.assertIn('state_checked="true"', pill)


class GlassBloomLibraryMenu(unittest.TestCase):
    """Kenjiro 2026-12-26: Glass Bloom (choice D) for the library menu: the hero blooms
    open with a light sweep across the glass and a tiny overshoot, covers pop in gently
    one after another, still no bounce."""

    def test_bloom_easing_overshoot_no_bounce(self):
        motion = (UI / 'Motion.java').read_text(encoding='utf-8')
        self.assertIn('new PathInterpolator(0.34f, 1.3f, 0.4f, 1f)', motion,
                      'the mockup easing: a tiny overshoot past full size, then it settles')
        self.assertIn('BLOOM_MS = 750, SWEEP_MS = 900', motion, 'the mockup timing, a touch longer so it reads in the hand')
        bloom = motion[motion.index('Glass Bloom (Kenjiro'):motion.index('static void enterPage')]
        self.assertNotIn('BounceInterpolator', bloom, 'no bounce, ever')
        self.assertNotIn('OVERSHOOT', bloom, 'the overshoot is the easing alone, gentle')
        self.assertIn('set(hero, 0.80f);', bloom, 'the hero blooms from 80 %: unmistakable in the hand')
        self.assertIn('sweep.setTranslationX(-1.2f * w);', bloom, 'the light band starts off the glass')
        self.assertIn('sweep.animate().translationX(1.2f * w)', bloom, 'and crosses it once')
        self.assertIn('withEndAction(() -> sweepOff(sweep))', bloom, 'then hides: no band rests on the art')
        self.assertIn('if (!on()) { sweepOff(sweep); return; }', bloom,
                      'reduced motion: no sweep, the fade alone')
        self.assertIn('60L * n', bloom, 'the menu pieces bloom 60 ms apart, as the mockup')
        self.assertIn('if (r.getVisibility() == View.GONE) continue;', bloom,
                      'a hidden bar between the tabs and the stage does not stop the entrance')

    def test_hero_blooms_on_swap_covers_pop_on_entrance(self):
        lib = (UI / 'Library.java').read_text(encoding='utf-8')
        self.assertIn('if (fade) heroBloom(art);', lib, 'another game chosen: the hero blooms')
        self.assertIn('Motion.bloomHero(hero, heroSweep);', lib)
        self.assertIn('if (now - heroBloomAt < 300) { heroFade(art); return; }', lib,
                      'a held direction swaps faster than a bloom: those fade, no jump back under the finger')
        self.assertIn('GradientDrawable.Orientation.TL_BR', lib, 'the diagonal light band')
        self.assertIn('0x61FFFFFF', lib, 'white at 38 % in the middle, as the mockup')
        self.assertIn('v.setVisibility(View.INVISIBLE);', lib, 'the sweep is hidden at rest')
        spot = lib[lib.index('private void spotlight(List<Row> show) {'):lib.index('private FrameLayout heroBox()')]
        self.assertIn('if (bloomStage) bloomSpotlight(ks, at, sh);', spot,
                      'the entrance blooms only when the user caused the rebuild, or the first')
        self.assertIn('Motion.bloomSweep(hero, heroSweep, 120);', spot, 'the sweep crosses on entrance')
        self.assertIn('Motion.bloomIn(facts, 180, 0.94f);', spot, 'the facts bloom in under the hero')
        self.assertIn('Motion.bloomIn(frame.getChildAt(j), 300L + 60L * n, 0.88f);', spot,
                      'covers pop in gently, 300 ms in and 60 ms apart, as the mockup')
        self.assertIn('HomeShelf.place owns the frame', spot,
                      'the inner tile pops, never the frame the strip glides')
        self.assertIn('Motion.bloomRows(l.box, 0);', lib, 'the splash reveal blooms the menu')
        self.assertIn('if (enter) Motion.bloomRows(box, 0);', lib, 'a tab or filter change blooms the menu')
        self.assertNotIn('enterRows', lib, 'the old rise entrance is gone, bloom replaces it')
        motion = (UI / 'Motion.java').read_text(encoding='utf-8')
        self.assertNotIn('static void enterRows', motion)


class WelcomeTourLiquidFrostDefault(unittest.TestCase):
    """Kenjiro 2026-12-26: Glass Bloom was not working, Liquid frost is the default with
    this update, and a welcome tour explains how Emu Native differs."""

    def test_bloom_not_killed_by_heat_or_battery(self):
        motion = (UI / 'Motion.java').read_text(encoding='utf-8')
        self.assertIn('Haptics.screenReader(c)', motion,
                      'only Reduced motion and a screen reader take decorative motion away')
        self.assertNotIn('reduced = PeanutsPrefs.motionReduced(c) || Haptics.strained(c);', motion,
                         'battery saver and heat never kill Glass Bloom: pretty first')
        self.assertIn('hero.invalidate();', motion,
                      'the sweep asks for its pre-draw pass, or it never crosses a drawn hero')
        lib = (UI / 'Library.java').read_text(encoding='utf-8')
        self.assertIn('Motion.bloomSweep(hero, heroSweep, 0);   // the banner replaced the art mid-bloom', lib,
                      'a banner landing mid-bloom re-crosses the sweep on the real art')

    def test_liquid_frost_is_the_default_with_this_update(self):
        prefs = (REPO / 'app/src/main/java/dev/peanuts/PeanutsPrefs.java').read_text(encoding='utf-8')
        self.assertIn('liquid_frost_default', prefs, 'the one-time default migration')
        self.assertIn('.putString("theme", "frost")', prefs, 'Liquid frost chosen once on update')
        self.assertIn('.putBoolean("glass_panels", true)', prefs, 'with glass panels on')
        themes = (UI / 'Themes.java').read_text(encoding='utf-8')
        self.assertIn('ALL = {FROST, CLASSIC,', themes, 'Liquid frost first on the Theme page')
        self.assertIn('return FROST;   // EMU NATIVE: Liquid frost is the default theme', themes,
                      'an unknown theme reads as Liquid frost')

    def test_welcome_tour_differentiators_no_setup(self):
        tour = (UI / 'WelcomeTour.java').read_text(encoding='utf-8')
        for words in ('Welcome to', 'Cold phone mode', 'Adaptive Cold', 'Power budget',
                      'EmuFlow', 'Quality MAX', 'Build kits', 'Liquid frost', 'Start exploring',
                      'Shown once after updating'):
            self.assertIn(words, tour, words)
        self.assertNotIn('emulator', tour.lower(), 'never call it an emulator')
        for demo in ('DemoView', 'Ghosting', 'Cleaner motion', 'sliding white handle',
                     'NEW DEFAULT', 'Heat load', 'Getting warm', 'Resolution eases',
                     'demoAnim', '"Next"', 'Skip tour', 'A Next | B Back'):
            self.assertIn(demo, tour, 'exact mockup demo images: ' + demo)
        self.assertIn('PeanutsPrefs.welcomeTourSeenVersion(a) < TOUR_VERSION && !SetupPage.needed(a)', tour,
                      'once per tour version, and never over the first-run setup')
        self.assertIn('TOUR_VERSION = 3', tour,
                      'the demo-images tour is version 2: it shows again after the text-only one')
        prefs = (REPO / 'app/src/main/java/dev/peanuts/PeanutsPrefs.java').read_text(encoding='utf-8')
        self.assertIn('welcome_tour_seen_version', prefs, 'the seen flag is versioned')
        self.assertIn('p.getBoolean("welcome_tour_seen", false) ? 1 : 0', prefs,
                      'the old boolean counts as version 1, never as the current tour')
        self.assertIn('public static void reset(Activity a)', tour, 'the tour can be watched again')
        main_row = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('"Welcome tour"', main_row, 'Settings > Help replays the welcome tour')
        self.assertIn('WelcomeTour.reset(this)', main_row, 'the row forgets the seen flag, then shows it')
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('WelcomeTour.show(this, frame,', main, 'first open of the update shows the tour')
        self.assertIn('WelcomeTour.onBack(this)', main, 'Back walks the tour')


    def test_tour_fits_a_console_screen_next_always_visible(self):
        # AYN Portal (about 640x360 dp): the tour column was about 790 dp tall, so text and the demo
        # image were cut in half and Next sat off screen. Now the card scrolls inside itself, the
        # footer with the clear Next button is pinned under it, A advances, the stick is trapped,
        # and the library loads only after the tour.
        tour = (UI / 'WelcomeTour.java').read_text(encoding='utf-8')
        self.assertIn('boolean compact = cf.screenHeightDp < 600;', tour, 'short console screens are compact')
        self.assertIn('Gravity.CENTER_HORIZONTAL | Gravity.TOP', tour,
                      'the column is pinned to the top, never vertically centred with the footer mid-screen')
        self.assertIn('Math.max(140, cf.screenHeightDp - 82)', tour,
                      'on a console the card has an explicit height, not a weight that collapsed on the Portal')
        self.assertIn('card.setAlpha(1f);', tour,
                      'the card rests fully visible: a bloom never fades it back to a mid-fade alpha')
        self.assertNotIn('Motion.bloomIn(card', tour,
                         'no alpha bloom owns the card: build 242 blank portrait pages')
        self.assertIn('scroll.scrollTo(0, 0);', tour, 'every page starts at its title')
        self.assertIn('ScrollView cardScroll = new ScrollView(a);', tour, 'words and demo scroll inside the card')
        self.assertIn('column.addView(buttons, buttonsLp);', tour, 'the footer is under the card, always on screen')
        self.assertIn('next.setMinWidth(PUi.dp(a, 160));', tour, 'a clear, wide Next button')
        self.assertIn('page == PAGES.length - 1 ? "Start exploring" : "Next"', tour, 'Next on every page but the last')
        self.assertIn('float scale = Math.min(1f, Math.min(getWidth() / dp(508), getHeight() / dp(196)));', tour,
                      'the demo image scales down whole, never cut')
        self.assertIn('setNextFocusRightId(back.getId())', tour, 'the focus cycles inside the tour')
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('KEYCODE_BUTTON_A', main, 'A is the next screen')
        self.assertIn('WelcomeTour.advance(this)', main)
        self.assertIn('SOURCE_JOYSTICK', main, 'the stick never moves the games behind the tour')
        self.assertIn('welcomeView = null; refresh(); dev.peanuts.ui.Library.enterAfterSplash();', main,
                      'the library loads after the tour, then blooms in')
        lib = (UI / 'Library.java').read_text(encoding='utf-8')
        self.assertIn('if (WelcomeTour.needed(a)) {', lib, 'no covers, scan or offers behind the tour')
        gate = lib[lib.index('if (WelcomeTour.needed(a)) {'):]
        self.assertLess(gate.index('return;'), gate.index('l.render();'),
                        'the gate returns before the library renders or scans')


class SettingsOptionsTourStyle(unittest.TestCase):
    """Kenjiro approved the Settings options mockup (2026-12-26): tour bar colors, sliding
    handles, clean ghosting demo, light readable text on every glass card."""

    def test_gradient_bar_white_unit_handle(self):
        sheet = (UI / 'Sheet.java').read_text(encoding='utf-8')
        for token in ('tourBar(c, bar, names)', '0xFF2DD4BF', '0xFF7DD3FC', '0xFFC4B5FD',
                      '0xFFF9A8D4', '0xFF6D28D9', 'setSplitTrack(false)'):
            self.assertIn(token, sheet, 'exact mockup gradient bar and handle: ' + token)

    def test_tour_switch_everywhere(self):
        pui = (UI / 'PUi.java').read_text(encoding='utf-8')
        self.assertIn('tourSwitch(toggle)', pui, 'PUi rows wear the tour switch')
        self.assertIn('0xFF38BDF8', pui)
        self.assertIn('0xFFA855F7', pui)
        ui = (REPO / 'app/src/main/java/dev/peanuts/app/Ui.java').read_text(encoding='utf-8')
        self.assertIn('PUi.tourSwitch(toggle)', ui, 'Ui rows wear the tour switch')

    def test_demo_images_in_settings_details(self):
        novice = (REPO / 'app/src/main/java/dev/peanuts/app/NoviceDetail.java').read_text(encoding='utf-8')
        self.assertIn('WelcomeTour.demo(a, demo)', novice, 'exact demo images in Settings')
        for title in ('"Cold phone mode") ? 1', '"Adaptive Cold") ? 2', '"EmuFlow ghosting") ? 4'):
            self.assertIn(title, novice, title)
        self.assertIn('Color.rgb(91, 33, 182)', novice, 'white Recommended pill, violet words')
        tour = (UI / 'WelcomeTour.java').read_text(encoding='utf-8')
        self.assertIn('public static View demo(Activity a, int page)', tour)

class ConsoleSpotlightShelf(unittest.TestCase):
    """Kenjiro picked D Spotlight Shelf (2026-12-26): on a console screen the hero and
    the covers sit inside one full-width glass card, banner on top, shelf inside the
    same card at the bottom. Phone Spotlight stays as approved."""

    def test_spotlight_shelf_one_glass_card_console_only(self):
        lib = (UI / 'Library.java').read_text(encoding='utf-8')
        spot = lib[lib.index('private void spotlight(List<Row> show) {'):lib.index('private void bloomSpotlight')]
        self.assertIn('consoleShelf = !docked() && widthDp() > heightDp() && widthDp() >= 600;',
                      spot, 'console screens only: Portal, DeX, TV; phone upright unchanged')
        self.assertIn('card.setBackground(PUi.glass(a, 28));', spot, 'one glass card, 28 dp corners')
        self.assertIn('card.setClipToOutline(true);', spot)
        self.assertIn('shelfWrap.setBackground(shelfBg);', spot, 'the shelf inside the same card')
        self.assertIn('0x6B140C46', spot, 'mockup shelf rgba(20,12,70,.42)')
        self.assertIn('divider.setBackgroundColor(0x47FFFFFF);', spot, 'border-top white 28 %')
        self.assertIn('shlp.leftMargin = PUi.dp(a, 16);', spot, 'shelf padding 16 sides')
        self.assertIn('shlp.topMargin = PUi.dp(a, 12);', spot, 'shelf padding 12 top')
        self.assertIn('shlp.bottomMargin = PUi.dp(a, 14);', spot, 'shelf padding 14 bottom')
        self.assertIn('consoleShelf ? 64 : 104', spot, 'shelf covers 56 dp in a 64 dp frame, phone strip unchanged')
        self.assertIn('consoleShelf ? 56 : 96', spot)
        self.assertIn('} else {\n            PUi.add(stage, hero, 0,', spot, 'phone keeps hero, facts, strip separate')
        overlay = lib[lib.index('private void heroOverlay(Cover k) {'):lib.index('private View heroSweepView()')]
        self.assertIn('GradientDrawable.Orientation.LEFT_RIGHT', overlay, 'shade dark at the left, clear over the art')
        self.assertIn('new float[] {0f, 0.52f, 0.76f}', overlay, 'mockup shade stops')
        self.assertIn('PUi.text(a, k.name, 40,', overlay, 'title 40 sp in the banner')
        self.assertIn('ip.leftMargin = PUi.dp(a, 28);', overlay, 'info bottom-left, 28 in')
        self.assertIn('ip.bottomMargin = PUi.dp(a, 18);', overlay, 'info 18 up from the shelf')
        self.assertIn('plp2.leftMargin = PUi.dp(a, 20);', overlay, 'pills beside the title, 20 gap')
        self.assertIn('0x8C1E125F', lib, 'mockup pill rgba(30,18,95,.55)')
        self.assertIn('consoleShelf && spotlight', lib, 'facts are Play and Game page alone, no second title')
        self.assertIn('0xFF4F7CFF, 0xFF9B5CFF', lib, 'Play gradient pill inside the banner')

class SwitchClassicGlass(unittest.TestCase):
    """Kenjiro picked A Switch Classic Glass (2026-12-26): the console home menu that
    feels like a Switch, exact mockup. Light frost, status row, chosen game named on
    top with pills, one row of big square tiles, round glass icons, corner hints.
    On a console screen it is the only home, no views; the phone library is unchanged."""

    def test_switch_classic_exact_mockup_console_default(self):
        lib = (UI / 'Library.java').read_text(encoding='utf-8')
        views = (UI / 'HomeViews.java').read_text(encoding='utf-8')
        self.assertIn('SWITCH = 6, COUNT = 7', views, 'Switch is a home view of its own')
        self.assertIn('"spotlight", "switch"', views)
        self.assertIn('"Spotlight", "Switch"', views)
        self.assertIn('static boolean switchOnly(int widthDp, int heightDp) { return widthDp > heightDp && widthDp >= 600; }', views,
                      'a console screen: wider than high, at least 600 dp across (AYN Portal, DeX, TV)')
        self.assertIn('if (switchOnly()) view = HomeViews.SWITCH;', lib,
                      'handheld/console home is the Switch menu only, whatever view is stored; the stored word is not rewritten')
        self.assertIn('HomeViews.tools(any && !docked, several, !find.isEmpty(), canBuildAll, !switchOnly())', lib,
                      'no View button on a console screen')
        self.assertIn('if (switchOnly()) return;   // a console screen has no views to cycle', lib,
                      'the View press cannot cycle away from the Switch menu on a console screen')
        self.assertIn('if (switchOnly(a)) { if (after != null) after.run(); return; }', lib,
                      'no choose sheet on a console screen')
        settings = (UI / 'LibrarySettings.java').read_text(encoding='utf-8')
        self.assertIn('if (!Library.switchOnly(a)) card.addView(homeViewRow.view);', settings,
                      'no Home view row in Settings on a console screen')
        self.assertIn('int next = HomeViews.next(view);', lib,
                      'View cycles from the view on screen: from the stored Spotlight it landed on Switch again and pressing did nothing')
        self.assertIn('current.view : HomeViews.of(PeanutsPrefs.homeView(a))', lib,
                      'the choose sheet ticks the view on screen, Switch on a console')
        self.assertIn('if ((Integer) v.getTag() == cur) pick.accept(v);', lib,
                      'pressing the ticked Switch view still answers and closes the sheet')
        self.assertIn('else if (view == HomeViews.SWITCH) switchClassic(show);', lib)
        sw = lib[lib.index('private void switchClassic(List<Row> show) {'):lib.index('// ---- Spotlight:')]
        self.assertIn('0xFFF4F7FF, 0xFFE3E9FB, 0xFFDBEAFE', sw, 'mockup light frost gradient')
        self.assertIn('new float[] {0f, 0.55f, 1f}', sw, 'frost stops')
        self.assertIn('"Your games, ready"', sw, 'status row words')
        self.assertIn('R.drawable.ic_peanut_happy', sw, 'the emu avatar disc')
        self.assertIn('home.scale = HomeViews.switchScale(widthDp(), heightDp())', sw, 'sized by the screen height: build 236 read too small at the mockup proportions, seven tiles and an empty band')
        self.assertIn('home.title = switchText("", 40, SWITCH_INK, 880)', sw, 'chosen game named at 40 stage px, 54 sp on the Portal at the height scale')
        self.assertIn('home.chrome(switchMenu && !show.isEmpty() && filter != BUILDING)', lib,
                      'Switch takes the whole screen: no library header above the mockup')
        self.assertIn('c.setVisibility(View.GONE);', lib, 'header rows hide in Switch, back after (only what chrome hid, build 241 rotation)')
        self.assertIn('pg.setPadding(0, 0, 0, 0)', lib, 'no page gutter round the frost: full bleed as the mockup stage')
        # Build 236: an inset rounded box round the whole menu. Ui.page's insets listener reapplied its
        # gutter and 900 dp max width after switchChrome zeroed the padding; the full-bleed tag stops it.
        self.assertIn('pg.setTag(PUi.FULL_BLEED_TAG)', lib, 'the page stays full bleed through every insets dispatch')
        self.assertIn('pg.requestApplyInsets()', lib, 'the tag takes effect at once, scrim included')
        self.assertIn('lp.setMargins(0, 0, 0, 0)', lib, 'no box margin on any edge')
        self.assertIn('content.setPadding(0, 0, 0, 0)', lib, 'the page column never insets the frost')
        self.assertIn('panel.setElevation(0)', sw, 'no shadow frame round the menu')
        ui_page = (UI.parent / 'app' / 'Ui.java').read_text(encoding='utf-8')
        self.assertIn('PUi.FULL_BLEED_TAG.equals(v.getTag())', ui_page,
                      'Ui.page honours the full-bleed tag: no gutter, no max width, no top scrim')
        views_src = (UI / 'HomeViews.java').read_text(encoding='utf-8')
        self.assertIn('Math.min(1.5f, Math.min(widthDp / 700f, heightDp / 400f))', views_src,
                      'height-sized console scale, capped for DeX/TV')
        self.assertNotIn('frost.setCornerRadius', sw, 'no inset card corners: the stage is the screen')
        self.assertIn('panel.setPadding(0, 0, 0, sd(4))', sw, 'hints just off the bottom edge, inside the screen')
        self.assertIn('status.setPadding(sd(30), sd(10), sd(30), 0)', sw, 'A Balanced: breathing room above the avatar, clock/battery balanced with the header (build 245 upper-left too high)')
        self.assertIn('sel.setPadding(sd(44), 0, sd(44), 0)', sw, 'mockup main column sides, scaled')
        self.assertIn('new LinearLayout.LayoutParams(1, 0, 3f)', sw,
                      'A Balanced: extra height mostly below the tiles, row pulled up toward the pills, icons and hints at the bottom')
        self.assertIn('box.setClipChildren(!on)', lib, 'chosen tile scale/lift never clipped by the box')
        self.assertIn('content.setClipChildren(!on)', lib, 'nor by the page column')
        self.assertIn('pg.setClipChildren(!on)', lib, 'nor by the page scroll')
        self.assertIn('sd(30) - PUi.dp(a, 4)', sw, 'tile tops 30 stage px under the pills (A Balanced gap): lift 12, growth 5, ring edge 6.5, 6.5 clear frost to the pills, whole, never flat-cut (build 242)')
        self.assertIn('home.kicker.setLetterSpacing(0.18f)', sw, 'kicker tracking')
        self.assertIn('int tileDp = Math.round(112 * home.scale)', sw, 'the 112 tile at the height scale: 151 dp on the Portal, five across')
        self.assertIn('float scale = on ? 1.09f : 1f, lift = on ? -sd(12) : 0f;', sw,
                      'chosen tile grows 1.09 and lifts 12 stage px, scaled, as the mockup')
        self.assertIn('SWITCH_SKY = 0xFF38BDF8', lib, 'sky ring on the chosen tile')
        for word in ('"Find"', '"Add game"', '"Build kits"', '"Controllers"', '"Settings"', '"Sleep"'):
            self.assertIn(word, sw, f'round icon {word}')
        self.assertIn('int discDp = Math.round(56 * home.scale)', sw, 'the 56 disc at the height scale: 76 dp on the Portal')
        self.assertIn('sd(78)', sw, '78 stage px icon cells, 26 apart, at the height scale: 807 dp wide on the Portal, inside the screen')
        for hint in ('switchHint(hints, "+", "Options"', 'switchHint(hints, "B", "Back"', 'switchHint(hints, "A", "Start"'):
            self.assertIn(hint, sw, f'corner hint {hint}')
        self.assertIn('PUi.joined("Cold", "30 fps")', sw, 'Cold pill beside state and play time')
        self.assertIn('switchFall(ks.get(i).frame, 420 + 70L * i,', sw, 'tiles fall into place staggered, the chosen landing lifted')
        self.assertIn('KitsPage.open(a, false)', sw, 'Build kits icon opens the kits page')
        self.assertIn('ScreensOff.show(a, false)', sw, 'Sleep icon turns the screens off, stays until tapped')
        self.assertNotIn('Nintendo', sw, 'Switch-style only, no copied branding')
        # Portal, builds 233-234: the ring sat a whole lift above the chosen tile (blank band over the
        # cover, over the pills) and above the focused disc (white crescent over the gradient), because
        # focusRect added the view's lift/growth on top of a window location that already carried them.
        # The contract now: focusRect is the part in the view's own coordinates, FocusGlide composes
        # every ancestor transform exactly once, as drawing does.
        glide = (UI / 'FocusGlide.java').read_text(encoding='utf-8')
        self.assertIn('matrix.postConcat(step)', glide, 'each ancestor transform composed exactly once')
        self.assertIn('step.set(cur.getMatrix())', glide, 'scale about the pivot and translation from the view matrix')
        self.assertNotIn('v.getLocationInWindow(a)', glide, 'no window location to double-count the lift against')
        self.assertIn('out.set(x, y, x + tile.getWidth() * sx, y + tile.getHeight() * sy);', lib,
                      'the tile rect in the frame coordinates only; the frame lift is applied once, by FocusGlide')
        self.assertIn('out.set(disc.getLeft(), disc.getTop()', lib, 'the disc rect in the cell coordinates only')
        self.assertIn('drawClean', glide, 'the Switch ring is one clean sky outline, no dark inner duplicate edge')
        self.assertIn('class SwitchIcon extends LinearLayout implements FocusGlide.Part', lib,
                      'a round icon says where its disc is')
        self.assertIn('icon.disc = discF;', sw, 'the ring goes round the disc alone, a circle')
        self.assertIn('disc.getWidth() * getScaleX() / 2f', lib, 'the disc ring radius is half the disc: round, not square')
        self.assertEqual(sw.count('setDefaultFocusHighlightEnabled(false)'), 2,
                         "Android's square focus highlight off on tiles and round icons")
        # build 236: a line overlapped the chosen icon. The activated ring was stroked inside the
        # frame's edge (4 dp from the cover), so its inner edge landed on the cover, on nearly the
        # same line as the gliding ring; the glow reached back across the gap; the cover's glass rim
        # stroked inside the picture's edge; elevation drew a shadow edge. One ring now, entirely
        # outside the icon with clear frost, glow outward only, no rim, no elevation, no ripple mask.
        self.assertIn('cf.switchOut = sd(5)', sw, 'tile ring centreline 5 stage px out: 3.5 of clear frost')
        self.assertIn('icon.ringOut = sd(5)', sw, 'disc ring centreline 5 stage px out: 3.5 of clear frost')
        self.assertNotIn('new InsetDrawable', sw, 'no foreground ring clipped to the frame bounds: only right and bottom showed')
        self.assertNotIn('new RippleDrawable', sw, 'no ripple mask line over the tile')
        self.assertIn('f.setElevation(0)', sw, 'no shadow edge under the chosen tile')
        self.assertIn('discF.setElevation(0)', sw, 'no shadow line under the disc')
        self.assertIn('new SwitchCover(art, sd(24), sd(1.5f))', sw, 'picture whole fit inside a thin frost inset, never cropped, stretched or white-framed (build 242)')
        glass = (UI / 'Glass.java').read_text(encoding='utf-8')
        self.assertIn('float out = (glowW - strokePx) / 2f;', glass, 'glow starts at the ring inner edge, spreads outward only')
        # build 238: selected image and round image cut flat at the top, behind something; chosen
        # ring only right and bottom. Foreground ring clipped to frame bounds, outline clip and
        # background bounds were three different shapes, ancestors above the page still clipped.
        self.assertIn('class SwitchCover extends Drawable', lib, 'one drawable, one shape for the picture')
        self.assertIn('Math.min(w / bm.getWidth(), h / bm.getHeight())', lib, 'fit inside: whole picture, own aspect')
        self.assertIn('k.tile.setClipToOutline(false)', sw, 'no outline clip cutting the picture top corners flat')
        self.assertIn('class SwitchDisc extends Drawable', lib, 'disc oval drawn inside its bounds')
        self.assertIn('new SwitchDisc(true, sd(2)', sw, 'focused disc whole, no flat cut or white crescent')
        self.assertIn('glyph.setPadding(sd(13), sd(13), sd(13), sd(13))', sw, 'whole glyph inside the disc, big enough to read')
        self.assertIn('f.setForeground(null)', sw, 'no clipped foreground ring')
        self.assertIn('public void draw(Canvas c)', lib, 'CoverFrame draws the chosen ring itself, whole')
        self.assertIn('f.forceHasOverlappingRendering(false)', sw, 'no layer cut at the tile frame bounds')
        self.assertIn('icon.forceHasOverlappingRendering(false)', sw, 'no layer cut at the icon cell bounds')
        self.assertIn('((ViewGroup) p).setClipChildren(false)', lib, 'no ancestor to the root clips the chosen tile or disc')
        self.assertIn('icons.setPadding(0, sd(18), 0, 0)', sw, 'focused disc ring whole inside the icon row')
        # build 240: the row would not scroll and the chosen tile kept landing at the right edge.
        # bringToFront in a LinearLayout removes the child and re-adds it at the end, so selecting a
        # game moved its tile to the end of the row and the row shuffled under the focus (Settings
        # likewise ended the icon row). Drawing order alone now, layout order never changes, and one
        # scroll owner keeps the chosen tile whole with its margin.
        self.assertNotIn('.bringToFront()', sw, 'no bringToFront in the Switch menu: it reorders a LinearLayout row')
        self.assertIn('class SwitchRow extends LinearLayout', lib, 'rows draw the chosen/focused child last by drawing order')
        self.assertIn('getChildDrawingOrder', lib, 'drawing order only, layout order untouched')
        self.assertIn('home.tiles.top = at', sw, 'the chosen tile drawn over its neighbours')
        self.assertIn('icons.top =', sw, 'the focused disc drawn over the icon row')
        self.assertIn('static int switchScrollX(', views, 'one scroll arithmetic owner, JVM-tested at every console geometry')
        self.assertIn('HomeViews.switchScrollX(frame.getLeft(), frame.getRight()', lib, 'the row scrolls with the choice')
        self.assertIn('if (animate) home.scrollTo(k.frame, true);', sw, 'every choice scrolls: D-pad, stick, tap, letter jump')
        self.assertIn('scroll.smoothScrollTo(target, 0)', lib, 'the row glides, it does not jump')
        self.assertIn('f.setNextFocusRightId(i < ks.size() - 1', sw, 'right walks the tiles in order, stops at the last')
        self.assertIn('f.setNextFocusLeftId(i > 0', sw, 'left walks back, stops at the first')
        self.assertIn('icon.setNextFocusRightId(i < icons.getChildCount() - 1', sw, 'right walks the round icons, stops at Sleep')
        self.assertIn('setNextFocusUpId(k.frame.getId())', sw, 'up from a round icon returns to the chosen game')
        self.assertIn('else switchTileFocused = false;', sw, 'X is Settings again once no tile holds the focus')
        self.assertIn('home.chrome(switchMenu && !show.isEmpty() && filter != BUILDING)', lib,
                      'Find with no hit keeps Home header and gutter: the frost only when the menu renders')
        self.assertIn('chromeAncestors', lib, 'ancestors unclipped for the menu are re-clipped when it leaves')
        self.assertIn('chromeContentPad', lib, 'the page column padding is restored when the menu leaves')
        self.assertIn('while (titleSp > 26 * home.scale', sw, 'a long game name shrinks to fit instead of truncating')
        self.assertIn('home.startHint.setText(act', sw, 'the A hint names the chosen game action truly')
        # Kenjiro: one whole package instead of dividing. SwitchHome owns the surface end to end:
        # frost, status, title/pills, tile scroll, icons, hints, scale, clipping, focus. Separate
        # page-chrome padding/insets/clip owners are neutralised in its chrome() and restored on exit.
        self.assertIn('class SwitchHome', lib, 'one whole package owns the Switch home surface')
        self.assertIn('private final SwitchHome home = new SwitchHome();', lib, 'one owner instance, not scattered fields')
        self.assertIn('void chrome(boolean on)', lib, 'page chrome neutralised and restored in the one place')
        self.assertIn('void scrollTo(View frame, boolean smooth)', lib, 'scroll-to-selected owned by the package')
        self.assertIn('home.reset();', lib, 'a rebuild tears every piece down together')
        for scattered in ('switchScaleF', 'switchChromePad', 'switchStartHint', 'switchCovers'):
            self.assertNotIn(scattered, lib, f'no scattered {scattered} owner left outside SwitchHome')
        # Kenjiro: the battery percentage is cool, but a battery icon too. Percent stays, icon
        # beside it with fill matching the level, bolt while charging, red when low, read on the
        # same render as the percentage (no polling of its own), drawn inside its bounds.
        self.assertIn('batt[0] + " %"', sw, 'the percentage stays')
        self.assertIn('new SwitchBattery(batt[0], batt[1] == 1', sw, 'the battery icon beside the percentage')
        self.assertIn('new LinearLayout.LayoutParams(sd(31), sd(15))', sw, 'icon sized with the status text, scaled')
        self.assertIn('class SwitchBattery extends Drawable', lib, 'one drawable, drawn inside its bounds: never clipped')
        self.assertIn('Math.min(100, Math.max(0, pct)) / 100f', lib, 'fill matching the actual level')
        self.assertIn('float in = stroke * 1.45f;', lib, 'tight battery track: 70 % reads as 70 %, not low behind a thick inset (build 242)')
        self.assertIn('isInTouchMode()) return;', lib, 'no blue ring in touch selection (Kenjiro, Fold touch); controller ring is FocusGlide, whole outside the tile')
        self.assertIn('f.setClipChildren(false);', sw, 'grown tile and check never flat-cut at the frame top (build 242)')
        self.assertIn('tilesRow.setClipToPadding(false);', sw, 'nor at the tile row boundary')
        self.assertIn('setStartDelay(0)', sw, 'a choice cancels the entrance fall delay holding the lift down')
        self.assertIn('BATTERY_STATUS_CHARGING', lib, 'charging read from the same battery intent')
        self.assertIn('pct <= 20 && !charging ? 0xFFDC2626', lib, 'low battery red, unless charging')
        self.assertIn('0xFF16A34A', lib, 'charging fill green with the bolt over it')
        # Kenjiro build 245: the upper-left sat too high and not centred; he picked mockup
        # A Balanced. Header lowered as one block, pills-to-tile gap shrunk, extra height
        # mostly below the tiles. The stage exactly fills a console screen (400 stage px),
        # so the lowering is funded inside the stage: +10 status top, +4 kicker margin,
        # -8 tile top pad, -2 pill padding, -2 icon label margin = 0; hints stay on screen,
        # tile size/order/scroll/ring/title/battery/icons unchanged, phone views untouched.
        self.assertIn('sell.topMargin = sd(4)', sw, 'kicker breathes under the subtitle, header lowered as one block')
        self.assertIn('p.setPadding(sd(14), sd(5), sd(14), sd(5))', lib, 'pill padding funds the lowered header inside the exact stage')
        self.assertIn('ll.topMargin = sd(5)', sw, 'icon label margin funds it too, ring still clears the label')
        self.assertIn('new LinearLayout.LayoutParams(1, 0, 1f)', sw, 'the spacer above the tiles keeps weight 1 against 3 below')

    def test_rotation_rebuilds_one_clean_home(self):
        # Kenjiro build 241 phone video: landscape (Switch menu) then portrait glitched with an
        # empty preparing card above the tabs, pushing the library under the dock. Root cause:
        # SwitchHome.chrome(false) set every sibling of the game box VISIBLE, resurrecting the
        # Ondevice card its own show() had hidden (empty texts: a ready, listed job). Chrome now
        # restores only what it hid, exactly as it was, and a rebuilt page starts with fresh
        # saved chrome instead of the old page's padding/margins/ancestors.
        lib = (UI / 'Library.java').read_text(encoding='utf-8')
        self.assertNotIn('c.setVisibility(on ? View.GONE : View.VISIBLE)', lib,
                         'chrome never resurrects every sibling on exit')
        self.assertIn('chromeHidden.add(c); chromeHiddenVis.add(c.getVisibility());', lib,
                      'chrome records what it hid and how it stood')
        self.assertIn('chromeHidden.get(i).setVisibility(chromeHiddenVis.get(i))', lib,
                      'only what chrome hid comes back, exactly as it was')
        self.assertIn('if (content != chromeContent)', lib,
                      'a rebuilt page (rotation) does not inherit the old page saved chrome')
        self.assertIn('frame.getParent() != row', lib,
                      'a stale tile from a replaced row never scrolls the new Switch row')
        self.assertIn('if (box == postedBox) LetterRail.show', lib,
                      'a letter rail posted before rotation never lands on the rebuilt page')
        self.assertIn('else if (!on) pg.setOnScrollChangeListener(null);', lib,
                      'the wide-screen scroll lock never pins the upright page after rotation')
        ondevice = (REPO / 'app/src/ondevice/java/dev/peanuts/app/Ondevice.java').read_text(encoding='utf-8')
        self.assertIn('view.setVisibility(View.GONE);   // until show() fills it', ondevice,
                      'the preparing card starts gone: never an empty card on a rebuilt page')
        main = (REPO / 'app/src/main/java/dev/peanuts/app/MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('"Emu Native", "Your games, ready", trailing', main,
                      'Home subtitle is clean words, not the branch@hash build identifier')
        self.assertNotIn('Shown.version(Prefs.buildId())', main,
                         'the build identifier lives in Settings About, not on Home')
        self.assertIn('if (settingsMorphing) { if (morphKeep != null) for (View v : morphKeep) if (v != null) v.animate().cancel(); morphKeep = null; settingsMorphing = false; }', main,
                      'a closing Settings morph never overlays the rebuilt page after rotation')
        self.assertIn('WelcomeTour.pageOf(this)', main,
                      'the welcome tour rebuilds on its page after rotation, sized for the new window')
        tour = (UI / 'WelcomeTour.java').read_text(encoding='utf-8')
        self.assertIn('public static void showPage(Activity a, int page)', tour,
                      'the rebuilt tour returns to the page the player left')

if __name__ == '__main__':

    unittest.main()
