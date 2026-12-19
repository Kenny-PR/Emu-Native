package dev.peanuts.ingame;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.security.MessageDigest;

import dev.peanuts.shaders.ShaderWatch;
import dev.peanuts.ui.GameStats;

/**
 * This session, measured the whole time the game runs, whether a menu shows or not (the quick menu's Peanuts tab: the session card, Battery target and the
 * session report). Every 2 seconds, on a thread of its own (the game's UI thread hands out the controller's keys): the frames the host presented since the
 * last look (Bridge.frameTimes, also given to ShaderWatch, which counts the stutters), the power from the battery's current and voltage, the battery's
 * level and the time left, the SoC's temperature. A look without new frames (the game paused, or in the background) counts for nothing. The report (what this
 * session ran at, the driver, the settings) is written to the app's external files, reports/, as text and JSON, every minute and when asked, so a tester
 * also gets it with adb (peanuts-docs/development/SESSION-REPORT.md).
 */
public final class Session {
    private Session() {}

    static final long STEP_MS = 2000, SAVE_MS = 60_000;
    private static final int MAX = 4 * 60 * 60 * 1000 / (int) STEP_MS;   // four hours of samples for the graph and the recent averages; the totals cover all
    static final int KEEP_REPORTS = 100;   // the newest 50 sessions' pairs stay in reports/
    /** The session's frame times by 0.25 ms, the last one 100 ms and over: its 1% low */
    static final float BUCKET_MS = 0.25f;
    private static final int BUCKETS = 401;

    private static Handler worker;
    private static Context app;
    private static String titleId = "", name = "", version, base;
    private static long startedAt, lastSave;
    private static boolean pruned;
    // Written on the worker under the class's lock; read under it (the arrays) or as they are (the numbers of the moment)
    private static final float[] fps = new float[MAX], watts = new float[MAX];
    private static int n;
    private static final long[] hist = new long[BUCKETS];
    private static long frameCount;
    private static double frameMs, wattSum, wattSeconds;
    private static int wattCount;
    private static volatile float low1 = Float.NaN, nowFps = Float.NaN, nowWatts = Float.NaN;
    private static float ampsAvg = Float.NaN;
    private static volatile int level = -1, minutesLeft = -1, socNow = dev.peanuts.overlay.SocTemp.NONE, socPeak = Integer.MIN_VALUE;
    private static volatile boolean charging;
    private static volatile double whLeft = Double.NaN;
    // Schema 2 / Cold adaptativo Phase 0 (shadow only): conditions and what the controller would have done.
    private static int batteryStart = -1, socStart = dev.peanuts.overlay.SocTemp.NONE, thermalStart = -1, thermalMax = -1, thermalNow = -1;
    private static float headroomStart = Float.NaN, headroomMax = Float.NaN, headroomNow = Float.NaN, headroomSum = 0f;
    private static int headroomCount, chargingSamples, playedSamples;
    private static String endState = "running";
    private static String shadowState = "STEADY", shadowLever = "none", shadowReason = "start";
    private static int shadowChanges;
    private static long lastShadowLogMs, shadowStateSinceMs;
    private static double[] lastPaceCounts;
    private static final int[] socRing = new int[31]; // one sample each 2 s: about a minute for the warming slope
    private static int socRingN;
    private static final float[] frames = new float[512], prev = new float[512];
    private static int prevN;

    /** The game's process starts measuring (InGamePeanuts.attach): again after its screen was made anew changes nothing; another game starts a new session */
    public static synchronized void start(Context c, String tid, String gameName, long started) {
        app = c.getApplicationContext();
        String id = tid == null ? "" : tid;
        if (worker != null && id.equals(titleId)) return;
        titleId = id;
        name = gameName == null ? "" : gameName;
        version = null;
        startedAt = started > 0 ? started : SystemClock.elapsedRealtime();
        clear();
        ShaderWatch.reset();
        if (worker == null) {
            HandlerThread t = new HandlerThread("peanuts-session");
            t.start();
            worker = new Handler(t.getLooper());
        }
        worker.removeCallbacks(TICK);
        worker.postDelayed(TICK, STEP_MS);
    }

