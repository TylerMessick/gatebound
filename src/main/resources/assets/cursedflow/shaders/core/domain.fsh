#version 150
// Repaints everything inside the ring using the depth buffer: near ground turns to blood, far terrain
// is replaced by an endless flooded plain, and the sky by a black sun.
uniform sampler2D Sampler0; // colour
uniform sampler2D Sampler1; // depth
uniform sampler2D Sampler2; // mirrored shrine
uniform sampler2D Sampler3; // depth of the bare ground
uniform mat4 InvMat;
uniform mat4 Mat;
uniform vec3 Cam;    // camera minus centre
uniform vec2 Fwd;    // horizontal direction the caster faced
uniform float Rad;
uniform float Time;
uniform float CutIn; // 1 = only the caster exists
uniform vec3 Caster; // caster feet minus camera
uniform vec3 Look;
uniform float Orb;
uniform float Eyes;
uniform float Wake;  // rings spreading from the shrine
uniform float Kind;   // 0 the shrine, 1 the void, 2 the gamble, 3 the hands, 4 the beach, 5 the garden
uniform vec3 Reels;   // where each reel stands, in symbols
uniform vec3 Blur;
uniform vec3 Lamp;    // the color of the chance
uniform float Heat;
uniform float Race;   // how far the train is, below 0 = none
uniform float Scene;
in vec2 uv;
out vec4 fragColor;
uniform sampler2D Sampler5;   // soft noise, ready made

float h(vec3 p) { p = fract(p * vec3(.1031, .1030, .0973)); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }
float h2(vec2 p) { return h(vec3(p, 7.7)); }
float n(vec2 p) { vec2 i = floor(p), f = p - i; f = f * f * (3. - 2. * f); return texture(Sampler5, (i + f + .5) / 256.).r; }                   // the same soft noise as before, looked up instead of worked out
float fb(vec2 p) { return n(p) * .5 + n(p * 2.03 + 3.) * .25 + n(p * 4.1 + 7.) * .125 + n(p * 8.3) * .0625; }

vec3 rayAt(vec2 q, float d) { vec4 p = InvMat * vec4(q * 2. - 1., d * 2. - 1., 1.); return p.xyz / p.w; }
vec3 local(vec3 v) { return vec3(v.x * -Fwd.y + v.z * Fwd.x, v.y, -(v.x * Fwd.x + v.z * Fwd.y)); } // shrine axes: -z is away

vec3 sky(vec3 d) { // d in shrine axes
    vec3 b = mix(vec3(0.190, 0.023, 0.013), vec3(0.028, 0.003, 0.002), smoothstep(-.02, .75, d.y));
    vec2 q = d.xz / (abs(d.y) + .16);
    float c = fb(q * vec2(.55, 1.7) + vec2(Time * .03, 0.));
    b += vec3(0.320, 0.040, 0.023) * pow(c, 2.) * 1.5;
    vec2 sq = floor(vec2(atan(d.x, -d.z), d.y) * 95.);
    float s = h2(sq);
    b += step(.9955, s) * smoothstep(.02, .25, d.y) * vec3(1.000, 0.299, 0.261) * (.45 + .55 * sin(Time * 2. + s * 900.));
    vec3 mc = normalize(vec3(0., .40, -1.)), rt = normalize(cross(mc, vec3(0, 1, 0))), up = cross(rt, mc);
    if (dot(d, mc) > 0.) {
        vec2 m = vec2(dot(d, rt), dot(d, up)) / .43;
        float r = length(m), an = atan(m.y, m.x);                              // a dead black sun, burning only at the edge
        float lick = fb(vec2(an * 2.6 + 40., r * 1.6 - Time * .16)), fine = fb(vec2(an * 9. + 80., r * 2.2 - Time * .3));
        b = mix(b, vec3(.010, .001, .002) + vec3(.10, .008, .010) * fb(m * 3.) * smoothstep(.2, 1., r), smoothstep(1.005, .99, r));
        float out_ = max(0., r - 1.);
        b += (vec3(1., .20, .10) * exp(-out_ * 2.2) * (.30 + 1.1 * lick) + vec3(1., .55, .32) * exp(-out_ * 9.) * (.35 + .9 * fine)) * smoothstep(.985, 1.01, r);
    }
    return b;
}

bool alive(vec2 q) { float d = texture(Sampler1, q).r; return d < .99999 && d < texture(Sampler3, q).r - 1e-6; }
vec3 moonlit(vec3 c) { float l = dot(c, vec3(.3, .59, .11)); return mix(vec3(0.085, 0.009, 0.005), vec3(1.000, 0.220, 0.166), pow(l, 1.35)); }

// bodies standing in the water: a short march along the mirrored ray (rel = hit point minus camera)
vec4 bodies(vec3 rel, vec3 r) {
    float s = .10, st = .16;
    for (int i = 0; i < 26; i++) {
        vec3 q = rel + r * s;
        vec4 c = Mat * vec4(q, 1.);
        vec2 u = c.xy / c.w * .5 + .5;
        if (c.w <= 0. || u.x < 0. || u.x > 1. || u.y < 0. || u.y > 1.) break;
        if (alive(u)) {
            float dz = length(q) - length(rayAt(u, texture(Sampler1, u).r));
            if (dz > -.05 && dz < .75) return vec4(moonlit(texture(Sampler0, u).rgb) * .8, 1. - smoothstep(2., 6., s));
        }
        s += st; st *= 1.09;
    }
    return vec4(0.);
}

vec3 water(vec3 w, vec3 d, vec2 suv, vec3 hit) { // w: point in shrine axes, d: view direction
    float far = length(w.xz - local(Cam).xz);
    float det = 1. / (1. + far * .035);
    vec2 a = w.xz;
    float e = .12;
    float t = Time;
    #define HT(q) (fb((q) * .55 + vec2(t * .10, t * .22)) * .7 + fb((q) * 1.7 - vec2(t * .3, t * .1)) * .3)
    float c0 = HT(a);
    vec2 g = vec2(HT(a + vec2(e, 0.)) - c0, HT(a + vec2(0., e)) - c0) / e;
    float rw = length(a - vec2(0., -42.));   // rings from the shrine front
    float wave = Wake * 58.;
    float pulse = sin((rw - wave) * 1.3) * exp(-abs(rw - wave) * .22) * (1. - Wake) * step(.001, Wake);
    g += normalize(a - vec2(0., -42.) + .001) * pulse * .9;
    float rc = length(a);                    // slow rings around the caster
    g += normalize(a + .001) * sin(rc * 3.2 - t * 3.6) * .10 * exp(-rc * .16);
    vec3 nn = normalize(vec3(-g.x * .20 * det, 1., -g.y * .20 * det));
    vec3 r = reflect(d, nn);
    r.y = abs(r.y);
    float fres = .10 + .90 * pow(1. - max(0., dot(-d, nn)), 3.2);
    vec3 c = vec3(.050, .002, .004) + sky(normalize(r)) * fres * 1.05;
    vec4 mir = texture(Sampler2, clamp(suv + vec2(nn.x, nn.z * .6) * .30 * min(1., 9. / (far + 3.)), .001, .999));
    c = mix(c, mir.rgb * (.35 + .55 * fres), mir.a * .92);
    if (far < 26.) {
        vec3 wn = vec3(nn.x * -Fwd.y - nn.z * Fwd.x, 0., nn.x * Fwd.x - nn.z * Fwd.y) * .5;
        vec4 bd = bodies(hit, normalize(reflect(normalize(hit), normalize(vec3(wn.x, 1., wn.z)))));
        c = mix(c, bd.rgb, bd.a * .75 * smoothstep(26., 18., far));
    }
    float streak = smoothstep(.56, .72, fb(vec2(a.x * .13 + t * .05, a.y * 1.15)));
    c += vec3(0.360, 0.049, 0.028) * streak * .35 * det;
    float vein = smoothstep(.022, .0, abs(fb(a * .30 + vec2(t * .03, 0.)) - .455));
    c += vec3(1.000, 0.171, 0.099) * vein * .16 * det;
    c += vec3(1.000, 0.266, 0.198) * max(0., pulse) * .35;
    return mix(c, sky(normalize(vec3(d.x, .015, d.z))), smoothstep(60., 260., far));
}

