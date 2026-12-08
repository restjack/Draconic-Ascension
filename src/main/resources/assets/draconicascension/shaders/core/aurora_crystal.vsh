#version 330

// DA's aurora crystal (#174), vertex stage: passes the position in the crystal's own space and in view space on to
// the fragment stage, which draws the ribbons.

#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <draconicascension:aurora_params.glsl>

in vec3 Position;
in vec2 UV0;

out vec3 crystalPos;
out vec3 viewPos;
out vec2 texCoord0;

void main() {
    vec4 view = ModelViewMat * ModelMat * vec4(Position, 1.0);
    gl_Position = ProjMat * view;
    viewPos = view.xyz;
    crystalPos = (LocalMat * vec4(Position, 1.0)).xyz;
    texCoord0 = UV0;
}
