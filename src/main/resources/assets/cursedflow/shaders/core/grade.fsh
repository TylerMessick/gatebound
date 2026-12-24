#version 150
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform float Glow;
uniform float Flash;
uniform float Impact; // smears the picture outward and splits colours
uniform float Frame;  // 1 = ink frame, 2 = inverted ink frame
uniform float Vig;
uniform float Time;
in vec2 uv;
out vec4 fragColor;
void main() {
    vec2 c = uv - .5;
    vec3 col;
    if (Impact > .003) {
        col = vec3(0.);
        for (int i = 0; i < 8; i++) {
            float s = float(i) / 7. * Impact * .09;
            col.r += texture(Sampler0, uv - c * s * 1.25).r;
            col.g += texture(Sampler0, uv - c * s).g;
            col.b += texture(Sampler0, uv - c * s * .72).b;
        }
        col /= 8.;
    } else col = texture(Sampler0, uv).rgb;
    col += (texture(Sampler1, uv).rgb * .75 + texture(Sampler2, uv).rgb * .85) * Glow;
    if (Frame > .5) {
        float l = dot(texture(Sampler0, uv).rgb, vec3(.33));
        float ang = atan(c.y, c.x) * 34.;
        float line = step(.80, fract(sin(floor(ang) * 91.7 + floor(Time * 30.)) * 4375.5)) * smoothstep(.25, .6, length(c));
        float b = max(smoothstep(.40, .46, l), line);
        if (Frame > 6.5) { // three of a kind
            col = mix(vec3(.20, .05, .0), vec3(1., .72, .16), smoothstep(.10, .60, l + line * .4)) + vec3(1., .95, .75) * smoothstep(.62, .95, l) * .8;
        } else if (Frame > 5.5) { // Purple: nothing but violet and white
            col = mix(vec3(.05, .0, .11), vec3(.66, .24, 1.), smoothstep(.12, .62, l + line * .35)) + vec3(1., .85, 1.) * smoothstep(.66, .96, l) * .8;
        } else if (Frame > 4.5) { // the cut: black shapes on blood red
            col = mix(vec3(.90, .035, .05), vec3(.012, .0, .003), 1. - b);
        } else if (Frame > 3.5) { // fire: the whole picture caught in its light
            col = mix(vec3(.05, .006, .0), vec3(1., .50, .12), smoothstep(.10, .62, l + line * .3)) + vec3(1., .9, .6) * smoothstep(.70, .98, l) * .7;
        } else if (Frame > 2.5) { // Black Flash: everything goes black, the shapes stay in red
            float r = max(smoothstep(.30, .62, l), line * .9);
            col = mix(vec3(.02, .0, .012), vec3(.93, .05, .09), r) + vec3(1., .75, .72) * smoothstep(.80, .97, l) * .8;
        } else col = Frame > 1.5 ? vec3(1. - b) * vec3(.93, .97, 1.) : vec3(b) * vec3(.93, .97, 1.);
    }
    col *= 1. - Vig * smoothstep(.25, .85, length(c * vec2(1.15, 1.)));
    col += Flash * vec3(.82, .93, 1.);
    fragColor = vec4(col, 1.);
}