// ---- Unlimited Void: too much of everything, all at once
vec2 clouds(vec2 q) {
    float w1 = fb(q * vec2(1.4, 2.6) + vec2(Time * .05, -Time * .02));
    return vec2(w1, fb(q * vec2(2.6, 5.) + w1 * 2.4 + vec2(-Time * .07, 0.)));
}
vec3 voidSky(vec3 d) {
    float up = d.y, az = atan(d.x, -d.z);
    vec3 c = mix(vec3(.010, .022, .060), vec3(.002, .004, .014), smoothstep(-.1, .8, up));
    vec2 w = clouds(vec2(az * 1.3, up * 2.2));
    float seam = smoothstep(2.3, 3.1416, abs(az)) * .5;                                    // it closes behind him without a line
    if (seam > 0.) w = mix(w, clouds(vec2((az - sign(az) * 6.28319) * 1.3, up * 2.2)), seam);
    float w1 = w.x, w2 = w.y;
    c += vec3(.05, .16, .46) * pow(w1, 1.8) * 1.5 + vec3(.30, .22, .75) * pow(w2, 3.) * 1.7;
    float th = abs(w2 - .47);                                                              // threads of thought, thin and bright
    c += vec3(.62, .86, 1.) * exp(-th * 95.) * (.25 + .9 * w1);
    for (int i = 0; i < 2; i++) {                                                          // points of light, round and small, no two alike
        vec2 g = vec2(az * 9.5, up * 15.) * (1. + float(i) * .9), ce = floor(g), f = fract(g) - .5;
        float s = h2(ce + float(i) * 31.), k = length(f - (vec2(h2(ce + 5.), h2(ce + 9.)) - .5) * .7);
        c += step(.62, s) * vec3(.80, .92, 1.) * exp(-k * k * mix(1800., 340., s * s * s)) * (.55 + .45 * sin(Time * 2.4 + s * 700.)) * 1.2;
    }
    // where it all goes: a hole with a burning ring, straight ahead
    vec3 m = normalize(vec3(0., .34, -1.)), rt = normalize(cross(m, vec3(0, 1, 0))), u2 = cross(rt, m);
    if (dot(d, m) > 0.) {
        vec2 v = vec2(dot(d, rt), dot(d, u2)) / .30;
        float r = length(v), an = atan(v.y, v.x), pull = 1. / (r * r + .25);
        float sw = fb(vec2(an * 1.9 + 30. + pull * 1.6 - Time * .5, r * 2.2 - Time * .15)), sw2 = fb(vec2(an * 5.7 + 90. - Time * 1.1, r * 3.));
        c = mix(c, vec3(.0), smoothstep(1.02, .97, r));
        c += (vec3(.95, .98, 1.) * exp(-abs(r - 1.05) * 16.) * (.8 + .6 * sw2) + vec3(.35, .62, 1.) * exp(-max(r - 1., 0.) * 1.9) * (.15 + 1.2 * sw * sw)) * smoothstep(.97, 1.02, r);
        float tilt = v.y * 3.6 + v.x * .55, band = exp(-abs(tilt) * 5.), front = smoothstep(.0, -.25, tilt) * step(-.34, tilt) * step(r, 1.03);   // the disc: behind the hole, and a thin line across it
        float disc = (band * step(1.0, r) + exp(-abs(tilt + .16) * 15.) * step(r, 1.0) * .9) * smoothstep(3.6, 1.0, abs(v.x));
        c += vec3(.92, .96, 1.) * disc * (.35 + 1.1 * sw2) * .95;
    }
    return c;
}
vec3 voidFloor(vec3 w, vec3 d) {
    float far = length(w.xz - local(Cam).xz), rc = length(w.xz), an = atan(w.z, w.x);
    vec2 g = vec2(n(w.xz * .7 + Time * .15), n(w.xz * .7 + 40. - Time * .12)) - .5;
    vec3 r = reflect(d, normalize(vec3(g.x * .10 / (1. + far * .05), 1., g.y * .10 / (1. + far * .05))));
    r.y = abs(r.y);
    float fr = .30 + .70 * pow(1. - max(0., -d.y), 3.);
    vec3 c = voidSky(normalize(r)) * fr;
    float ray = pow(n(vec2(an * 26., 3.)), 5.) * 2.6, run = fract(n(vec2(floor(an * 26.), 9.)) * 7. + Time * .55 - rc * .045);       // it pours toward him from every side
    c += vec3(.55, .82, 1.) * ray * smoothstep(.75, 1., 1. - run) * smoothstep(1., 5., rc) / (1. + far * .03);
    c += vec3(.60, .85, 1.) * exp(-abs(fract(rc * .16 - Time * .22) - .5) * 30.) * .35 * exp(-rc * .05);
    return mix(c, voidSky(normalize(vec3(d.x, .015, d.z))), smoothstep(50., 220., far));
}

// ---- Idle Death Gamble: the inside of a machine, as wide as a station at night
const float FAR = 20.;                                                                       // where the board stands
const vec2 PT[37] = vec2[37](vec2(-.32,.55),vec2(.05,.9),vec2(.05,-.9), vec2(-.5,.5),vec2(-.1,.9),vec2(.45,.5),vec2(-.5,-.9),vec2(.55,-.9), vec2(-.5,.9),vec2(.5,.9),vec2(-.05,.18),vec2(.5,-.32),vec2(.1,-.9),vec2(-.52,-.68),
    vec2(.22,-.9),vec2(.22,.9),vec2(-.55,-.35),vec2(.58,-.35), vec2(.5,.9),vec2(-.38,.9),vec2(-.45,.1),vec2(.2,.2),vec2(.5,-.32),vec2(.1,-.9),vec2(-.52,-.72), vec2(.3,.9),vec2(-.45,-.1),vec2(-.42,-.7),vec2(0.,-.9),vec2(.45,-.62),vec2(.4,-.12),vec2(-.4,-.05), vec2(-.55,.62),vec2(-.55,.9),vec2(.52,.9),vec2(-.08,-.1),vec2(-.18,-.9));
const int AT[8] = int[8](0, 3, 8, 14, 18, 25, 32, 37);
float seg(vec2 p, vec2 a, vec2 b) { vec2 q = p - a, e = b - a; return length(q - e * clamp(dot(q, e) / dot(e, e), 0., 1.)); }
float digit(vec2 p, int k) { float d = 9.; for (int i = AT[k]; i < AT[k + 1] - 1; i++) d = min(d, seg(p, PT[i], PT[i + 1])); return d; }

vec3 reel(vec2 p, float pos, float blur, vec3 lamp) {                                          // p: -1..1 over the window
    float a = asin(clamp(p.y, -.995, .995)), shade = pow(max(0., cos(a)), .75);
    vec3 c = vec3(0.);
    float ink = 0., glow = 0., m = 0.;
    for (int i = 0; i < 9; i++) {
        if (blur < .03 && i > 0) break;
        m += 1.;
        float s = pos + a / 1.25 + (blur < .03 ? 0. : (float(i) + h2(p * 311.)) / 9. - .5) * blur, id = mod(floor(s + .5), 7.);
        vec2 q = vec2(p.x * 1.05, (fract(s + .5) - .5) * 2.75);
        float d = digit(q, int(id));
        ink += smoothstep(.165, .135, d);
        glow += exp(-max(d - .15, 0.) * 7.);
        c += mix(vec3(.90, .93, 1.), id == 6. ? vec3(1., .16, .10) : id == 2. ? vec3(1., .62, .14) : vec3(.72, .84, 1.), .75);
    }
    ink /= m; glow /= m; c /= m;
    vec3 back = mix(vec3(.035, .036, .046), vec3(.012, .012, .018), abs(p.y)) + lamp * .035;
    back += vec3(.05) * smoothstep(.985, 1., abs(p.x) + .02);
    return (mix(back, c * 1.08, ink) + c * lamp * glow * .16) * shade + lamp * .10 * exp(-abs(p.y) * 30.) * (1. - ink) * .6;
}

