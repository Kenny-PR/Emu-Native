#version 450
// EMU NATIVE: EmuScale, this fork's own spatial upscaler (phase 1, test only), as the present's scaling step
// (vka_present.c emuscale_copy, DM_VK_PRESENT_EMUSCALE). One fused fragment pass straight into the letterbox of
// the swapchain image, drawn with fsr.vert's covering triangle (as SGSR 1 and the CRT look), no intermediate image.
//
// The reconstruction is a 12-tap radial Lanczos-2 kernel (the 4x4 footprint without its corners, whose weights
// are near zero at the scales this runs at), normalised by the weight sum. The first version was a fast
// B-spline bicubic and read blurry on the phone at x0.75 next to native: a B-spline does not pass through the
// texels and its detail extrapolation could not put the edge slope back. Lanczos-2 has negative outer lobes, so
// edges reconstruct steep instead of soft, and in an offline downscale/upscale check on a phone screenshot it
// beat the bicubic on both error and edge slope before any sharpening. On top of it, the same pass sharpens
// along the edge direction only: the luma gradient over the 12 taps gives the direction across the local edge,
// two extra bilinear samples sit 0.75 texels either side of the centre along that direction, and the centre's
// luma detail against their average is added back scaled by emu.x (the launcher's existing sharpness stops,
// converted in vka_present.c: Off 0 = the pure kernel, Softer about 0.33, Soft about 0.46, Default about 0.55,
// Max 0.65). Sharpening across the edge steepens it without ringing along it, and only the luma part is added,
// so colours do not fringe. The result is clamped per channel to the central 2x2 texels' range widened by
// 12%: an edge can steepen but never overshoot into a halo past what its own texels hold, which keeps text and
// hard edges clean. Sample positions are clamped to the crop's texel centres, so the kernel never pulls in
// whatever lies outside the picture (black bars, an atlas neighbour). All colour maths is mediump (fp16 on
// Adreno); only the coordinates are highp, as in sgsr_present.frag.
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
    vec4 emu;                 // x: the edge-sharpening amount (0 = pure kernel); yzw unused
} pc;
layout(location = 0) out vec4 o;

const vec3 LUMA = vec3(0.299, 0.587, 0.114);

// One tap of the kernel: the texel at base + off, weighted by the radial Lanczos-2 of its distance from the
// sample point (f is the sample's offset inside the central 2x2). The weight is a polynomial in r2 fitted to
// sinc(r) * sinc(r / 2) on r in 0..2 (largest error 0.005, checked offline), so a tap costs five multiply-adds
// and no sine or square root; taps past r = 2 weigh nothing.
vec3 tap(highp vec2 base, vec2 off, vec2 f, highp vec2 uvLo, highp vec2 uvHi, inout float wsum, inout float luma) {
    vec3 c = textureLod(tex, clamp((base + off + 0.5) * pc.ViewportInfo.xy, uvLo, uvHi), 0.0).rgb;
    vec2 d = off - f;
    float r2 = dot(d, d);
    float w = r2 < 4.0 ? 1.0 + r2 * (-2.0359813 + r2 * (1.4592810 + r2 * (-0.5064801 + r2 * (0.0879884 - 0.0061716 * r2)))) : 0.0;
    wsum += w;
    luma = dot(c, LUMA);
    return c * w;
}

void main() {
    ivec2 q = ivec2(gl_FragCoord.xy);
    highp vec2 lp = vec2(q.x * pc.m.xy + q.y * pc.m.zw + pc.t) + 0.5;
    highp vec2 uv = pc.uv.xy + (lp / pc.size) * pc.uv.zw;
    // The source position in texels, texel centres on the integers (uv.w < 0 flips it, which the taps follow)
    highp vec2 p = uv * pc.ViewportInfo.zw - 0.5;
    highp vec2 base = floor(p);
    vec2 f = vec2(p - base);
    // The crop's texel-centre bounds in texture coordinates: no tap leaves the picture
    highp vec2 uvLo = min(pc.uv.xy, pc.uv.xy + pc.uv.zw) + 0.5 * pc.ViewportInfo.xy;
    highp vec2 uvHi = max(pc.uv.xy, pc.uv.xy + pc.uv.zw) - 0.5 * pc.ViewportInfo.xy;
    // The 12 taps, rows top to bottom, and their lumas for the gradient and the centre
    float wsum = 0.0;
    float l01, l02, l10, l11, l12, l13, l20, l21, l22, l23, l31, l32;
    vec3 acc = tap(base, vec2(0.0, -1.0), f, uvLo, uvHi, wsum, l01)
             + tap(base, vec2(1.0, -1.0), f, uvLo, uvHi, wsum, l02)
             + tap(base, vec2(-1.0, 0.0), f, uvLo, uvHi, wsum, l10);
    vec3 c11 = tap(base, vec2(0.0, 0.0), f, uvLo, uvHi, wsum, l11);
    vec3 c12 = tap(base, vec2(1.0, 0.0), f, uvLo, uvHi, wsum, l12);
    acc += c11 + c12 + tap(base, vec2(2.0, 0.0), f, uvLo, uvHi, wsum, l13)
         + tap(base, vec2(-1.0, 1.0), f, uvLo, uvHi, wsum, l20);
    vec3 c21 = tap(base, vec2(0.0, 1.0), f, uvLo, uvHi, wsum, l21);
    vec3 c22 = tap(base, vec2(1.0, 1.0), f, uvLo, uvHi, wsum, l22);
    acc += c21 + c22 + tap(base, vec2(2.0, 1.0), f, uvLo, uvHi, wsum, l23)
         + tap(base, vec2(0.0, 2.0), f, uvLo, uvHi, wsum, l31)
         + tap(base, vec2(1.0, 2.0), f, uvLo, uvHi, wsum, l32);
    vec3 kernel = acc / max(wsum, 0.0001);
    // The centre luma: the bilinear of the central 2x2 lumas, no extra fetch
    float centre = mix(mix(l11, l12, f.x), mix(l21, l22, f.x), f.y);
    // The luma gradient across the local edge (central differences, outer taps at quarter weight)
    vec2 grad = vec2((l12 + l22 - l11 - l21) * 0.5 + (l13 + l23 - l10 - l20) * 0.125,
                     (l21 + l22 - l11 - l12) * 0.5 + (l31 + l32 - l01 - l02) * 0.125);
    vec2 across = grad / max(length(grad), 0.00001);
    // Two bilinear samples 0.75 texels either side along the gradient: their average is what the centre would
    // be if the edge were blurred across, so centre minus that average is the edge detail to put back
    highp vec2 step = vec2(across) * 0.75;
    float plus = dot(textureLod(tex, clamp((p + step + 0.5) * pc.ViewportInfo.xy, uvLo, uvHi), 0.0).rgb, LUMA);
    float minus = dot(textureLod(tex, clamp((p - step + 0.5) * pc.ViewportInfo.xy, uvLo, uvHi), 0.0).rgb, LUMA);
    float detail = (centre - 0.5 * (plus + minus)) * pc.emu.x;
    vec3 sharp = kernel + detail;
    // Halo clamp: the sharpened luma stays inside the central 2x2 luma range widened by 12%
    float lo = min(min(l11, l12), min(l21, l22));
    float hi = max(max(l11, l12), max(l21, l22));
    float pad = (hi - lo) * 0.12;
    float lumaOut = dot(sharp, LUMA);
    sharp += clamp(lumaOut, lo - pad, hi + pad) - lumaOut;
    o = vec4(clamp(sharp, 0.0, 1.0), 1.0);
}
