// SPDX-FileCopyrightText: Copyright 2026 Emu Native
// SPDX-License-Identifier: GPL-3.0-or-later

// The own frame generation chain: the same interface as lsfg_chain (lsfg/lsfg.h),
// with our own shaders instead of the user's Lossless.dll. Stage 3 generates
// frames: the warp between the previous and the current frame, along the block
// motion, still blocks unwarped.
#pragma once
#include <stddef.h>
#include <stdint.h>

#ifdef VK_VERSION_1_0
enum { FG_LEVELS = 3, FG_MAX_GENERATIONS = 3 };
typedef struct fg_chain fg_chain;
// A chain image worth looking at (DM_LSFG_DUMP, vka_framegen.c): the inputs and
// the luma pyramid, the motion fields and the still mask, in GENERAL layout
typedef struct { VkImage img; VkExtent2D ext; VkFormat fmt; const char *name; } fg_dbg_img;
// The chain for frames of extent ext (RGBA8 UNORM inputs); outs[g] are the images generation g writes (storage, RGBA8).
// quality: 1 EmuFlow Quality MAX (half-resolution luma pyramid, exhaustive coarse search, refine + median +
// penalties + subpixel: the most motion quality this chain can do, GPU cost be damned), 0 Cold (quarter-resolution
// pyramid, predictor search with early-outs, the cheap phone-first chain), 2 smart savings autoflow low
// (eighth-resolution pyramid, Cold's search: the tier autoflow drops to while the GPU is busy). The pyramid
// size is baked into the chain's images, so toggling Quality rebuilds the chain (vka_framegen.c), one hitch
fg_chain *fg_chain_new(VkExtent2D ext, VkImage outs[FG_MAX_GENERATIONS], VkImageView out_views[FG_MAX_GENERATIONS], int quality);
void fg_chain_free(fg_chain *c);   // the GPU must be done with it
VkImage fg_chain_input(fg_chain *c, uint64_t count);   // the image game frame count is copied into (GENERAL layout)
void fg_chain_shared(fg_chain *c, VkCommandBuffer cb, uint64_t count, int quality, int still_only);   // the luma pyramid, motion search (Quality MAX: + refine and median) and still mask of frame count; still_only runs luma level 0 + still mask only (smart savings still pause: no search, no generation)
VkImage fg_chain_still(fg_chain *c, VkExtent2D *ext);   // the still mask image and its extent (smart savings' delayed readback)
void fg_chain_generate(fg_chain *c, VkCommandBuffer cb, uint64_t count, size_t ngen, size_t gen);  // generation gen of ngen between frames count - 1 and count, into outs[gen]
int fg_chain_debug_images(fg_chain *c, fg_dbg_img *out, int max);
#endif