vec3 board(vec2 p, vec3 d) {
    vec3 lamp = Lamp;
    float dx = abs(p.x), lit = .5 + .5 * sin(Time * 5. + floor(p.x * .8) * 1.7);
    vec3 c = mix(vec3(.020, .017, .026), vec3(.004, .004, .009), smoothstep(4., 30., length(p - vec2(0., 8.)))) + lamp * (.20 + .25 * Heat) * exp(-length((p - vec2(0., 8.5)) * vec2(.5, .8)) * .16) * (.75 + .5 * fb(p * .22 + Time * .2));
    // pins, and steel running down between them
    vec2 g = p / 2.3; float row = floor(g.y); g.x += mod(row, 2.) * .5;
    vec2 cell = floor(g), f = (fract(g) - .5) * 2.3;
    float pin = length(f), clear_ = smoothstep(0., 1.2, max(dx - 13.2, abs(p.y - 8.5) - 6.6));
    vec3 brass = mix(vec3(.42, .27, .10), vec3(1., .82, .50), smoothstep(.10, -.06, f.x + f.y * -1. + .02));
    c = mix(c, brass * (.42 + .6 * exp(-length(p - vec2(0., 8.)) * .05) + .25 * Heat), smoothstep(.22, .18, pin) * clear_);
    c += lamp * exp(-pin * 3.2) * .20 * clear_ * (.4 + Heat);
    for (int i = 0; i < 2; i++) {
        float lane = floor(p.x / 2.3 + float(i) * .5), r = h2(vec2(lane, float(i) + 3.)), sp = 3.2 + 3. * r, y = mod(-Time * sp * (1. + Heat) + r * 60., 34.) - 4.;
        float hop = abs(sin(y * 1.366)) * .62 * sign(r - .5);
        vec2 q = p - vec2((lane + .5 - float(i) * .5) * 2.3 + hop, y);
        float b = length(q);
        vec3 st = mix(vec3(.12, .13, .16), vec3(.95, .98, 1.), pow(max(0., 1. - length(q - vec2(-.16, .19)) / .50), 1.5));
        c = mix(c, st + lamp * .18 * smoothstep(.2, .5, b), smoothstep(.48, .44, b) * step(r, .5) * clear_);
    }
    // the frame round the three reels
    float fr = max(dx - 12.4, abs(p.y - 8.5) - 5.6), inr = max(dx - 11.7, abs(p.y - 8.5) - 4.9);
    if (fr < 0.) {
        float ed = max(fr, -inr), sh = .5 + .5 * sin((p.x + p.y) * .7 + 1.);
        c = mix(vec3(.10, .055, .020), vec3(.92, .66, .30), pow(sh, 3.) * .7 + .12) * (.55 + .45 * smoothstep(-.7, -.1, fr));
        // bulbs run round it
        float run = dx * sign(p.x) + (p.y - 8.5) * sign(p.x * (p.y - 8.5)), bulb = length(vec2(fract(run * 1.0) - .5, max(abs(fr + .35), 0.) * 1.));
        float on = .35 + .65 * step(.5, fract(floor(run) * .3333 - Time * 1.6));
        c += (lamp * 1.1 + .35) * smoothstep(.24, .12, bulb) * on * 1.3 + lamp * exp(-bulb * 7.) * on * .5;
    }
    if (inr < 0.) {
        c = vec3(.006, .006, .010);
        for (int i = 0; i < 3; i++) {
            vec2 q = vec2(p.x - (float(i) - 1.) * 7.75, p.y - 8.5) / vec2(3.55, 4.6);
            if (abs(q.x) < 1. && abs(q.y) < 1.) c = reel(q, Reels[i], Blur[i], lamp);
        }
    }
    // above: the line, and the train that has to make it
    float ty = p.y - 17.4;
    c += vec3(.55, .60, .70) * exp(-abs(ty + 1.25) * 16.) * .5 * step(dx, 24.) + lamp * exp(-abs(ty + 1.25) * 3.) * .10 * step(dx, 24.);
    if (Race >= 0.) {
        float nose = mix(-23., 17.6, Race), len = 9. + 7. * step(3.5, Scene), x = nose - p.x, car = fract(x / 4.6), body = step(0., x) * step(x, len) * smoothstep(1.05, 1.0, abs(ty)) * smoothstep(.012, .03, min(car, 1. - car));
        vec3 paint = mix(vec3(.10, .11, .14), vec3(.60, .64, .72), smoothstep(-1., 1., ty));
        paint = mix(paint, lamp * .8, smoothstep(.16, .12, abs(ty + .45)));
        float win = step(abs(fract(car * 4.) - .5), .33) * smoothstep(.42, .38, abs(ty - .32));
        paint = mix(paint, vec3(1., .88, .62) * 1.2, win);
        c = mix(c, paint, body);
        c += vec3(1., .92, .75) * exp(-length(vec2(max(-x, 0.) * .35, ty * 1.3 + max(-x, 0.) * .04)) * 1.7) * step(x, .3) * .9;
        float gate = abs(p.x - 19.);
        c += lamp * (exp(-gate * 6.) * step(abs(ty), 2.3) * 1.2 + exp(-length(vec2(gate, ty)) * .7) * .35) * (.6 + .4 * sin(Time * 9.));
    }
    return c;
}

