#version 150
in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 u;
out vec4 k;
out vec3 tint;
void main() { u = UV0; k = Color; tint = Normal; gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0); }
