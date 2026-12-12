// DA's aurora crystal shader (#174): the 176-byte parameter block as this shader reads it. Brandon's Core's BCShader
// owns the buffer (name BCParams, same size); the Java side is client/AuroraShader, the offsets client/AuroraLayout.
layout(std140) uniform BCParams {
    mat4 ModelMat;    // 0: where the crystal sits (Brandon's Core puts the pose here at draw time)
    vec4 TierColour;  // 64: rgb = the crystal's tier colour, a = strength
    ivec4 Unused0;    // 80: Brandon's Core's UV overrides, not read here
    float Time;       // 96: seconds
    float Far;        // 100: 0 = close, 1 = far away (the heartbeat band gets softer)
    float Unused1;    // 104
    float Unused2;    // 108
    mat4 LocalMat;    // 112: vertex position to the crystal's own space (y = up along the crystal)
};