vec3 hall(vec3 o, vec3 d) {
    float up = d.y, az = atan(d.x, -d.z);
    vec3 c = vec3(.006, .006, .012) + Lamp * .016 * smoothstep(.5, .0, abs(up));
    if (abs(d.z) > .02) {                                                                    // the board ahead; one without reels at his back
        float s = d.z < 0. ? -1. : 1., t = (s * FAR - o.z) / d.z;
        vec3 p = o + d * t;
        if (t > 0. && p.y < 30. && abs(p.x) < 60.) {
            float edge = smoothstep(60., 26., abs(p.x)) * smoothstep(30., 20., p.y);
            c = mix(c, board(vec2(p.x * -s, s < 0. ? p.y : p.y + 40.), d), edge);
        }
    }
    // lights of the platform roof, running away on both sides
    if (up > .02) {
        float t = (21. - o.y) / up; vec2 q = o.xz + d.xz * t;
        float tube = smoothstep(.55, .35, abs(abs(q.x) - 24.)) * step(.22, fract(q.y / 9.)), far = exp(-length(q) * .035);
        c += (vec3(.80, .92, 1.) * .8 + Lamp * .3) * tube * far * 1.3 + vec3(.6, .75, 1.) * exp(-abs(abs(q.x) - 24.) * .5) * far * .12;
    }
    return c;
}
vec3 platform(vec3 w, vec3 o, vec3 d) {
    float far = length(w.xz - o.xz);
    vec2 g = vec2(n(w.xz * 1.3), n(w.xz * 1.3 + 40.)) - .5;
    vec3 r = reflect(d, normalize(vec3(g.x * .035, 1., g.y * .035)));
    r.y = abs(r.y);
    float fr = .22 + .60 * pow(1. - max(0., -d.y), 3.);
    vec2 tile = abs(fract(w.xz / 2.) - .5);
    float seam = smoothstep(.490, .498, max(tile.x, tile.y)) * exp(-far * .06);
    vec3 c = vec3(.016, .017, .024) * (1. - seam * .7) + hall(w, normalize(r)) * fr * (1. - seam * .5);
    float line = smoothstep(.30, .27, abs(abs(w.x) - 11.));                                      // stand back behind it
    vec2 dots = fract(vec2(w.x - 11., w.z) / .30) - .5;
    c = mix(c, vec3(.85, .60, .10) * (.30 + .35 * smoothstep(.36, .20, length(dots))) + hall(w, normalize(r)) * .10, line * .85);
    c += Lamp * .16 * exp(-length(w.xz) * .09) * (.5 + Heat);
    return mix(c, vec3(.006, .006, .012), smoothstep(40., 160., far));
}
// ---- Self-Embodiment of Perfection: he holds all of it in his hands
// one box from a to b, straight against the ray: no marching. o and d are the ray in the frame of the hand.
void bone(vec3 o, vec3 d, vec3 a, vec3 b, float ra, float rb, inout float best, inout vec3 N) {
    vec3 e = b - a, c = o - (a + b) * .5; float L = length(e), r = (ra + rb) * .5; e /= L;
    vec3 x = normalize(vec3(1., 0., 0.) - e * e.x), y = cross(e, x), O = vec3(dot(c, x), dot(c, e), dot(c, y)), D = vec3(dot(d, x), dot(d, e), dot(d, y)), H = vec3(r * .92, L * .5 + r * .35, r * .92);
    vec3 iv = 1. / (D + vec3(1e-6)), m = -O * iv, k = abs(iv) * H, t1 = m - k, t2 = m + k;
    float n0 = max(t1.x, max(t1.y, t1.z)), f0 = min(t2.x, min(t2.y, t2.z));
    if (n0 > f0 || n0 < .05 || n0 > best) return;
    best = n0; vec3 s = -sign(D) * step(t1.yzx, t1.xyz) * step(t1.zxy, t1.xyz); N = x * s.x + e * s.y + y * s.z;
}
// one hand standing on its wrist at the origin, palm toward +z, tall as a house; curl closes the fingers
void hand(vec3 o, vec3 d, float curl, inout float best, inout vec3 N) {
    bone(o, d, vec3(0., -6., -.8), vec3(0., 2.2, 0.), 1.35, 1.25, best, N);
    bone(o, d, vec3(-.9, 3.2, 0.), vec3(.9, 3.4, 0.), 1.25, 1.2, best, N);
    bone(o, d, vec3(-1.1, 4.8, .1), vec3(1.25, 5., .1), 1.0, .95, best, N);
    for (int i = 0; i < 4; i++) {
        float f = float(i) - 1.5, len = 1. - .13 * f * f, c = curl * (1. + .13 * f);
        vec3 a = vec3(f * .98, 5.4 - abs(f) * .22, .1), b = a + vec3(f * .16, cos(c * .5), sin(c * .5)) * 2.1 * len, e = b + vec3(f * .05, cos(c * 1.25), sin(c * 1.25)) * 1.6 * len, g = e + vec3(0., cos(c * 1.95), sin(c * 1.95)) * 1.2 * len;
        bone(o, d, a, b, .56, .48, best, N); bone(o, d, b, e, .49, .42, best, N); bone(o, d, e, g, .42, .30, best, N);
    }
    vec3 a = vec3(-1.7, 2.7, .4), b = a + vec3(-1.35, 1.15, .55 + curl * .3), e = b + vec3(-.35 + curl * .4, 1.25, .35 + curl * .55);
    bone(o, d, a, b, .72, .55, best, N); bone(o, d, b, e, .54, .36, best, N);
}
// two rows of them round the edge, leaning in; only the few whose ball the ray enters are looked at
float hands(vec3 o, vec3 d, float far, out vec3 N) {
    float best = far; N = vec3(0., 1., 0.);
    for (int k = 0; k < 2; k++) for (int j = 0; j < 8 + k; j++) {
        float i = float(j) - 4., a = i * 6.28319 / float(8 + k) - (k == 0 ? 0. : .45), s = 1.05 + .30 * h2(vec2(i, float(k))) + float(k);
        vec2 dir = vec2(sin(a), -cos(a));
        vec3 c = vec3(dir.x, 0., dir.y) * (k == 0 ? 20. : 40.) - vec3(0., 1. - 2.2 * float(k), 0.), v = c + vec3(0., 2.4 * s, 0.) - o; float near = dot(v, d), w = 8.6 * s;
        if (dot(v, v) - near * near > w * w || near < -w || near - w > best) continue;
        float lean = .30 + .10 * sin(Time * .5 + i * 2.) + .14 * h2(vec2(i, 5.)), cl = cos(lean), sl = sin(lean), roll = (h2(vec2(i, 9.)) - .5) * .7, cr = cos(roll), sr = sin(roll);
        mat3 M = mat3(cr, sr, 0., -sr, cr, 0., 0., 0., 1.) * mat3(1., 0., 0., 0., cl, -sl, 0., sl, cl) * mat3(-dir.y, 0., -dir.x, 0., 1., 0., dir.x, 0., -dir.y);
        float b0 = best / s; vec3 m = vec3(0.);
        float b1 = b0; hand(M * (o - c) / s, M * d, .55 + .40 * sin(Time * .7 + i * 1.9) + .75 * Wake, b1, m);
        if (b1 < b0) { best = b1 * s; N = m * M; }
    }
    return best;
}
vec3 weave(vec3 d) {                                                                         // above: arms laid over arms, closing
    vec2 q = d.xz / (max(d.y, 0.) + .32) * 2.1;
    float best = -9.; vec3 c = vec3(0.);
    for (int i = 0; i < 4; i++) {
        float a = float(i) * .82 + .3; vec2 r = vec2(q.x * cos(a) - q.y * sin(a), q.x * sin(a) + q.y * cos(a));
        r = floor(r * 9.) / 9.; r.y += sin(r.x * 1.1 + float(i) * 2. + Time * .12) * .30;
        float lane = floor(r.y / .92 + .5), f = r.y - lane * .92, wide = .25 + .05 * sin(r.x * 2.3 + lane * 4.) + .03 * n(vec2(r.x * 3., lane)), hgt = sqrt(max(0., wide * wide - f * f)) + .28 * sin(r.x * 1.7 + lane * 2.6 + float(i) * 1.6);
        if (abs(f) > wide || hgt < best || h2(vec2(lane, float(i))) < .22) continue;
        best = hgt;
        float t = f / wide, lit = .5 + .5 * dot(normalize(vec2(t, sqrt(max(0., 1. - t * t)))), normalize(vec2(-.6, .8)));
        c = vec3(.34, .32, .42) * pow(lit, 2.4) * (.7 + .5 * fb(vec2(r.x * 3., r.y * 6.))) * (.55 + .5 * smoothstep(-.3, .5, hgt)) + vec3(.35, .50, 1.) * pow(1. - sqrt(max(0., 1. - t * t)), 2.) * .20;
    }
    return c * smoothstep(-.05, .30, d.y) * exp(-length(q) * .16);
}
vec3 palmSky(vec3 o, vec3 d) {
    vec3 c = weave(d) + vec3(.010, .012, .024) + vec3(.05, .08, .20) * exp(-abs(d.y) * 5.);
    if (d.y > .85) return c;
    vec3 N; float t = hands(o, d, 62., N);
    if (t >= 62.) return c;
    vec3 p = o + d * t;
    vec3 px = floor(p * 2.4 - N * .02) / 2.4; float big = fb(px.xy * .35 + px.z * .3), fine = .55 + .5 * h(px * 7.);   // squares, like any skin here
    float up = max(0., dot(N, normalize(vec3(-p.x * .02, 1., -p.z * .02)))), mid = max(0., dot(N, normalize(vec3(0., 1.5, 0.) - p))), rim = pow(1. - max(0., dot(N, -d)), 3.);
    vec3 skin = mix(vec3(.40, .39, .50), vec3(.80, .73, .74), big * 1.4) * (.78 + .42 * fine);
    vec3 col = skin * (up * vec3(.35, .38, .55) + mid * vec3(.62, .78, 1.25) * (.45 + 7. / (4. + length(p.xz) * .35)) * .55 + .05) + vec3(.35, .52, 1.) * rim * .40;
    col += skin * vec3(.9, .2, .25) * pow(max(0., .4 - abs(dot(N, normalize(vec3(0., .4, 0.) - p * .05)))), 1.5) * .25;
    return mix(col, vec3(.030, .044, .100), smoothstep(26., 66., t) * .85 + .12 * smoothstep(3., -1., p.y));
}
vec3 palmFloor(vec3 w, vec3 o, vec3 d) {                                                     // skin, with its lines, and light in them
    float far = length(w.xz - o.xz); w.xz = floor(w.xz * 8.) / 8.; float rc = length(w.xz);                    // squares
    vec2 q = w.xz * .16; float a = fb(q * 1.3 + 3.), l1 = abs(fract(a * 3.2 + q.x * .35) - .5), l2 = abs(fract(fb(q * .8 + 20.) * 2.6 - q.y * .5) - .5), crease = min(l1, l2);
    float whorl = sin((rc + fb(w.xz * .5) * 2.4) * 9.) * .5 + .5, line = smoothstep(.085, .0, crease);
    vec3 N = normalize(vec3((fb(w.xz * .8) - .5) * .5, 1., (fb(w.zx * .8 + 9.) - .5) * .5));
    float fr = pow(1. - max(0., -d.y), 4.);
    vec3 c = mix(vec3(.11, .11, .165), vec3(.21, .19, .235), a * 1.4) * (.78 + .22 * whorl * exp(-far * .09)) * (.35 + .9 * exp(-rc * .07));
    c *= 1. - .72 * smoothstep(.12, .02, crease);
    c += vec3(.38, .56, 1.) * line * line * (.55 + .45 * sin(Time * 2. - rc * .7)) * exp(-rc * .055) * (.6 + 1.2 * Wake);
    c += weave(normalize(reflect(d, N) * vec3(1., 1., 1.))) * fr * .35 + vec3(.10, .15, .32) * fr * .5;
    return mix(c, vec3(.030, .044, .100), smoothstep(16., 60., far));
}

