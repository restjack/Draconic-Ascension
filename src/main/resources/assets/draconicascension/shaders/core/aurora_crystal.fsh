#version 330

// DA's crystal shader, fragment stage. #441: "Caustic veins" (the owner's pick D, 2026-12-12; it replaced pick C
// "Heartbeat", which the owner found too busy, and the #174 aurora ribbons before it). A soft web of light veins, like
// light through water, over a two-tone body in the tier colour; the web drifts slowly up the crystal. Same inputs,
// parameter block and file name as before, so the Java side and the #260 batched draw are unchanged.
// Toned down from the mockup to stay calm: the web flows at 0.1 cell a second (mockup 0.15), the veins sway once every
// 12 s (mockup about 7 s) and less far, and the veins are dimmer and softer (gain 1.0, mockup 1.4).
// Time only enters as fract(t / 12.0) and fract(t / 60.0), and AuroraLayout.WRAP_SECONDS (3600) is a whole number of
// both, so the look has no jump when the clock wraps (AuroraShaderTest checks this).

#ifdef DA_BATCHED
#moj_import <draconicascension:aurora_batch_params.glsl>
#else
#moj_import <draconicascension:aurora_params.glsl>
#endif

in vec3 crystalPos;
in vec3 viewPos;
in vec2 texCoord0;
#ifdef DA_BATCHED
// #260: one draw holds many crystals, so each one's colour and distance come from the vertex stage
flat in vec4 batchTierColour;
flat in float batchFar;
#define TierColour batchTierColour
#define Far batchFar
#endif

out vec4 fragColor;

const float PI = 3.14159265;
const float CELLS = 6.0;                            // cells round the crystal, and cells up before the web repeats

// normalize() is undefined for a zero vector (a flat pixel block); this one gives zero there instead
vec3 safeNormalize(vec3 v) {
    return v * inversesqrt(max(dot(v, v), 1e-30));
}

// cell number v (a whole number) brought into 0..5; the +0.5 keeps floor() off the exact edge, so GPU rounding in the
// division can't leave 6 as 6 instead of 0 (mod() can)
float wrapCell(float v) {
    return v - CELLS * floor((v + 0.5) / CELLS);
}

float hash(vec3 p) {
    p = fract(p * 0.3183099 + 0.1) * 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

void main() {
    vec3 p = crystalPos;
    float t = Time;
    vec3 bc = TierColour.rgb;

    // Flat facet normals from the slope of the position across the pixel; the crystal-space one turned outward.
    vec3 n = safeNormalize(cross(dFdx(p), dFdy(p)));
    if (dot(n, vec3(p.x, 0.0, p.z)) < 0.0) n = -n;
    vec3 nView = safeNormalize(cross(dFdx(viewPos), dFdy(viewPos)));
    vec3 toEye = normalize(-viewPos);
    float rim = pow(clamp(1.0 - abs(dot(nView, toEye)), 0.0, 1.0), 2.0);
    float lit = 0.55 + 0.45 * max(dot(n, normalize(vec3(0.4, 0.7, 0.6))), 0.0);

    // Far away the veins get wider and softer, so they don't flicker.
    float sharp = 1.0 - 0.55 * clamp(Far, 0.0, 1.0);

    float sway = fract(t / 12.0);                    // the veins sway once every 12 s
    float flow = fract(t / 60.0) * CELLS;            // the web climbs 6 cells a minute (0.1 cell a second)

    // atan(0, 0) is undefined: on the crystal's axis (the tips) any angle will do
    float ang = (abs(p.x) + abs(p.z) > 1e-6) ? atan(p.z, p.x) : 0.0;
    // surface coordinates: 6 cells round (seamless), about 3 up the crystal; the web repeats every 6 cells up, so the
    // flow can start again after 6 cells without a jump
    vec2 uv = vec2((ang + PI) / (2.0 * PI) * CELLS, p.y * 2.2 - flow);
    vec2 cell = floor(uv);
    vec2 fr = fract(uv);
    float d1 = 9.0, d2 = 9.0;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        vec2 g = vec2(float(i), float(j));
        vec2 id = vec2(wrapCell(cell.x + g.x), wrapCell(cell.y + g.y));
        float h1 = hash(vec3(id, 1.0)), h2 = hash(vec3(id, 2.0));
        vec2 o = 0.5 + 0.3 * sin(6.2831853 * (sway + vec2(h1, h2)));
        float d = length(g + o - fr);
        if (d < d1) { d2 = d1; d1 = d; } else if (d < d2) { d2 = d; }
    }
    // the mockup's smoothstep(0.12 / sharp, 0.0, x), written with the edges in order (GLSL leaves edge0 >= edge1
    // undefined) and a little softer
    float vein = 1.0 - smoothstep(0.0, 0.15 / sharp, d2 - d1);
    vec3 body = mix(bc * 0.22, bc.yzx * 0.12, smoothstep(-0.5, 0.5, p.y));
    vec3 c = body + bc * vein * 1.0 + vec3(1.0) * vein * vein * 0.15;
    c = c * lit + bc * rim * 0.7;

    float alpha = clamp(0.84 + 0.3 * rim + 0.1 * vein, 0.0, 1.0) * TierColour.a;
    fragColor = vec4(c, alpha);
}
