#version 150

#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform float FogStart;
uniform float FogEnd;
uniform float GameTime;

out vec4 haki;
out vec2 uv;
out vec2 along;
out vec2 spot;
out vec4 licks;
flat out float blaze;

// UV1: place along the outline in 1/64 pixels and a number that tells the outlines apart
// UV2: place in the picture in 1/32 pixels, seen from the middle of the body part
// Normal: how much the light burns, from 0 to 1
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    float time = GameTime * 1200.0;
    float number = float(UV1.y) / 64.0;
    float breath = 0.88 + 0.12 * sin(time * 2.6 + number);
    haki = vec4(Color.rgb, Color.a * breath * linear_fog_fade(fog_distance(Position, FogShape), FogStart, FogEnd));
    uv = UV0;
    along = vec2(float(UV1.x) * 0.0005 + number * 0.37, fract(time * 0.17));
    spot = vec2(UV2) / 32.0;
    blaze = Normal.x;
    // two layers of noise that climb at their own speed, so the flames lick upwards
    float side = spot.x + number * 11.0;
    licks = vec4(side * 0.021, spot.y * 0.010 - fract(time * 0.30), side * 0.055 + 0.4, spot.y * 0.022 - fract(time * 0.55));
}
