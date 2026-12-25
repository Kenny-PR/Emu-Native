package dev.peanuts.pack;

import android.app.Activity;
import android.os.SystemClock;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

import dev.peanuts.Bridge;

/**
 * What a pack made by an earlier build of the app gets at a game's start, without a rebuild. One thing now: main.orig.bin, the game's own bytes of the code the
 * rewriter changed ({@link OrigFill}), which packs have only had since 2026-11-14. Without it the runtime reads main's code as rewritten, and a package's
 * direct actions (its load plan) stay off.
 * <p>
 * dev.peanuts.companion.Companion.start calls {@link #atGameStart} from the game screen's onCreate, before the host starts. The order that makes the first start count:
 * the unfinished file (main.orig.bin.part) is made right there, on the caller's thread; the work runs on a thread of its own, so the game starts as always; the
 * host's companion runtime does not start while that file is there and fresh (engine/peanuts/peanuts.c rt_orig_pending), and reads main.orig.bin when it does
 * (rt_orig_load). Work that takes more than a minute, or a pack folder the app cannot write, leaves the first start as it was and the log says so.
 */
public final class PackUpgrade {
    // PREFS: a file of its own. The game's process writes it, and the launcher keeps "peanuts" (its folders and choices) in memory and writes it whole
    private static final String TAG = "peanuts", PREFS = "peanuts_pack", KEY = "origfill_", UPSTREAM = "dev.peanuts.app.";
    private static final AtomicBoolean ran = new AtomicBoolean();

    private PackUpgrade() {}

    /** The game screen was made (its intent names the game, the pack and the title); the host has not started. Once per process */
    public static void atGameStart(Activity game) {
        if (!ran.compareAndSet(false, true)) return;
        String g = game.getIntent().getStringExtra("game"), p = game.getIntent().getStringExtra("pack"), id = game.getIntent().getStringExtra("title_id");
        if (g == null || p == null || id == null) return;
        File pack = new File(p), part = new File(pack, "main" + OrigFill.PART);
        if (new File(pack, "main.orig.bin").isFile()) {   // every pack since 2026-11-14, and every later start of an older one
            part.delete();
            return;
        }
        if (!new File(pack, "main.patched.bin").isFile()) return;   // not a pack: the launcher says so
        boolean held = false;
        if (new File(pack, "main.changed.tsv").isFile()) {
            try { new FileOutputStream(part).close(); held = true; } catch (IOException e) { /* the work below reports the folder */ }
        }
        final boolean waits = held;
        Thread t = new Thread(() -> fill(id, new File(g), pack, part, waits), "peanuts-origfill");
        t.setPriority(Thread.NORM_PRIORITY - 1);
        t.start();
    }

    private static void fill(String id, File game, File pack, File part, boolean waits) {
        long t0 = SystemClock.elapsedRealtime();
        try {
            String[] label = {null};
            OrigFill.Module main = main(game, pack, label);
            long n = OrigFill.fill(pack, "main", main, label[0]);
            long ms = SystemClock.elapsedRealtime() - t0;
            boolean late = Bridge.rtStateSafe() != Bridge.RT_PENDING;
            if (n < 0) Log.i(TAG, "pack " + id + ": main.orig.bin is there");
            else Log.i(TAG, "pack " + id + ": main.orig.bin made from the game's file " + label[0] + " (" + n + " bytes of the code the rewriter changed, " + ms
                    + " ms): the pack was built before the app kept them"
                    + (late ? "; the runtime had started already" + (waits ? " (the work took too long)" : "") + ", so it is used from the next start"
                            : "; the runtime reads it at this start"));
        } catch (IOException | ReflectiveOperationException | RuntimeException | OutOfMemoryError e) {
            part.delete();
            String why = e instanceof OutOfMemoryError ? "the app ran out of memory reading the game's main" : e.getMessage() == null ? e.toString() : e.getMessage();
            Log.w(TAG, "pack " + id + ": main.orig.bin not made: " + why + ". Direct actions stay off until the game is built again");
        }
    }

    /**
     * The game's main of the pack's version, through upstream's own readers (Pack.gameVersion, BuildCheck.mod: a dump folder's file, or a .nup's, read whole and
     * checked against its SHA-256). label[0] gets its name for the log
     */
    private static OrigFill.Module main(File game, File pack, String[] label) throws IOException, ReflectiveOperationException {
        Class<?> packK = Class.forName(UPSTREAM + "Pack");
        Object pk = call(packK, null, "read", new Class<?>[] {File.class}, pack);
        String version = String.valueOf(call(packK, pk, "gameVersion", new Class<?>[] {File.class}, game));
        Object mod = call(Class.forName(UPSTREAM + "BuildCheck"), null, "mod", new Class<?>[] {File.class, String.class, String.class}, game, version, "main");
        label[0] = String.valueOf(get(mod, "label"));
        Object error = get(mod, "error"), file = get(mod, "file"), nup = get(mod, "nup"), node = get(mod, "node");
        if (error != null) throw new IOException(error.toString());
        if (file != null) {
            File f = (File) file;
            if (!f.isFile()) throw new IOException("the game's file is not there (" + f + ")");
            return () -> new BufferedInputStream(new FileInputStream(f), 1 << 16);
        }
        if (nup == null || node == null || Boolean.TRUE.equals(get(node, "dir"))) throw new IOException("the game has no " + label[0] + " (" + game.getName() + ")");
        byte[] all = (byte[]) call(nup.getClass(), nup, "read", new Class<?>[] {node.getClass(), long.class}, node, -1L);
        return () -> new ByteArrayInputStream(all);
    }

    private static Object call(Class<?> k, Object self, String name, Class<?>[] types, Object... args) throws IOException, ReflectiveOperationException {
        Method m = k.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            return m.invoke(self, args);
        } catch (InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof IOException) throw (IOException) c;
            if (c instanceof RuntimeException) throw (RuntimeException) c;
            if (c instanceof Error) throw (Error) c;
            throw new ReflectiveOperationException(name + ": " + c, c);
        }
    }

    private static Object get(Object self, String field) throws ReflectiveOperationException {
        Field f = self.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return f.get(self);
    }
}
