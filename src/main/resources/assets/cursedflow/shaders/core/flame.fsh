#version 150
// One big flame per part of the body: light at the edge, smoke in the heart, color streaming up through it.
uniform float GameTime;
in vec2 u;  // x: seed + 0..1 (+100: a burst, +200: along a blade), y: root to tip
in vec4 k;  // color, strength
out vec4 fragColor;
uniform sampler2D Sampler5;   // soft noise, ready made
float h(vec2 p) { p = fract(p * vec2(123.34, 345.45)); p += dot(p, p + 34.345); return fract(p.x * p.y); }
float n(vec2 p) { vec2 i = floor(p), f = p - i; f = f * f * (3. - 2. * f); return texture(Sampler5, (i + f + .5) / 256.).r; }                   // the same soft noise as before, looked up instead of worked out
float fbm(vec2 p) { return n(p) * .54 + n(p * 2.03 + 17.) * .28 + n(p * 4.1 + 41.) * .18; }
float smax(float a, float b, float r) { float q = max(r - abs(a - b), 0.) / r; return max(a, b) + q * q * r * .25; }
// a tongue standing at x0, w wide at its belly, reaching up to top; it curls more the higher it gets
float tongue(vec2 p, float x0, float w, float top, float s, float t) {
    float yy = p.y / top, y = min(yy, 1.), bow = (n(vec2(s, t * .9)) - .5) * 1.5 * y * y + (n(vec2(s + 5., y * 2.2 - t * 2.4)) - .5) * .85 * y;
    float wide = w * pow(max(0., 1. - y), .85) * (.55 + .45 * smoothstep(.0, .3, y));
    return wide - abs(p.x - x0 - bow * top * .62) - max(yy - 1., 0.) * 1.6;
}
void main() {
    float id = floor(u.x), kind = floor(id / 100.), seed = mod(id, 100.), x = fract(u.x) * 2. - 1., y = u.y;
    bool jagged = kind > 2.5;                      // energy with an edge like broken glass
    if (jagged) kind = 0.;
    float t = GameTime * 1200. + seed * 3.1, f = -1.;
    if (kind > .5 && kind < 1.5) { // burst: one splash torn open from the point of impact; k.a runs from 1 to 0
        // an unbroken ring of fire thrown outward, its tongues all swept the same way
        vec2 p = vec2(x, y * 2. - 1.);
        float r = length(p), age = 1. - k.a, open = 1. - (1. - age) * (1. - age), r0 = mix(.10, .56, open), thick = mix(.24, .07, open);
        float turn = (atan(p.y, p.x) / 6.28318 + .5) * 7. + seed + max(r - r0, 0.) * 2.6;
        f = thick - abs(r - r0);
        for (int i = -1; i < 2; i++) {
            float cell = floor(turn) + float(i), id2 = mod(cell - floor(seed), 7.), len = (.22 + .26 * h(vec2(id2, seed))) * (1. - .35 * open);
            float q = max(r - r0, 0.) / len, off = abs(turn - cell - .5) / 7. * 6.28318 * max(r, .2);
            f = smax(f, (.24 + .16 * h(vec2(seed, id2 + 4.))) * mix(.8, .7, open) * pow(max(1. - q, 0.), .8) - off - max(q - 1., 0.) * .5 - max(r0 - r - thick, 0.) * 4., .10);
        }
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
    f -= smoothstep(.76, 1., abs(x)) * .5 + smoothstep(.93, 1., y) * .5;
    if (kind < .5 || kind > 1.5) f = min(f, (y - .02 - .17 * x * x) * 1.1);
    // where it is thrown to: up, or outward for a burst
    bool ring = kind > .5 && kind < 1.5;
    vec2 q = vec2(x, y * 2. - 1.);
    float along = ring ? length(q) : y;
    vec2 at = ring ? q / max(along, .02) * (1.6 + along * .5) + vec2(seed, 0.) : vec2(x * 1.5 + seed, along);
    if (f < -.40) discard;
    f += (fbm(vec2(at.x * 2.3, at.y * 2.4 - t * 2.3)) - .5) * (.10 + .20 * along);      // torn by its own heat
    if (jagged) {
        float side = smoothstep(.10, .42, abs(x)), a = fract(y * 4.4 - t * 1.05 - abs(x) * 2.6 + step(0., x) * .5 + seed), b = fract(y * 8.2 - t * 1.6 - abs(x) * 3.4 + step(0., x) * .3);
        f += (.05 - .21 * a - .06 * b) * side * smoothstep(.05, .20, y) * (1. - .4 * y);             // saw teeth: up slowly, down at once
    }
    float inside = smoothstep(-.012, .035, f), heart = smoothstep(.05, .27, f), tip = 1. - .75 * smoothstep(.45, 1., along);
    float edge = exp(-abs(f - .012) * 26.), halo = exp(-max(-f, 0.) * 13.) * (1. - inside) * smoothstep(-.40, -.16, f) * smoothstep(1., .80, abs(x)) * smoothstep(.0, .08, y) * smoothstep(1., .90, y);
    float flow = fbm(vec2(at.x * 2.6 + 9., at.y * 1.5 - t * 2.9)), vein = pow(1. - abs(flow * 2. - 1.), 5.);
    vec3 c = k.rgb, hot = mix(c, vec3(1.), .62);
    vec3 light = mix(c, hot, edge) * edge * (.35 + .75 * flow) * tip                                 // the burning edge, uneven
               + c * inside * (1. - heart) * .42 * tip                                               // the color under it
               + mix(c, hot, .35) * vein * inside * (.55 - .25 * heart) * tip                        // currents
               + c * halo * .30 * tip;                                                               // what it throws on the air
    float cover = inside * mix(.46, .70, heart) * (.70 + .30 * flow) * mix(1., tip, .7);
    cover = max(cover, edge * .72 * tip);                                                         // its own color, whatever is behind it
    light += c * c * .10 * cover;
    fragColor = vec4(light, cover) * (ring ? min(1., k.a * 1.8) : k.a);
}
