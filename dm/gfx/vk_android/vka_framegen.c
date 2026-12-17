// Frame generation in the present (Lossless Scaling's LSFG, ported from Eden in dm/gfx/vk_android/lsfg, GPL-3.0-or-later): the present thread hands each game frame here
// before it presents it (vka_fg_frame, one call in vka_present.c present_main). The frame's picture (the window texture's crop) is copied into the chain's input, the shared
// passes run, and the generated frames between the previous game frame and this one are written to images of their own, which the present shows before the game frame,
// each held for an equal share of the game's measured frame interval (display timing). The work is one command buffer per game frame on the replay's queue: it waits for the
// frame's own timeline value as the present does, and the presents after it read the outputs in queue order behind a full barrier. Off by default; the user's own
// Lossless.dll (the launcher finds it and passes DM_LSFG_DLL) is read once. Without NX_LSFG (a build without the GPL folder) every call reports "not in this build".
// The own chain (dm/gfx/vk_android/fg, DM_FG_OWN=1) replaces the LSFG chain with our own shaders and no DLL: stage 3 runs the luma pyramid, the motion search,
// the still mask, and the warp, and generates frames between the previous and the current game frame, paced like LSFG's.
// The engine is picked by DM_FG_OWN=1 at launch or by the launcher's setting while the game runs (nxhost_framegen_engine_set); vka_fg_frame reads it every frame and
// rebuilds the chain on the next frame when it changes, so the switch is live.
// Settings: DM_LSFG=1, DM_LSFG_MULT=2..4, DM_LSFG_TARGET=0|fps, DM_LSFG_FLOW=0 (auto: the optical flow at the game's own resolution) or 25..100 (%), changed while running by
// nxhost_framegen_set (the launcher's in-game settings)
#if defined(__ANDROID__)
#include "vka.h"
#include "vk_android.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <math.h>
#ifdef NX_LSFG
#include "lsfg/lsfg.h"
#include "fg/fg_chain.h"
#include "fg/fg_smart.h"   // EMU NATIVE: smart savings decision math (still/movie/autoflow)
#include "vka_fg_pace.h"   // PEANUTS(upstream-candidate): closed-loop pacing math
#endif

static _Atomic int g_on = -1, g_mult = 2, g_target, g_flow = 75, g_state;   // g_state: 0 off, 1 generating, 2 on and not generating, -1 unavailable
static _Atomic int g_own = 0;   // DM_FG_OWN=1: the own chain (fg/) instead of LSFG
static _Atomic int g_quality = 0;   // EMU NATIVE: DM_FG_QUALITY=1, EmuFlow Quality MAX (half-res flow, exhaustive + refine + median + subpixel); 0 Cold, the default
static _Atomic int g_smart = 1;   // EMU NATIVE: DM_FG_SMART=1, smart savings (still pause, movie pause, autoflow tier drop); on by default in this test, the in-game switch turns it off for the A/B
static char g_reason[256] = "off";
static pthread_mutex_t g_rmu = PTHREAD_MUTEX_INITIALIZER;
static void reason(const char *fmt, const char *a) { pthread_mutex_lock(&g_rmu); snprintf(g_reason, sizeof g_reason, fmt, a); pthread_mutex_unlock(&g_rmu); }

static void settings_init(void) {
    int exp = -1;
    if (atomic_load(&g_on) != -1) return;
    const char *e;
    if ((e = getenv("DM_LSFG_MULT"))) atomic_store(&g_mult, atoi(e));
    if ((e = getenv("DM_LSFG_TARGET"))) atomic_store(&g_target, atoi(e));
    if ((e = getenv("DM_LSFG_FLOW"))) atomic_store(&g_flow, atoi(e));
    if ((e = getenv("DM_FG_OWN"))) atomic_store(&g_own, atoi(e) ? 1 : 0);   // the own chain instead of LSFG
    if ((e = getenv("DM_FG_QUALITY"))) atomic_store(&g_quality, atoi(e) ? 1 : 0);   // EMU NATIVE: EmuFlow Quality at the start (the in-game switch changes it live)
    if ((e = getenv("DM_FG_SMART"))) atomic_store(&g_smart, atoi(e) ? 1 : 0);   // EMU NATIVE: smart savings at the start (the in-game switch changes it live)
    e = getenv("DM_LSFG");
    atomic_compare_exchange_strong(&g_on, &exp, e && atoi(e) ? 1 : 0);
}

// PEANUTS: let window display policy observe initialized requested FG state independently of rendering warm-up.
int nxhost_framegen_enabled(void) { settings_init(); return atomic_load(&g_on) > 0; }

void nxhost_framegen_set(int on, int multiplier, int target_rate, int flow_pct) {
    atomic_store(&g_mult, multiplier < 2 ? 2 : multiplier > 4 ? 4 : multiplier);
    atomic_store(&g_target, target_rate < 0 ? 0 : target_rate);
    atomic_store(&g_flow, flow_pct <= 0 ? 0 : flow_pct < 25 ? 25 : flow_pct > 100 ? 100 : flow_pct);
    atomic_store(&g_on, on ? 1 : 0);
    VLOG("frame generation: %s, x%d, target %d fps, flow %d%%", on ? "on" : "off", atomic_load(&g_mult), atomic_load(&g_target), atomic_load(&g_flow));
}

// The chain to use: 1 the own chain, 0 LSFG. vka_fg_frame reads g_own every frame, so the switch takes effect on the next frame (the rebuild below tears the old chain
// down and makes the new one); it also applies while frame generation is off, for the next time it is turned on.
void nxhost_framegen_engine_set(int own) {
    atomic_store(&g_own, own ? 1 : 0);
    VLOG("frame generation: engine %s", own ? "own" : "LSFG");
}

int nxhost_framegen_engine(void) { settings_init(); return atomic_load(&g_own); }

// EMU NATIVE: EmuFlow Quality MAX, the in-game menu's switch. The Quality
// chain's luma pyramid is half resolution (Cold's is quarter), so the size is
// baked into the chain's images: vka_fg_frame reads g_quality every frame and
// rebuilds the own chain on the next frame when it changes (one hitch in the
// menu, generation warms up again); LSFG ignores it
void nxhost_framegen_quality_set(int quality) {
    atomic_store(&g_quality, quality ? 1 : 0);
    VLOG("frame generation: EmuFlow %s", quality ? "Quality MAX (half-res flow, exhaustive + refine + median + subpixel)" : "Cold");
}

// EMU NATIVE: smart savings, the in-game menu's switch. Live: vka_fg_frame
// reads g_smart every frame; turning it off leaves any pause and restores the
// player's flow tier on the next frame (one chain rebuild if autoflow had
// dropped it). LSFG ignores it, like Quality MAX
void nxhost_framegen_smart_set(int smart) {
    atomic_store(&g_smart, smart ? 1 : 0);
    VLOG("frame generation: EmuFlow smart savings %s (still pause, movie pause, autoflow)", smart ? "on" : "off");
}

