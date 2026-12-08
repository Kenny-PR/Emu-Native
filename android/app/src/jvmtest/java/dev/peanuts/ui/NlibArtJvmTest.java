// PEANUTS: Nlib's banner (peanuts/tests/test_frontend_media.py); prints "ok <n>" or exits 1 naming the first case that differs
package dev.peanuts.ui;

/** Nlib's entry, as api.nlib.cc answers it: the banner URL, and what is not one */
public final class NlibArtJvmTest {
    static int n;

    static void check(String what, Object got, Object want) {
        n++;
        if (!String.valueOf(got).equals(String.valueOf(want))) { System.out.println(what + ": got " + got + ", want " + want); System.exit(1); }
    }

    /** A real entry, cut to the fields the banner needs (the full entry is a description and screenshots besides) */
    static final String CASTLEVANIA = "{\"description\":\"Medieval Paris, 1499. Paris is engulfed in flames.\",\"id\":\"0100BA4026E94000\",\"name\":\"Castlevania: Belmont's Curse\",\"publisher\":\"KONAMI\",\"releaseDate\":\"2026-10-15\",\"icon\":\"http://api.nlib.cc/nx/0100BA4026E94000/icon\",\"banner\":\"http://api.nlib.cc/nx/0100BA4026E94000/banner\",\"screens\":{\"count\":6}}";

    public static void main(String[] args) {
        check("a real entry", NlibArt.banner(CASTLEVANIA), "https://api.nlib.cc/nx/0100BA4026E94000/banner");
        check("a banner already on https", NlibArt.banner("{\"id\":\"0100BA4026E94000\",\"banner\":\"https://api.nlib.cc/nx/0100BA4026E94000/banner\"}"), "https://api.nlib.cc/nx/0100BA4026E94000/banner");
        check("no banner field", NlibArt.banner("{\"id\":\"0100BA4026E94000\",\"name\":\"Castlevania: Belmont's Curse\"}"), null);
        check("a null banner", NlibArt.banner("{\"id\":\"0100BA4026E94000\",\"banner\":null}"), null);
        check("a banner that is not a string", NlibArt.banner("{\"id\":\"0100BA4026E94000\",\"banner\":1920}"), null);
        check("not JSON at all", NlibArt.banner("Service Unavailable"), null);
        check("null text", NlibArt.banner(null), null);
        check("an unterminated banner", NlibArt.banner("{\"id\":\"0100BA4026E94000\",\"banner\":\"https://api.nlib.cc/nx/0100BA4026E94000/banner}"), null);
        check("a banner on another scheme", NlibArt.banner("{\"id\":\"0100BA4026E94000\",\"banner\":\"ftp://api.nlib.cc/nx/0100BA4026E94000/banner\"}"), null);
        check("http becomes https", NlibArt.https("http://api.nlib.cc/nx/0100BA4026E94000/banner"), "https://api.nlib.cc/nx/0100BA4026E94000/banner");
        check("https stays", NlibArt.https("https://api.nlib.cc/nx/0100BA4026E94000/banner"), "https://api.nlib.cc/nx/0100BA4026E94000/banner");
        check("null address", NlibArt.https(null), null);
        System.out.println("ok " + n);
    }
}
