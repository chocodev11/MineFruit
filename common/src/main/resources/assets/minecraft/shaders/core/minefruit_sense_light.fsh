#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4 ColorModulator;
uniform float GameTime;
uniform vec2 Size;
uniform float Reach;
uniform float Detail;

in vec2 uv;

out vec4 fragColor;

const vec2 WAYS[8] = vec2[](vec2(1.0, 0.0), vec2(0.7071, 0.7071), vec2(0.0, 1.0), vec2(-0.7071, 0.7071),
        vec2(-1.0, 0.0), vec2(-0.7071, -0.7071), vec2(0.0, -1.0), vec2(0.7071, -0.7071));

float strength(float a) {
    return clamp(a < 0.53 ? (a - 0.2) * 4.0 : (a - 0.6) * 2.5, 0.0, 1.0);
}

vec3 hue(vec3 color) {
    return color / max(max(color.r, color.g), max(color.b, 0.01));
}

// Turns the picture of the bodies (see minefruit_sense_body.fsh) into light: a line and a glow around each, and a figure of light where
// the world hides them. A wave is in the picture as well, with an alpha of 0.
void main() {
    vec4 here = texture(Sampler0, uv);
    bool body = here.a > 0.1;
    vec3 colors = vec3(0.0);
    float line = 0.0;
    float glow = 0.0;
    float open = 0.0;
    float sum = 0.0;
    int step = Detail > 0.5 ? 1 : 2;
    int rings = Detail > 1.5 ? 4 : 3;
    for (int ring = 0; ring < rings; ring++) {
        float radius = ring == 0 ? 1.0 : ring == 1 ? Reach * 0.38 : ring == 2 ? Reach : Reach * 2.0;
        float weight = ring == 0 ? 0.0 : ring == 1 ? 0.5 : ring == 2 ? 0.35 : 0.22;
        // the second ring is turned by half a step, so the glow does not show its samples
        float turn = ring == 2 ? 0.3827 : 0.0;
        for (int i = 0; i < 8; i += step) {
            vec2 way = WAYS[i] * sqrt(1.0 - turn * turn) + vec2(-WAYS[i].y, WAYS[i].x) * turn;
            vec4 there = texture(Sampler0, uv + way * radius / Size);
            if (there.a > 0.1) {
                float s = strength(there.a);
                colors += hue(there.rgb) * (s + 0.01);
                sum += s + 0.01;
                line = ring == 0 ? max(line, s) : line;
                glow += weight * s * float(step) * 0.125;
            } else {
                open += weight * float(step) * 0.125;
            }
        }
    }
    vec4 light = vec4(0.0);
    if (body) {
        float s = strength(here.a);
        vec3 color = hue(here.rgb);
        if (here.a > 0.53) {
            // energy drifts upwards through the figure
            float drift = texture(Sampler1, vec2(uv.x * Size.x / Size.y * 5.0, uv.y * 1.6 - GameTime * 220.0)).r;
            light.rgb = here.rgb * (0.24 + 0.48 * drift * drift + 0.14 * s) * (0.5 + 0.8 * s) + color * open * open * 1.7 * s;
            light.a = 0.70 * smoothstep(0.0, 0.4, s);
        } else {
            light.rgb = color * open * 0.75 * s;
            light.a = open * 0.35 * s;
        }
    } else if (sum > 0.0) {
        vec3 color = colors / sum;
        light.rgb = mix(color, vec3(1.0), 0.22 * line) * line * 0.85 + color * glow * 0.8;
        light.a = line * 0.6 + glow * 0.3;
    }
    if (!body) {
        light.rgb += here.rgb;
        light.a = max(light.a, max(here.g, here.b) * 0.35);
    }
    // the edge of the screen lights up when the aura saves the player
    vec2 far = abs(uv - 0.5) * 2.0;
    float edge = smoothstep(0.70, 1.35, length(far * vec2(0.95, 1.0))) * ColorModulator.a;
    light.rgb += ColorModulator.rgb * edge * 0.6;
    light.a = min(1.0, light.a + edge * 0.35);
    fragColor = light;
}