int nxhost_framegen_status(char *buf, int n) {
    settings_init();
    int st = atomic_load(&g_state);
    if (buf && n > 0) { pthread_mutex_lock(&g_rmu); snprintf(buf, (size_t)n, "%s", g_reason); pthread_mutex_unlock(&g_rmu); }
    return st;
}

#ifndef NX_LSFG
int vka_fg_frame(uint64_t serial, const int *crop, double period, uint64_t fence, int format,
                 double acq_s, double game_wait_s, vka_img **gen, double *hold, double *out_period) {   // PEANUTS(upstream-candidate)
    (void)serial; (void)crop; (void)period; (void)fence; (void)format; (void)acq_s; (void)game_wait_s; (void)gen;
    settings_init(); *hold = 0; *out_period = 0;
    if (atomic_load(&g_on) > 0) { atomic_store(&g_state, -1); reason("%s", "not in this build (built without NX_LSFG)"); vka_fps_fg(-1, 1); }
    return 0;
}
#else
enum { NFG = 3 };
static struct {
    int state;                         // 0 not tried, 1 ready (modules loaded), -1 unavailable
    lsfg_modules mods;
    lsfg_chain *chain; fg_chain *own; VkExtent2D ext; int flow; int quality;   // EMU NATIVE: the own chain's Quality MAX state, for the rebuild check
    vka_img *out[LSFG_MAX_GENERATIONS]; VkImageView out_view[LSFG_MAX_GENERATIONS];
    VkCommandPool pool; struct { VkCommandBuffer cb; VkFence fence; vka_img *held; int submitted; } fr[NFG]; unsigned fi;
    lsfg_pacer pacer; uint64_t count; uint32_t warm_streak; size_t prev_ng;   // PEANUTS(upstream-candidate): prev_ng
    uint32_t idle_streak; int shared_idle;   // EMU NATIVE: consecutive ng=0 frames, and the own chain's shared passes are being skipped (below)
    fg_smart smart; int movie_paused; int smart_resume;   // EMU NATIVE smart savings: still/autoflow state (fg_smart.h), the movie pause, and one full-shared resume frame after a pause
    struct { VkBuffer buf; VkDeviceMemory mem; uint8_t *map; size_t size; int pending; } still_rb[NFG];   // the still mask's delayed readback, one host buffer per submission slot
    uint64_t smart_still_frames, smart_movie_frames; int smart_tier_changes, smart_still_pauses; double smart_log_at, smart_still_max, smart_still_last; uint64_t smart_still_readbacks;   // counters + still diagnostic for the periodic smart savings log line
    double out_period, longer_since;   // the output period the window's frame rate is set for, and since when a longer one is wanted
} F;

static double mono_s(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec + t.tv_nsec / 1e9; }
static void unavailable(const char *why, const char *a) { F.state = -1; reason(why, a); atomic_store(&g_state, -1); VRED("frame generation unavailable: %s", g_reason); }

// The device must have what the shaders use (Float16, StorageImageExtendedFormats, StorageImageWriteWithoutFormat), null descriptors, and storage images of the chain's formats
static int device_ok(void) {
    VkPhysicalDeviceVulkan12Features f12 = {VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_2_FEATURES};
    VkPhysicalDeviceFeatures2 f2 = {VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_FEATURES_2, .pNext = &f12};
    vk.vkGetPhysicalDeviceFeatures2(V.pd, &f2);
    const char *miss = !f12.shaderFloat16 ? "shaderFloat16" : !f2.features.shaderStorageImageExtendedFormats ? "shaderStorageImageExtendedFormats"
                     : !f2.features.shaderStorageImageWriteWithoutFormat ? "shaderStorageImageWriteWithoutFormat" : !V.null_desc ? "null descriptors (robustness2)" : NULL;
    VkFormat fmts[3] = {VK_FORMAT_R8G8B8A8_UNORM, VK_FORMAT_R8_UNORM, VK_FORMAT_R16G16B16A16_SFLOAT};
    for (int i = 0; i < 3 && !miss; i++) {
        VkFormatProperties fp; vk.vkGetPhysicalDeviceFormatProperties(V.pd, fmts[i], &fp);
        if (!(fp.optimalTilingFeatures & VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT) || !(fp.optimalTilingFeatures & VK_FORMAT_FEATURE_SAMPLED_IMAGE_FILTER_LINEAR_BIT)) miss = "storage images of R8, RGBA8 or RGBA16F";
    }
    if (miss) { unavailable("the GPU lacks %s", miss); return 0; }
    return 1;
}

static int load(void) {
    int own = atomic_load(&g_own) > 0;
    if (F.state > 0 && (own || F.mods.n > 0)) return 1;   // ready for the selected engine
    if (F.state < 0 && !own) return 0;                    // LSFG unavailable, already reported
    if (!F.state && !device_ok()) return 0;               // first try: the device must have what the shaders use
    if (own) {   // the own chain needs no DLL: only the device check above
        if (!F.state) VLOG("frame generation: own chain (stage 3: generating frames)");
        F.state = 1;
        return 1;
    }
    if (F.mods.n > 0) { F.state = 1; return 1; }   // the DLL is already loaded (the engine was switched back to LSFG)
    const char *path = getenv("DM_LSFG_DLL");
    if (!path || !*path) { unavailable("%s", "no Lossless.dll (the launcher looks in Documents/Emulation/bios, Switch2 and the app's files; or pick it in the launcher)"); return 0; }
    uint64_t t0 = now_ns();
    int r = lsfg_dll_load(path, &F.mods);
    if (r) { char b[200]; snprintf(b, sizeof b, "%s: %s", path, lsfg_status_name(r)); unavailable("%s", b); return 0; }
    VLOG("frame generation: %d shaders from %s (%.1f ms)", F.mods.n, path, (now_ns() - t0) / 1e6);
    F.state = 1;
    return 1;
}

static void teardown(void) {
    if (!F.chain && !F.own && !F.out[0]) return;
    vka_queue_idle();   // (a CPU wait: a gate holding the queue opens, vka_dev.c)
    for (int i = 0; i < NFG; i++) if (F.fr[i].held) { vka_tex_drop(F.fr[i].held); F.fr[i].held = NULL; }
    lsfg_chain_free(F.chain); F.chain = NULL;
    fg_chain_free(F.own); F.own = NULL;
    for (int i = 0; i < LSFG_MAX_GENERATIONS; i++) {
        if (F.out_view[i]) vk.vkDestroyImageView(V.dev, F.out_view[i], NULL);
        F.out_view[i] = VK_NULL_HANDLE;
        if (F.out[i]) vka_tex_drop(F.out[i]);   // the last reference: destroyed by vka_tex.c (with the views the present made of it)
        F.out[i] = NULL;
    }
    lsfg_pacer_reset(&F.pacer); F.count = 0; F.warm_streak = 0; F.prev_ng = 0; F.out_period = 0; F.longer_since = 0;   // PEANUTS(upstream-candidate)
    F.idle_streak = 0; F.shared_idle = 0; F.quality = 0;   // EMU NATIVE (smart state survives a rebuild: autoflow's tier is why it rebuilt)
    for (int i = 0; i < NFG; i++) {   // EMU NATIVE: the still readback buffers are sized to the old chain's mask
        if (F.still_rb[i].buf) vk.vkDestroyBuffer(V.dev, F.still_rb[i].buf, NULL);
        if (F.still_rb[i].mem) vk.vkFreeMemory(V.dev, F.still_rb[i].mem, NULL);
        F.still_rb[i] = (typeof(F.still_rb[i])){0};
    }
    for (int i = 0; i < NFG; i++) vka_gp_fg_collect(i);   // EMU NATIVE: the queue is idle above, so a pending profile can be read
}

