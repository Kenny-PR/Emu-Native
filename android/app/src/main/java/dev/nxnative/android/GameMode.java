package dev.nxnative.android;

import android.app.GameManager;
import android.content.Context;
import android.os.Build;

import java.util.List;
import java.util.Locale;

/** Android Game Mode (EMU NATIVE test): the phone's Battery choice can turn Cold phone mode on for one
 *  game session, without rewriting the saved Cold switch. Performance never turns Cold off. */
final class GameMode {
    private GameMode() {}
    static final int UNAVAILABLE = -1;
    static int read(Context c) {
        if (Build.VERSION.SDK_INT < 31) return UNAVAILABLE;
        try {
            GameManager gm = c.getSystemService(GameManager.class);
            return gm == null ? UNAVAILABLE : gm.getGameMode();
        } catch (RuntimeException | LinkageError e) { return UNAVAILABLE; }
    }
    static String name(int mode) {
        switch (mode) {
            case UNAVAILABLE: return "unavailable";
            case 0: return "unsupported";
            case 1: return "standard";
            case 2: return "performance";
            case 3: return "battery";
            case 4: return "custom";
            default: return "unknown:" + mode;
        }
    }
    /** DM_GAME_MODE=off (the last user line wins) ignores Game Mode for behaviour; the real mode is still logged. */
    static boolean ignoredByEnv(List<String> userLines) {
        String v = null;
        if (userLines != null) for (String kv : userLines) if (kv.startsWith("DM_GAME_MODE=")) v = kv.substring(13).trim().toLowerCase(Locale.ROOT);
        return "off".equals(v) || "0".equals(v) || "false".equals(v) || "no".equals(v);
    }
    static boolean coldSession(int mode, boolean coldPref, boolean follow, boolean ignored) {
        return coldPref || (follow && !ignored && mode == 3);   // Battery only adds Cold; Performance/Standard/Custom/Unsupported respect the saved switch
    }
    static String reason(int mode, boolean coldPref, boolean follow, boolean ignored) {
        if (ignored) return "ignored=env";
        if (!follow) return "ignored=switch";
        if (mode == 3) return coldPref ? "cold+battery" : "battery";
        return coldPref ? "cold" : "pref";
    }
    static String logLine(int mode, boolean coldPref, boolean follow, boolean ignored, boolean coldSession, boolean gameOwned) {
        return "[nxlaunch] game mode: " + name(mode) + " (source=GameManager, follow=" + (follow ? "on" : "off")
                + ", cold_pref=" + (coldPref ? "on" : "off") + ", cold_session=" + (coldSession ? "on" : "off")
                + ", reason=" + reason(mode, coldPref, follow, ignored) + ", game_owned=" + (gameOwned ? 1 : 0) + ")";
    }
}
