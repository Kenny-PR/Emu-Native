// Descriptor dirty Phase 1 (EMU NATIVE test, DM_DESC_DIRTY, off by default): the pure parts of reusing the previous
// draw's resolved descriptor for a binding that cannot have changed, so stage_writes (vka_draw.c) skips resolving it
// again. Only bindings whose resolution has no side effect and whose identity is fully checked are pure: the shader's
// own c1, the static support buffer (no alpha test, no resolution scale), and a combined/sampled/sampler descriptor
// whose texture/sampler memo entry still validates (vka_tex.c: registration versions, image epoch, mapping stamp, not
// a target of the open pass). Buffers, driver segments, gmem, storage/RW, texel buffers, declared-format and
// cross-format views, nulls, dynamic handle arrays, dry (instanced) writes and non-push sets are never pure: they
// are resolved fresh every draw, in the same order, and push_same still compares every write before pushing.
// Free of Android and Vulkan so dm/host/tests/t_android_descdirty.c can check it.
#ifndef VKA_DESCDIRTY_H
#define VKA_DESCDIRTY_H
#include <stdint.h>
#include <stdio.h>
#include <string.h>

enum { VKDD_NONE = 0, VKDD_C1, VKDD_SUPPORT, VKDD_COMBINED, VKDD_SAMPLED, VKDD_SAMPLER };
enum { VKDD_MAX = 1024 };   // the most stage writes one snapshot holds (a push set past this is resolved fresh)

// One stage write as the walker gave it (vka_bind.h vka_res, plus its stage), and how pure its resolution was
typedef struct {
    uint8_t what, desc, flags, dim, stage, pure;
    uint16_t binding, elem;
    int16_t bank;
    int32_t tid, sid;
    uint64_t addr, size;
} vkdd_tuple;

// The same binding asking for the same thing (pure is the snapshot's verdict, not part of the identity)
static inline int vkdd_tuple_eq(const vkdd_tuple *a, const vkdd_tuple *b) {
    return a->what == b->what && a->desc == b->desc && a->flags == b->flags && a->dim == b->dim && a->stage == b->stage
        && a->binding == b->binding && a->elem == b->elem && a->bank == b->bank && a->tid == b->tid && a->sid == b->sid
        && a->addr == b->addr && a->size == b->size;
}

// Everything outside the tuples that decides how a pure binding resolves: the command buffer and submission slot,
// frame and fence, pipeline layout, each stage's shader (by identity) and walk count and pool use, rasterizer
// discard, the descriptor pools, the sample count, the alpha test, resolution scale, the RT log and texture peek
// (both observe resolutions), a pending texel-buffer GPU write (it reroutes buffer textures) and cross-format
// storage alias overrides. Any difference: no reuse from the snapshot at all.
typedef struct {
    uint64_t cb, layout, frame, fence, sh[8];
    int32_t n[8], pool[8];
    int32_t bp, slot, rast_discard, tex_base, samp_base, tex_first, samp_first, samples, alpha_func;
    uint32_t alpha_ref;
    int32_t rs_on, rtl, peek, tbuf_gw, csa_n, total;
} vkdd_ctx;

static inline int vkdd_ctx_eq(const vkdd_ctx *a, const vkdd_ctx *b) {
    if (a->cb != b->cb || a->layout != b->layout || a->frame != b->frame || a->fence != b->fence) return 0;
    for (int st = 0; st < 8; st++) if (a->sh[st] != b->sh[st] || a->n[st] != b->n[st] || a->pool[st] != b->pool[st]) return 0;
    return a->bp == b->bp && a->slot == b->slot && a->rast_discard == b->rast_discard
        && a->tex_base == b->tex_base && a->samp_base == b->samp_base && a->tex_first == b->tex_first && a->samp_first == b->samp_first
        && a->samples == b->samples && a->alpha_func == b->alpha_func && a->alpha_ref == b->alpha_ref
        && a->rs_on == b->rs_on && a->rtl == b->rtl && a->peek == b->peek && a->tbuf_gw == b->tbuf_gw && a->csa_n == b->csa_n
        && a->total == b->total;
}

// What one write did while the test was on. eligible: a pure snapshot write at the same index with the same tuple
// in a matching context, so reuse was attempted. reused: it also passed its generation/current check and was
// copied. invalid: eligible but the check failed, so it was resolved fresh. excluded: everything else (not pure,
// tuple changed, context mismatch, non-push, dry, past VKDD_MAX), resolved fresh as today.
typedef struct { uint64_t eligible, reused, excluded, invalid, ctx_miss; } vkdd_counters;

enum { VKDD_EXCLUDED = 0, VKDD_REUSED, VKDD_INVALID };
static inline int vkdd_classify(int pure, int tuple_eq, int gen_ok) {
    if (!pure || !tuple_eq) return VKDD_EXCLUDED;
    return gen_ok ? VKDD_REUSED : VKDD_INVALID;
}
static inline void vkdd_count(vkdd_counters *c, int cls) {
    if (cls == VKDD_REUSED) { c->eligible++; c->reused++; }
    else if (cls == VKDD_INVALID) { c->eligible++; c->invalid++; }
    else c->excluded++;
}

// The pace line's part, for the counts since the last line; empty when nothing was examined (the test is off, so
// the pace line is exactly as before)
static inline void vkdd_pace(char *b, size_t n, const vkdd_counters *d) {
    if (!n) return;
    if (!d->eligible && !d->excluded && !d->ctx_miss) { b[0] = 0; return; }
    snprintf(b, n, "desc-dirty eligible %llu reused %llu excluded %llu invalid %llu ctx-miss %llu",
             (unsigned long long)d->eligible, (unsigned long long)d->reused, (unsigned long long)d->excluded,
             (unsigned long long)d->invalid, (unsigned long long)d->ctx_miss);
}
#endif