    private static void clear() {
        n = 0; prevN = 0; frameCount = 0; frameMs = 0; wattSum = 0; wattSeconds = 0; wattCount = 0;
        Arrays.fill(hist, 0);
        low1 = nowFps = nowWatts = ampsAvg = Float.NaN;
        socPeak = Integer.MIN_VALUE;
        batteryStart = -1; socStart = dev.peanuts.overlay.SocTemp.NONE; thermalStart = thermalMax = thermalNow = -1;
        headroomStart = headroomMax = headroomNow = Float.NaN; headroomSum = 0f; headroomCount = chargingSamples = playedSamples = 0;
        endState = "running"; shadowState = "STEADY"; shadowLever = "none"; shadowReason = "start"; shadowChanges = 0;
        lastShadowLogMs = 0; shadowStateSinceMs = SystemClock.elapsedRealtime(); lastPaceCounts = null; socRingN = 0;
        base = null; lastSave = SystemClock.elapsedRealtime(); pruned = false;
    }

    public static synchronized void version(String v) { version = v; }

    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            try { synchronized (Session.class) { sample(); } } catch (RuntimeException | UnsatisfiedLinkError e) { android.util.Log.w("peanuts", "session sample: " + e); }
            long now = SystemClock.elapsedRealtime();
            if (now - lastSave >= SAVE_MS) { lastSave = now; save(); }
            worker.postDelayed(this, STEP_MS);
        }
    };

    private static void sample() {
        int fn;
        try { fn = Math.min(dev.peanuts.Bridge.frameTimes(frames), frames.length); } catch (UnsatisfiedLinkError e) { fn = 0; }
        int fresh = fn <= 0 ? 0 : GameStats.newFrames(prev, prevN, frames, fn);
        if (fn > 0) {
            ShaderWatch.frames(frames, fn);
            System.arraycopy(frames, 0, prev, 0, fn);
            prevN = fn;
        }
        battery();
        if (batteryStart < 0 && level >= 0) batteryStart = level;
        thermalSample();
        int t = dev.peanuts.overlay.SocTemp.celsius();
        if (socStart == dev.peanuts.overlay.SocTemp.NONE && t != dev.peanuts.overlay.SocTemp.NONE) socStart = t;
        if (socRingN < socRing.length) socRing[socRingN++] = t; else { System.arraycopy(socRing, 1, socRing, 0, socRing.length - 1); socRing[socRing.length - 1] = t; }
        socNow = t;
        if (t != dev.peanuts.overlay.SocTemp.NONE && (socPeak == Integer.MIN_VALUE || t > socPeak)) socPeak = t;
        float f = Float.NaN, w = Float.NaN;
        if (fresh > 0) {   // the game presented frames since the last look: it plays
            nowFps = GameStats.fps(frames, fn);
            float[] s = Arrays.copyOf(frames, fn);
            Arrays.sort(s);
            float p99 = s[Math.max(0, (int) Math.ceil(fn * 0.99) - 1)];
            low1 = p99 > 0 ? 1000f / p99 : Float.NaN;
            double ms = 0;
            for (int i = fn - fresh; i < fn; i++) { float v = frames[i]; if (v > 0) { ms += v; hist[Math.min(BUCKETS - 1, (int) (v / BUCKET_MS))]++; } }
            if (ms > 0) { f = (float) (fresh * 1000.0 / ms); frameCount += fresh; frameMs += ms; }
            if (!charging && !Float.isNaN(nowWatts)) { w = nowWatts; wattSum += w; wattCount++; wattSeconds += w * STEP_MS / 1000.0; }
        } else {
            nowFps = low1 = Float.NaN;   // paused or away: no numbers of the moment
        }
        if (fresh > 0) { playedSamples++; if (charging) chargingSamples++; shadow(fresh); }
        if (n == MAX) { System.arraycopy(fps, 1, fps, 0, MAX - 1); System.arraycopy(watts, 1, watts, 0, MAX - 1); n--; }
        fps[n] = f; watts[n] = w; n++;
    }


    private static void thermalSample() {
        try {
            PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            thermalNow = pm.getCurrentThermalStatus();
            if (thermalStart < 0 && thermalNow >= 0) thermalStart = thermalNow;
            if (thermalNow > thermalMax) thermalMax = thermalNow;
            float h = pm.getThermalHeadroom(10);
            if (!Float.isNaN(h) && h >= 0f) {
                headroomNow = h;
                if (Float.isNaN(headroomStart)) headroomStart = h;
                if (Float.isNaN(headroomMax) || h > headroomMax) headroomMax = h;
                headroomSum += h; headroomCount++;
            }
        } catch (RuntimeException e) { /* no thermal signal on this OEM: schema records -1/NaN, shadow stays conservative */ }
    }

    /** Cold adaptativo Phase 0: compute the state/lever only. This method must never write env, ctl, caps or prefs. */
    private static void shadow(int fresh) {
        if (!shadowOn()) return;
        long now = SystemClock.elapsedRealtime();
        if (playedMs() < 60_000 || fresh <= 0) return; // loading/shader minute and pauses do not decide
        double[] counts = pacingCounts();
        double even = Double.NaN, shown = 0;
        if (counts != null && lastPaceCounts != null) {
            double de = Math.max(0, counts[0] - lastPaceCounts[0]), ds = Math.max(0, counts[1] - lastPaceCounts[1]), dl = Math.max(0, counts[2] - lastPaceCounts[2]);
            shown = de + ds + dl;
            if (shown >= 100) even = 100.0 * de / shown;
        }
        if (counts != null) lastPaceCounts = counts;
        int cap = configInt("cap_current", 0), budget = configInt("power_budget_deciw", 0);
        boolean max = configBool("emuflow_max");
        float watts30 = average(true, 15);
        int socSlope = socRingN >= socRing.length && socRing[0] != dev.peanuts.overlay.SocTemp.NONE && socNow != dev.peanuts.overlay.SocTemp.NONE ? socNow - socRing[0] : 0;
        String state, lever, reason;
        if ((!Double.isNaN(even) && even < 98.5) || (cap > 0 && !Float.isNaN(low1) && low1 < cap * 0.90f)) {
            state = "RECOVER"; lever = "revert_last_then_floor_auto_25_50"; reason = "pacing";
        } else if (thermalNow >= 3 || (!Float.isNaN(headroomNow) && headroomNow >= 1.0f)) {
            state = "HOT_HOLD"; lever = max ? "emuflow_max_to_cold+prewarm_pause" : "prewarm_pause"; reason = "thermal_critical";
        } else if (thermalNow >= 2 || (!Float.isNaN(headroomNow) && headroomNow >= 0.95f) || (!charging && budget > 0 && !Float.isNaN(watts30) && watts30 > budget / 10f * 1.05f)) {
            boolean longShed = "SHED".equals(shadowState) && now - shadowStateSinceMs >= 60_000;
            state = "SHED"; lever = longShed && max ? "emuflow_max_to_cold" : "resolution_quarter_step"; reason = thermalNow >= 2 ? "thermal" : !Float.isNaN(headroomNow) && headroomNow >= 0.95f ? "headroom" : "power_budget";
        } else if ((!Float.isNaN(headroomNow) && headroomNow >= 0.85f) || socSlope >= 2) {
            state = "WARMING"; lever = "prepare_resolution_quarter_step"; reason = socSlope >= 2 ? "soc_slope" : "headroom";
        } else {
            state = "STEADY"; lever = "none"; reason = "within_budget";
        }
        boolean changed = !state.equals(shadowState) || !lever.equals(shadowLever);
        if (changed) { shadowState = state; shadowLever = lever; shadowReason = reason; shadowChanges++; shadowStateSinceMs = now; }
        if (changed || now - lastShadowLogMs >= 30_000) {
            lastShadowLogMs = now;
            String line = String.format(Locale.ROOT,
                    "cold-adaptive shadow: state=%s would=%s reason=%s pacing_even=%s low1=%s cap=%d thermal=%d headroom=%s soc=%d soc_slope60=%d watts30=%s charging=%s changes=%d",
                    shadowState, shadowLever, shadowReason, Double.isNaN(even) ? "nan" : String.format(Locale.ROOT, "%.1f", even),
                    Float.isNaN(low1) ? "nan" : String.format(Locale.ROOT, "%.1f", low1), cap, thermalNow,
                    Float.isNaN(headroomNow) ? "nan" : String.format(Locale.ROOT, "%.2f", headroomNow), socNow, socSlope,
                    Float.isNaN(watts30) ? "nan" : String.format(Locale.ROOT, "%.2f", watts30), charging, shadowChanges);
            android.util.Log.i("peanuts", line);
            java.util.function.Consumer<String> log = shadowLogger;
            if (log != null) try { log.accept(line); } catch (RuntimeException | UnsatisfiedLinkError ignored) {}
        }
    }

    private static double[] pacingCounts() {
        String[] p = dev.peanuts.Bridge.pacingSafe().trim().split("\\s+");
        if (p.length < 4) return null;
        try { return new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3])}; }
        catch (NumberFormatException e) { return null; }
    }

    private static void battery() {
        Intent b;
        try { b = app.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); } catch (RuntimeException e) { b = null; }
        int mv = -1;
        if (b != null) {
            int l = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100), st = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            level = l >= 0 && sc > 0 ? l * 100 / sc : -1;
            mv = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
            boolean ch = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL || b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            if (ch != charging) ampsAvg = Float.NaN;
            charging = ch;
        }
        BatteryManager bm = (BatteryManager) app.getSystemService(Context.BATTERY_SERVICE);
        float amps = bm == null ? Float.NaN : GameStats.amps(bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW));
        long charge = bm == null ? -1 : bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
        if (!Float.isNaN(amps)) ampsAvg = Float.isNaN(ampsAvg) ? amps : ampsAvg + (amps - ampsAvg) * 0.3f;
        nowWatts = GameStats.watts(ampsAvg, mv);
        minutesLeft = charging ? -1 : GameStats.minutesLeftAt(charge, ampsAvg);
        double wh = charge > 0 && mv > 0 ? charge / 1_000_000.0 * mv / 1000.0 : Double.NaN;
        whLeft = wh > 0.1 && wh < 500 ? wh : Double.NaN;   // a charge counter in other units than µAh gives nothing rather than a wrong goal
    }

    // ---- What the tab reads ----

    public static long playedMs() { return startedAt <= 0 ? 0 : SystemClock.elapsedRealtime() - startedAt; }
    /** The frame rate now (the host's last frames), NaN while the game shows no new frames */
    public static float fps() { return nowFps; }
    public static float low1() { return low1; }
    public static float watts() { return nowWatts; }
    public static int level() { return level; }
    public static boolean charging() { return charging; }
    public static int minutesLeft() { return minutesLeft; }
    /** The energy left in the battery (Wh, the charge counter times the voltage); NaN where the device does not report its charge */
    public static double whLeft() { return whLeft; }
    public static int soc() { return socNow; }
    public static int socPeak() { return socPeak; }
    public static synchronized double whUsed() { return wattSeconds / 3600.0; }

    /** The average of the last count samples while the game played (NaN without one): fps or watts */
    public static synchronized float average(boolean ofWatts, int count) {
        float sum = 0; int k = 0;
        for (int i = Math.max(0, n - count); i < n; i++) { float v = ofWatts ? watts[i] : fps[i]; if (!Float.isNaN(v) && v > 0) { sum += v; k++; } }
        return k == 0 ? Float.NaN : sum / k;
    }

    /** The whole session's frame rate: its frames over their time (NaN before one) */
    public static synchronized float fpsAverage() { return frameMs > 0 ? (float) (frameCount * 1000.0 / frameMs) : Float.NaN; }
    /** The whole session's power while it played and did not charge (NaN without a reading) */
    public static synchronized float wattsAverage() { return wattCount > 0 ? (float) (wattSum / wattCount) : Float.NaN; }

    /** The whole session's 1% low: the frame rate of its slowest 1% of frames (NaN before one) */
    public static synchronized float low1Session() { return GameStats.low1(hist, BUCKET_MS); }

    /** The frame rate over the session, at most count points (the report's graph), oldest first: the worst of each stretch, so dips stay visible */
    public static synchronized float[] fpsHistory(int count) {
        if (n <= count) return Arrays.copyOf(fps, n);
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            int from = (int) ((long) i * n / count), to = (int) ((long) (i + 1) * n / count);
            float min = Float.MAX_VALUE;
            for (int j = from; j < to; j++) if (!Float.isNaN(fps[j]) && fps[j] < min) min = fps[j];
            out[i] = min == Float.MAX_VALUE ? Float.NaN : min;
        }
        return out;
    }

    // ---- The report ----

    private static String appVersion() {
        try { return app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName; } catch (Exception e) { return null; }
    }

    /** The report as text (the share sheet, the evidence for a new game's test build) */
    public static synchronized String text() {
        String settings = settingsNow(), driver = driverNow(), av = appVersion();
        ShaderWatch.Status sw = ShaderWatch.status(app, titleId);
        StringBuilder s = new StringBuilder();
        s.append("Emu Native session report\n");
        s.append("Game: ").append(name).append(" (").append(titleId).append(version != null ? ", " + version : "").append(")\n");
        if (av != null) s.append("App: Emu Native ").append(av).append('\n');
        s.append("Device: ").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL).append(", Android ").append(android.os.Build.VERSION.RELEASE).append('\n');
        if (driver != null) s.append("GPU driver: ").append(driver).append('\n');
        s.append("Played: ").append(GameStats.duration((int) (playedMs() / 60000))).append('\n');
        float f = fpsAverage(), l = low1Session(), w = wattsAverage();
        if (!Float.isNaN(f)) s.append(String.format(Locale.ROOT, "Frame rate: %.1f fps on average, 1%% low %.0f fps%n", f, l));
        double[] pace = pacing();
        if (pace != null) s.append(String.format(Locale.ROOT, "Pacing: %.1f%% even holds, %.1f%% short, %.1f%% long, %.1f shown fps%n", pace[0], pace[1], pace[2], pace[3]));
        s.append("Stutters: ").append(sw.stutters).append('\n');
        if (!Float.isNaN(w)) s.append(String.format(Locale.ROOT, "Power: %.1f W on average, %.1f Wh used%n", w, whUsed()));
        if (socPeak != Integer.MIN_VALUE) s.append("SoC: peak ").append(socPeak).append(" C\n");
        s.append(String.format(Locale.ROOT, "Schema: 2, battery %d%% -> %d%%, charging %.0f%%, thermal max %d, headroom max %s, end %s%n",
                batteryStart, level, playedSamples > 0 ? 100.0 * chargingSamples / playedSamples : 0, thermalMax,
                Float.isNaN(headroomMax) ? "nan" : String.format(Locale.ROOT, "%.2f", headroomMax), endState));
        if (shadowOn()) s.append("Cold adaptativo shadow: ").append(shadowState).append(", would ").append(shadowLever)
                .append(" (").append(shadowReason).append("), changes ").append(shadowChanges).append('\n');
        if (settings != null && !settings.isEmpty()) s.append("Settings: ").append(settings).append('\n');
        s.append("Written: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date())).append('\n');
        return s.toString();
    }

    /** The same as JSON, for tools (adb pull, an issue's digest) */
    public static synchronized String json() {
        String settings = settingsNow(), driver = driverNow(), av = appVersion();
        ShaderWatch.Status sw = ShaderWatch.status(app, titleId);
        StringBuilder s = new StringBuilder("{");
        s.append("\"report\":2,\"schema\":2,\"title_id\":\"").append(esc(titleId)).append("\",\"name\":\"").append(esc(name)).append('"');
        if (version != null) s.append(",\"version\":\"").append(esc(version)).append('"');
        if (av != null) s.append(",\"app\":\"").append(esc(av)).append('"');
        s.append(",\"device\":\"").append(esc(android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL)).append("\",\"android\":\"").append(esc(android.os.Build.VERSION.RELEASE)).append('"');
        if (driver != null) s.append(",\"driver\":\"").append(esc(driver)).append('"');
        s.append(",\"played_s\":").append(playedMs() / 1000);
        s.append(String.format(Locale.ROOT, ",\"fps_avg\":%.2f,\"fps_low1\":%.2f,\"stutters\":%d,\"watts_avg\":%.2f,\"wh_used\":%.2f,\"soc_peak\":%d",
                nz(fpsAverage()), nz(low1Session()), sw.stutters, nz(wattsAverage()), whUsed(), socPeak == Integer.MIN_VALUE ? -1 : socPeak));
        double[] pace = pacing();
        if (pace != null) s.append(String.format(Locale.ROOT, ",\"pacing_even_pct\":%.1f,\"pacing_short_pct\":%.1f,\"pacing_long_pct\":%.1f,\"shown_fps\":%.2f", pace[0], pace[1], pace[2], pace[3]));
        if (settings != null) s.append(",\"settings\":\"").append(esc(settings)).append('"');
        String cfg = configNow();
        if (cfg != null && !cfg.isEmpty()) s.append(",\"config\":").append(cfg).append(",\"config_hash\":\"").append(hash(cfg)).append('"');
        s.append(String.format(Locale.ROOT,
                ",\"frames\":%d,\"battery_start_pct\":%d,\"battery_end_pct\":%d,\"charging_fraction\":%.3f,\"soc_start\":%d,\"soc_end\":%d,\"thermal_start\":%d,\"thermal_max\":%d,\"headroom_start\":%s,\"headroom_max\":%s,\"headroom_mean\":%s,\"end_state\":\"%s\"",
                frameCount, batteryStart, level, playedSamples > 0 ? (double) chargingSamples / playedSamples : 0,
                socStart == dev.peanuts.overlay.SocTemp.NONE ? -1 : socStart, socNow == dev.peanuts.overlay.SocTemp.NONE ? -1 : socNow,
                thermalStart, thermalMax, num(headroomStart), num(headroomMax), num(headroomCount > 0 ? headroomSum / headroomCount : Float.NaN), esc(endState)));
        s.append(String.format(Locale.ROOT, ",\"cold_adaptive_shadow\":{\"enabled\":%s,\"state\":\"%s\",\"would\":\"%s\",\"reason\":\"%s\",\"changes\":%d}",
                shadowOn(), esc(shadowState), esc(shadowLever), esc(shadowReason), shadowChanges));
        s.append(",\"fps\":[");
        float[] h = fpsHistory(120);
        for (int i = 0; i < h.length; i++) s.append(i > 0 ? "," : "").append(Float.isNaN(h[i]) ? "null" : String.format(Locale.ROOT, "%.1f", h[i]));
        s.append("]}");
        return s.toString();
    }

    /** Pacing error from the host (Bridge.pacing): even / short / long as percents of shown frames, and the shown rate; null without readings */
    private static double[] pacing() {
        String[] p = dev.peanuts.Bridge.pacingSafe().trim().split("\\s+");
        if (p.length < 4) return null;
        try {
            double e = Double.parseDouble(p[0]), s = Double.parseDouble(p[1]), l = Double.parseDouble(p[2]), fps = Double.parseDouble(p[3]);
            double n = e + s + l;
            return n > 0 ? new double[]{100 * e / n, 100 * s / n, 100 * l / n, fps} : null;
        } catch (NumberFormatException ex) { return null; }
    }

    private static float nz(float v) { return Float.isNaN(v) ? -1 : v; }
    private static String esc(String v) { return v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " "); }
    private static String num(float v) { return Float.isNaN(v) || Float.isInfinite(v) ? "null" : String.format(Locale.ROOT, "%.3f", v); }
    private static String hash(String v) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.UTF_8));
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < 8; i++) h.append(String.format(Locale.ROOT, "%02x", d[i]));
            return h.toString();
        } catch (Exception e) { return "unknown"; }
    }
    private static boolean configBool(String key) { String c = configNow(); return c != null && c.contains("\"" + key + "\":true"); }
    private static int configInt(String key, int fallback) {
        String c = configNow(); if (c == null) return fallback;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\":(-?\\d+)").matcher(c);
        try { return m.find() ? Integer.parseInt(m.group(1)) : fallback; } catch (RuntimeException e) { return fallback; }
    }

    /** The report's folder: the app's external files, reports/ (adb pull /sdcard/Android/data/<application ID>/files/reports) */
    public static File dir(Context c) { File d = new File(c.getExternalFilesDir(null), "reports"); d.mkdirs(); return d; }

    private static java.util.function.Supplier<String> settings;
    /** What the report names as the settings, asked each time it is written (InGamePeanuts: the frame rate cap, the power profile, the tab's switches) */
    public static void settings(java.util.function.Supplier<String> s) { settings = s; }
    public static String settingsNow() {
        java.util.function.Supplier<String> s = settings;
        if (s == null) return null;
        try { return s.get(); } catch (RuntimeException | UnsatisfiedLinkError e) { return null; }
    }

    private static java.util.function.Supplier<String> config;
    /** Structured config JSON object (InGamePeanuts), canonical key order; Session hashes it for schema 2 */
    public static void config(java.util.function.Supplier<String> c) { config = c; }
    public static String configNow() {
        java.util.function.Supplier<String> c = config;
        if (c == null) return null;
        try { return c.get(); } catch (RuntimeException | UnsatisfiedLinkError e) { return null; }
    }
    private static java.util.function.BooleanSupplier shadowEnabled;
    private static java.util.function.Consumer<String> shadowLogger;
    /** Phase 0 only: whether to log shadow decisions, and where the game log line goes (Native.note) */
    public static void shadow(java.util.function.BooleanSupplier enabled, java.util.function.Consumer<String> logger) { shadowEnabled = enabled; shadowLogger = logger; }
    private static boolean shadowOn() {
        java.util.function.BooleanSupplier e = shadowEnabled;
        try { return e != null && e.getAsBoolean(); } catch (RuntimeException ex) { return false; }
    }
    /** The activity was destroyed normally; a crash leaves the last periodic schema 2 file at end_state=running */
    public static synchronized void finish(String reason) { endState = reason == null || reason.isEmpty() ? "normal" : reason; save(); }

    /** The driver the game runs with: the overlay's DRV row (GameActivity gives it that) */
    public static String driverNow() { return dev.peanuts.overlay.Hud.driverName(); }

    /** Writes the report now: <title ID>-<start>.txt and .json, and latest.json / latest.txt; the text file (null when it could not be written) */
    public static synchronized File save() {
        if (app == null) return null;
        try {
            File d = dir(app);
            if (base == null) base = titleId + "-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(new Date(System.currentTimeMillis() - playedMs()));
            String t = text(), j = json();
            write(new File(d, base + ".txt"), t); write(new File(d, base + ".json"), j);
            write(new File(d, "latest.txt"), t); write(new File(d, "latest.json"), j);
            File byGame = new File(new File(d, "sessions"), titleId); byGame.mkdirs();
            write(new File(byGame, base + ".json"), j);
            write(new File(d, "last-" + titleId + ".json"), j);
            if (!pruned) { pruned = true; prune(d); }
            return new File(d, base + ".txt");
        } catch (IOException | RuntimeException e) {
            android.util.Log.w("peanuts", "session report: " + e);
            return null;
        }
    }

    /** The newest KEEP_REPORTS session files stay (latest.* always) */
    private static void prune(File d) {
        File[] l = d.listFiles(f -> f.isFile() && f.getName().matches("[0-9A-Fa-f]{16}-\\d{8}-\\d{4}\\.(txt|json)"));
        if (l == null || l.length <= KEEP_REPORTS) return;
        Arrays.sort(l, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = KEEP_REPORTS; i < l.length; i++) l[i].delete();
    }

    private static void write(File f, String s) throws IOException {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) throw new IOException("cannot write " + f); }
    }
}
