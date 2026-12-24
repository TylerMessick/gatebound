#version 150
in vec3 Position;
uniform mat4 Mat;   // world, seen from the eye, to screen
out vec3 at;
void main() { at = Position; gl_Position = Mat * vec4(Position, 1.0); }
