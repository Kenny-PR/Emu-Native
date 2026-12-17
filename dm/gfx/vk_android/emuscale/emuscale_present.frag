#version 450
// EMU NATIVE: EmuScale, this fork's own spatial upscaler (phase 1, test only), as the present's scaling step
// (vka_present.c emuscale_copy, DM_VK_PRESENT_EMUSCALE). One fused fragment pass straight into the letterbox of
// the swapchain image, drawn with fsr.vert's covering triangle (as SGSR 1 and the CRT look), no intermediate image.
//
// The reconstruction is a fast bicubic: the cubic B-spline kernel, whose four 1D weights are all positive, so each
// pair of neighbouring texels collapses into one hardware bilinear sample and the whole 4x4 footprint costs four
// bilinear taps instead of sixteen fetches. A B-spline alone is soft (it does not pass through the texels), so the
// same pass sharpens: a fifth, plain bilinear sample at the centre is the sharper reference, and the output is the
// bicubic extrapolated toward and past it by emu.x (the launcher's existing sharpness stops, converted in
// vka_present.c: Off 0 = the pure bicubic, Softer about 0.93, Soft about 1.31, Default about 1.56, Max 1.85).
// Only the luma part of that detail is added, so colours do not fringe, and the result is clamped per channel to
// the range of the four bicubic taps: the sharpening can steepen an edge but never overshoot past what the
// neighbourhood already holds, which is what keeps halos off text and hard edges. Sample positions are clamped to
// the crop's texel centres, so the kernel never pulls in whatever lies outside the picture (black bars, an atlas
// neighbour). All colour maths is mediump (fp16 on Adreno); only the coordinates are highp, as in sgsr_present.frag.
//
// The swapchain pixel q is turned back to the letterbox pixel by q.x * m.xy + q.y * m.zw + t (fsr_copy's turns, for
// a pre-rotated swapchain), and the letterbox's own l in 0..1 to the texture coordinate uv.xy + l * uv.zw
// (uv.w < 0: the texture is stored bottom-up). The input is the game's display-encoded picture and the target a
// UNORM swapchain image, so the output is clamped to 0..1.
precision mediump float;
precision highp int;
layout(set = 0, binding = 0) uniform mediump sampler2D tex;
layout(push_constant) uniform P {
    ivec4 m; ivec2 t;
    highp vec2 size;          // the letterbox in pixels (dw, dh)
    highp vec4 uv;            // texture coordinates = uv.xy + l * uv.zw
    highp vec4 ViewportInfo;  // 1 / texture width, 1 / texture height, texture width, texture height
    vec4 emu;                 // x: the sharpening extrapolation (0 = pure bicubic); yzw unused
} pc;
layout(location = 0) out vec4 o;

// One axis of the fast bicubic: for the fractional position f between texels 0 and 1 (the footprint is texels
// -1, 0, 1, 2), the pair weights g and the pair sample offsets h from texel 0, so that two bilinear samples at
// h.x and h.y weighted g.x and g.y are exactly the B-spline cubic. The weights are the cubic B-spline's:
// ((1-f)^3, 3f^3-6f^2+4, -3f^3+3f^2+3f+1, f^3) / 6, all positive for f in 0..1, which is what lets each pair
// collapse into one bilinear sample (a Catmull-Rom kernel's negative outer weights cannot).
void cubicAxis(float f, out vec2 g, out vec2 h) {
    float f2 = f * f, f3 = f2 * f;
    vec4 w = vec4((1.0 - f) * (1.0 - f) * (1.0 - f), 3.0 * f3 - 6.0 * f2 + 4.0,
                  -3.0 * f3 + 3.0 * f2 + 3.0 * f + 1.0, f3) * (1.0 / 6.0);
    g = vec2(w.x + w.y, w.z + w.w);
    h = vec2(-1.0 + w.y / g.x, 1.0 + w.w / g.y);
}

void main() {
    ivec2 q = ivec2(gl_FragCoord.xy);
    highp vec2 lp = vec2(q.x * pc.m.xy + q.y * pc.m.zw + pc.t) + 0.5;
    highp vec2 uv = pc.uv.xy + (lp / pc.size) * pc.uv.zw;
    // The source position in texels, texel centres on the integers (uv.w < 0 flips it, which the taps follow)
    highp vec2 p = uv * pc.ViewportInfo.zw - 0.5;
    highp vec2 base = floor(p);
    vec2 f = vec2(p - base);
    vec2 gx, hx, gy, hy;
    cubicAxis(f.x, gx, hx);
    cubicAxis(f.y, gy, hy);
    // The crop's texel-centre bounds in texture coordinates: no tap leaves the picture
    highp vec2 uvLo = min(pc.uv.xy, pc.uv.xy + pc.uv.zw) + 0.5 * pc.ViewportInfo.xy;
    highp vec2 uvHi = max(pc.uv.xy, pc.uv.xy + pc.uv.zw) - 0.5 * pc.ViewportInfo.xy;
    vec3 s00 = textureLod(tex, clamp((base + vec2(hx.x, hy.x) + 0.5) * pc.ViewportInfo.xy, uvLo, uvHi), 0.0).rgb;
    vec3 s10 = textureLod(tex, clamp((base + vec2(hx.y, hy.x) + 0.5) * pc.ViewportInfo.xy, uvLo, uvHi), 0.0).rgb;
    vec3 s01 = textureLod(tex, clamp((base + vec2(hx.x, hy.y) + 0.5) * pc.ViewportInfo.xy, uvLo, uvHi), 0.0).rgb;
    vec3 s11 = textureLod(tex, clamp((base + vec2(hx.y, hy.y) + 0.5) * pc.ViewportInfo.xy, uvLo, uvHi), 0.0).rgb;
    vec3 bicubic = (s00 * gx.x + s10 * gx.y) * gy.x + (s01 * gx.x + s11 * gx.y) * gy.y;
    // The centre bilinear sample: the sharper reference the bicubic is extrapolated toward and past
    vec3 centre = textureLod(tex, clamp(uv, uvLo, uvHi), 0.0).rgb;
    float detail = dot(centre - bicubic, vec3(0.299, 0.587, 0.114)) * pc.emu.x;
    // Halo clamp: never past the neighbourhood the four taps already hold, per channel
    vec3 lo = min(min(s00, s10), min(s01, s11));
    vec3 hi = max(max(s00, s10), max(s01, s11));
    o = vec4(clamp(bicubic + detail, lo, hi), 1.0);
}
