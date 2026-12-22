#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 place;
out vec2 uv;
flat out vec4 sense;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    place = Position;
    uv = UV0;
    sense = Color;
}
