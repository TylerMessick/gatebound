#version 150
in vec3 Position;
in vec4 Color;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 lp;
out vec3 nn;
out vec4 col;
void main() { lp = Position; nn = Normal; col = Color; gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0); }
