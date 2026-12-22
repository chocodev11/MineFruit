#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 place;
out vec2 uv;

void main() {
    vec4 at = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * at;

    place = at.xyz;
    uv = UV0;
}