// An output as a vka_img, so the present shows it as it shows the window texture (blit or the rotated copy) and keeps it alive while it reads it
static vka_img *out_new(VkExtent2D e, int i, VkImageView *view) {
    vka_img *im = calloc(1, sizeof *im);
    if (!im) return NULL;
    im->serial = 0xF6000000ull + (uint64_t)i; im->refs = 1; im->inited = 1; im->gpu_owned = 1;
    im->f = (vka_fmt){VK_FORMAT_R8G8B8A8_UNORM, VK_FORMAT_R8G8B8A8_UNORM, 0, 0, 4, 1, 1};
    im->d.target = NVN_TEXTURE_TARGET_2D; im->d.width = e.width; im->d.height = e.height;
    im->usage = VK_IMAGE_USAGE_STORAGE_BIT | VK_IMAGE_USAGE_SAMPLED_BIT | VK_IMAGE_USAGE_TRANSFER_SRC_BIT | VK_IMAGE_USAGE_TRANSFER_DST_BIT;
    im->aspect = VK_IMAGE_ASPECT_COLOR_BIT; im->w = e.width; im->h = e.height; im->depth = im->layers = im->levels = im->samples = 1;
    VkImageCreateInfo ci = {VK_STRUCTURE_TYPE_IMAGE_CREATE_INFO, .imageType = VK_IMAGE_TYPE_2D, .format = im->f.vk, .extent = {e.width, e.height, 1}, .mipLevels = 1, .arrayLayers = 1,
        .samples = VK_SAMPLE_COUNT_1_BIT, .tiling = VK_IMAGE_TILING_OPTIMAL, .usage = im->usage};
    VkResult r = vk.vkCreateImage(V.dev, &ci, NULL, &im->img);
    VkMemoryRequirements mr = {0}; if (!r) vk.vkGetImageMemoryRequirements(V.dev, im->img, &mr);
    VkMemoryAllocateInfo ai = {VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO, .allocationSize = mr.size, .memoryTypeIndex = vka_mem_type(mr.memoryTypeBits, VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT, 0)};
    if (!r && ai.memoryTypeIndex == UINT32_MAX) r = VK_ERROR_OUT_OF_DEVICE_MEMORY;
    if (!r) r = vk.vkAllocateMemory(V.dev, &ai, NULL, &im->m.dm);   // its own allocation (vka_imem with no block; size 0: not in the image memory stats)
    if (!r) r = vk.vkBindImageMemory(V.dev, im->img, im->m.dm, 0);
    VkImageViewCreateInfo vi = {VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO, .image = im->img, .viewType = VK_IMAGE_VIEW_TYPE_2D, .format = im->f.vk, .subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1}};
    if (!r) r = vk.vkCreateImageView(V.dev, &vi, NULL, view);
    if (r) { VRED("frame generation: output image %ux%u: %d", e.width, e.height, r); vka_tex_drop(im); return NULL; }
    return im;
}

static VkFormat raw_unorm_twin(VkFormat f) {   // as vka_present.c's
    switch (f) {
    case VK_FORMAT_R8G8B8A8_SRGB: return VK_FORMAT_R8G8B8A8_UNORM;
    case VK_FORMAT_B8G8R8A8_SRGB: return VK_FORMAT_B8G8R8A8_UNORM;
    case VK_FORMAT_A8B8G8R8_SRGB_PACK32: return VK_FORMAT_A8B8G8R8_UNORM_PACK32;
    default: return f;
    }
}
// The window texture's own format when it shares an image of another format (vka_tex.c same_shape; vka_present.c present_fmt presents it through a view in that format),
// else VK_FORMAT_UNDEFINED. Fire Emblem Fortune's Weave's RGBA8 window textures can lie over its A2B10G10R10 target's image when that image is still alive at their first
// use: a blit reads the image's format, the chain got the RGBA8 bits as 10:10:10:2, and every generated frame was blue/violet noise while the game's own frames were clean.
static VkFormat own_fmt(const vka_img *im, int format) {
    VkFormat own = raw_unorm_twin(im->f.vk); vka_fmt wf;
    if (!format || !vka_fmt_of(format, &wf)) return VK_FORMAT_UNDEFINED;
    VkFormat w = raw_unorm_twin(wf.vk);
    if (w == own || !(vkfl_has(&im->fl, im->f.vk, w) || vkfl_has(&im->fl, im->f.vk, wf.vk))) return VK_FORMAT_UNDEFINED;
    return w;
}

static int rebuild_now(VkExtent2D e, int flow);
// On the present thread, which the game's thread waits for: the gates' time stands still meanwhile (vka_gate_host_stall), or a GPU wait for the game's next signal
// ran out during the chain's 327 ms and banned its event for the rest of the run
static int rebuild(VkExtent2D e, int flow) { vka_gate_host_stall(1); int ok = rebuild_now(e, flow); vka_gate_host_stall(0); return ok; }
static int rebuild_now(VkExtent2D e, int flow) {
    teardown();
    if (atomic_load(&g_own) > 0) {   // the own chain writes its generated frames into F.out, like LSFG
        VkImage imgs[LSFG_MAX_GENERATIONS];
        for (int i = 0; i < LSFG_MAX_GENERATIONS; i++) { if (!(F.out[i] = out_new(e, i, &F.out_view[i]))) { teardown(); return 0; } imgs[i] = F.out[i]->img; }
        uint64_t t0 = now_ns();
        int quality = fg_smart_tier(atomic_load(&g_quality) > 0, atomic_load(&g_smart) > 0 && F.smart.flow_low);   // EMU NATIVE: the player's tier, dropped one by autoflow while the GPU is busy
        F.own = fg_chain_new(e, imgs, F.out_view, quality);
        if (!F.own) { teardown(); return 0; }
        F.ext = e; F.flow = flow; F.quality = quality;
        VLOG("frame generation: own chain for %ux%u (%s) made in %.1f ms", e.width, e.height, quality == 1 ? "Quality MAX" : quality == 2 ? "autoflow low" : "Cold", (now_ns() - t0) / 1e6);
        return 1;
    }
    VkImage imgs[LSFG_MAX_GENERATIONS];
    for (int i = 0; i < LSFG_MAX_GENERATIONS; i++) { if (!(F.out[i] = out_new(e, i, &F.out_view[i]))) { teardown(); return 0; } imgs[i] = F.out[i]->img; }
    uint64_t t0 = now_ns();
    F.chain = lsfg_chain_new(&F.mods, e, flow ? flow / 100.0f : 1.0f, imgs, F.out_view);
    if (!F.chain) { teardown(); return 0; }
    F.ext = e; F.flow = flow;
    VLOG("frame generation: chain for %ux%u made in %.1f ms", e.width, e.height, (now_ns() - t0) / 1e6);
    return 1;
}