// ---- Horizon of the Captivating Skandha: noon on a beach, all of it squares
vec2 slab(vec3 o, vec3 iv, vec3 lo, vec3 hi) { vec3 a = (lo - o) * iv, b = (hi - o) * iv, m = min(a, b), M = max(a, b); return vec2(max(m.x, max(m.y, m.z)), min(M.x, min(M.y, M.z))); }
void block(vec3 o, vec3 d, vec3 iv, vec3 lo, vec3 hi, vec3 tone, inout float best, inout vec3 col) {
    vec2 t = slab(o, iv, lo, hi); if (t.x > t.y || t.x < .05 || t.x > best) return;
    best = t.x; vec3 q = o + d * t.x, m = min(abs(q - lo), abs(q - hi)); float up = m.y < m.x && m.y < m.z ? (abs(q.y - hi.y) < abs(q.y - lo.y) ? 1. : .42) : m.x < m.z ? .62 : .78;
    float g = h(floor((q + 64.) * 5. + .01) * 1.37); col = tone * up * (.80 + .20 * floor(g * 4.) / 3.) * (.86 + .14 * smoothstep(0., .3, min(max(m.x, m.y), max(m.y, m.z))));
}
vec4 palms(vec3 o, vec3 d, float far) {
    float best = far; vec3 col = vec3(0.), iv = 1. / (d + vec3(1e-5));
    for (int i = 0; i < 12; i++) {
        float k = float(i), s = i % 2 == 0 ? 1. : -1., a = h2(vec2(k, 3.)), b = h2(vec2(k, 8.)); vec3 p = vec3(s * (9.5 + 9. * a + k * .6), 0., -8. + k * 2.3 + 2. * b); if (i > 8) p = vec3((k - 10.) * 9., 0., 19. + 6. * a); if (i > 9) p = vec3(-19. + (k - 10.) * 7., 1., -48. - (k - 10.) * 4.);
        float tall = 7. + floor(b * 4.), lean = (a - .5) * 2.4; vec2 t = slab(o, iv, p - vec3(5.6, 0., 5.6), p + vec3(5.6, tall + 2.5, 5.6)); if (t.x > t.y || t.y < 0. || t.x > best) continue;
        for (int j = 0; j < 5; j++) { float u = float(j) / 5., x = floor(lean * u * u * 8.) / 8.; block(o, d, iv, p + vec3(x - .42 + u * .1, u * tall - .05, -.42 + u * .1), p + vec3(x + .42 - u * .1, (u + .2) * tall, .42 - u * .1), vec3(.60, .43, .27) * (j % 2 == 0 ? 1. : .86), best, col); }
        vec3 c = p + vec3(lean, tall, 0.); vec3 g = vec3(.27, .60, .20);
        block(o, d, iv, c - vec3(.75, .3, .75), c + vec3(.75, .45, .75), g * 1.1, best, col); block(o, d, iv, c + vec3(.45, -.85, -.25), c + vec3(.95, -.3, .25), vec3(.42, .27, .16), best, col);
        for (int j = 0; j < 4; j++) { vec2 e = j == 0 ? vec2(1., 0.) : j == 1 ? vec2(-1., 0.) : j == 2 ? vec2(0., 1.) : vec2(0., -1.), w = abs(e.yx) * .62; float sw = .10 * floor(3. * sin(Time * 1.3 + k + float(j))) / 3.;
            for (int m = 0; m < 3; m++) { float r = .7 + float(m) * 1.45, y = .35 - float(m * m) * .42 + sw * float(m); vec2 A = e * r, B = e * (r + 1.5), lo = min(A, B) - w * (1. - .22 * float(m)), hi = max(A, B) + w * (1. - .22 * float(m)); block(o, d, iv, c + vec3(lo.x, y - .16, lo.y), c + vec3(hi.x, y + .16, hi.y), g * (1.05 - .10 * float(m)), best, col); } }
    }
    block(o, d, iv, vec3(-27., -1., -58.), vec3(-5., .7, -43.), vec3(.93, .84, .62), best, col); block(o, d, iv, vec3(-24., .7, -56.), vec3(-9., 1.5, -46.), vec3(.36, .64, .26), best, col);
    return vec4(col, best);
}
float shore(float x) { return -9.5 + floor(2.2 * sin(x * .21) + 1.4 * sin(x * .47 + 2.) + 1.1 * sin(Time * .55) * 2.) * .5; }
vec3 beachSky(vec3 o, vec3 d) {
    vec3 c = mix(vec3(.66, .84, .94), vec3(.20, .47, .86), smoothstep(0., .62, d.y));
    vec3 sc = normalize(vec3(.42, .62, -1.)), r = normalize(cross(sc, vec3(0., 1., 0.))), u = cross(r, sc); vec2 q = abs(vec2(dot(d, r), dot(d, u)) / max(.01, dot(d, sc)));
    float m = max(q.x, q.y); if (dot(d, sc) > 0.) c = mix(c, m < .058 ? vec3(1., .99, .90) : vec3(1., .95, .72), m < .075 ? 1. : .22 * step(m, .13));
    if (d.y > .03) { vec2 p = (o.xz + d.xz * (34. / d.y) + vec2(Time * .5, 0.)) / 5.; vec2 g = floor(p); float v = n(g * .31 + 9.) * .7 + n(g * .8) * .3; if (v > .56) c = mix(c, vec3(.97, .985, 1.) * (n((g + vec2(0., 1.)) * .31 + 9.) > .5 ? 1. : .92), .92 * smoothstep(.03, .16, d.y)); }
    vec4 t = palms(o, d, 90.); return t.w < 90. ? t.rgb : c;
}
vec3 beachFloor(vec3 w, vec3 o, vec3 d) {
    float far = length(w.xz - o.xz), cut = far > 40. ? 2. : far > 16. ? 8. : 16.; vec2 p = floor(w.xz * cut) / cut; float g = h2(p * 3.17 + 5.), soft = n(p * .7) * .6 + n(p * 2.3) * .4, line = shore(p.x), s = line - p.y; vec3 c;
    if (s < 0.) {
        float v = floor(clamp(soft * .75 + g * .35, 0., .99) * 4.) / 3.; c = mix(vec3(.80, .70, .49), vec3(.965, .895, .70), v); c *= mix(1., .74, smoothstep(-2.6, -1.6, s)); if (g > .994) c = vec3(.98, .93, .88);
    } else {
        float deep = smoothstep(0., 22., s), wave = sin(p.y * .85 + Time * 1.5 + 2.4 * n(vec2(p.x * .16, Time * .15))) * .5 + .5, tile = floor((n(p * vec2(.55, 1.5) + vec2(Time * .35, Time * .5)) * .75 + g * .25) * 4.) / 3.;
        c = mix(vec3(.30, .78, .76), vec3(.05, .30, .56), deep) * (.80 + .26 * tile + .10 * wave); if (wave > .93 && tile > .55 && s > 2.) c = mix(c, vec3(.90, .98, 1.), .75);
        if (s < .55 + .5 * g) c = vec3(.96, .99, 1.); c = mix(c, vec3(.60, .82, .94), .55 * pow(1. - max(0., -d.y), 6.)); if (g > .985 && far > 6.) c += .35;
    }
    vec4 t = palms(o, d, length(w - o)); return t.w < length(w - o) - .02 ? t.rgb : mix(c, vec3(.62, .82, .93), smoothstep(60., 170., far) * .7);
}

