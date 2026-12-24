#version 150
// Flesh: tapered limbs melted into one body and drawn point by point, so nothing about it has an edge it was not given.
uniform mat4 Mat;
uniform mat4 S0; uniform mat4 S1; uniform mat4 S2; uniform mat4 S3; uniform mat4 S4; uniform mat4 S5; uniform mat4 S6; uniform mat4 S7;   // two limbs each: from.xyz, radius, to.xyz, radius
uniform vec4 Ball;   // everything is inside this
uniform vec4 Flat;   // squeezed along this way, by that much (0 = round)
uniform vec4 Eye0;
uniform vec4 Eye1;
uniform vec3 Skin;
uniform vec3 Soul;   // the light under it
uniform vec3 Origin; // where the pattern hangs, so it moves with the body
uniform float Count;
uniform float Melt;  // how far limbs run into each other
uniform float Time;
uniform float Bright;
uniform float Heat;  // how much of the light comes through
uniform float Steps;
in vec3 at;
out vec4 fragColor;
float h(vec3 p) { p = fract(p * vec3(.1031, .1030, .0973)); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }
float n(vec3 p) { vec3 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f); return mix(mix(mix(h(i), h(i + vec3(1, 0, 0)), f.x), mix(h(i + vec3(0, 1, 0)), h(i + vec3(1, 1, 0)), f.x), f.y), mix(mix(h(i + vec3(0, 0, 1)), h(i + vec3(1, 0, 1)), f.x), mix(h(i + vec3(0, 1, 1)), h(i + vec3(1, 1, 1)), f.x), f.y), f.z); }
float limb(vec3 p, vec4 a, vec4 b) { vec3 q = p - a.xyz, e = b.xyz - a.xyz; float k = clamp(dot(q, e) / max(dot(e, e), 1e-6), 0., 1.); return length(q - e * k) - mix(a.w, b.w, k); }
float smin(float a, float b, float k) { float q = max(k - abs(a - b), 0.) / k; return min(a, b) - q * q * k * .25; }
vec2 pair(vec3 p, mat4 m, float i) { return vec2(i < Count ? limb(p, m[0], m[1]) : 99., i + 1. < Count ? limb(p, m[2], m[3]) : 99.); }
float body(vec3 p) {
    if (Flat.w > 0.) p += Flat.xyz * dot(p - S0[0].xyz, Flat.xyz) * Flat.w;
    float d = 99.; vec2 q;
    q = pair(p, S0, 0.); d = smin(smin(d, q.x, Melt), q.y, Melt);
    if (Count > 2.) { q = pair(p, S1, 2.); d = smin(smin(d, q.x, Melt), q.y, Melt); }
    if (Count > 4.) { q = pair(p, S2, 4.); d = smin(smin(d, q.x, Melt), q.y, Melt); }
    if (Count > 6.) { q = pair(p, S3, 6.); d = smin(smin(d, q.x, Melt), q.y, Melt); }
    if (Count > 8.) { q = pair(p, S4, 8.); d = smin(smin(d, q.x, Melt), q.y, Melt); }
    if (Count > 10.) { q = pair(p, S5, 10.); d = smin(smin(d, q.x, Melt), q.y, Melt); }
    if (Count > 12.) { q = pair(p, S6, 12.); d = smin(smin(d, q.x, Melt), q.y, Melt); }
    if (Count > 14.) { q = pair(p, S7, 14.); d = smin(smin(d, q.x, Melt), q.y, Melt); }
    return Flat.w > 0. ? d / (1. + Flat.w * .92) : d;
}
void main() {
    vec3 d = normalize(at), c = Ball.xyz;
    float b = dot(d, c), q = b * b - dot(c, c) + Ball.w * Ball.w;
    if (q < 0.) discard;
    q = sqrt(q);
    float t = max(.02, b - q), far = b + q, g = 0., near = 9.;
    if (far < 0.) discard;
    bool hit = false;
    for (int i = 0; i < 90; i++) {
        if (float(i) >= Steps * (1. + Flat.w * .3) || t > far) break;
        g = body(d * t);
        near = min(near, g);
        if (g < .0016 * max(1., t * .5)) { hit = true; break; }
        t += g * .92;
    }
    if (!hit) discard;
    vec3 p = d * t, w = p - Origin;
    vec2 e = vec2(.004 * max(1., t * .35), 0.);
    vec3 N = normalize(vec3(body(p + e.xyy) - g, body(p + e.yxy) - g, body(p + e.yyx) - g));
    float k = 6.5, big = n(w * 2.6 + 9.), mid = n(w * k), fine = n(w * 27.);
    vec3 bump = vec3(n(w * k + vec3(.12, 0., 0.)) - mid, n(w * k + vec3(0., .12, 0.)) - mid, n(w * k + vec3(0., 0., .12)) - mid) * 1.5 + (vec3(n(w * 27. + vec3(.3, 0., 0.)), n(w * 27. + vec3(0., .3, 0.)), n(w * 27. + vec3(0., 0., .3))) - fine) * .28;
    vec3 M = normalize(N - bump * .55);
    // seams: where it was joined
    float sw = big * 1.5 + w.y * .42, line = abs(fract(sw) - .5) * 2., seam = smoothstep(.10, .02, abs(line - .5)), stitch = seam * smoothstep(.30, .42, abs(fract((w.x - w.z + w.y * .4) * 5.5) - .5));
    float vein = pow(1. - abs(n(w * 4.4 + vec3(0., Time * .25, 0.)) * 2. - 1.), 9.);
    vec3 L = normalize(vec3(.35, .85, .30)), V = -d;
    float lit = dot(M, L), wrap = max(0., (lit + .45) / 1.45), sky = .5 + .5 * M.y, thin = clamp(1. - body(p - N * .16) / -.16, 0., 1.);
    float ao = clamp(.35 + body(p + N * .14) / .14 * .65, 0., 1.) * clamp(.55 + body(p + N * .45) / .45 * .45, 0., 1.);
    float blot = smoothstep(.52, .74, n(w * 3.7 + 30.)), pore = smoothstep(.62, .80, fine);
    vec3 skin = Skin * mix(vec3(.60, .64, .80), vec3(1.08, 1.0, .96), smoothstep(.25, .75, big)) * (.72 + .46 * mid) * (.90 + .20 * fine) * (1. - .16 * pore);
    skin = mix(skin, skin * vec3(.92, .60, .66), blot * .55);
    skin = mix(skin, skin * vec3(.40, .28, .36), seam * .75);
    skin = mix(skin, vec3(.10, .08, .11), stitch * .85);
    if (Flat.w > 0.) {                                                      // drawn thin enough it stops being flesh: bone, with an edge
        float edge = smoothstep(.55, .95, 1. - abs(dot(N, Flat.xyz)) * .9), out_ = smoothstep(.5, 1.5, length(p - S0[0].xyz));
        skin = mix(skin, vec3(.90, .87, .82) * (.8 + .3 * mid), edge * out_);
        skin = mix(skin, vec3(.62, .58, .62) * (.7 + .5 * n(w * vec3(3., 20., 20.))), .45 * out_ * (1. - edge));
        seam *= 1. - out_; stitch *= 1. - out_;
    }
    vec3 col = skin * (wrap * vec3(1.02, .96, .88) + sky * vec3(.26, .30, .42) + .10) * ao * Bright;
    col += skin * vec3(.90, .20, .20) * (thin * .16 + pow(max(0., .35 - abs(lit)), 1.2) * .40) * Bright * ao;            // light going through it
    float spec = pow(max(0., dot(M, normalize(L + V))), 42.), rim = pow(1. - max(0., dot(N, V)), 3.2);
    col += vec3(.85, .92, 1.) * spec * .42 * Bright * (.5 + fine);
    col += Soul * (rim * (.18 + .75 * Heat) + vein * Heat * Heat * .9 + seam * Heat * .45);
    for (int i = 0; i < 2; i++) {
        vec4 y = i == 0 ? Eye0 : Eye1;
        if (y.w <= 0.) continue;
        float r = length(p - y.xyz) / y.w;
        vec3 qv = (p - y.xyz) / y.w; float slit = length(qv * vec3(1., 2.6, 1.));                     // a sunken place, and something looking out of it
        col *= mix(1., .12, smoothstep(2.3, .9, r));
        col = mix(col, Soul * .35 + vec3(.95, .97, 1.), smoothstep(.95, .55, slit));
        col += Soul * exp(-slit * 1.1) * .45;
    }
    vec4 clip = Mat * vec4(p, 1.);
    gl_FragDepth = clip.z / clip.w * .5 + .5;
    fragColor = vec4(col, 1.);
}
