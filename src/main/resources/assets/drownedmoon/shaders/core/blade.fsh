#version 150
in vec2 u;
in vec4 k; // r reveal, g life, b kind (0 blade, .5 star, 1 ring), a tint
out vec4 fragColor;
float h(vec2 p) { return fract(sin(dot(p, vec2(12.98, 78.23))) * 43758.54); }
void main() {
    vec3 tint = mix(vec3(.30, .62, 1.), vec3(1., .55, .2), step(.5, k.a) * 0.);
    if (k.b > .75) { // shock ring
        float r = length(u * 2. - 1.);
        float a = smoothstep(.72, .97, r) * smoothstep(1., .97, r) * k.g;
        fragColor = vec4((vec3(.8, .92, 1.) * a + tint * a * .6), a * .25);
        return;
    }
    if (k.b > .25) { // four-point glint
        vec2 q = abs(u * 2. - 1.);
        float s = max(0., 1. - (q.x + q.y * 9.)) + max(0., 1. - (q.y + q.x * 9.)) + .25 * max(0., 1. - length(q) * 2.6);
        fragColor = vec4(vec3(.85, .95, 1.) * s * k.g * 1.3, 0.);
        return;
    }
    float x = u.x * 2. - 1.;
    if (u.x > k.r) discard;
    float w = pow(max(0., 1. - abs(x)), .5);
    float jag = (sin(u.x * 61.) * .5 + sin(u.x * 143. + 2.) * .3 + sin(u.x * 311.) * .2) * .045;
    float y = abs(u.y * 2. - 1.) / max(w, .001) + jag;
    float head = smoothstep(.10, .0, k.r - u.x) * step(k.r, .995);
    float core = smoothstep(.30, .22, y), edge = smoothstep(.52, .34, y) * (1. - core), glow = exp(-y * 3.) * (1. - core) * .55;
    vec3 c = vec3(1.) * edge * 1.45 + tint * glow + vec3(1.) * head * smoothstep(.5, .0, y) * 1.4;
    fragColor = vec4(c * k.g, (core * .97 + edge) * k.g);
}