// DM_LSFG_DUMP=<n> (live; set it again to another value to dump again): the next n game frames that generate write their chain's images and their generated frames as
// PNGs into the DM_CTL folder (lsfg-<count>-<name>.png), after the frame generation's submission is done; the present waits for it (a diagnostic: the frame hitches).
// With the own chain, which generates only once warm, it dumps the next n frames' chain images (inputs, luma, motion, still) and their generated frames.
// RGBA8 as it is, R8 as grey, RGBA16F (motion) channel by channel as grey around 128 scaled to the largest magnitude, logged
static float half_f(uint16_t h) {
    uint32_t s = h >> 15, e = h >> 10 & 31, m = h & 1023; float v = e == 0 ? m / 16777216.0f : e == 31 ? 65504.0f : (1.0f + m / 1024.0f) * (float)(1u << e) / 32768.0f;
    return s ? -v : v;
}
static void fg_dump(unsigned k, uint64_t count, size_t ng) {
    lsfg_dbg_img im[16]; int n;
    if (F.own) {   // the own chain's images (fg_dbg_img has the same layout): inputs, luma, motion, still
        fg_dbg_img fim[15]; int fn = fg_chain_debug_images(F.own, fim, 15);
        n = 0; for (int i = 0; i < fn && n < 16; i++) im[n++] = (lsfg_dbg_img){fim[i].img, fim[i].ext, fim[i].fmt, fim[i].name};
    } else n = lsfg_chain_debug_images(F.chain, im, 12);
    for (size_t g = 0; g < ng && n < 16; g++) { static const char *gn[3] = {"gen0", "gen1", "gen2"}; im[n++] = (lsfg_dbg_img){F.out[g]->img, F.ext, VK_FORMAT_R8G8B8A8_UNORM, gn[g]}; }
    VkDeviceSize off[16], tot = 0;
    for (int i = 0; i < n; i++) { int bpp = im[i].fmt == VK_FORMAT_R8_UNORM ? 1 : im[i].fmt == VK_FORMAT_R16G16B16A16_SFLOAT ? 8 : 4; off[i] = tot; tot += ((VkDeviceSize)im[i].ext.width * im[i].ext.height * bpp + 255) & ~(VkDeviceSize)255; }
    vk.vkWaitForFences(V.dev, 1, &F.fr[k].fence, VK_TRUE, 2000000000ull);
    VkBuffer buf = VK_NULL_HANDLE; VkDeviceMemory mem = VK_NULL_HANDLE; void *map = NULL; VkCommandBuffer cb = VK_NULL_HANDLE; VkFence fe = VK_NULL_HANDLE;
    VkBufferCreateInfo bi = {VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO, .size = tot, .usage = VK_BUFFER_USAGE_TRANSFER_DST_BIT};
    VkResult r = vk.vkCreateBuffer(V.dev, &bi, NULL, &buf);
    VkMemoryRequirements mr = {0}; if (!r) vk.vkGetBufferMemoryRequirements(V.dev, buf, &mr);
    uint32_t t = vka_mem_type(mr.memoryTypeBits, VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT, 0);
    VkMemoryAllocateInfo ai = {VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO, .allocationSize = mr.size, .memoryTypeIndex = t};
    if (!r && t == UINT32_MAX) r = VK_ERROR_OUT_OF_DEVICE_MEMORY;
    if (!r) r = vk.vkAllocateMemory(V.dev, &ai, NULL, &mem);
    if (!r) r = vk.vkBindBufferMemory(V.dev, buf, mem, 0);
    if (!r) r = vk.vkMapMemory(V.dev, mem, 0, VK_WHOLE_SIZE, 0, &map);
    static VkCommandBuffer dcb;   // (one for every dump, from the frame generation's pool: the table has no vkFreeCommandBuffers)
    VkCommandBufferAllocateInfo ca = {VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO, .commandPool = F.pool, .level = VK_COMMAND_BUFFER_LEVEL_PRIMARY, .commandBufferCount = 1};
    if (!r && !dcb) r = vk.vkAllocateCommandBuffers(V.dev, &ca, &dcb);
    cb = dcb; if (!r) vk.vkResetCommandBuffer(cb, 0);
    VkFenceCreateInfo fi = {VK_STRUCTURE_TYPE_FENCE_CREATE_INFO};
    if (!r) r = vk.vkCreateFence(V.dev, &fi, NULL, &fe);
    if (!r) {
        VkCommandBufferBeginInfo cbi = {VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO, .flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT};
        vk.vkBeginCommandBuffer(cb, &cbi); vka_barrier(cb);
        for (int i = 0; i < n; i++) { VkBufferImageCopy c = {off[i], 0, 0, {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1}, {0, 0, 0}, {im[i].ext.width, im[i].ext.height, 1}}; vk.vkCmdCopyImageToBuffer(cb, im[i].img, VK_IMAGE_LAYOUT_GENERAL, buf, 1, &c); }
        VkMemoryBarrier mb = {VK_STRUCTURE_TYPE_MEMORY_BARRIER, .srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT, .dstAccessMask = VK_ACCESS_HOST_READ_BIT};
        vk.vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_HOST_BIT, 0, 1, &mb, 0, NULL, 0, NULL);
        vk.vkEndCommandBuffer(cb);
        VkSubmitInfo si = {VK_STRUCTURE_TYPE_SUBMIT_INFO, .commandBufferCount = 1, .pCommandBuffers = &cb};
        pthread_mutex_lock(&V.qmu); r = vk.vkQueueSubmit(V.q, 1, &si, fe); pthread_mutex_unlock(&V.qmu);
        if (!r) r = vk.vkWaitForFences(V.dev, 1, &fe, VK_TRUE, 2000000000ull);
    }
    char line[600]; int o = snprintf(line, sizeof line, "frame generation: dump of game frame %llu (%zu generated, %ux%u, flow %d%%):", (unsigned long long)count, ng, F.ext.width, F.ext.height, F.flow);
    for (int i = 0; !r && i < n; i++) {
        int w = (int)im[i].ext.width, h = (int)im[i].ext.height; uint8_t *rgb = malloc((size_t)w * h * 3); if (!rgb) break;
        const uint8_t *s = (const uint8_t *)map + off[i]; float mx[3] = {0, 0, 0};
        if (im[i].fmt == VK_FORMAT_R16G16B16A16_SFLOAT) {
            const uint16_t *p = (const uint16_t *)s;
            for (size_t q = 0; q < (size_t)w * h; q++) for (int c = 0; c < 3; c++) { float v = fabsf(half_f(p[4 * q + c])); if (v > mx[c] && v < 65504.0f) mx[c] = v; }
            for (size_t q = 0; q < (size_t)w * h; q++) for (int c = 0; c < 3; c++) { float v = mx[c] > 0 ? half_f(p[4 * q + c]) / mx[c] : 0; if (v > 1) v = 1; if (v < -1) v = -1; rgb[3 * q + c] = (uint8_t)(128 + v * 127); }
        } else if (im[i].fmt == VK_FORMAT_R8_UNORM) { for (size_t q = 0; q < (size_t)w * h; q++) rgb[3 * q] = rgb[3 * q + 1] = rgb[3 * q + 2] = s[q]; }
        else { for (size_t q = 0; q < (size_t)w * h; q++) { rgb[3 * q] = s[4 * q]; rgb[3 * q + 1] = s[4 * q + 1]; rgb[3 * q + 2] = s[4 * q + 2]; } }
        char path[1200]; snprintf(path, sizeof path, "%s/lsfg-%llu-%s.png", vka_ctl_dir(), (unsigned long long)count, im[i].name);
        int ok = vka_png_rgb(path, rgb, w, h); free(rgb);
        if (o < (int)sizeof line) o += snprintf(line + o, sizeof line - (size_t)o, " %s %dx%d%s", im[i].name, w, h, ok ? "" : " (not written)");
        if (im[i].fmt == VK_FORMAT_R16G16B16A16_SFLOAT && o < (int)sizeof line) o += snprintf(line + o, sizeof line - (size_t)o, " [max %.3g %.3g %.3g]", mx[0], mx[1], mx[2]);
    }
    if (r) VLOG("frame generation: dump of game frame %llu failed (%d)", (unsigned long long)count, r); else VLOG("%s", line);
    if (fe) vk.vkDestroyFence(V.dev, fe, NULL);
    if (buf) vk.vkDestroyBuffer(V.dev, buf, NULL);
    if (mem) vk.vkFreeMemory(V.dev, mem, NULL);
}

