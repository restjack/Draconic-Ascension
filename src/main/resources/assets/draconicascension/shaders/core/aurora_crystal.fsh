#version 330

// DA's aurora crystal (#174), fragment stage: two wavy light ribbons in the tier colour wrap the crystal and drift up,
// over a dim body with a bright rim. Logic from the owner's approved mockup (issue #174, 2026-12-08); a preview of the
// same maths is tools/make_aurora_preview.py.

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

    // Far away the ribbons get wider and softer, so they don't flicker.
    float sharp = 1.0 - 0.55 * clamp(Far, 0.0, 1.0);

    float ang = atan(p.z, p.x);
    float wave = sin(ang * 3.0 + t * 1.2 + p.y * 4.0) * 0.12 + sin(ang * 5.0 - t * 0.8) * 0.05;
    float x1 = fract(p.y * 1.1 + wave - t * 0.22) - 0.5;
    float a1 = exp(-x1 * x1 * 90.0 * sharp);
    float x2 = fract(p.y * 1.1 + wave * 1.6 - t * 0.22 + 0.33) - 0.5;
    float a2 = exp(-x2 * x2 * 140.0 * sharp);
    vec3 second = mix(bc, bc.zxy, 0.45);

    vec3 c = bc * 0.14 + bc * a1 * 1.7 + second * a2 * 1.3 + vec3(1.0) * a1 * a1 * 0.35;
    float rim = pow(1.0 - abs(dot(nView, toEye)), 2.0);
    float lit = 0.55 + 0.45 * max(dot(n, normalize(vec3(0.4, 0.7, 0.6))), 0.0);
    c = c * lit + bc * rim * 0.9;

    float alpha = clamp(0.82 + 0.18 * max(a1, a2) + 0.3 * rim, 0.0, 1.0) * TierColour.a;
    fragColor = vec4(c, alpha);
}
