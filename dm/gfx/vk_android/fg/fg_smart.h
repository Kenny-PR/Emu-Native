// SPDX-FileCopyrightText: Copyright 2026 Emu Native
// SPDX-License-Identifier: GPL-3.0-or-later

// EmuFlow smart savings (EMU NATIVE test): the decision math for still pause,
// movie pause and autoflow, kept pure so peanuts/tests can compile and check it
// without a GPU. The ideas follow Banana Native 0.3.54's LSFG controls as
// ported by 3decker-NX (DM_LSFG_STILL / DM_LSFG_MOVIE / DM_LSFG_AUTOFLOW,
// GPL-3.0); the thresholds and the EmuFlow adaptation are ours: still is read
// from EmuFlow's own still mask (delayed, no stall), movie from the host's
// dm_movie_playing signal, and autoflow drops EmuFlow one flow tier
// (Quality MAX half -> Cold quarter -> autoflow-low eighth) instead of
// scaling LSFG's flow percentage.
#pragma once

// A frame counts as still when at least this fraction of the still mask's
// blocks barely changed. 99% leaves room for a blinking cursor or a clock;
// a menu with an animated background stays under it and keeps generating.
#define FG_SMART_STILL_FRAC 0.99
// Consecutive still readbacks before generation pauses (the readback lags
// two frames). 12 is about 0.4 s at 30 fps: a BOTW menu whose small motion
// briefly crosses 99% still must not pause generation for a blink (the
// 2026-12-17 phone log flapped still pause 73 times in 4.8 minutes).
#define FG_SMART_STILL_STREAK 12
// Hysteresis on the way out: once paused, resume only when the picture is
// clearly moving again -- below this still fraction for
// FG_SMART_RESUME_STREAK consecutive readbacks. In that same log the median
// resume was at 98.8% still and 50 of 73 resumes were at 98.5% or more:
// resuming on a 0.2% dip is what made menus bounce between 30 and 40 shown
// fps. At 98.8% still, staying paused at a steady 30 is both cheaper and
// smoother than generating again; real movement drops far below 98%.
#define FG_SMART_RESUME_FRAC 0.98
#define FG_SMART_RESUME_STREAK 3
// Autoflow: drop a tier when the frame's total GPU busy time stays above
// this fraction of the game frame period for FG_SMART_BUSY_S seconds, and
// climb back only when it stays below FG_SMART_CALM_FRAC for
// FG_SMART_CALM_S seconds. The wide gap is the hysteresis: a tier change
// rebuilds the chain (one hitch), so it must never flap.
#define FG_SMART_BUSY_FRAC 0.35
#define FG_SMART_BUSY_S 2.0
#define FG_SMART_CALM_FRAC 0.20
#define FG_SMART_CALM_S 10.0

typedef struct {
    int still_streak;    // consecutive still readbacks
    int resume_streak;   // consecutive clearly-moving readbacks while paused
    int still_paused;    // generation paused on a still picture
    int flow_low;        // autoflow dropped EmuFlow one flow tier
    double busy_since;   // when GPU busy first crossed the busy fraction (0 = not busy)
    double calm_since;   // when GPU busy first fell under the calm fraction while low
} fg_smart;

// One delayed still-mask readback: frac is the still fraction of that frame.
// Returns 1 when the pause state changed (entered or left still pause).
static inline int fg_smart_still(fg_smart *s, double frac) {
    if (!s->still_paused) {
        s->resume_streak = 0;
        if (frac >= FG_SMART_STILL_FRAC) {
            if (++s->still_streak >= FG_SMART_STILL_STREAK) { s->still_paused = 1; s->still_streak = 0; return 1; }
        } else s->still_streak = 0;
    } else if (frac < FG_SMART_RESUME_FRAC) {
        if (++s->resume_streak >= FG_SMART_RESUME_STREAK) { s->still_paused = 0; s->resume_streak = 0; s->still_streak = 0; return 1; }
    } else s->resume_streak = 0;   // still enough (or a small menu motion): stay paused, no flapping
    return 0;
}

// One autoflow sample: gpu_frac is total GPU busy / game frame period
// (negative = no measurement yet), now is monotonic seconds. Returns 1 when
// the flow tier changed (the caller rebuilds the chain at the new tier).
static inline int fg_smart_autoflow(fg_smart *s, double gpu_frac, double now) {
    if (gpu_frac < 0) return 0;
    if (!s->flow_low) {
        if (gpu_frac > FG_SMART_BUSY_FRAC) {
            if (!s->busy_since) s->busy_since = now;
            else if (now - s->busy_since >= FG_SMART_BUSY_S) { s->flow_low = 1; s->busy_since = 0; s->calm_since = 0; return 1; }
        } else s->busy_since = 0;
    } else {
        if (gpu_frac < FG_SMART_CALM_FRAC) {
            if (!s->calm_since) s->calm_since = now;
            else if (now - s->calm_since >= FG_SMART_CALM_S) { s->flow_low = 0; s->calm_since = 0; s->busy_since = 0; return 1; }
        } else s->calm_since = 0;
    }
    return 0;
}

// The chain tier to build: the player's Quality MAX choice, dropped one
// tier while autoflow says the GPU is busy (1 half -> 0 quarter -> 2 eighth).
static inline int fg_smart_tier(int quality_max, int flow_low) {
    return flow_low ? (quality_max ? 0 : 2) : (quality_max ? 1 : 0);
}
