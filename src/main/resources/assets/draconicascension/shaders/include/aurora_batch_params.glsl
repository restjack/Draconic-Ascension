// DA's aurora crystal shader, batched draw (#260): Brandon's Core's 176-byte block (aurora_params.glsl; only Time is
// read here), then one entry per crystal. The Java side is client/AuroraBatchLayout; UV0.x of a vertex is its entry.
struct AuroraCrystal {
    mat4 ModelMat;    // where the crystal sits (the pose the old per-crystal draw put at offset 0)
    vec4 TierColour;  // rgb = the crystal's tier colour, a = strength
    vec4 FarFlip;     // x = 0 close .. 1 far away; y = 1, or -1 when the crystal is drawn upside down
};
layout(std140) uniform BCParams {
    mat4 SharedModelMat;    // 0: not read (each crystal has its own)
    vec4 SharedTierColour;  // 64: not read
    ivec4 Unused0;          // 80
    float Time;             // 96: seconds
    float SharedFar;        // 100: not read
    float Unused1;          // 104
    float Unused2;          // 108
    mat4 SharedLocalMat;    // 112: not read
    AuroraCrystal Crystals[AURORA_SLOTS]; // 176
};
