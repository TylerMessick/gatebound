#version 150
uniform sampler2D Sampler0;
uniform vec2 Step;
in vec2 uv;
out vec4 fragColor;
void main() {
    vec3 c = texture(Sampler0, uv).rgb * .1964;
    c += (texture(Sampler0, uv + Step * 1.41).rgb + texture(Sampler0, uv - Step * 1.41).rgb) * .2969;
    c += (texture(Sampler0, uv + Step * 3.29).rgb + texture(Sampler0, uv - Step * 3.29).rgb) * .0945;
    c += (texture(Sampler0, uv + Step * 5.2).rgb + texture(Sampler0, uv - Step * 5.2).rgb) * .0104;
    fragColor = vec4(c, 1.);
}