// ---- Chimera Shadow Garden: a lake of shadow under ribs, and things that surface in it
vec3 gardenSky(vec3 o, vec3 d) {
    vec2 sq = floor(vec2(atan(d.x, -d.z) * 24., d.y * 26.)); vec3 c = mix(vec3(.060, .075, .125), vec3(.012, .014, .028), smoothstep(0., .55, d.y)) * (.80 + .35 * n(sq * .33 + vec2(Time * .10, 0.)));
    c += vec3(.10, .13, .24) * exp(-abs(d.y) * 9.) * (.7 + .5 * n(vec2(sq.x * .4, Time * .3)));
    float best = 200.; vec3 col = vec3(0.), iv = 1. / (d + vec3(1e-5)), bone = vec3(.52, .55, .62);
    for (int i = 0; i < 7; i++) {                                                            // a spine far above, a pair of ribs at every joint
        float z = 20. - float(i) * 9.5, w = 21. + 2.5 * sin(float(i) * 1.7);
        block(o, d, iv, vec3(-1.6, 25., z - 2.2), vec3(1.6, 28., z + 2.2), bone, best, col); block(o, d, iv, vec3(-.7, 28., z - 1.), vec3(.7, 31., z + 1.), bone * .8, best, col);
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 6; k++) { float a = (float(k) + .5) / 6. * 1.5708, A = float(k) / 6. * 1.5708, C = float(k + 1) / 6. * 1.5708; vec2 p = vec2(sin(A) * w, cos(A) * 26. - 1.), q = vec2(sin(C) * w, cos(C) * 26. - 1.); float th = 1.25 - .10 * float(k); vec2 lo = min(p, q), hi = max(p, q);
            block(o, d, iv, vec3(s > 0 ? lo.x : -hi.x, lo.y, z - th * .6) - vec3(th * .4, 0., 0.), vec3(s > 0 ? hi.x : -lo.x, hi.y, z + th * .6) + vec3(th * .4, 0., 0.), bone * (1. - .09 * float(k)), best, col); }
    }
    if (best < 200.) c = mix(col * .95, vec3(.050, .062, .105), smoothstep(14., 74., best) * .85);
    return c;
}
vec3 gardenFloor(vec3 w, vec3 o, vec3 d) {
    float far = length(w.xz - o.xz), cut = far > 30. ? 2. : 8.; vec2 p = floor(w.xz * cut) / cut; float rc = length(p), v = n(p * .55 + vec2(Time * .10, Time * .07)) * .6 + n(p * 1.7 - Time * .16) * .4;
    vec3 c = mix(vec3(.010, .012, .022), vec3(.040, .050, .088), floor(v * 5.) / 4.) + vec3(.05, .065, .12) * step(.78, n(p * vec2(.35, 1.4) + Time * .22));
    vec2 cell = floor(p / 9.), q = p - (cell + .5) * 9.; float t0 = Time * .35 + h2(cell) * 9., life = fract(t0); vec2 at = (vec2(h2(cell + floor(t0)), h2(cell - floor(t0))) - .5) * 5.; q -= at;   // something looks up, and is gone again
    float open = smoothstep(.1, .25, life) * smoothstep(.75, .6, life); vec2 e = abs(vec2(abs(q.x) - 1.1, q.y)); if (rc > 7. && e.x < .5 && e.y < .30 * open) c = vec3(.62, .74, 1.);
    c = mix(c, gardenSky(w, vec3(d.x, -d.y, d.z)) * .8, .30 * pow(1. - max(0., -d.y), 2.5)); return mix(c, vec3(.050, .062, .105), smoothstep(22., 90., far) * .8);
}

