#version 150
uniform float Time;
uniform float Mode;   // 0 shrine, 1 mirrored shrine, 2 debris in daylight, 3 debris in the domain
uniform vec3 Origin;  // part origin in shrine axes, y = how far it has risen
uniform float Dim;
in vec3 lp;
in vec3 nn;
in vec4 col;
out vec4 fragColor;
float h(vec3 p) { p = fract(p * vec3(.1031, .1030, .0973)); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }
void main() {
    vec3 N = normalize(nn), P = lp + Origin;
    if (Mode > 1.5) {
        float l = .55 + .45 * max(0., dot(N, normalize(vec3(.3, .9, .4))));
        vec3 a = Mode > 2.5 ? vec3(0.400, 0.061, 0.041) * (.4 + 2.4 * dot(col.rgb, vec3(.33))) : col.rgb;
        if (Mode < 2.5 && col.a > .5) l = 1.15;                                // it gives its own light
        fragColor = vec4(a * l, 1.);
        return;
    }
    if (P.y < -.02) discard;
    vec3 k = floor(lp * 8. + N * .02);
    float px = h(k), big = h(floor(lp * 1.7 + 9.));
    vec3 c;
    if (col.a > .5) {
        float fl = .90 + .10 * sin(Time * 6. + big * 40.) * step(col.b, col.r);
        c = col.rgb * (1.02 + .18 * px) * fl * 1.12;
    } else {
        vec3 al = col.rgb * (.74 + .34 * px + .18 * big);
        float grain = step(.5, fract((abs(N.y) > .5 ? lp.x : lp.y) * 1.9 + px * .3));
        al *= .94 + .08 * grain;
        float back = max(0., dot(N, normalize(vec3(.12, .62, -.8)))), front = max(0., dot(N, normalize(vec3(-.45, .55, .75)))), top = max(0., N.y);
        vec3 l = vec3(0.270, 0.043, 0.030) + vec3(1.150, 0.271, 0.213) * back * 1.15 + vec3(0.840, 0.164, 0.131) * front * 1.15 + vec3(0.620, 0.112, 0.080) * top * .55;
        float hall = length((P - vec3(0., 5.5, -4.)) * vec3(.62, 1., .8));
        l += vec3(1., .52, .18) * 1.25 * exp(-hall * .17) * (.35 + .65 * max(0., dot(N, normalize(vec3(0., 5., -6.) - P))));
        float path = min(abs(abs(P.x) - 7.), 6.);
        l += vec3(1., .5, .18) * .55 * exp(-path * .9 - abs(P.y - 3.) * .55) * step(6., P.z);
        l *= .62 + .38 * smoothstep(-1., 7., P.y);
        if (N.y < -.5) l *= .45;
        c = al * l;
        float wet = smoothstep(1.1, .0, P.y);
        c = mix(c, c * .45, wet);
        c += vec3(1.000, 0.224, 0.147) * smoothstep(.16, .0, abs(P.y - .10 - .05 * sin(Time * 3. + P.x * 2. + P.z))) * .55;
    }
    float dist = length(P - vec3(0., 2., 42.));
    c = mix(c, vec3(0.150, 0.017, 0.009), smoothstep(48., 130., dist) * .82);
    fragColor = vec4(c * Dim, 1.);
}
