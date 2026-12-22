#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform mat4 ProjMat;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float Detail;

in vec3 place;
in vec3 facing;
in vec2 uv;
in vec2 face;
in float front;
in float vertexDistance;
flat in vec2 halfSize;
flat in float hurt;
flat in float flare;
flat in vec3 haki;
flat in vec3 light;
flat in float time;
flat in vec2 turn;
flat in vec4 arc;

out vec4 fragColor;

// directions in which the two coordinates grow on the surface
mat2x3 frame(vec2 c) {
    vec3 px = dFdx(place);
    vec3 py = dFdy(place);
    vec2 cx = dFdx(c);
    vec2 cy = dFdy(c);
    float side = sign(cx.x * cy.y - cx.y * cy.x);
    return mat2x3(normalize((px * cy.y - py * cx.y) * side + 1.0e-9), normalize((py * cx.x - px * cy.x) * side + 1.0e-9));
}

float grey(vec3 color) {
    return dot(color, vec3(0.3, 0.59, 0.11));
}

// what the metal mirrors: a dark room with a strip of light above that slowly goes round, and a faint one below
float room(vec3 r) {
    float around = (2.0 * r.x * r.z * turn.x + (r.x * r.x - r.z * r.z) * turn.y) / (r.x * r.x + r.z * r.z + 1.0e-4);
    float strip = smoothstep(0.05, 0.36, r.y) * smoothstep(0.80, 0.46, r.y) * (0.55 + 0.45 * around);
    float low = smoothstep(-0.60, -0.38, r.y) * smoothstep(-0.10, -0.32, r.y);
    return strip * 0.8 + low * 0.18 + 0.08 * smoothstep(-0.5, 1.0, r.y);
}

// Sampler1 holds noise in red and in green how far the next arc is, 4 pixels to either side; it repeats after 100 pixels.
// Fragments are only thrown away at the end, because their neighbours still need them for the derivatives. Detail is 0 for fast graphics,
// which leave out the engraving, the wave and the arcs, 1 for fancy and 2 for fabulous ones, which have more arcs.
void main() {
    vec4 skin = texture(Sampler0, uv);
    float detail = grey(skin.rgb);
    float pixel = max(fwidth(face.x), fwidth(face.y));
    bool box = halfSize.x > 0.0;
    vec3 view = ProjMat[3][3] > 0.5 ? vec3(0.0, 0.0, 1.0) : normalize(-place);
    vec3 normal = normalize(facing);
    vec3 bright = mix(haki, vec3(1.0), 0.4);
    float edge = 0.0;
    if (box) {
        // the picture of the skin is engraved in the metal, and every limb reads as a rounded body with bevelled edges
        mat2x3 along = frame(face);
        ivec2 texel = ivec2(uv * vec2(textureSize(Sampler0, 0)));
        vec2 slope = vec2(0.0);
        if (Detail > 0.5) {
            slope = vec2(grey(texelFetch(Sampler0, max(texel - ivec2(1, 0), 0), 0).rgb), grey(texelFetch(Sampler0, max(texel - ivec2(0, 1), 0), 0).rgb)) - detail;
        }
        vec2 gap = halfSize - abs(face);
        vec2 tilt = face / halfSize * vec2(0.5, 0.2) + smoothstep(vec2(0.9), vec2(0.0), gap) * 0.7 * sign(face) + slope * 0.16;
        normal = normalize(normal + along[0] * tilt.x + along[1] * tilt.y);

        float d = min(gap.x, gap.y);
        float width = max(0.12, pixel * 0.7);
        edge = min(1.0, min(halfSize.x, halfSize.y) * 0.6);
        edge *= exp(-d * d / (width * width)) * min(1.0, 0.12 / width) * 0.42 + exp(-d * 1.3) * 0.16;
    }
    float facingView = dot(normal, view);
    float turned = 1.0 - min(abs(facingView), 1.0);
    float rim = turned * turned * turned;

    // a wave of energy climbs over body and blade
    float wave = Detail < 0.5 ? 0.0 : max(0.0, cos((box ? face.y : face.x + face.y) * 0.16 + (box ? time : -time) * 2.4));
    wave *= wave;
    wave *= wave;
    wave *= wave;

    vec3 metal = box ? vec3(0.010) + haki * 0.010 + detail * mix(vec3(0.10), haki * 0.12, 0.4)
            : mix(skin.rgb, detail * haki * 1.3, 0.55) * 0.24 + 0.01;
    vec3 mirror = room(2.0 * facingView * normal - view) * mix(vec3(1.0), haki, 0.35) * (box ? 0.40 + 0.60 * rim : 0.22 + 0.5 * rim);
    vec3 color = (metal + mirror) * (light * 0.88 + 0.12);

    vec3 glow = haki * rim * (box ? 0.75 : 0.4) + bright * edge;
    glow *= 1.0 + wave * 0.7 + flare;
    glow += bright * (wave * (box ? 0.05 : 0.10 + 0.35 * detail) + flare * (0.05 + 0.22 * detail));

    if (arc.w > 0.0 && Detail > 0.5) {
        float run = box ? face.y + halfSize.y : face.y;
        float away = abs(texture(Sampler1, face * 0.01 + arc.xy + facing.xz * 0.13).g - 0.5) * 8.0;
        float seen = arc.w * smoothstep(arc.z, arc.z - 5.0, run);
        glow += (bright * exp(-away * away * 40.0) * min(1.0, 0.16 / pixel) * 1.3 + haki * exp(-away * 2.2) * 0.45) * seen;
        if (Detail > 1.5) {
            // thin branches between the arcs
            away = abs(texture(Sampler1, face.yx * 0.017 + arc.yx + facing.zx * 0.21).g - 0.5) * 5.0;
            glow += (bright * exp(-away * away * 60.0) * min(1.0, 0.12 / pixel) * 0.7 + haki * exp(-away * 3.0) * 0.18) * seen;
        }
    }

    // the aura eats its way over the body with a ragged, burning border
    bool gone = skin.a < 0.1;
    if (front < 15.0) {
        float left = front - texture(Sampler1, floor(face * 2.0) * 0.025 + vec2(0.0, time * 0.12)).r * 3.0;
        gone = gone || left < 0.0;
        left = max(left, 0.0);
        glow += bright * exp(-left * 1.3) * 1.3 + haki * exp(-left * 0.35) * 0.45;
    }
    if (gone) {
        discard;
    }
    color = mix(color + glow, vec3(1.0, 0.0, 0.0), hurt * 0.4);
    fragColor = linear_fog(vec4(color, 1.0) * ColorModulator, vertexDistance, FogStart, FogEnd, FogColor);
}
