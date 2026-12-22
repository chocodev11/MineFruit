#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform vec4 ColorModulator;
uniform float Age;
uniform vec2 Size;
uniform vec2 Planes;

in vec3 place;
in vec2 uv;

out vec4 fragColor;

float away(float depth) {
    return 2.0 * Planes.x * Planes.y / (Planes.y + Planes.x - (depth * 2.0 - 1.0) * (Planes.y - Planes.x));
}

// An image of a player that crumbles pixel by pixel while it ages from 0 to 1. It goes into the same picture as the bodies, see
// minefruit_sense_body.fsh, but only where nothing hides it. Sampler1 is the depth of the world, Sampler2 noise.
void main() {
    vec4 skin = texture(Sampler0, uv);
    vec3 normal = normalize(cross(dFdx(place), dFdy(place)));
    float turned = 1.0 - abs(dot(normal, normalize(place)));
    float left = texture(Sampler2, floor(uv * 128.0) * 0.0237).r - (Age * 1.3 - 0.45);
    float own = away(gl_FragCoord.z);
    if (skin.a < 0.1 || left < 0.0 || own > away(texture(Sampler1, gl_FragCoord.xy / Size).r) + 0.02) {
        discard;
    }
    float shade = 0.45 + 0.35 * turned + 0.45 * dot(skin.rgb, vec3(0.3, 0.59, 0.11)) + 0.5 * smoothstep(0.16, 0.0, left);
    fragColor = vec4(ColorModulator.rgb * min(shade, 1.0), 0.6 + 0.4 * ColorModulator.a);
}
