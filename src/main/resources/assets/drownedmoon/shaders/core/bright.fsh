#version 150
uniform sampler2D Sampler0;
uniform float Cut;
in vec2 uv;
out vec4 fragColor;
void main() {
    vec2 p = 1. / vec2(textureSize(Sampler0, 0));
    vec3 c = vec3(0.);
    for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) c += texture(Sampler0, uv + vec2(x, y) * p).rgb;
    c *= .25;
    float l = max(c.r, max(c.g, c.b));
    fragColor = vec4(c * smoothstep(Cut, Cut + .25, l), 1.);
}
