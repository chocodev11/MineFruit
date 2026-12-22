#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4 ColorModulator;
uniform mat4 ToWorld;
uniform vec3 Middle;
uniform float Radius;

in vec2 uv;

out vec4 fragColor;

// A sphere that grows around the player and lights up whatever it passes. Sampler0 is the depth of the world, Sampler1 noise.
void main() {
    float depth = texture(Sampler0, uv).r;
    vec4 at = ToWorld * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    vec3 way = at.xyz / at.w - Middle;
    float behind = Radius - length(way);
    float sky = step(depth, 0.99999);
    float noise = texture(Sampler1, way.xz * 0.035 + way.y * 0.021).r;
    float line = exp(-behind * behind * 9.0);
    float tail = step(0.0, behind) * exp(-behind * 0.42);
    // thin echoes run after the front
    float echo = pow(0.5 + 0.5 * cos(behind * 3.4), 12.0) * tail;
    float light = line * (0.55 + 0.45 * noise) + echo * 0.34 * noise + tail * 0.10 * smoothstep(0.35, 0.8, noise);
    fragColor = vec4(ColorModulator.rgb * light * sky * ColorModulator.a, 0.0);
}
