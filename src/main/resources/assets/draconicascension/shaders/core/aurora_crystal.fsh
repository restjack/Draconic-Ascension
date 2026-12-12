#version 330

// DA's crystal shader, fragment stage. #441: "Heartbeat" (the owner's pick C, 2026-12-12) replaced the #174 aurora
// ribbons. A double heartbeat glow sits at the crystal's waist; with each beat a bright band runs out along both points
// to the tips. Same inputs, parameter block and file name as the aurora, so the Java side and the #260 batched draw are
// unchanged. The old aurora maths is still in tools/make_aurora_preview.py.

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

void main() {
    vec3 p = crystalPos;
    float t = Time;
    vec3 bc = TierColour.rgb;

    // Flat facet normals from the slope of the position across the pixel; the crystal-space one turned outward.
    vec3 n = normalize(cross(dFdx(p), dFdy(p)));
    if (dot(n, vec3(p.x, 0.0, p.z)) < 0.0) n = -n;
    vec3 nView = normalize(cross(dFdx(viewPos), dFdy(viewPos)));
    vec3 toEye = normalize(-viewPos);
    float rim = pow(1.0 - abs(dot(nView, toEye)), 2.0);
    float lit = 0.55 + 0.45 * max(dot(n, normalize(vec3(0.4, 0.7, 0.6))), 0.0);

    // Far away the band gets wider and softer, so it doesn't flicker.
    float sharp = 1.0 - 0.55 * clamp(Far, 0.0, 1.0);

    float a = abs(p.y) / 0.75;                       // 0 at the waist, 1 at the tips (crystal.obj points at y +-0.75)
    float ph = fract(t / 1.3);                       // one beat every 1.3 s
    float beat = exp(-ph * 12.0) + 0.6 * step(0.2, ph) * exp(-(ph - 0.2) * 12.0);
    float core = exp(-a * 3.0);
    float w = a - ph * 1.25;                         // band moving out from the waist
    // the mockup's smoothstep(0.12 / sharp, 0.0, x), written with the edges in order (GLSL leaves edge0 >= edge1 undefined)
    float band = (1.0 - smoothstep(0.0, 0.12 / sharp, abs(w))) * (1.0 - ph);

    vec3 c = bc * 0.12 + bc * core * (0.5 + beat) * 1.2 + mix(bc, vec3(1.0), 0.4) * band * 1.1 + vec3(1.0) * core * beat * 0.25;
    c = c * lit + bc * rim * 0.7;

    float alpha = clamp(0.82 + 0.3 * rim + 0.2 * band, 0.0, 1.0) * TierColour.a;
    fragColor = vec4(c, alpha);
}