// EMU NATIVE smart savings helpers. The movie signal is the host's own
// (hle_movie.c: a decoder handed out a picture in the last half second);
// weak, so a build without the movie library never pauses
__attribute__((weak)) int dm_movie_playing(void) { return 0; }
uint64_t vka_frame(void); double mtl_gpu_ms(uint64_t f);   // vka_exec.c: the frame counter and a frame's GPU busy ms (in ~8 frames late)
// Total GPU busy as a fraction of the game frame period, averaged over the
// recent frames whose times are in (as vka_fps.c gpu_ms); -1 = no measure yet
static double smart_gpu_frac(double period) {
    if (period <= 0) return -1;
    uint64_t f = vka_frame(); double sum = 0; int n = 0;
    for (uint64_t i = f > 41 ? f - 41 : 0; i + 9 <= f; i++) { double g = mtl_gpu_ms(i); if (g >= 0) { sum += g; n++; } }
    return n >= 5 ? (sum / n) / (period * 1e3) : -1;
}
// The still mask's host readback buffer for submission slot k, sized to the
// chain's mask; made once per chain (teardown frees them). 0 = unavailable,
// smart savings then simply never still-pauses
static int smart_rb_ensure(unsigned k, size_t size) {
    if (F.still_rb[k].map && F.still_rb[k].size >= size) return 1;
    VkBufferCreateInfo bi = {VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO, .size = size, .usage = VK_BUFFER_USAGE_TRANSFER_DST_BIT};
    VkResult r = vk.vkCreateBuffer(V.dev, &bi, NULL, &F.still_rb[k].buf);
    VkMemoryRequirements mr = {0}; if (!r) vk.vkGetBufferMemoryRequirements(V.dev, F.still_rb[k].buf, &mr);
    uint32_t t = vka_mem_type(mr.memoryTypeBits, VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT, 0);
    VkMemoryAllocateInfo ai = {VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO, .allocationSize = mr.size, .memoryTypeIndex = t};
    if (!r && t == UINT32_MAX) r = VK_ERROR_OUT_OF_DEVICE_MEMORY;
    if (!r) r = vk.vkAllocateMemory(V.dev, &ai, NULL, &F.still_rb[k].mem);
    if (!r) r = vk.vkBindBufferMemory(V.dev, F.still_rb[k].buf, F.still_rb[k].mem, 0);
    void *map = NULL;
    if (!r) r = vk.vkMapMemory(V.dev, F.still_rb[k].mem, 0, VK_WHOLE_SIZE, 0, &map);
    if (r) { VRED_ONCE("frame generation: smart savings still readback buffer: %d (still pause off)", r); return 0; }
    F.still_rb[k].map = map; F.still_rb[k].size = size;
    return 1;
}
// Read slot k's finished still readback (its fence was just waited): the
// still fraction of that frame, fed to the still-pause decision. The copy
// was recorded after that frame's shared passes, so this lags two frames
// and never stalls the present
static void smart_rb_read(unsigned k) {
    if (!F.still_rb[k].pending || !F.still_rb[k].map) return;
    F.still_rb[k].pending = 0;
    VkExtent2D e; fg_chain_still(F.own, &e);
    size_t n = (size_t)e.width * e.height; if (n > F.still_rb[k].size) n = F.still_rb[k].size;
    if (!n) return;
    size_t still = 0;
    for (size_t i = 0; i < n; i++) still += F.still_rb[k].map[i] > 127;
    double frac = (double)still / (double)n;
    F.smart_still_last = frac; if (frac > F.smart_still_max) F.smart_still_max = frac; F.smart_still_readbacks++;
    if (fg_smart_still(&F.smart, frac)) {
        if (F.smart.still_paused) F.smart_still_pauses++;
        if (!F.smart.still_paused) F.smart_resume = 1;   // motion_prev is stale from the pause: refresh it before generating
        VLOG("frame generation: smart savings still %s (%.1f%% of blocks still, %llu frames paused so far)",
             F.smart.still_paused ? "pause: picture still, generation and motion search off" : "resume: picture moving again",
             100.0 * (double)still / (double)n, (unsigned long long)F.smart_still_frames);
    }
}

