#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform mat4 ToWorld;
uniform vec3 Middle;
uniform float Radius;
uniform vec2 Amount;

in vec2 uv;

out vec4 fragColor;

const vec3 TINT = vec3(0.50, 0.95, 1.08);

// The world as the aura sees it: paler and bluish, more so at the edge of the screen than in the middle (Amount). Sampler0 is the picture
// of the world, Sampler1 its depth.
void main() {
    vec3 color = texture(Sampler0, uv).rgb;
    vec2 far = abs(uv - 0.5) * 2.0;
    float amount = mix(Amount.x, Amount.y, smoothstep(0.45, 1.30, length(far)));
    if (Radius >= 0.0) {
        // the wave brings the colour with it
        float depth = texture(Sampler1, uv).r;
        vec4 at = ToWorld * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
        amount *= smoothstep(0.0, 5.0, Radius - min(length(at.xyz / at.w - Middle), 34.0));
    }
    float top = max(color.r, max(color.g, color.b));
    float low = min(color.r, min(color.g, color.b));
    // skills, fire and all else that glows keeps its colour
    float vivid = smoothstep(0.62, 0.95, top) * smoothstep(0.35, 0.75, (top - low) / max(top, 0.01));
    float light = dot(color, vec3(0.299, 0.587, 0.114));
    vivid = max(vivid, smoothstep(0.93, 1.0, light) * 0.8);
    // the dark gets easier to see through, but what is black stays black
    vec3 seen = light * TINT * (0.86 + 0.8 * exp(-light * 9.0));
    fragColor = vec4(mix(color, seen, amount * (1.0 - 0.85 * vivid)), 1.0);
}
