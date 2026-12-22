// EMU NATIVE descriptor dirty Phase 1 test (dm/gfx/vk_android/vka_descdirty.h; vka_draw.c stage_writes/bind_sets):
// tuple identity, context invalidation, pure/excluded/invalid classification, counters and the pace line's part.
#include <assert.h>
#include <stdio.h>
#include <string.h>
#include "../../gfx/vk_android/vka_descdirty.h"

static vkdd_tuple tup(void) {
    return (vkdd_tuple){6, 1, 0, 1, 1, VKDD_COMBINED, 40, 0, 0, 123, 45, 0, 0};   // what, desc, flags, dim, stage, pure, binding, elem, bank, tid, sid, addr, size
}
static vkdd_ctx ctx(void) {
    vkdd_ctx c; memset(&c, 0, sizeof c);
    c.cb = 11; c.layout = 22; c.frame = 33; c.fence = 44; c.sh[0] = 55; c.sh[1] = 66;
    c.n[0] = 3; c.n[1] = 8; c.total = 11; c.tex_base = 256; c.alpha_func = 7; c.alpha_ref = 0x3f000000u;
    return c;
}

int main(void) {
    // The same tuple is the same binding, whatever pure verdict the snapshot recorded
    vkdd_tuple a = tup(), b = tup(); b.pure = VKDD_NONE;
    assert(vkdd_tuple_eq(&a, &b));
    // Every identity field matters: a different texture, sampler, shape, binding, element, stage or flags is another binding
    b = tup(); b.tid++; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.sid++; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.dim ^= 0x20; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.binding++; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.elem++; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.stage = 0; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.flags = 1; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.what = 0; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.desc = 2; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.addr = 4096; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.size = 256; assert(!vkdd_tuple_eq(&a, &b));
    b = tup(); b.bank = 2; assert(!vkdd_tuple_eq(&a, &b));

    // The same context reuses; any difference invalidates the whole snapshot
    vkdd_ctx x = ctx(), y = ctx();
    assert(vkdd_ctx_eq(&x, &y));
    y = ctx(); y.cb++; assert(!vkdd_ctx_eq(&x, &y));            // another command buffer / part
    y = ctx(); y.layout++; assert(!vkdd_ctx_eq(&x, &y));        // another pipeline layout
    y = ctx(); y.frame++; assert(!vkdd_ctx_eq(&x, &y));         // another frame
    y = ctx(); y.fence++; assert(!vkdd_ctx_eq(&x, &y));         // another submission
    y = ctx(); y.sh[1]++; assert(!vkdd_ctx_eq(&x, &y));         // another fragment shader
    y = ctx(); y.n[1]++; y.total++; assert(!vkdd_ctx_eq(&x, &y));   // another write count
    y = ctx(); y.pool[1] = 1; assert(!vkdd_ctx_eq(&x, &y));     // pool reads appeared
    y = ctx(); y.rast_discard = 1; assert(!vkdd_ctx_eq(&x, &y));
    y = ctx(); y.tex_base = 0; assert(!vkdd_ctx_eq(&x, &y));    // another descriptor pool
    y = ctx(); y.alpha_ref++; assert(!vkdd_ctx_eq(&x, &y));     // the alpha test's reference moved
    y = ctx(); y.rs_on = 1; assert(!vkdd_ctx_eq(&x, &y));       // resolution scale came on (support buffer)
    y = ctx(); y.rtl = 1; assert(!vkdd_ctx_eq(&x, &y));         // the RT log observes resolutions
    y = ctx(); y.peek = 1; assert(!vkdd_ctx_eq(&x, &y));
    y = ctx(); y.tbuf_gw = 1; assert(!vkdd_ctx_eq(&x, &y));     // a texel-buffer GPU write reroutes buffer textures
    y = ctx(); y.csa_n = 1; assert(!vkdd_ctx_eq(&x, &y));
    y = ctx(); y.bp = 1; assert(!vkdd_ctx_eq(&x, &y));          // compute is its own snapshot
    y = ctx(); y.slot++; assert(!vkdd_ctx_eq(&x, &y));

    // Classification: only a pure snapshot write with the same tuple is eligible; its generation check decides
    assert(vkdd_classify(VKDD_COMBINED, 1, 1) == VKDD_REUSED);
    assert(vkdd_classify(VKDD_C1, 1, 1) == VKDD_REUSED);
    assert(vkdd_classify(VKDD_SUPPORT, 1, 0) == VKDD_INVALID);
    assert(vkdd_classify(VKDD_SAMPLED, 1, 0) == VKDD_INVALID);
    assert(vkdd_classify(VKDD_NONE, 1, 1) == VKDD_EXCLUDED);    // buffers, driver segments, storage, nulls: never pure
    assert(vkdd_classify(VKDD_SAMPLER, 0, 1) == VKDD_EXCLUDED); // the tuple changed

    // Counters: eligible is reused + invalid; excluded counts the rest
    vkdd_counters c = {0, 0, 0, 0, 0};
    vkdd_count(&c, VKDD_REUSED); vkdd_count(&c, VKDD_REUSED); vkdd_count(&c, VKDD_INVALID);
    vkdd_count(&c, VKDD_EXCLUDED); vkdd_count(&c, VKDD_EXCLUDED); vkdd_count(&c, VKDD_EXCLUDED);
    assert(c.eligible == 3 && c.reused == 2 && c.invalid == 1 && c.excluded == 3);

    // The pace line's part, and silence while nothing was examined (the test off)
    char buf[160];
    vkdd_pace(buf, sizeof buf, &c);
    assert(!strcmp(buf, "desc-dirty eligible 3 reused 2 excluded 3 invalid 1 ctx-miss 0"));
    vkdd_counters z = {0, 0, 0, 0, 0};
    vkdd_pace(buf, sizeof buf, &z);
    assert(buf[0] == 0);
    printf("ok\n");
    return 0;
}
