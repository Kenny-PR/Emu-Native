package dev.peanuts.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings › Screens' picture of this device (ScreensCard) as data: the kind of device (the picture's shape and Screens' icon), its screen and a TV in a
 * picture twice as wide as it is high, what each one shows while a game plays as the settings are now, and the group of Screens each one
 * leads to. Plain Java, no Android: DeviceScreensJvmTest runs it.
 */
public final class DeviceScreens {
    private DeviceScreens() {}

    /** Screens' groups (SettingsSections), where a screen of the picture leads */
    public static final String TV = "TV", DISPLAY = "Display";

    /** The kind of device: its name, Screens' icon on it, and the word the page uses for it ("this phone") */
    public enum Kind {
        FOLDABLE("Foldable", "foldable", "foldable"),
        HANDHELD("Handheld", "handheld", "handheld"),
        TABLET("Tablet", "tablet", "tablet"),
        PHONE("Phone", "phone", "phone");
        public final String label, icon, noun;
        Kind(String label, String icon, String noun) { this.label = label; this.icon = icon; this.noun = noun; }
    }

    /**
     * hinge: Android lists a hinge angle sensor; builtInPad: a gamepad that is
     * part of the device, not plugged in or paired; smallestDp and largestDp: the screen's sides. A hinge alone is no foldable: Android's emulator lists one
     * for every phone, and a foldable closed or a flip open is used as a phone. Open like a book its screen is nearly square
     */
    public static Kind kind(boolean hinge, boolean builtInPad, int smallestDp, int largestDp) {
        if (hinge && largestDp * 2 <= smallestDp * 3) return Kind.FOLDABLE;
        if (builtInPad) return Kind.HANDHELD;
        return smallestDp >= 600 ? Kind.TABLET : Kind.PHONE;
    }

    /** What a box of the picture is: the device's body, a screen with the game, Android or nothing on it, no TV, a TV's stand, a fold */
    public enum Look { SHELL, GAME, ANDROID, OFF, NO_TV, STAND, FOLD }

    /** One box of the picture: where (fractions of the picture's width and height), what it is, its word, the group it leads to (null: none), and what is said for it */
    public static final class Box {
        public final float l, t, r, b;
        public final Look look;
        public final String word, group, says;
        Box(float l, float t, float r, float b, Look look, String word, String group, String says) {
            this.l = l; this.t = t; this.r = r; this.b = b; this.look = look; this.word = word; this.group = group; this.says = says;
        }
        @Override public String toString() { return look + (word != null ? " " + word : "") + (group != null ? " > " + group : "") + " at " + Math.round(l * W) + "," + Math.round(t * H); }
    }

    /** The settings the picture follows and whether a TV or monitor is connected */
    public static final class State {
        public boolean tv, tvPlay;
    }

    // The picture is 200 x 100 units: the device on the left, the TV on the right. Each device: its body, then its screen
    private static final float W = 200, H = 100;
    private static final float[] TV_AT = {138, 22, 196, 55};
    private static final float[][] BODY = {
            {10, 6, 116, 94},           // FOLDABLE: open like a book
            {2, 20, 122, 84},           // HANDHELD: a wide body with its grips
            {4, 10, 120, 90},           // TABLET: sideways
            {4, 26, 120, 78}};          // PHONE: sideways
    private static final float[][] SCREEN = {{13, 9, 113, 91}, {24, 27, 100, 77}, {8, 14, 116, 86}, {7, 29, 117, 75}};

    private static Box box(float[] at, Look look, String word, String group, String says) {
        return new Box(at[0] / W, at[1] / H, at[2] / W, at[3] / H, look, word, group, says);
    }

    private static boolean gameOnTv(State s) { return s.tv && s.tvPlay; }

    /** The boxes of the picture, back to front */
    public static List<Box> picture(Kind k, State s) {
        List<Box> out = new ArrayList<>();
        float[] body = BODY[k.ordinal()], screen = SCREEN[k.ordinal()];
        String here = "This " + k.noun;
        out.add(box(body, Look.SHELL, null, null, null));
        if (gameOnTv(s)) out.add(box(screen, Look.ANDROID, "Android", DISPLAY, here + ": Android's own screen"));
        else out.add(box(screen, Look.GAME, "Game", DISPLAY, here + ": the game"));
        if (k == Kind.FOLDABLE) out.add(box(new float[] {62.5f, screen[1], 63.5f, screen[3]}, Look.FOLD, null, null, null));
        if (!s.tv) out.add(box(TV_AT, Look.NO_TV, "No TV", TV, "No TV or monitor connected"));
        else {
            out.add(box(new float[] {163, 55, 171, 63}, Look.STAND, null, null, null));
            out.add(box(new float[] {153, 62, 181, 66}, Look.STAND, null, null, null));
            if (gameOnTv(s)) out.add(box(TV_AT, Look.GAME, "Game", TV, "TV: the game"));
            else out.add(box(TV_AT, Look.ANDROID, "Android", TV, "TV: what Android sends it"));
        }
        return out;
    }

    /** One sentence of what the picture shows */
    public static String line(Kind k, State s) {
        if (gameOnTv(s)) return "While you play, the game is on the TV.";
        return "The game has the whole screen.";
    }
}
