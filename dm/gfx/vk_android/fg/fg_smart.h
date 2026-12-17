// SPDX-FileCopyrightText: Copyright 2026 Emu Native
// SPDX-License-Identifier: GPL-3.0-or-later

// EmuFlow smart savings (EMU NATIVE test): the decision math for still pause
// (movie pause is the host signal in vka_framegen.c), kept pure so
// peanuts/tests can compile and check it without a GPU. The ideas follow
// Banana Native 0.3.54's LSFG controls as ported by 3decker-NX
// (DM_LSFG_STILL / DM_LSFG_MOVIE, GPL-3.0); the thresholds and the EmuFlow
// adaptation are ours: still is read from EmuFlow's own still mask (delayed,
// no stall), movie from the host's dm_movie_playing signal. Autoflow was
// removed 2026-12-17: dropping a flow tier at 35% GPU busy cost smoothness
// in normal BOTW gameplay, and the player's tier is now never touched.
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

typedef struct {
    int still_streak;    // consecutive still readbacks
    int resume_streak;   // consecutive clearly-moving readbacks while paused
    int still_paused;    // generation paused on a still picture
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