// ---- Authentic Mutual Love: mist, cords tied across the sky, and a sword for every promise
vec2 around(vec3 o, vec3 d, float R) { float a = dot(d.xz, d.xz), b = dot(o.xz, d.xz), c = dot(o.xz, o.xz) - R * R; float q = b * b - a * c; return q < 0. ? vec2(-1.) : vec2((-b + sqrt(q)) / a, 1.); }
vec4 graves(vec3 o, vec3 d, float far) {
    for (int k = 0; k < 5; k++) {
        float R = 19. + float(k * k) * 2.6 + float(k) * 4.5; float t = around(o, d, R).x; if (t < 0. || t > far) continue;
        vec3 p = o + d * t; if (p.y > 3.6 || p.y < 0.) continue;
        float st = 1.7 + .25 * float(k), arc = atan(p.x, -p.z) * R / st, id = floor(arc), r = h2(vec2(id, float(k) + 2.)); if (r < .30) continue;
        vec2 q = vec2((fract(arc) - .5) * st, p.y); q.x += (h2(vec2(id, 7.)) - .5) * .6 - (q.y - .2) * (r - .65) * .9; q = floor(q * 16.) / 16. + .03; float x = abs(q.x), up = 1.15 + .5 * h2(vec2(id, 11.));
        vec3 c = vec3(0.); float a = 0.;
        if (q.y < up && x < .10) { c = mix(vec3(.52, .52, .64), vec3(.92, .92, 1.), step(q.x, 0.)); a = 1.; }
        if (q.y >= up && q.y < up + .13 && x < .30) { c = vec3(.40, .30, .62); a = 1.; }
        if (q.y >= up + .13 && q.y < up + .85 && x < .10) { c = mix(vec3(.08, .06, .14), vec3(.88, .86, .94), step(.5, fract(q.y * 4.))); a = 1.; }
        if (a > 0.) return vec4(mix(c, vec3(.70, .65, .78), smoothstep(14., 80., t) * .92), 1.);
    }
    return vec4(0.);
}
vec3 vowSky(vec3 o, vec3 d) {
    float up = max(d.y, 0.); vec3 c = mix(vec3(.74, .69, .82), vec3(.30, .26, .46), smoothstep(0., .42, up)); c = mix(c, vec3(.090, .072, .165), smoothstep(.35, .95, up));
    vec2 q = d.xz / (up + .22) * 3.; vec2 g = floor(q * 6.) / 6.; c += vec3(.20, .17, .26) * smoothstep(.46, .72, fb(g * .55 + vec2(Time * .02, 0.))) * smoothstep(.02, .3, up) * (1. - smoothstep(.6, 1., up));
    vec3 m = normalize(vec3(.12, .46, -1.)), rt = normalize(cross(m, vec3(0., 1., 0.))), u2 = cross(rt, m); if (dot(d, m) > 0.) { vec2 v = vec2(dot(d, rt), dot(d, u2)) / dot(d, m); v = floor(v * 90.) / 90.; float r = length(v); c = mix(c, vec3(.97, .95, 1.) * (.90 + .10 * n(v * 40.)), smoothstep(.205, .195, r)); c += vec3(.42, .36, .60) * exp(-max(r - .2, 0.) * 7.) * .55; }
    for (int i = 0; i < 6; i++) {                                                          // the cords: each hangs through its own arc and is never quite straight
        float k = float(i), a = k * 1.047 + .35, sag = .16 + .07 * h2(vec2(k, 4.)); vec2 e = vec2(cos(a), sin(a)); vec3 N = normalize(vec3(e.x, -.30 - .28 * h2(vec2(k, 9.)), e.y)), A = normalize(cross(N, vec3(0., 1., 0.)));
        float along = atan(dot(d, A), dot(d, cross(A, N))), off = dot(d, N) + sag * (along * along * .22) - .05 * sin(along * 3. + k), w = .020 + .012 * h2(vec2(k, 2.)); off = floor(off * 230.) / 230.;
        if (up < .015 || abs(off) > w) { if (up > .015) c *= 1. - .22 * smoothstep(w * 2.2, w, abs(off)); continue; }
        float lit = 1. - .55 * abs(off) / w, twist = fract(along * 8. + off / w * .35); c = mix(c, (twist < .74 ? vec3(.93, .91, .98) : twist < .82 ? vec3(.60, .55, .72) : vec3(.34, .22, .58)) * (.45 + .6 * lit), smoothstep(.015, .11, up));
    }
    vec4 s = graves(o, d, 200.); c = mix(c, s.rgb, s.a); return c;
}
vec3 vowFloor(vec3 w, vec3 o, vec3 d) {
    float far = length(w.xz - o.xz), cut = far > 30. ? 2. : 8.; vec2 p = floor(w.xz * cut) / cut; float a = fb(p * .22 + 3.), g = h2(p * 3.1);
    vec3 c = mix(vec3(.34, .31, .42), vec3(.66, .62, .74), a * 1.5) * (.86 + .22 * g); c *= 1. - .35 * smoothstep(.055, .02, abs(fb(p * .5 + 9.) - .46));
    float leaf = step(.985, h2(floor(w.xz * 4.) + 31.)); c = mix(c, vec3(.95, .92, 1.), leaf * step(far, 34.)); c = mix(c, vec3(.52, .38, .80), step(.9925, h2(floor(w.xz * 4.) + 77.)) * step(far, 34.));
    c = mix(c, vec3(.74, .69, .82), smoothstep(12., 75., far)); vec4 s = graves(o, d, length(w - o)); return mix(c, s.rgb, s.a);
}
// ---- Ceremonial Sea of Light: a meadow without an end, and everything in it turned toward the light
vec4 trunks(vec3 o, vec3 d, float far) {
    for (int k = 0; k < 3; k++) {
        float R = 27. + 15. * float(k), t = around(o, d, R).x; if (t < 0. || t > far) continue;
        vec3 p = o + d * t; if (p.y < 0. || p.y > 40.) continue;
        float st = 13. + 4. * float(k), arc = atan(p.x, -p.z) * R / st + .3 * float(k), id = floor(arc), r = h2(vec2(id, float(k) + 5.)); vec2 q = vec2((fract(arc) - .5) * st, p.y); q.x += (r - .5) * 3.; q = floor(q * 4.) / 4.;
        q.x += sin(q.y * .28 + r * 6.) * .8; float wide = 1.1 + .7 * r + 2.6 * exp(-q.y * .75) + .8 * smoothstep(9., 20., q.y); if (abs(q.x) > wide) continue;
        float bark = h2(vec2(floor(q.x * 3.), floor(q.y * .8 + r * 9.))), lit = .55 + .45 * (q.x / wide); vec3 c = mix(vec3(.20, .13, .08), vec3(.62, .44, .26), bark * .6 + .3 * lit) * (.6 + .5 * lit); c = mix(c, vec3(.36, .52, .20), step(.72, h2(floor(q * 2.) + 3.)) * smoothstep(6., 0., q.y));
        return vec4(mix(c, vec3(.96, .95, .76), .25 + .20 * float(k)), 1.);
    }
    return vec4(0.);
}
vec3 seaSky(vec3 o, vec3 d) {
    float up = max(d.y, 0.); vec3 c = mix(vec3(1., .97, .80), vec3(.62, .86, .74), smoothstep(0., .40, up)); c = mix(c, vec3(.36, .68, .66), smoothstep(.35, .9, up));
    vec4 k = trunks(o, d, 200.); c = mix(c, k.rgb, k.a);
    float t = (15. - o.y) / max(d.y, .02); vec2 q = o.xz + d.xz * t, g = floor(q * 1.6) / 1.6; float leaf = n(g * .20 + 4.) * .6 + n(g * .55) * .4, hole = smoothstep(9., 2.5, length(q - vec2(1., -7.))), see = smoothstep(.10, .26, up);
    if (leaf - hole * .5 > .40) { float v = h2(g * 2.3); vec3 l = mix(vec3(.13, .34, .13), vec3(.55, .74, .26), v * .7 + .3 * leaf); l = mix(l, vec3(1., .72, .84), step(.93, v)); c = mix(c, l + vec3(.30, .28, .10) * smoothstep(.52, .40, leaf - hole * .5), see * .94); }
    vec3 s = normalize(vec3(1., 15., -7.) - vec3(0., 0., 0.)); float cone = max(0., dot(d, s)); c += vec3(1., .92, .62) * pow(cone, 26.) * .75;
    float an = atan(d.x, -d.z), ray = n(vec2(an * 7. + 60., 2.)) * n(vec2(an * 17. + 20. - Time * .10, 5.)); c += vec3(1., .94, .66) * smoothstep(.22, .55, ray) * exp(-up * 1.6) * smoothstep(.0, .08, up) * .42;
    return c;
}
vec3 seaFloor(vec3 w, vec3 o, vec3 d) {
    float far = length(w.xz - o.xz), cut = far > 42. ? 1.5 : far > 18. ? 4. : 8.; vec2 p = floor(w.xz * cut) / cut; float g = h2(p * 2.7 + 1.), a = fb(p * .16), b = fb(p * .13 + 40.);
    vec3 grass = mix(vec3(.16, .36, .13), vec3(.44, .66, .24), g * .55 + a * .6), kind = a > .50 ? vec3(.98, .62, .80) : b > .48 ? vec3(.66, .66, 1.) : vec3(1., .97, .88);
    float many = smoothstep(.30, .62, n(p * .33 + 11.)) * .55 + .14; vec3 c = mix(grass, kind * (.80 + .25 * h2(p * 5.1)), step(1. - many, h2(p * 7.7 + 3.)));
    float roll = smoothstep(.55, 1., sin(p.x * .16 + p.y * .10 - Time * .9) * .5 + .5); c += vec3(.24, .22, .10) * roll; c *= .92 + .35 * exp(-length(w.xz) * .07);
    c = mix(c, vec3(1., .97, .80), smoothstep(14., 80., far) * .92); vec4 k = trunks(o, d, length(w - o)); return mix(c, k.rgb, k.a);
}
uniform sampler2D Sampler4;   // the same place, drawn small beforehand
uniform float Small;          // 1 while it is being drawn small, 2 when it only has to be looked up
vec3 skyOf(vec3 o, vec3 d) { return Kind > 6.5 ? seaSky(o, d) : Kind > 5.5 ? vowSky(o, d) : Kind > 4.5 ? gardenSky(o, d) : Kind > 3.5 ? beachSky(o, d) : Kind > 2.5 ? palmSky(o, d) : Kind > 1.5 ? hall(o, d) : Kind > .5 ? voidSky(d) : sky(d); }
vec3 floorOf(vec3 w, vec3 o, vec3 d, vec2 suv, vec3 hit) { return Kind > 6.5 ? seaFloor(w, o, d) : Kind > 5.5 ? vowFloor(w, o, d) : Kind > 4.5 ? gardenFloor(w, o, d) : Kind > 3.5 ? beachFloor(w, o, d) : Kind > 2.5 ? palmFloor(w, o, d) : Kind > 1.5 ? platform(w, o, d) : Kind > .5 ? voidFloor(w, d) : water(w, d, suv, hit); }

