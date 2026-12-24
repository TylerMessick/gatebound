#version 150
// A drawn flame, not a simulated one: hard bands of color, an inked edge, and a shape that is held for a twelfth of a second at a time.
uniform float GameTime;
in vec2 u;  // x: seed + 0..1, y: root to tip
in vec4 k;  // color, strength
out vec4 fragColor;
float h(vec2 p) { p = fract(p * vec2(123.34, 345.45)); p += dot(p, p + 34.345); return fract(p.x * p.y); }
float n(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f); return mix(mix(h(i), h(i + vec2(1., 0.)), f.x), mix(h(i + vec2(0., 1.)), h(i + vec2(1., 1.)), f.x), f.y); }
void main() {
    float seed = floor(u.x), x = fract(u.x) * 2. - 1., y = u.y;
    float t = floor(GameTime * 14400. + seed * .37) / 12. + seed * 3.1;
    float sway = (n(vec2(seed * 5.7, y * 1.7 - t * 2.1)) - .5) * 1.5 * y * y + sin(t * 3. + seed) * .10 * y;
    x += sway;
    float body = .62 * pow(max(0., 1. - y), .62) * smoothstep(-.02, .20, y);
    float lick = (n(vec2(x * 2.6 + seed * 9.1, y * 2.6 - t * 3.4)) - .5) * .62 + (n(vec2(x * 5.8 + seed, y * 5.2 - t * 5.2)) - .5) * .26;
    float f = body - abs(x) + lick * (.25 + .95 * y) * smoothstep(0., .18, y);
    f -= smoothstep(.72, 1., abs(fract(u.x) * 2. - 1.)) * .6 + smoothstep(.86, 1., y) * .6 + smoothstep(.10, .0, y) * .5;
    if (f < -.075) discard;
    vec3 c = k.rgb, hot = mix(c, vec3(1.), .55), deep = c * c * .30;
    vec4 o;
    if (f < .0) o = vec4(deep * .15, .62);                        // ink
    else if (f < .085) o = vec4(hot, .80);                        // rim
    else if (f < .24) o = vec4(c * .92, .66);                     // body
    else o = vec4(deep * .8, .60);                                     // the dark inside
    fragColor = vec4(o.rgb * o.a + (f > .0 && f < .085 ? c * .25 : vec3(0.)), o.a) * k.a;
}