int vka_fg_frame(uint64_t serial, const int *crop, double period, uint64_t fence, int format,
                 double acq_s, double game_wait_s, vka_img **gen, double *hold, double *out_period) {   // PEANUTS(upstream-candidate)
    settings_init();
    *hold = 0; *out_period = 0;
    if (vka_hung()) return 0;
    int on = atomic_load(&g_on) > 0, mult = atomic_load(&g_mult), target = atomic_load(&g_target), flow = atomic_load(&g_flow);
    if (!on) {
        if (F.chain || F.own) { teardown(); VLOG("frame generation off"); }
        F.smart = (fg_smart){0}; F.movie_paused = 0; F.smart_resume = 0;   // EMU NATIVE smart savings starts fresh next time
        if (F.state >= 0) { atomic_store(&g_state, 0); reason("%s", "off"); }
        vka_fps_fg(F.state < 0 ? -1 : 0, 1);
        return 0;
    }
    if (!load()) { vka_fps_fg(-1, 1); return 0; }
    int own = atomic_load(&g_own) > 0;   // the own chain: luma, motion search, still mask, and the warp (stage 3)
    // The game's frame period is never shorter than the host's frame limit allows (hle_fpslock.c): a game that asks for interval 1 (16.7 ms) but is held to 30 fps has two
    // refreshes of a 60 Hz panel a frame, room for one generated frame, and its output rate is 60, not 120. Donkey Kong Bananza's presents ride the host's tick
    // (DM_PRESENT_INTERVAL=display, 8.3 ms at 120 Hz) whatever its limit
    int nxhost_fps_limit_get(void) __attribute__((weak)), nxhost_fps_decoupled(void) __attribute__((weak));
    { int lim = &nxhost_fps_limit_get ? nxhost_fps_limit_get() : 0; if (lim > 0 && period < 1.0 / lim) period = 1.0 / lim; }
    // The window's frame rate: a shorter output period at once, a longer one only after it held for 2 s. DKB switches its own present interval between 1 and 2 (60 and
    // 30 fps) many times a minute, and each switch would change the panel's mode (120 <-> 60 Hz); the generated frames are paced by hold, not by the panel's rate.
    {   double want = target > 0 ? 1.0 / target : period / (mult < 2 ? 2 : mult > 4 ? 4 : mult), tnow = mono_s();
        if (F.out_period <= 0 || want < F.out_period - 1e-4) { F.out_period = want; F.longer_since = 0; }
        else if (want > F.out_period + 1e-4) { if (!F.longer_since) F.longer_since = tnow; else if (tnow - F.longer_since >= 2.0) { F.out_period = want; F.longer_since = 0; } }
        else F.longer_since = 0;
        *out_period = F.out_period;
    }
    vka_img *im = vka_tex_acquire(serial);
    if (!im) return 0;
    int cx = 0, cy = 0, cw = (int)im->w, ch = (int)im->h;
    if (crop && crop[2] > 0 && crop[3] > 0) { cx = crop[0]; cy = crop[1]; cw = crop[2]; ch = crop[3]; }
    if (im->rsc && crop && crop[2] > 0 && crop[3] > 0 && !vka_rs_rect(im, &cx, &cy, &cw, &ch)) { cx = cy = 0; cw = (int)im->w; ch = (int)im->h; }   // PEANUTS: DM_RES_SCALE: the crop in a scaled window texture's pixels (the chain is then made at that size, as the present reads it)
    VkFormatProperties fp = {0}; vk.vkGetPhysicalDeviceFormatProperties(V.pd, im->f.vk, &fp);
    if (!im->inited || im->aspect != VK_IMAGE_ASPECT_COLOR_BIT || im->f.kind || im->samples != 1 || !(fp.optimalTilingFeatures & VK_FORMAT_FEATURE_BLIT_SRC_BIT) || cw <= 0 || ch <= 0) {
        VRED_ONCE("frame generation: window texture serial %llu (format %#x) cannot be copied into the chain: not generating", (unsigned long long)im->serial, im->d.format);
        vka_tex_drop(im); F.warm_streak = 0; atomic_store(&g_state, 2); vka_fps_fg(2, 1); return 0;
    }
    // A window texture over an image of another format: copied bit for bit (both 32-bit formats, one sample) into the RGBA8 input (lsfg_chain.c LSFG_FORMAT), so the chain reads it in its own format.
    // Any other format has no such copy into the input: no frame generated
    VkFormat wv = own_fmt(im, format);
    if (wv && (wv != VK_FORMAT_R8G8B8A8_UNORM || !(fp.optimalTilingFeatures & VK_FORMAT_FEATURE_TRANSFER_SRC_BIT) || !(im->usage & VK_IMAGE_USAGE_TRANSFER_SRC_BIT))) {
        VRED_ONCE("frame generation: window texture serial %llu (NVN format %#x, VkFormat %d) shares an image of VkFormat %d (owner serial %llu) and cannot be copied into the chain in its own format: not generating",
                  (unsigned long long)serial, format, wv, im->f.vk, (unsigned long long)im->serial);
        vka_tex_drop(im); F.warm_streak = 0; atomic_store(&g_state, 2); vka_fps_fg(2, 1); return 0;
    }
    if (wv) { static int told; if (!told++) VLOG("frame generation: window texture serial %llu (NVN format %#x, VkFormat %d) shares an image of VkFormat %d (owner serial %llu): copied in its own format",
                                                (unsigned long long)serial, format, wv, im->f.vk, (unsigned long long)im->serial); }
    VkExtent2D e = {(uint32_t)cw, (uint32_t)ch};
    if ((!own && !F.chain) || (own && !F.own) || F.ext.width != e.width || F.ext.height != e.height || F.flow != flow
        || (own && F.own && F.quality != fg_smart_tier(atomic_load(&g_quality) > 0, atomic_load(&g_smart) > 0 && F.smart.flow_low))) {   // EMU NATIVE: Quality MAX or autoflow tier changed, the pyramid size changes
        if (!rebuild(e, flow)) { vka_tex_drop(im); unavailable("%s", "the frame generation chain could not be made (see the [RED] lines)"); vka_fps_fg(-1, 1); return 0; }
    }
    F.pacer.decoupled = &nxhost_fps_decoupled && nxhost_fps_decoupled();   // the game's speed follows its measured rate (hle_fpslock.c sead_rate), not only held by the limiter
    F.pacer.min_base = (float)VKA_ENV("DM_LSFG_MIN_FPS", 30);   // its floor (live)
    // DM_VK_FG_REFRESH_CAP=0: no cap (a driver whose display timing reports a refresh the panel does not run at)
    uint64_t rns = VKA_ENV("DM_VK_FG_REFRESH_CAP", 1) ? vka_refresh_ns() : 0;
    uint64_t count = F.count;
    // The pacer decides how many frames to generate for the next game frame (0 while it warms up); the own chain uses the same pacer as LSFG
    // PEANUTS(upstream-candidate): break FIFO/display_timing slowdown feedback loop in vka_fg_pace_step
    vka_fg_pace_out po = vka_fg_pace_step(&F.pacer, &F.count, &F.warm_streak, LSFG_MAX_GENERATIONS, mult, target, period, rns, mono_s(), F.prev_ng, acq_s, game_wait_s);
    int warm = po.warm, capped = po.capped; size_t ng = po.ng;
    { static int was_thr, nthr;
      if (po.throttled && (!was_thr || nthr < 4) && nthr < 16) {
          nthr++;
          VLOG("frame generation: display backpressure detected (acq %.1f ms, game wait %.1f ms, smoothed %.1f ms -> %.1f ms, period %.1f ms)",
               acq_s * 1e3, game_wait_s * 1e3, F.pacer.smoothed_interval * 1e3, po.interval * 1e3, period * 1e3);
      }
      was_thr = po.throttled; }

    // EMU NATIVE begin: the own chain's shared passes (luma pyramid, motion search, still mask: most of its GPU cost) ran every frame, even when
    // nothing was generated (a game at native 60, a menu at refresh rate, below the minimum fps), where LSFG runs its shared passes only while warm.
    // After 30 consecutive ng=0 frames they are skipped until generation is wanted again. The input copy still runs every frame, so the two input
    // slots always hold the last two game frames; on the first frame generation is wanted again the shared passes run but nothing is generated
    // that frame, so no generated frame ever reads the stale motion_prev the skip left behind (that frame's shared run refreshes it, and the next
    // frame generates from a consecutive pair with fresh predictors, exactly as without the skip). One frame later back to generating, nothing
    // else changes. A dump (DM_LSFG_DUMP) keeps the shared passes running, so its images are this frame's
    int run_shared = 1;
    if (own) {
        if (ng > 0) {
            F.idle_streak = 0;
            if (F.shared_idle) {
                F.shared_idle = 0; ng = 0; F.pacer.issued = 0;   // the resume frame: shared runs, generation waits one frame (above)
                static int nres; if (nres++ < 4) VLOG("frame generation: EmuFlow shared passes resumed after skipping, generating from the next frame");
            }
        } else if (F.shared_idle) run_shared = 0;
        else if (++F.idle_streak >= 30 && !VKA_ENV("DM_LSFG_DUMP", 0)) {
            F.shared_idle = 1; run_shared = 0;
            static int nidle; if (nidle++ < 4) VLOG("frame generation: EmuFlow not generating for 30 frames, shared passes skipped until it does");
        }
    }
    // EMU NATIVE end

    // EMU NATIVE smart savings (test): still pause, movie pause and autoflow,
    // adapted from Banana Native's LSFG controls (via 3decker-NX) to EmuFlow.
    // Still: the delayed still-mask readback (smart_rb_read) pauses generation
    // and the motion search on a still picture, keeping only luma level 0 +
    // the still mask running so motion resumes the frame it returns. Movie:
    // the host's dm_movie_playing signal pauses generation and all shared
    // passes while a decoder hands out pictures. Autoflow: sustained GPU busy
    // drops EmuFlow one flow tier (MAX half -> Cold quarter -> eighth) and a
    // long calm climbs back; a tier change rebuilds the chain, so this frame
    // only refreshes the shared passes. Every pause ends with one resume
    // frame (full shared, nothing generated), so no generated frame ever
    // reads motion from before the pause
    int smart = own && atomic_load(&g_smart) > 0, still_only = 0;
    if (own && !smart && (F.smart.still_paused || F.movie_paused || F.smart.flow_low)) {
        F.smart = (fg_smart){0}; F.movie_paused = 0; F.smart_resume = 1;   // switched off mid-pause: leave it (the tier rebuild already happened above)
        VLOG("frame generation: smart savings off, pauses left and flow tier restored");
    }
    if (smart) {
        double tnow = mono_s();
        if (ng > 0 || F.smart.flow_low) {
            double frac = smart_gpu_frac(period);
            if (fg_smart_autoflow(&F.smart, frac, tnow)) {
                F.smart_tier_changes++;
                VLOG("frame generation: smart savings autoflow %s (GPU busy %.0f%% of the %.1f ms frame period, tier change %d)",
                     F.smart.flow_low ? "drops EmuFlow one flow tier" : "restores the player's flow tier", frac * 100.0, period * 1e3, F.smart_tier_changes);
                if (!rebuild(e, flow)) { vka_tex_drop(im); unavailable("%s", "the frame generation chain could not be made (see the [RED] lines)"); vka_fps_fg(-1, 1); return 0; }
                count = F.count; ng = 0; F.pacer.issued = 0; run_shared = 1; F.smart_resume = 0;
            }
        }
        int movie = dm_movie_playing();
        if (movie != F.movie_paused) {
            VLOG("frame generation: smart savings movie %s (%llu frames paused so far)",
                 movie ? "pause: a movie is playing, generation off" : "resume: movie over", (unsigned long long)F.smart_movie_frames);
            if (!movie) F.smart_resume = 1;
            F.movie_paused = movie;
        }
        if (F.movie_paused) { ng = 0; F.pacer.issued = 0; run_shared = 0; F.smart_movie_frames++; }
        else if (F.smart.still_paused) { ng = 0; F.pacer.issued = 0; run_shared = 1; still_only = 1; F.smart_still_frames++; }
        else if (F.smart_resume) { ng = 0; F.pacer.issued = 0; run_shared = 1; F.smart_resume = 0; }
        if (tnow - F.smart_log_at >= 30.0) {
            F.smart_log_at = tnow;
            VLOG("frame generation: smart savings so far: %llu still-paused frames in %d pauses, %llu movie-paused frames, %d autoflow tier changes (flow %s); still diagnostic: max %.1f%% still, last %.1f%%, %llu readbacks in the last 30 s, still %s",
                 (unsigned long long)F.smart_still_frames, F.smart_still_pauses, (unsigned long long)F.smart_movie_frames, F.smart_tier_changes,
                 F.smart.flow_low ? "low" : "player's tier", 100.0 * F.smart_still_max, 100.0 * F.smart_still_last,
                 (unsigned long long)F.smart_still_readbacks, F.smart.still_paused ? "paused" : "not paused");
            F.smart_still_max = 0; F.smart_still_readbacks = 0;
        }
    }

    unsigned k = F.fi++ % NFG;
    if (!F.fr[k].cb) {
        if (!F.pool) { VkCommandPoolCreateInfo pi = {VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO, .flags = VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT, .queueFamilyIndex = V.qf}; vk.vkCreateCommandPool(V.dev, &pi, NULL, &F.pool); }
        VkCommandBufferAllocateInfo ai = {VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO, .commandPool = F.pool, .level = VK_COMMAND_BUFFER_LEVEL_PRIMARY, .commandBufferCount = 1};
        VkFenceCreateInfo fi = {VK_STRUCTURE_TYPE_FENCE_CREATE_INFO, .flags = VK_FENCE_CREATE_SIGNALED_BIT};
        vk.vkAllocateCommandBuffers(V.dev, &ai, &F.fr[k].cb); vk.vkCreateFence(V.dev, &fi, NULL, &F.fr[k].fence);
    }
    if (F.fr[k].submitted) {
        VkResult wait = vk.vkWaitForFences(V.dev, 1, &F.fr[k].fence, VK_TRUE, UINT64_MAX);
        if (wait != VK_SUCCESS) {
            if (wait == VK_ERROR_DEVICE_LOST) vka_device_lost("vkWaitForFences on a frame generation submission");
            // The old input can still be in use. Skip the new one and leave the fence and command buffer for a later wait.
            vka_tex_drop(im); F.count = count; F.warm_streak = 0; F.pacer.issued = 0; F.prev_ng = 0;
            return 0;
        }
        vka_gp_fg_collect((int)k);   // EMU NATIVE: this slot's profiled frame is done (DM_VK_GPUPROF, vka_gprof.c)
        if (smart) smart_rb_read(k);   // EMU NATIVE smart savings: this slot's still readback is done, feed the still pause
    }
    if (F.fr[k].held) { vka_tex_drop(F.fr[k].held); F.fr[k].held = NULL; }
    vk.vkResetFences(V.dev, 1, &F.fr[k].fence);
    VkCommandBuffer cb = F.fr[k].cb; vk.vkResetCommandBuffer(cb, 0);
    VkCommandBufferBeginInfo bi = {VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO, .flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT};
    vk.vkBeginCommandBuffer(cb, &bi);
    vka_gp_fg_begin(cb, (int)k, count, own, (int)ng, run_shared);   // EMU NATIVE: DM_VK_GPUPROF per-pass timing (vka_gprof.c)
    vka_barrier(cb);   // the replay's writes to the window texture, and the presents still reading the outputs (earlier submissions)
    VkImage input = own ? fg_chain_input(F.own, count) : lsfg_chain_input(F.chain, count);
    if (wv) {   // the same rectangle as the blit (1:1, no flip), without the read in the image's format
        VkImageCopy c = {{VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1}, {cx, cy, 0}, {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1}, {0, 0, 0}, {(uint32_t)cw, (uint32_t)ch, 1}};
        vk.vkCmdCopyImage(cb, im->img, VK_IMAGE_LAYOUT_GENERAL, input, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
    } else {
        VkImageBlit b = {{VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1}, {{cx, cy, 0}, {cx + cw, cy + ch, 1}}, {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1}, {{0, 0, 0}, {cw, ch, 1}}};
        vk.vkCmdBlitImage(cb, im->img, VK_IMAGE_LAYOUT_GENERAL, input, VK_IMAGE_LAYOUT_GENERAL, 1, &b, VK_FILTER_NEAREST);
    }
    if (vka_gp_fg_active) vka_gp_fg_mark(cb, 50);   // EMU NATIVE: the input copy done
    if (own) { if (run_shared) fg_chain_shared(F.own, cb, count, atomic_load(&g_quality), still_only); }   // EMU NATIVE: the luma pyramid, motion search and still mask, skipped while idle (above); still_only while still-paused (smart savings)
    if (smart && run_shared) {   // EMU NATIVE smart savings: copy the still mask to this slot's host buffer, read back when its fence is waited (no stall)
        VkExtent2D se; VkImage simg = fg_chain_still(F.own, &se);
        if (smart_rb_ensure(k, (size_t)se.width * se.height)) {
            VkMemoryBarrier mb = {VK_STRUCTURE_TYPE_MEMORY_BARRIER, .srcAccessMask = VK_ACCESS_SHADER_WRITE_BIT, .dstAccessMask = VK_ACCESS_TRANSFER_READ_BIT};
            vk.vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT, 0, 1, &mb, 0, NULL, 0, NULL);
            VkBufferImageCopy c = {0, 0, 0, {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1}, {0, 0, 0}, {se.width, se.height, 1}};
            vk.vkCmdCopyImageToBuffer(cb, simg, VK_IMAGE_LAYOUT_GENERAL, F.still_rb[k].buf, 1, &c);
            VkMemoryBarrier hb = {VK_STRUCTURE_TYPE_MEMORY_BARRIER, .srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT, .dstAccessMask = VK_ACCESS_HOST_READ_BIT};
            vk.vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_HOST_BIT, 0, 1, &hb, 0, NULL, 0, NULL);
            F.still_rb[k].pending = 1;
        }
    }
    if (!own && warm) lsfg_chain_shared(F.chain, cb, count);
    if (own) for (size_t g = 0; g < ng; g++) fg_chain_generate(F.own, cb, count, ng, g);
    else for (size_t g = 0; g < ng; g++) lsfg_chain_generate(F.chain, cb, count, ng, g);
    vka_barrier(cb);   // the outputs for the presents after this
    vka_gp_fg_end(cb, (int)k);   // EMU NATIVE
    vk.vkEndCommandBuffer(cb);
    VkPipelineStageFlags st = VK_PIPELINE_STAGE_ALL_COMMANDS_BIT;
    VkTimelineSemaphoreSubmitInfo ti = {VK_STRUCTURE_TYPE_TIMELINE_SEMAPHORE_SUBMIT_INFO, .waitSemaphoreValueCount = 1, .pWaitSemaphoreValues = &fence};
    VkSubmitInfo si = {VK_STRUCTURE_TYPE_SUBMIT_INFO, .pNext = &ti, .waitSemaphoreCount = fence ? 1 : 0, .pWaitSemaphores = &V.tl, .pWaitDstStageMask = &st,
                       .commandBufferCount = 1, .pCommandBuffers = &cb};
    pthread_mutex_lock(&V.qmu); VkResult r = vk.vkQueueSubmit(V.q, 1, &si, F.fr[k].fence); pthread_mutex_unlock(&V.qmu);
    F.fr[k].submitted = r == VK_SUCCESS;   // teardown can release the held image without changing the fence
    F.fr[k].held = im;   // the window texture stays alive until this submission is done
    if (r == VK_ERROR_DEVICE_LOST) { vka_device_lost("a frame generation submission"); return 0; }
    if (r) {
        static _Atomic int n; if (atomic_fetch_add(&n, 1) < 8) VRED("frame generation submission %d", r);
        // No work will signal the reset fence or fill this input. Leave the slot idle and retry the same input index on the next game frame.
        vka_tex_drop(im); F.fr[k].held = NULL;
        F.count = count; F.warm_streak = 0; F.pacer.issued = 0; ng = 0;
    }
    { static int last, left; int d = VKA_ENV("DM_LSFG_DUMP", 0);   // (see fg_dump)
      if (d != last) { last = d; left = d > 0 ? d : 0; }
      if (left > 0 && (ng || own)) { left--; fg_dump(k, count, ng); } }
    for (size_t g = 0; g < ng; g++) gen[g] = F.out[g];
    F.prev_ng = ng;   // PEANUTS(upstream-candidate)
    double interval = po.interval;
    if (ng) *hold = po.hold;
    int st2 = ng ? 1 : 2;
    static int was_capped;
    if (atomic_exchange(&g_state, st2) != st2 || (st2 == 2 && capped != was_capped)) {
        char why[96]; snprintf(why, sizeof why, "on, the display runs at %.0f Hz: no refresh left for a generated frame", rns ? 1e9 / (double)rns : 0.0);
        reason("%s", own ? (st2 == 1 ? "EmuFlow (stage 3): generating frames" : capped ? why : "EmuFlow (stage 3): on, waiting for a steady frame rate") : st2 == 1 ? "generating" : capped ? why : "on, waiting for a steady frame rate");
        static int ncap; if (st2 == 2 && capped && ncap++ < 4) VLOG("frame generation: not generating, %s (game frame period %.1f ms, measured %.1f ms)", why + 4, period * 1e3, F.pacer.smoothed_interval * 1e3);
        static int logged; if (st2 == 1 && !logged) { logged = 1; VLOG("frame generation: first %zu generated frame(s), game frame interval %.1f ms", ng, interval * 1e3); }
    }
    was_capped = st2 == 2 && capped;
    vka_fps_fg(st2, (int)ng + 1);
    return (int)ng;
}
#endif
#endif
