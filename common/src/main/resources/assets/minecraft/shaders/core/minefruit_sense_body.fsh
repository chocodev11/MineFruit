#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec2 Size;
uniform vec2 Planes;

in vec3 place;
in vec2 uv;
flat in vec4 sense;

out vec4 fragColor;

float away(float depth) {
    return 2.0 * Planes.x * Planes.y / (Planes.y + Planes.x - (depth * 2.0 - 1.0) * (Planes.y - Planes.x));
}

// Sampler1 is the depth of the world. The result holds the shaded colour of a body, and in alpha its strength: up to 0.45 where it can be
// seen anyway, and from 0.6 on where something hides it.
void main() {
    vec4 skin = texture(Sampler0, uv);
    vec3 normal = normalize(cross(dFdx(place), dFdy(place)));
    float turned = 1.0 - abs(dot(normal, normalize(place)));
    float own = away(gl_FragCoord.z);
    bool hidden = own > away(texture(Sampler1, gl_FragCoord.xy / Size).r) + 0.08 + own * 0.012;
    if (skin.a < 0.1) {
        discard;
    }
    float shade = 0.34 + 0.40 * turned + 0.40 * dot(skin.rgb, vec3(0.3, 0.59, 0.11));
    fragColor = vec4(sense.rgb * shade, hidden ? 0.6 + 0.4 * sense.a : 0.2 + 0.25 * sense.a);
}
