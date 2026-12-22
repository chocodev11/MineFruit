#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform float GameTime;

out vec3 place;
out vec3 facing;
out vec2 uv;
out vec2 face;
out float front;
out float vertexDistance;
flat out vec2 halfSize;
flat out float hurt;
flat out float flare;
flat out vec3 haki;
flat out vec3 light;
flat out float time;
flat out vec2 turn;
flat out vec4 arc;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

// UV1: place on the face in 1/64 pixels, counted from its middle
// UV2: half the size of the face in quarters of a pixel, then light, then on one side whether the player is hurt and a number that
// tells the parts of the model apart, on the other side how much the aura flares up
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    place = Position;
    facing = Normal;
    uv = UV0;
    face = vec2(UV1) / 64.0;
    front = (Color.a * 255.0 - 127.0) / 8.0;
    vertexDistance = fog_distance(Position, FogShape);
    halfSize = vec2(UV2 & 255) / 4.0;
    hurt = float(UV2.x >> 12 & 1);
    flare = float(UV2.y >> 12 & 15) / 15.0;
    haki = Color.rgb;
    light = minecraft_sample_lightmap(Sampler2, (UV2 >> 8 & 15) * 16).rgb;
    time = GameTime * 1200.0;
    turn = vec2(cos(time * 0.7), sin(time * 0.7));

    // Every part of the body is struck by lightning of its own now and then: it shoots along the part, flickers and dies down.
    // arc: place of the strike in the sheet, how far it has come in pixels, and its strength
    float number = float(UV2.x >> 13 & 7);
    float clock = time * 1.3 + number * 0.377;
    float strike = floor(clock);
    float since = fract(clock);
    float alive = step(0.42, hash(vec2(strike, number + 3.0))) * max(0.0, 1.0 - since * 1.7) * (0.72 + 0.28 * sin(since * 75.0));
    float quick = floor(time * 11.0);
    arc = vec4(hash(vec2(strike, number)), hash(vec2(number, strike + 7.0)), since * 90.0, alive);
    if (flare * 0.9 > alive) {
        arc = vec4(hash(vec2(quick, number)), hash(vec2(number, quick + 7.0)), 1000.0, flare * 0.9);
    }
}