void main() {
    if (Small > .5 && Small < 1.5) {                                    // only the place itself, for every direction
        vec3 v = normalize(rayAt(uv, .99)), d = local(v);
        if (v.y < -.0004 && Cam.y > 0.) { vec3 hit = v * (-Cam.y / v.y); fragColor = vec4(floorOf(local(hit + Cam), local(Cam), d, uv, hit), 1.); }
        else fragColor = vec4(skyOf(local(Cam), d), 1.);
        gl_FragDepth = 1.;
        return;
    }
    float depth = texture(Sampler1, uv).r;
    vec4 src = texture(Sampler0, uv);
    vec3 rel = rayAt(uv, depth);
    vec3 dir = normalize(rayAt(uv, .99));
    vec3 col = src.rgb;
    float outD = depth;
    vec2 px = 1. / vec2(textureSize(Sampler1, 0));
    if (CutIn > .001) {
        vec3 rx = rayAt(uv + vec2(px.x, 0), texture(Sampler1, uv + vec2(px.x, 0)).r) - rel;
        vec3 ry = rayAt(uv + vec2(0, px.y), texture(Sampler1, uv + vec2(0, px.y)).r) - rel;
        vec3 N = normalize(cross(rx, ry)); if (dot(N, rel) > 0.) N = -N;
        vec3 q = rel - Caster;
        float self = step(length(q.xz), .95) * step(.10, q.y) * step(q.y, 2.15) * step(depth, .99999);
        vec3 orb = Caster + Look * .62 + vec3(0., 1.16, 0.);
        vec3 L = orb - rel; float ld = length(L);
        float lum = dot(src.rgb, vec3(.3, .59, .11));
        vec3 side = normalize(cross(Look, vec3(0, 1, 0)));
        vec3 c = mix(src.rgb, vec3(lum), .55) * (vec3(1.000, 0.271, 0.213) * max(0., dot(N, L / ld)) / (.10 + ld * ld * 1.6) * Orb * .55
               + vec3(1.000, 0.202, 0.142) * (pow(max(0., dot(N, normalize(side - Look * .5))), 1.5) + pow(max(0., dot(N, normalize(-side - Look * .7))), 1.5)) * 1.1 + .015);
        c *= self * smoothstep(0., .4, Eyes + Orb);
        vec3 eye = Caster + vec3(0., 1.53, 0.) + Look * .27; // two lit eyes
        for (int i = -1; i <= 1; i += 2) {
            vec3 p = eye + side * .125 * float(i);
            vec2 e = abs(vec2(dot(dir * length(p) - p, side), (dir * length(p) - p).y));
            float vis = step(length(p) - .12, length(rel));
            c += vec3(1.000, 0.323, 0.280) * Eyes * vis * (step(max(e.x - .035, e.y), .028) * 2.6 + .010 / (.004 + dot(e, e)) * .10);
        }
        float od = length(cross(dir, orb)), core = .085 * Orb;
        float halo = exp(-max(0., od - core) * 13.) * Orb;
        c = mix(c, vec3(0.), smoothstep(core, core * .86, od) * step(.01, Orb));
        c += vec3(1.000, 0.197, 0.127) * halo * step(core, od) * 1.15 + vec3(1.000, 0.342, 0.312) * smoothstep(.02, .0, abs(od - core)) * Orb * 1.2;
        if (Kind > .5) c = c.bgr;
        col = mix(col, c, CutIn);
    }
    if (Rad > .01) {
        vec3 P = rel + Cam;
        bool isSky = depth > .999995;
        float dist = isSky ? 150. : length(P);
        dist = min(dist, 40. + 110. * clamp(dir.y * 1.5 + .05 * h(floor(dir * 26.)), 0., 1.));  // past the horizon the edge climbs the sky
        float real = length(P);
        float edge = dist - Rad;
        if (edge < 0.) {
            vec3 d = local(dir);
            vec3 lp = local(P);
            bool vanish = isSky || !alive(uv) || real > (Kind > .5 ? 19. : 34.) || P.y < (Kind > .5 ? -1.5 : -.03);
            if (vanish) {
                if (dir.y < -.0004 && Cam.y > 0.) {
                    float t = -Cam.y / dir.y;
                    vec3 hit = dir * t;
                    vec4 cl = Mat * vec4(hit, 1.);
                    outD = clamp(cl.z / cl.w * .5 + .5, 0., .999999);
                    col = Small > 1.5 ? texture(Sampler4, uv).rgb : floorOf(local(hit + Cam), local(Cam), d, uv, hit);
                } else { outD = 1.; col = Small > 1.5 ? texture(Sampler4, uv).rgb : skyOf(local(Cam), d); }
            } else {
                vec3 xa = rayAt(uv + vec2(px.x, 0), texture(Sampler1, uv + vec2(px.x, 0)).r) - rel, xb = rel - rayAt(uv - vec2(px.x, 0), texture(Sampler1, uv - vec2(px.x, 0)).r);
                vec3 ya = rayAt(uv + vec2(0, px.y), texture(Sampler1, uv + vec2(0, px.y)).r) - rel, yb = rel - rayAt(uv - vec2(0, px.y), texture(Sampler1, uv - vec2(0, px.y)).r);
                vec3 N = normalize(cross(dot(xa, xa) < dot(xb, xb) ? xa : xb, dot(ya, ya) < dot(yb, yb) ? ya : yb));
                if (dot(N, rel) > 0.) N = -N;
                vec3 ln = local(N);
                float lum = dot(src.rgb, vec3(.3, .59, .11));
                vec3 c = mix(vec3(0.085, 0.009, 0.005), vec3(1.000, 0.220, 0.166), pow(lum, 1.35));
                float key = max(0., dot(ln, normalize(vec3(.1, .55, -1.)))), fill = max(0., dot(ln, normalize(vec3(-.4, .5, .8))));
                c *= .40 + key * 1.35 + fill * .70;
                c += vec3(1.000, 0.157, 0.096) * pow(1. - max(0., dot(N, -dir)), 3.) * .62 * smoothstep(.1, .5, ln.y + .6);
                c += vec3(1., .5, .16) * lum * max(0., -ln.z) * .22 * smoothstep(34., 6., length(lp - vec3(0., 4., -34.)));
                if (Kind > 6.5) c = src.rgb * (.80 + .35 * key) + vec3(.09, .085, .04);
                else if (Kind > 5.5) c = src.rgb * (.62 + .50 * fill) * vec3(.98, .94, 1.08) + vec3(.40, .34, .62) * pow(1. - max(0., dot(N, -dir)), 2.5) * .45;
                else if (Kind > 4.5) c = src.rgb * (.55 + .55 * fill) * vec3(.88, .94, 1.12) + vec3(.30, .38, .62) * pow(1. - max(0., dot(N, -dir)), 2.5) * .7;
                else if (Kind > 3.5) c = src.rgb * (.82 + .30 * key) + vec3(.05, .05, .03);
                else if (Kind > 2.5) c = src.rgb * (.40 + .55 * fill) * vec3(.88, .94, 1.12) + vec3(.32, .48, 1.) * pow(1. - max(0., dot(N, -dir)), 2.5) * .55;
                else if (Kind > 1.5) c = src.rgb * (.62 + .5 * key) + (Lamp * .22 + vec3(.10, .12, .15)) * pow(1. - max(0., dot(N, -dir)), 2.5) + Lamp * lum * .25;
                else if (Kind > .5) c = mix(src.rgb * .55, c.bgr, .55) + vec3(.30, .50, .9) * pow(1. - max(0., dot(N, -dir)), 2.5) * .7;
                if (ln.y > .8 && P.y < .12) c = mix(c, Small > 1.5 ? texture(Sampler4, uv).rgb : floorOf(lp, local(Cam), d, uv, rel), .9);
                col = c * (1. - (Kind > 3.5 && Kind < 4.5 || Kind > 5.5 ? 0. : .35) * smoothstep(14., 30., dist));
            }
        }
        float w = exp(-abs(edge) * (edge > 0. ? 2.6 : .8)) * step(Rad, 135.);
        vec3 lit = vec3(1.000, 0.250, 0.181) * w * 1.5 + vec3(1.) * exp(-abs(edge) * 9.) * step(Rad, 135.);
        col += Kind > 2.5 ? lit.bgr * vec3(.7, .9, 1.) : Kind > 1.5 ? vec3(dot(lit, vec3(.4))) * (Lamp * .7 + .3) : Kind > .5 ? lit.bgr : lit;
    }
    fragColor = vec4(col, 1.);
    gl_FragDepth = outD;
}
