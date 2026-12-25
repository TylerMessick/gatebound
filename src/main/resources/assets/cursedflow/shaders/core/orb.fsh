#version 150
// The spheres of Limitless. The picture behind them is bent: inward for Blue, outward for Red, torn for Purple.
uniform sampler2D Sampler0;
uniform vec2 Size;   // of the screen; 0 = nothing to bend
uniform float Time;
uniform sampler2D Sampler1;
uniform vec2 Deep;   // of the projection; 0 = no soft end
in vec2 u;
in vec4 k;           // kind / 8, strength, seed, how far along
out vec4 fragColor;
uniform sampler2D Sampler5;   // soft noise, ready made
float h(vec2 p) { p = fract(p * vec2(123.34, 345.45)); p += dot(p, p + 34.345); return fract(p.x * p.y); }
float n(vec2 p) { vec2 i = floor(p), f = p - i; f = f * f * (3. - 2. * f); return texture(Sampler5, (i + f + .5) / 256.).r; }                   // the same soft noise as before, looked up instead of worked out
float fbm(vec2 p) { return n(p) * .54 + n(p * 2.03 + 17.) * .28 + n(p * 4.1 + 41.) * .18; }
const float REACH = 4.;   // the quad is this many radii wide
void main() {
    vec2 p = (u * 2. - 1.) * REACH;
    float r = length(p), kind = floor(k.r * 8. + .5), s = k.g, seed = k.b * 60., edge = smoothstep(REACH, REACH * .55, r);
    if (r > REACH) discard;
    vec2 d = p / max(r, .001);
    vec3 light = vec3(0.);
    float cover = 0., bend = 0.;
    if (kind < .5) {                                                       // Blue: everything spirals in and does not come out
        float tw = log(max(r, .05)) * 2.4 + Time * 3.2;
        vec2 q = mat2(cos(tw), -sin(tw), sin(tw), cos(tw)) * d;
        float arms = fbm(q * 2.1 + seed), fine = fbm(q * 5.5 + vec2(r * .8 + Time * 2.2, seed));
        float fall = exp(-max(r - 1., 0.) * 1.25), body = smoothstep(1.04, .94, r);
        light += vec3(.10, .42, 1.) * pow(arms, 2.2) * 2.7 * fall * (1. - body) + vec3(.55, .85, 1.) * pow(fine, 4.) * 2.4 * fall * (1. - body);
        float z = sqrt(max(0., 1. - r * r)), inner = fbm(q * 1.6 + r * 2.);
        light += body * (vec3(.05, .28, 1.) * (.35 + 1.1 * inner) * (1. - z * .75) + vec3(.70, .92, 1.) * exp(-abs(r - .97) * 13.) * 1.1);
        light *= mix(1., smoothstep(.0, .42, r), body);                      // nothing at all in the middle
        cover = body * .93 + (1. - body) * fall * .30 * arms;
        bend = -.085 * exp(-pow(r - 1.1, 2.) * .9);
    } else if (kind < 1.5) {                                               // Red: beating, pressing out
        float beat = .5 + .5 * sin(Time * 26. + seed), a = fbm(d * 2.6 + vec2(seed, 0.) - d * Time * 1.6);
        float body = smoothstep(1.05, .90, r + (a - .5) * .16), fall = exp(-max(r - 1., 0.) * 1.5);
        float rays = pow(fbm(d * 6. + seed + floor(Time * 14.) * 3.7), 3.) * 3.2, wave = exp(-abs(fract(Time * 2.2) * 3. + 1. - r) * 6.);
        light += vec3(1., .10, .08) * fall * (.55 + .35 * beat) * (1. - body) + vec3(1., .35, .22) * rays * fall * (1. - body) + vec3(1., .22, .16) * wave * .45;
        light += body * mix(vec3(1., .08, .05), vec3(1., .86, .74), smoothstep(.75, .0, r) * (.75 + .25 * beat)) * (.85 + .5 * a);
        cover = body * .90 + (1. - body) * fall * .22;
        bend = .060 * exp(-pow(r - 1.2, 2.) * 1.3) * (.7 + .5 * beat);
    } else if (kind < 2.5) {                                               // Purple: neither, and both
        float tw = r * .9 - Time * 1.4;
        vec2 q = mat2(cos(tw), -sin(tw), sin(tw), cos(tw)) * d;
        float a = fbm(q * 2.4 + seed), b = fbm(q * 4.6 + vec2(-r * 1.6 + Time * 1.8, seed + 9.)), body = smoothstep(1.03, .95, r + (a - .5) * .10), fall = exp(-max(r - 1., 0.) * 1.15);
        float z = sqrt(max(0., 1. - min(r, 1.) * min(r, 1.)));
        vec3 skin = mix(vec3(.34, .04, .80), vec3(.80, .30, 1.), pow(b, 1.3)) * (.35 + 1.0 * (1. - z)) + vec3(1., .82, 1.) * exp(-abs(r - .96) * 15.) * 1.1;
        float veins = exp(-abs(fbm(p * 1.7 + vec2(Time * .7, seed)) - .5) * 34.);
        light += body * (skin + vec3(.95, .70, 1.) * veins * .85);
        float jag = fbm(d * 3.4 + vec2(floor(Time * 17.) * 5.1, seed)), arc = exp(-abs(r - 1.05 - jag * 1.1) * 15.) * smoothstep(.42, .62, jag);
        light += (1. - body) * (vec3(.55, .16, 1.) * fall * (.45 + .8 * a) + vec3(1., .86, 1.) * arc * 1.4 + vec3(.20, .35, 1.) * pow(max(0., -d.x), 3.) * fall * .8 + vec3(1., .15, .25) * pow(max(0., d.x), 3.) * fall * .8);
        cover = body * .94 + (1. - body) * fall * .34;
        bend = .070 * exp(-pow(r - 1.15, 2.) * 1.1) * (a - .3) * 2.;
    } else if (kind > 5.5) {                                               // a ball of steel, and the color it came up in
        float hue = floor(k.b * 60. + .5), body = smoothstep(1.02, .97, r), z = sqrt(max(0., 1. - r * r));
        vec3 tint = hue < .5 ? vec3(.80, .88, 1.) : hue < 1.5 ? vec3(.12, 1., .42) : hue < 2.5 ? vec3(1., .10, .08) : hue < 3.5 ? vec3(1., .70, .16) : .55 + .45 * cos(Time * 5. + p.y * 2.2 + vec3(0., 2.1, 4.2));
        vec3 N = vec3(p, z), R = reflect(vec3(0., 0., -1.), N);
        vec3 room = Size.x > 1. ? texture(Sampler0, clamp(gl_FragCoord.xy / Size + vec2(-R.x, -R.y) * .32 * (1.15 - z), .002, .998)).rgb : vec3(.4 + .5 * R.y);
        vec3 metal = mix(room, vec3(dot(room, vec3(.33))), .5) * mix(vec3(1.), tint, hue < .5 ? .2 : .55) * (.45 + .75 * smoothstep(-.5, .9, R.y));
        float spec = pow(max(0., dot(N, normalize(vec3(-.45, .62, .64)))), 46.), low = pow(max(0., dot(N, normalize(vec3(.5, -.6, .4)))), 7.);
        light = body * (metal + vec3(1.) * spec * 1.2 + tint * (low * (hue < .5 ? .15 : .55) + pow(1. - z, 3.) * (hue < .5 ? .25 : .9)));
        light += (1. - body) * tint * exp(-max(r - 1., 0.) * 2.6) * (hue < .5 ? .05 : .38);
        cover = body + (1. - body) * exp(-max(r - 1., 0.) * 2.6) * .10;
    } else if (kind > 4.5) {                                               // a step through folded space: it closes on a line and is gone
        float t = k.a, x = abs(p.x), y = abs(p.y), open = 1. - smoothstep(0., .75, t), line = exp(-x * mix(3., 26., t)) * smoothstep(REACH * .95 * (1. - .4 * t), .0, y);
        float th = n(vec2(p.x * 9. + seed, p.y * .8)), fall = exp(-r * .8);
        light = vec3(.75, .92, 1.) * line * (1. - t) * 1.5 + vec3(.22, .52, 1.) * pow(th, 3.) * fall * (1. - t) * 1.6;
        cover = line * (1. - t) * .5;
        bend = -.16 * open * exp(-r * r * .35);
    } else if (kind > 3.5) {                                               // Infinity: what comes in slows down for ever, ring in ring
        float t = k.a, fade = (1. - t) * (1. - t), z = log(max(r, .02)) * 2.6 + t * 3.2, wob = n(d * 3. + seed);
        float ring = exp(-abs(fract(z) - .5) * 11.) * exp(-r * .95) * smoothstep(REACH * .9, .3, r), core = exp(-r * 7.);
        light = (vec3(.62, .84, 1.) * ring * (.35 + .75 * wob) + vec3(.90, .97, 1.) * core * .9) * fade;
        cover = (ring * .25 + core * .4) * fade;
        bend = .055 * sin(z * 6.2831) * exp(-r * .8) * fade;
    } else {                                                               // the Void from outside: a black shell
        float rim = exp(-abs(r - 1.) * 26.), haze = exp(-max(r - 1., 0.) * 7.), body = smoothstep(1.004, .996, r), f = fbm(d * 5. + Time * .2);
        light = vec3(.55, .80, 1.) * (rim * (.5 + .8 * f) + haze * .16 * (1. - body)) + body * vec3(.004, .006, .014);
        cover = body + (1. - body) * haze * .15;
        edge = 1.;
    }
    if (kind < 2.5 && Deep.y != 0.) {                                      // it ends softly on the floor and on whoever stands in it
        float behind = Deep.y / (texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0).r * 2. - 1. + Deep.x), here = Deep.y / (gl_FragCoord.z * 2. - 1. + Deep.x), thick = max(.05, k.a * 8.);
        float soft = smoothstep(-.9, .5, (behind - here) / thick);
        edge *= soft;
    }
    if (kind > 3.5 && Deep.y != 0. && gl_FragCoord.z > texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0).r + .0004) discard;
    light *= s * edge;
    cover *= s * edge;
    vec4 o = vec4(light, cover);
    if (Size.x > 1. && kind != 3. && kind < 5.5) {
        float w = smoothstep(REACH * .95, REACH * .45, r) * min(1., s) * step(.001, edge);
        vec2 at = clamp(gl_FragCoord.xy / Size - d * bend * w * vec2(Size.y / Size.x, 1.), .001, .999);
        vec3 behind = texture(Sampler0, at).rgb * (1. - cover);
        o = vec4(light + behind * w, cover + (1. - cover) * w);
    }
    fragColor = o;
}
