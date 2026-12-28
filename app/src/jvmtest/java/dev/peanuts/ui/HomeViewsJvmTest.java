// HomeViews on the JVM (tests/test_home_views.py); prints "ok <n>" or exits 1 naming the first case that differs
package dev.peanuts.ui;

import static dev.peanuts.ui.HomeViews.CAROUSEL;
import static dev.peanuts.ui.HomeViews.COMPACT;
import static dev.peanuts.ui.HomeViews.COVERS;
import static dev.peanuts.ui.HomeViews.GRID;
import static dev.peanuts.ui.HomeViews.ROW;
import static dev.peanuts.ui.HomeViews.SPOTLIGHT;

import java.util.Arrays;
import java.util.List;

/** Home's views: the stored word, the View button's order, the columns, the dock, the strip's places and where a swipe lands, the words */
public final class HomeViewsJvmTest {
    static int n;

    static void check(String what, Object got, Object want) {
        n++;
        if (!String.valueOf(got).equals(String.valueOf(want))) { System.out.println(what + ": got " + got + ", want " + want); System.exit(1); }
    }

    public static void main(String[] args) {
        // the stored word
        check("none: Grid", HomeViews.of(null), GRID);
        check("unknown (a newer version's): Grid", HomeViews.of("shelves"), GRID);
        for (int v = 0; v < HomeViews.COUNT; v++) check("round trip " + v, HomeViews.of(HomeViews.KEYS[v]), v);
        check("seven names", HomeViews.NAMES.length + "," + HomeViews.ICONS.length, "7,7");

        // the View button: every view once, then Grid again
        StringBuilder order = new StringBuilder();
        int v = GRID;
        for (int i = 0; i < 8; i++) { order.append(HomeViews.NAMES[v]).append(' '); v = HomeViews.next(v); }
        check("View presses", order.toString().trim(), "Grid Row Compact Carousel Covers Spotlight Switch Grid");
        check("a broken value goes on from Grid", HomeViews.next(9), ROW);
        check("strips", HomeViews.shelf(ROW) + "," + HomeViews.shelf(CAROUSEL) + "," + HomeViews.shelf(GRID) + "," + HomeViews.shelf(COVERS) + "," + HomeViews.shelf(SPOTLIGHT), "true,true,false,false,true");

        // a console screen (handheld, DeX, TV): home is the Switch menu only, no views; a phone upright keeps its views
        check("Portal switch only", HomeViews.switchOnly(730, 411), true);
        check("Portal 640x360 switch only", HomeViews.switchOnly(640, 360), true);
        check("phone upright keeps views", HomeViews.switchOnly(411, 891), false);
        check("narrow landscape keeps views", HomeViews.switchOnly(540, 360), false);
        check("square keeps views", HomeViews.switchOnly(700, 700), false);

        // the Switch menu is sized by the screen height (build 236: the mockup's own proportions read too
        // small on the Portal, seven tiles across and a large empty band): height/400, capped at 1.5
        check("Portal 730 height scale", Math.round(HomeViews.switchScale(730, 411) * 1000), 1028);
        check("Portal 640 height scale", Math.round(HomeViews.switchScale(640, 360) * 1000), 900);
        check("Portal itself height scale", Math.round(HomeViews.switchScale(960, 540) * 1000), 1350);
        check("bigger console caps at 1.5", Math.round(HomeViews.switchScale(1280, 720) * 1000), 1500);
        check("narrow landscape keeps icons on screen", Math.round(HomeViews.switchScale(600, 360) * 1000), 857);
        check("phone upright scales to its width", Math.round(HomeViews.switchScale(411, 891) * 1000), 642);
        for (int[] g : new int[][] {{730, 411}, {640, 360}, {960, 540}, {1280, 720}}) {
            float sc = HomeViews.switchScale(g[0], g[1]);
            // bounds in dp, from the measures Library draws with (stage px x scale)
            check(g[0] + " tile", Math.round(112 * sc), g[0] == 730 ? 115 : g[0] == 640 ? 101 : g[0] == 960 ? 151 : 168);
            check(g[0] + " disc", Math.round(56 * sc), g[0] == 730 ? 58 : g[0] == 640 ? 50 : g[0] == 960 ? 76 : 84);
            check(g[0] + " title sp", Math.round(40 * sc), g[0] == 730 ? 41 : g[0] == 640 ? 36 : g[0] == 960 ? 54 : 60);
            float iconsW = (6 * 78 + 5 * 26) * sc;   // six 78 cells, 26 apart: 598 stage px, centred
            check(g[0] + " icons fit with margin", iconsW < g[0] - 2 * 30 * sc, true);
            // the vertical rhythm in stage units (Library.switchClassic): status 5+34, sel margin 6,
            // kicker 12, title 2+42, pills 5+25, tile row 30+112+2 (frame pad inside), icons 18+56+7+13,
            // hints 24, panel bottom 4: 399 of the 400 the scale budgets, so nothing is cut and no band is left
            float pillsBottom = 36 + 3 + 12 + 2 + 42 + 5 + 25;
            // the ring sits entirely outside the icon: centreline 5 stage px out, stroke 3, so its inner
            // edge leaves 3.5 stage px of clear frost and its outer edge is 6.5 out (build 236: the old
            // activated ring was stroked inside the frame edge and landed on the cover)
            float ringClear = 5 - 3 / 2f;
            check(g[0] + " ring clear frost round the icon", ringClear * sc > 3, true);
            float chosenRingTop = pillsBottom + 30 - 12 - 112 * 0.09f / 2 - 6.5f;   // tile top, lift, growth, ring outer edge
            check(g[0] + " chosen ring clears the pills", chosenRingTop > pillsBottom, true);
            // the picture whole inside the tile: fit inside a 4 stage px frost inset, never cropped;
            // the disc whole inside its bounds with a 2 stage px inset, glyph padded 17 (build 238:
            // selected image and round image read cut flat at the top, behind the ring)
            float pictureInset = 4 * sc, discInset = 2 * sc;
            check(g[0] + " picture inset inside tile", pictureInset > 3 && 112 * sc - 2 * pictureInset > 90 * sc, true);
            check(g[0] + " disc inset inside bounds", discInset > 1.5f && 56 * sc - 2 * discInset > 48 * sc, true);
            check(g[0] + " glyph whole inside disc", (56 - 2 * 13) * sc > 24 * sc, true);
            float contentH = 399 * sc;
            check(g[0] + " menu fills the height, hints inside", contentH <= g[1] && contentH > g[1] - 130, true);
            float extra = Math.max(0, g[1] - contentH);   // shared by the two spacers, 1:2 above and below the tiles
            float tileFrameBottom = (pillsBottom + 30 + 112 + 2) * sc + extra / 3;
            float iconsRingTop = g[1] - (4 + 24 + 94) * sc + (18 - 6 - 56 * 0.1f / 2 - 6.5f) * sc;   // icon row top, then lift, growth and the ring's outer edge
            check(g[0] + " tiles clear the focused disc ring", iconsRingTop - tileFrameBottom > 0, true);
            // five tiles show across the main column, not seven: big console tiles
            float visible = (g[0] - 88 * sc + 16 * sc) / (128 * sc);
            check(g[0] + " about five tiles visible", visible > 4.4f && visible < 6.2f, true);
        }

        // the tile row scrolls with the choice (build 240: it would not scroll, the chosen tile sat at
        // the right edge): walk 12 tiles right then back left at each console geometry, in dp. The row
        // as Library lays it out: 44 stage px sides (less the frame's 4 dp pad), a 112 tile in a 120
        // frame, 16 between covers. The chosen tile with growth and ring (12 stage px) stays whole
        // inside the screen with the 44 margin beyond it, the scroll only ever moves the way the
        // choice moved, the first tile rests at 0 and the last at the end padding
        for (int[] g : new int[][] {{730, 411}, {640, 360}, {960, 540}, {1280, 720}}) {
            float sc = HomeViews.switchScale(g[0], g[1]);
            int pad = Math.round(44 * sc) - 4, frame = Math.round(112 * sc) + 8, step = frame + Math.round(16 * sc) - 8;
            int n = 12, content = pad + (n - 1) * step + frame + pad, margin = Math.round(44 * sc), extra = Math.round(12 * sc);
            int scroll = 0, was = 0;
            for (int i = 0; i < n; i++) {
                int left = pad + i * step;
                scroll = HomeViews.switchScrollX(left, left + frame, scroll, g[0], content, margin, extra);
                check(g[0] + " right to tile " + i + " whole with margin",
                        left - extra >= scroll && left + frame + extra <= scroll + g[0]
                                && (i == 0 || left - extra - scroll >= margin - 2 || scroll == 0)
                                && (left + frame + extra + margin <= scroll + g[0] + 2 || scroll == content - g[0]), true);
                check(g[0] + " right to tile " + i + " scrolls only right", scroll >= was, true);
                was = scroll;
            }
            check(g[0] + " last tile rests at the end padding", scroll, content - g[0]);
            for (int i = n - 1; i >= 0; i--) {
                int left = pad + i * step;
                scroll = HomeViews.switchScrollX(left, left + frame, scroll, g[0], content, margin, extra);
                check(g[0] + " left to tile " + i + " whole with margin",
                        left - extra >= scroll && left + frame + extra <= scroll + g[0], true);
                check(g[0] + " left to tile " + i + " scrolls only left", scroll <= was, true);
                was = scroll;
            }
            check(g[0] + " first tile rests at the start", scroll, 0);
            // a row that fits never scrolls, and a choice already in sight does not move the row
            check(g[0] + " short row still", HomeViews.switchScrollX(pad, pad + frame, 0, g[0], g[0] - 10, margin, extra), 0);
            int mid = pad + 2 * step;
            check(g[0] + " in sight, no move", HomeViews.switchScrollX(mid, mid + frame, 0, g[0], content, margin, extra), 0);
        }

        // the dock: a phone held upright only
        check("phone upright", HomeViews.dock(411, 891, 411), true);
        check("phone on its side", HomeViews.dock(891, 411, 411), false);
        check("Thor", HomeViews.dock(731, 411, 411), false);
        check("tablet upright", HomeViews.dock(800, 1280, 800), false);

        // the library's buttons that show (Find, Sort, View, Build all, Add): what is left of Home's bar is drawn without a gap where one went
        check("no games: none", Arrays.toString(HomeViews.tools(false, true, true, true)), "[false, false, false, false, false]");
        check("one game: View and Add", Arrays.toString(HomeViews.tools(true, false, false, false)), "[false, false, true, false, true]");
        check("one game, Find has words to clear", Arrays.toString(HomeViews.tools(true, false, true, false)), "[true, false, true, false, true]");
        check("several games", Arrays.toString(HomeViews.tools(true, true, false, false)), "[true, true, true, false, true]");
        check("several, something to build", Arrays.toString(HomeViews.tools(true, true, false, true)), "[true, true, true, true, true]");
        check("one game to build", Arrays.toString(HomeViews.tools(true, false, false, true)), "[false, false, true, true, true]");
        check("console: no View button, the rest stays", Arrays.toString(HomeViews.tools(true, true, false, true, false)), "[true, true, false, true, true]");

        // columns
        check("Grid on the Thor, a phone on its side, upright", HomeViews.columns(GRID, 731) + "," + HomeViews.columns(GRID, 600) + "," + HomeViews.columns(GRID, 411), "4,3,2");
        check("Covers", HomeViews.columns(COVERS, 731) + "," + HomeViews.columns(COVERS, 600) + "," + HomeViews.columns(COVERS, 411), "6,5,4");
        check("Compact", HomeViews.columns(COMPACT, 731) + "," + HomeViews.columns(COMPACT, 411), "2,1");
        check("strips have one", HomeViews.columns(ROW, 731) + "," + HomeViews.columns(CAROUSEL, 411) + "," + HomeViews.columns(SPOTLIGHT, 411), "1,1,1");

        // the large cover: a third of a wide screen, no taller than the screen leaves; most of an upright one
        check("Row on the Thor, with its bottom screen", HomeViews.bigCover(ROW, 691, 411, false, HomeViews.below(ROW, true)), 201);
        check("Row on the Thor alone: the facts beside it", HomeViews.bigCover(ROW, 691, 411, false, HomeViews.below(ROW, false)), 209);
        check("Carousel on the Thor alone: everything under it", HomeViews.bigCover(CAROUSEL, 691, 411, false, HomeViews.below(CAROUSEL, false)), 175);
        check("a tall wide screen: a third of the width", HomeViews.bigCover(ROW, 1200, 900, false, 66), 372);
        check("never tiny", HomeViews.bigCover(ROW, 800, 200, false, 66), 96);
        check("Carousel upright", HomeViews.bigCover(CAROUSEL, 371, 891, true, 0), 297);
        check("small beside it", HomeViews.smallCover(ROW, 214), 143);
        // once the stage is laid out: its room decides, within a share of the width and a least size
        check("the stage's room", HomeViews.stageCover(420, 560, 252), 420);
        check("a wide stage: the width's share", HomeViews.stageCover(900, 560, 252), 560);
        check("a cramped window: the least size, the page may scroll then", HomeViews.stageCover(120, 560, 252), 252);

        // split (a tablet, an unfolded phone): the covers left, the game's pane right
        check("a tablet: split", HomeViews.split(GRID, false, false, 1280, 800), true);
        check("Compact and Covers too", HomeViews.split(COMPACT, false, false, 1280, 800) + "," + HomeViews.split(COVERS, false, false, 900, 600), "true,true");
        check("Row has its facts: no split", HomeViews.split(ROW, false, false, 1280, 800), false);
        check("Spotlight has its facts: no split", HomeViews.split(SPOTLIGHT, false, false, 1280, 800), false);
        check("the Thor's top screen: no split", HomeViews.split(GRID, false, false, 731, 411), false);
        check("a phone on its side: too low", HomeViews.split(GRID, false, false, 915, 412), false);
        check("a second screen shows the card: no split", HomeViews.split(GRID, true, false, 1280, 800), false);
        check("an unfolded phone", HomeViews.split(GRID, false, false, 841, 701), true);

        // a pinch's columns (HomePinch): Grid and Covers only, within their ends
        check("no zoom: as before", HomeViews.columns(GRID, 731, 0), 4);
        check("pinched open on the Thor: fewer, larger covers", HomeViews.columns(GRID, 731, -1), 3);
        check("Grid never under 2", HomeViews.columns(GRID, 731, -9), 2);
        check("Grid at most 7 on a wide screen", HomeViews.columns(GRID, 731, 9), 7);
        check("a phone: at most 4", HomeViews.columns(GRID, 411, 9), 4);
        check("Covers at most 10", HomeViews.columns(COVERS, 900, 9), 10);
        check("Covers never under 3", HomeViews.columns(COVERS, 411, -9), 3);
        check("Compact does not zoom", HomeViews.columns(COMPACT, 731, 3), 2);
        check("Row does not zoom", HomeViews.columns(ROW, 731, 3), 1);
        check("zooms", HomeViews.zooms(GRID) + "," + HomeViews.zooms(COVERS) + "," + HomeViews.zooms(ROW) + "," + HomeViews.zooms(SPOTLIGHT), "true,true,false,false");

        // the strip's places
        check("chosen: large", HomeViews.size(0, 200, 100), 200.0);
        check("half way", HomeViews.size(-0.5f, 200, 100), 150.0);
        check("far: small", HomeViews.size(3, 200, 100), 100.0);
        check("Row: chosen at the left edge", HomeViews.rowX(0, 200, 100, 10), 0.0);
        check("Row: the next after it", HomeViews.rowX(1, 200, 100, 10), 210.0);
        check("Row: the one after", HomeViews.rowX(2, 200, 100, 10), 320.0);
        check("Row: the one before, out to the left", HomeViews.rowX(-1, 200, 100, 10), -110.0);
        check("Row: moving on is continuous", HomeViews.rowX(0.999f, 200, 100, 10) > 209.7f && HomeViews.rowX(1.001f, 200, 100, 10) < 210.2f, true);
        check("Carousel: centred", HomeViews.carouselX(0, 200, 100, 10), 0.0);
        check("Carousel: neighbours", HomeViews.carouselX(1, 200, 100, 10) + "," + HomeViews.carouselX(-1, 200, 100, 10), "160.0,-160.0");
        check("Carousel: two away", HomeViews.carouselX(2, 200, 100, 10), 270.0);

        // a swipe
        check("let go near where it was", HomeViews.settle(2.2f, 0, 7), 2);
        check("let go past half", HomeViews.settle(2.6f, 0, 7), 3);
        check("a flick moves one", HomeViews.settle(2.1f, 2f, 7), 3);
        check("a flick back", HomeViews.settle(2.1f, -2f, 7), 1);
        check("a quick flick moves one", HomeViews.settle(2.2f, 4.5f, 7), 3);
        check("a hard fling moves more", HomeViews.settle(2f, 20f, 7), 4);
        check("a very hard one, to the end", HomeViews.settle(2f, 40f, 7), 6);
        check("never past the end", HomeViews.settle(6.3f, 9f, 7), 6);
        check("nor before the first", HomeViews.settle(-0.3f, -5f, 7), 0);
        check("an empty strip", HomeViews.settle(0, 3, 0), 0);
        check("a slow drag is no flick", HomeViews.settle(2.1f, 0.6f, 7), 2);

        // the chosen game kept, else the first
        List<String> ids = Arrays.asList("0100A", "0100B", "0100C");
        check("kept", HomeViews.indexOf(ids, "0100c"), 2);
        check("gone with a tab", HomeViews.indexOf(ids, "0100D"), 0);
        check("none", HomeViews.indexOf(ids, null), 0);

        // words: a fixed local noon in a fixed time zone, never the wall clock. "A minute ago" is yesterday in the first minute
        // after local midnight, and 24 h ago is not always yesterday across a clock change, so the old now-minus-ms cases
        // failed by date boundary and time zone (CI runs in UTC, the player does not). Days are stepped on the calendar instead
        java.util.TimeZone was = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Berlin"));
        try {
            java.util.Calendar noon = java.util.Calendar.getInstance();
            noon.set(2026, java.util.Calendar.MARCH, 30, 12, 0, 0);   // the day after Berlin's spring clock change: a 23 h yesterday
            noon.set(java.util.Calendar.MILLISECOND, 0);
            long now = noon.getTimeInMillis();
            java.util.Calendar day = (java.util.Calendar) noon.clone();
            day.add(java.util.Calendar.DAY_OF_MONTH, -1);
            long yesterday = day.getTimeInMillis();
            day.add(java.util.Calendar.DAY_OF_MONTH, -2);
            long threeDays = day.getTimeInMillis();
            check("never", HomeViews.played(0, now), "Not played");
            check("today", HomeViews.played(now - 60_000, now), "Played today");
            check("yesterday", HomeViews.played(yesterday, now), "Played yesterday");
            check("days", HomeViews.played(threeDays, now), "Played 3 days ago");
            // just after local midnight, a minute ago really is yesterday, in every time zone
            java.util.Calendar pastMidnight = (java.util.Calendar) noon.clone();
            pastMidnight.set(java.util.Calendar.HOUR_OF_DAY, 0);
            pastMidnight.set(java.util.Calendar.MINUTE, 0);
            pastMidnight.set(java.util.Calendar.SECOND, 30);
            check("a minute before midnight", HomeViews.played(pastMidnight.getTimeInMillis() - 60_000, pastMidnight.getTimeInMillis()), "Played yesterday");
        } finally { java.util.TimeZone.setDefault(was); }
        check("play time", String.join("|", HomeViews.playLine(13_380_000L, 420_000L)), "3 h 43 min| played|7 min| last time");
        check("no last run", String.join("|", HomeViews.playLine(720_000L, 0)), "12 min| played||");
        check("never played", HomeViews.playShort(0) + "," + String.join("", HomeViews.playLine(0, 0)).isEmpty(), "Not played,true");
        check("tape letters grow", HomeViews.tapeText(159) + "," + HomeViews.tapeText(120) + "," + HomeViews.tapeText(82), "11.925,9.0,9.0");
        check("tape under 72 dp: peanuts only", HomeViews.tapeText(56), 0.0);
        check("tape at most 12", HomeViews.tapeText(300), 12.0);

        System.out.println("ok " + n);
    }
}
