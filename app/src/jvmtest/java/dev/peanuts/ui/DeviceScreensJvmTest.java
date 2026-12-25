// DeviceScreens on the JVM (tests/test_screens_page.py); prints "ok <n>" or throws
package dev.peanuts.ui;

public final class DeviceScreensJvmTest {
    private static int n;

    private static void eq(Object want, Object got) {
        n++;
        if (!String.valueOf(want).equals(String.valueOf(got))) throw new AssertionError("\nwant: " + want + "\n got: " + got);
    }

    public static void main(String[] a) {
        DeviceScreens.Kind PHONE = DeviceScreens.Kind.PHONE, FOLD = DeviceScreens.Kind.FOLDABLE;

        // the kind: a hinge with a nearly square screen, then a gamepad built in, then the screen's size
        eq(DeviceScreens.Kind.HANDHELD, DeviceScreens.kind(true, true, 900, 1600));   // a handheld with two screens is a handheld now
        eq(FOLD, DeviceScreens.kind(true, false, 673, 841));   // a book foldable open
        eq(PHONE, DeviceScreens.kind(true, false, 411, 914));   // Android's emulator (a hinge sensor on every phone), a foldable closed, a flip open
        eq(DeviceScreens.Kind.HANDHELD, DeviceScreens.kind(false, true, 400, 860));
        eq(DeviceScreens.Kind.TABLET, DeviceScreens.kind(false, false, 600, 960));
        eq(PHONE, DeviceScreens.kind(false, false, 411, 914));

        System.out.println("ok " + n);
    }
}
