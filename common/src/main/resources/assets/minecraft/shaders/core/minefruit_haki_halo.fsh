#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4 ColorModulator;

in vec4 haki;
in vec2 uv;
in vec2 along;
in vec2 spot;
in vec4 licks;
flat in float blaze;

out vec4 fragColor;

// The alpha of Sampler0 is the square of how near the body is.
vec4 calm() {
    float near = sqrt(texture(Sampler0, uv).a);
    // tongues of light run outwards, thinner the further they get
    float tongue = texture(Sampler1, vec2(along.x, near * 0.17 + along.y)).r;
    float flame = smoothstep(0.0, 0.8, near * 1.5 - (1.0 - tongue) * 0.8);
    float soft = near * near * 0.42 + near * flame * 0.55;
    float line = smoothstep(0.86, 0.97, near);
    vec3 color = haki.rgb * soft * 0.72 + mix(haki.rgb, vec3(1.0), 0.25) * line * 0.60;
    return vec4(color, min(1.0, soft * 0.5 + line * 0.5));
}

// White hot at the metal, then two tones of the colour, and a sharp bright outline where the flames end.
vec4 flames() {
    float soften = max(0.02, (fwidth(spot.x) + fwidth(spot.y)) * 0.07);
    float away = length(uv) * 0.9;
    float left = texture(Sampler1, licks.xy).r * 0.90 + texture(Sampler1, licks.zw).r * 0.35 - 0.12 - away;
    float inside = smoothstep(-soften, soften, left);
    float outline = inside * smoothstep(0.15 + soften, 0.07, left);
    float inner = smoothstep(0.32 - soften, 0.32 + soften, left);
    float core = smoothstep(0.20, 0.06, away);
    float body = inside * (0.40 + 0.22 * blaze);
    return vec4(haki.rgb * (body + inner * 0.16) + mix(haki.rgb, vec3(1.0), 0.32) * outline * 0.55 + mix(haki.rgb, vec3(1.0), 0.85) * core * 0.85,
            min(1.0, body + outline * 0.45 + core * 0.6));
}

// Sampler1 holds noise in red. Alpha takes some of the background away, so the colour also shows against a bright sky. Blaze is the same all
// over a body part, so only one of the two kinds of light has to be worked out, except in the short moment when the flames start.
void main() {
    vec4 light = blaze < 0.15 ? calm() : flames();
    if (blaze > 0.0 && blaze < 0.15) {
        light = mix(light, flames(), blaze / 0.15);
    }
    fragColor = light * haki.a * ColorModulator;
}
