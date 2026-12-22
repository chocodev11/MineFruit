#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 eye;
out vec2 place;
flat out vec2 halfSize;

// UV0: place in pixels, counted from the middle of the eye, with x growing towards the side of the head
// UV1: half the size of the eye in 1/16 pixels
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    eye = Color;
    place = UV0;
    halfSize = vec2(UV1) / 16.0;
}
