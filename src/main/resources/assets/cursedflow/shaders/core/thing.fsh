#version 150
in vec3 lp;
in vec3 nn;
in vec4 col;
out vec4 fragColor;
void main() { fragColor = vec4(col.rgb * (.55 + .45 * max(0., dot(normalize(nn), normalize(vec3(.3, .9, .4))))), 1.); }
