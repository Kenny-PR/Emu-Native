package dev.nxnative.android;

/** GfxMode (Graphics mode) on the JVM: the mode tables and the inference (match) — Speed, Normal and Quality, and Custom when the four values match no mode.
 * The Android-dependent reads and writes (Prefs, ResScale, GameUpscaler) are stand-ins in test_android_gfx_mode.py; only the pure logic runs here. Prints "ok" or throws */
public final class GfxModeJvmTest {
    private static void check(boolean c, String what) { if (!c) throw new AssertionError(what); }

    public static void main(String[] args) {
        // The tables: three modes, each with its four values
        check(GfxMode.NAMES.length == 3 && GfxMode.SPEED == 0 && GfxMode.NORMAL == 1 && GfxMode.QUALITY == 2 && GfxMode.CUSTOM == -1, "three modes");
        check(GfxMode.QUARTERS[GfxMode.SPEED] == 2 && GfxMode.QUARTERS[GfxMode.NORMAL] == 4 && GfxMode.QUARTERS[GfxMode.QUALITY] == 6, "the scales: 0.5x, 1x, 1.5x");
        check(GfxMode.UPSCALER[GfxMode.SPEED] == 1 && GfxMode.UPSCALER[GfxMode.NORMAL] == 4 && GfxMode.UPSCALER[GfxMode.QUALITY] == 4, "the upscalers: Bilinear, SGSR 1, SGSR 1");
        check(GfxMode.SHARP[GfxMode.SPEED] == 0.25f && GfxMode.SHARP[GfxMode.NORMAL] == 0.25f && GfxMode.SHARP[GfxMode.QUALITY] == 0.25f, "the sharpness: AMD's default everywhere");
        check(GfxMode.PSO[GfxMode.SPEED] && GfxMode.PSO[GfxMode.NORMAL] && !GfxMode.PSO[GfxMode.QUALITY], "the pipelines: on, on, off");
        // Normal is exactly today's defaults (ResScale.ONE, GameUpscaler.MODE_DEFAULT, 0.25f, on)
        check(GfxMode.QUARTERS[GfxMode.NORMAL] == 4 && GfxMode.UPSCALER[GfxMode.NORMAL] == GameUpscaler.MODE_DEFAULT, "Normal restores today's defaults");

        // match(): each mode's exact values
        check(GfxMode.match(2, 1, 0.25f, true) == GfxMode.SPEED, "Speed matches");
        check(GfxMode.match(4, 4, 0.25f, true) == GfxMode.NORMAL, "Normal matches");
        check(GfxMode.match(6, 4, 0.25f, false) == GfxMode.QUALITY, "Quality matches");
        // match(): one value off in each position reads as Custom
        check(GfxMode.match(3, 1, 0.25f, true) == GfxMode.CUSTOM, "0.75x is no mode");
        check(GfxMode.match(2, 2, 0.25f, true) == GfxMode.CUSTOM, "FSR 1 at 0.5x is no mode");
        check(GfxMode.match(2, 1, 0.5f, true) == GfxMode.CUSTOM, "sharper at 0.5x is no mode");
        check(GfxMode.match(2, 1, 0.25f, false) == GfxMode.CUSTOM, "pipelines off at 0.5x is no mode");
        check(GfxMode.match(8, 4, 0.25f, true) == GfxMode.CUSTOM, "2x is no mode");
        check(GfxMode.match(4, 0, 0.25f, true) == GfxMode.CUSTOM, "Native at 1x is no mode");
        // name()
        check(GfxMode.name(GfxMode.SPEED).equals("Speed") && GfxMode.name(GfxMode.NORMAL).equals("Normal") && GfxMode.name(GfxMode.QUALITY).equals("Quality")
                && GfxMode.name(GfxMode.CUSTOM).equals("Custom"), "the names");
        System.out.println("ok");
    }
}
