#version 330

// DA's crystal parts from GPU buffers (#359), vertex stage. Minecraft's own entity vertex shader (core/entity.vsh,
// 26.1.2) line for line, except that the part's vertices stay in the part's own space in the buffer and are placed
// here: PartModel is the pose the old path moved them by on the CPU (the block's place and the part's turn), PartNormal
// its normal matrix. The normal is then rounded to the byte the old path wrote (BufferBuilder: (int) (n * 127)), so the
// light from Light0 / Light1 is the same. Colour, overlay and light come from the buffer as before, except for a tinted
// part (#425, PartFlags.y): there every vertex takes PartTint as its colour and PartFlags.zw as its light, as the old
// path wrote them (CachedGeo.submitTinted). The fragment stage is Minecraft's core/entity.fsh, unchanged.

#moj_import <minecraft:light.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:sample_lightmap.glsl>

layout(std140) uniform DASteel {
    mat4 PartModel;
    mat4 PartNormal;
    vec4 PartFlags; // x: 1 when the pose's normals are trusted (PoseStack.Pose), so not normalised again; y: 1 when tinted; zw: the tint's light
    vec4 PartTint; // a tinted part's colour (R, G, B, A from 0 to 1)
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

#ifndef NO_OVERLAY
uniform sampler2D Sampler1;
#endif

#ifndef EMISSIVE
uniform sampler2D Sampler2;
#endif

out float sphericalVertexDistance;
out float cylindricalVertexDistance;

#ifdef PER_FACE_LIGHTING
out vec4 vertexPerFaceColorBack;
out vec4 vertexPerFaceColorFront;
#else
out vec4 vertexColor;
#endif

#ifndef EMISSIVE
out vec4 lightMapColor;
#endif

#ifndef NO_OVERLAY
out vec4 overlayColor;
#endif

out vec2 texCoord0;

void main() {
    bool tinted = PartFlags.y > 0.5;
    vec4 color = tinted ? PartTint : Color;
    ivec2 light2 = tinted ? ivec2(PartFlags.zw) : UV2;
    vec3 pos = (PartModel * vec4(Position, 1.0)).xyz;
    vec3 normal = mat3(PartNormal) * Normal;
    if (PartFlags.x < 0.5) {
        normal = normalize(normal);
    }
    normal = trunc(clamp(normal, -1.0, 1.0) * 127.0) / 127.0;

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);

#ifdef PER_FACE_LIGHTING
    vec2 light = minecraft_compute_light(Light0_Direction, Light1_Direction, normal);
    vertexPerFaceColorBack = minecraft_mix_light_separate(-light, color);
    vertexPerFaceColorFront = minecraft_mix_light_separate(light, color);
#elif defined(NO_CARDINAL_LIGHTING)
    vertexColor = color;
#else
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, normal, color);
#endif

#ifndef EMISSIVE
    lightMapColor = sample_lightmap(Sampler2, light2);
#endif

#ifndef NO_OVERLAY
    overlayColor = texelFetch(Sampler1, UV1, 0);
#endif

    texCoord0 = UV0;

#ifdef APPLY_TEXTURE_MATRIX
    texCoord0 = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
#endif
}
