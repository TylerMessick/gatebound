#version 150
// One big drawn flame per part of the body: hard bands of color, an inked edge, a dark heart, and a shape held for a twelfth of a second at a time.
uniform float GameTime;
in vec2 u;  // x: seed + 0..1 (+100: a burst, +200: along a blade), y: root to tip
in vec4 k;  // color, strength
out vec4 fragColor;
float h(vec2 p) { p = fract(p * vec2(123.34, 345.45)); p += dot(p, p + 34.345); return fract(p.x * p.y); }
float n(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f); return mix(mix(h(i), h(i + vec2(1., 0.)), f.x), mix(h(i + vec2(0., 1.)), h(i + vec2(1., 1.)), f.x), f.y); }
float smax(float a, float b, float r) { float q = max(r - abs(a - b), 0.) / r; return max(a, b) + q * q * r * .25; }
// a tongue standing at x0, w wide at its belly, reaching up to top; it curls more the higher it gets
float tongue(vec2 p, float x0, float w, float top, float s, float t) {
    float y = p.y / top, bow = (n(vec2(s, t * .9)) - .5) * 1.5 * y * y + (n(vec2(s + 5., y * 2.2 - t * 2.4)) - .5) * .85 * y;
    float wide = w * pow(max(0., 1. - y), .85) * (.55 + .45 * smoothstep(.0, .3, y));
    return (y > 1. ? -1. : wide - abs(p.x - x0 - bow * top * .62));
}
void main() {
    float id = floor(u.x), kind = floor(id / 100.), seed = mod(id, 100.), x = fract(u.x) * 2. - 1., y = u.y;
    float t = floor(GameTime * 14400. + seed * .37) / 12. + seed * 3.1, f = -1.;
    if (kind > .5 && kind < 1.5) { // burst: one splash torn open from the point of impact; k.a runs from 1 to 0
        vec2 p = vec2(x, y * 2. - 1.);
        float r = length(p), age = 1. - k.a, grow = mix(.45, 1., 1. - (1. - age) * (1. - age));
        for (int i = 0; i < 7; i++) {
            float fi = float(i), a = (fi + h(vec2(seed, fi)) * .75) * .8976 + seed, l = (.55 + .43 * h(vec2(fi, seed + 3.))) * grow;
            vec2 d = vec2(cos(a), sin(a));
            float along = dot(p, d), off = abs(dot(p, vec2(-d.y, d.x)) - (h(vec2(seed + fi, 9.)) - .5) * 1.1 * along * along);
            float q = along / l;
            if (q > -.1 && q < 1.) f = smax(f, .30 * grow * pow(1. - max(q, 0.), .8) - off, .10);
        }
        f = smax(f, .36 * grow - r, .16);
        f = min(f, (r - mix(-.3, .80, age * age) + (n(p * 2.4 + seed) - .5) * .5 * age) * 1.1) * .85;
    } else if (kind > 1.5) { // a sheet of fire running along an edge
        for (int i = 0; i < 5; i++) {
            float fi = float(i), x0 = -.66 + fi * .33;
            f = smax(f, tongue(vec2(x, y - .02), x0, .30, (.50 + .42 * n(vec2(fi * 3.7 + seed, t * 1.1))) * (1. - .35 * abs(x0)), seed + fi * 7., t + fi), .14);
        }
        f = smax(f, .20 - abs(y - .20) - smoothstep(.55, 1., abs(x)) * .3, .12) * .8;
    } else {
        vec2 p = vec2(x, y - .05);
        f = tongue(p, .02, .46, .92, seed * 5.7, t);
        f = smax(f, tongue(p, -.34, .32, .52 + .30 * n(vec2(seed, t * .9)), seed * 2.3 + 40., t * 1.1), .16);
        f = smax(f, tongue(p, .36, .32, .46 + .34 * n(vec2(seed + 7., t)), seed * 3.1 + 80., t * 1.05), .16);
        f = smax(f, (1. - length(vec2(x / .70, (y - .25) / .21))) * .26, .16);
    }
    f -= smoothstep(.84, 1., abs(x)) * .5 + smoothstep(.93, 1., y) * .5;
    if (kind < .5 || kind > 1.5) f = min(f, (y - .02 - .17 * x * x) * 1.1);
    if (f < -.045) discard;
    vec3 c = k.rgb, hot = mix(c, vec3(1.), .55), deep = c * c * .24;
    vec4 o;
    if (f < .0) o = vec4(deep * .15, .70);                        // ink
    else if (f < .060) o = vec4(hot, .92);                        // rim
    else if (f < .175) o = vec4(c * .95, .80);                    // body
    else o = vec4(deep, .62);                                     // the dark heart
    fragColor = vec4(o.rgb * o.a, o.a) * (kind > .5 && kind < 1.5 ? min(1., k.a * 2.5) : k.a);
}
