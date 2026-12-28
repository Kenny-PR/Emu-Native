package dev.peanuts.ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

import javax.net.ssl.HttpsURLConnection;

/**
 * Nlib (api.nlib.cc, a TitleDB mirror, no key): a wide banner for a game with none, for the home screen's hero. GamePictures asks it for one game at a
 * time and saves what comes back into that game's banner slot; this class only talks to Nlib and reads the answer. Plain Java, no Android
 * (NlibArtJvmTest).
 */
final class NlibArt {
    private NlibArt() {}

    /** Nlib's entry for a game, by title ID */
    static final String API = "https://api.nlib.cc/nx/";
    static final int CONNECT_MS = 12000, READ_MS = 20000;
    static final int MAX_BYTES = 8 << 20;

    /** The entry's banner URL, upgraded to https, or null when the entry has none or the text is not an entry. A null, a number or another type in the
     *  banner's place is no banner, as is a banner on another scheme. */
    static String banner(String json) {
        if (json == null) return null;
        int at = -8;
        while ((at = json.indexOf("\"banner\"", at + 8)) >= 0) {
            int i = at + 8;
            while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
            if (i >= json.length() || json.charAt(i) != ':') continue;
            i++;
            while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
            if (i >= json.length() || json.charAt(i) != '"') continue;   // null, or another type: not a banner
            StringBuilder out = new StringBuilder();
            boolean closed = false;
            for (i++; i < json.length(); i++) {
                char ch = json.charAt(i);
                if (ch == '"') { closed = true; break; }
                if (ch == '\\' && i + 1 < json.length()) { out.append(json.charAt(++i)); continue; }
                out.append(ch);
            }
            if (!closed) return null;
            String u = https(out.toString());
            if (u.startsWith("https://")) return u;
        }
        return null;
    }

    /** An http address as https; anything else as it is (banner() only takes https after this) */
    static String https(String url) {
        if (url == null) return null;
        return url.startsWith("http://") ? "https://" + url.substring(7) : url;
    }

    /** A GET over https, at most MAX_BYTES: the answer's bytes, or null when Nlib answers 404. Any other answer throws, as does a larger body. */
    static byte[] get(String url, String accept) throws IOException {
        URL u = new URL(url);
        if (!"https".equals(u.getProtocol())) throw new IOException("not an https address");
        HttpsURLConnection h = (HttpsURLConnection) u.openConnection();
        h.setRequestProperty("User-Agent", "EmuNative");
        h.setRequestProperty("Accept", accept);
        h.setConnectTimeout(CONNECT_MS);
        h.setReadTimeout(READ_MS);
        h.setInstanceFollowRedirects(true);
        int code = h.getResponseCode();
        if (code == 404) { h.disconnect(); return null; }
        if (code != 200) { h.disconnect(); throw new IOException("Nlib answered " + code); }
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BYTES) throw new IOException("larger than " + (MAX_BYTES >> 20) + " MB");
            }
            return out.toByteArray();
        } finally { h.disconnect(); }
    }
}
