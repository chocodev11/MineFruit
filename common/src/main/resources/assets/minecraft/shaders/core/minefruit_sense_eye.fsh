#version 150

uniform vec4 ColorModulator;
uniform float GameTime;

in vec4 eye;
in vec2 place;
flat in vec2 halfSize;

out vec4 fragColor;

void main() {
    vec2 gap = max(abs(place) - halfSize, 0.0);
    float core = 1.0 - step(0.001, max(gap.x, gap.y));
    float breath = 0.9 + 0.1 * sin(GameTime * 1200.0 * 3.1);
    // the light is drawn out towards the side of the head
    float side = place.x > 0.0 ? 0.55 : 1.3;
    vec2 far = vec2(gap.x * side, gap.y * 1.5);
    float glow = exp(-dot(far, far) * 1.1) * 0.55 * breath;
    vec2 streak = vec2(max(0.0, place.x) / (halfSize.x + 3.0), place.y / 0.55);
    glow += exp(-streak.y * streak.y) * max(0.0, 1.0 - streak.x) * step(0.0, place.x) * 0.5 * breath;
    // nothing is left at the border of the face that carries the light
    vec2 border = 1.0 - gap / vec2(3.0, 2.0);
    glow *= smoothstep(0.0, 0.35, min(border.x, border.y));
    vec2 middle = place / halfSize;
    vec3 color = mix(eye.rgb, vec3(1.0), 0.15 + 0.7 * exp(-dot(middle, middle) * 1.3)) * core + eye.rgb * glow * (1.0 - core);
    fragColor = vec4(color, core * 0.95 + glow * 0.4 * (1.0 - core)) * eye.a * ColorModulator;
}
