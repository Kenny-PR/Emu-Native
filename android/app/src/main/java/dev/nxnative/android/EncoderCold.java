package dev.nxnative.android;

import android.content.Context;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Encoder cold (Settings > Graphics > Performance, global only, EMU NATIVE test): the command encoder
 * thread (dm/gfx/vk_android/vka_enc.c, vk-enc) sleeps on its futex at once when it catches up with the
 * replay thread, instead of waiting awake on WFE for up to 200 us each time. Waiting awake counts as
 * busy CPU, keeps its core out of idle and looks busy to the frequency governor, so this tests whether
 * sleeping at once runs cooler. The replay thread keeps its 200 us wait (its wait is on the frame's
 * critical path). Off by default and exactly as before (both waits 200 us), for comparing in one build.
 * GameActivity writes DM_VK_ENC_SPIN=200 and DM_VK_ENC_SPIN_CONS=0/200 at the start (env.txt wins);
 * the switch also sends DM_VK_ENC_SPIN_CONS live to a running game through ctl.txt, as the Upscaler
 * does, and the host reads it from the next submission.
 */
final class EncoderCold {
    private EncoderCold() {}

    static boolean on(Context c) { return Prefs.of(c).getBoolean("encoder_cold", false); }

    static void set(Context c, boolean on) {
        Prefs.of(c).edit().putBoolean("encoder_cold", on).commit();
        File ext = c.getExternalFilesDir(null);   // GameActivity's DM_CTL: <app files>/ctl.txt (only the running game reads it)
        if (ext == null) return;
        try (FileWriter w = new FileWriter(new File(ext, "ctl.txt"), true)) {
            w.write("env DM_VK_ENC_SPIN_CONS=" + (on ? 0 : 200) + "\n");
        } catch (IOException e) { Native.note("[RED] encoder cold: the setting could not be sent to the game (" + e.getMessage() + "); it applies at the next start"); }
    }
}
