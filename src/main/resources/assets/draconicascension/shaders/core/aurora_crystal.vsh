#version 330

// DA's crystal shader (#174), vertex stage: passes the position in the crystal's own space and in view space on to
// the fragment stage, which draws the look (the caustic veins since #441).
// DA_BATCHED (#260): many crystals in one draw; each vertex reads its crystal's entry (UV0.x) instead of the shared
// block, and hands the crystal's colour and distance to the fragment stage. The maths is the same.

#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#ifdef DA_BATCHED
#moj_import <draconicascension:aurora_batch_params.glsl>
#else
#moj_import <draconicascension:aurora_params.glsl>
#endif

in vec3 Position;
in vec2 UV0;

out vec3 crystalPos;
out vec3 viewPos;
out vec2 texCoord0;
#ifdef DA_BATCHED
flat out vec4 batchTierColour;
flat out float batchFar;
#endif

void main() {
#ifdef DA_BATCHED
    AuroraCrystal crystal = Crystals[int(UV0.x)];
    vec4 view = ModelViewMat * crystal.ModelMat * vec4(Position, 1.0);
    // LocalMat was the identity or a y flip: the same position, y times 1 or -1
    vec3 local = vec3(Position.x, Position.y * crystal.FarFlip.y, Position.z);
    batchTierColour = crystal.TierColour;
    batchFar = crystal.FarFlip.x;
#else
    vec4 view = ModelViewMat * ModelMat * vec4(Position, 1.0);
    vec3 local = (LocalMat * vec4(Position, 1.0)).xyz;
#endif
    gl_Position = ProjMat * view;
    viewPos = view.xyz;
    crystalPos = local;
    texCoord0 = UV0;
}
