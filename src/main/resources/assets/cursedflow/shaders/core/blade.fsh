#version 150
in vec2 u;
in vec4 k; // r reveal, g life, b kind (0 blade, .25 streak, .5 glint, .75 bolt, 1 ring)
in vec3 tint;
out vec4 fragColor;
void main() {
    vec3 hot = mix(tint, vec3(1.), .62);
    if (k.b > .9) { // shock ring
        float r = length(u * 2. - 1.);
        float a = smoothstep(.70, .97, r) * smoothstep(1., .97, r) * k.g;
        fragColor = vec4(hot * a + tint * a * .7, a * .25);
    } else if (k.b > .65 && k.b < .8) { // black lightning with a colored rim
        float y = abs(u.y * 2. - 1.);
        float core = smoothstep(.40, .30, y), rim = smoothstep(.66, .44, y) * (1. - core), glow = exp(-y * 2.6) * (1. - core) * .55 * (1. - smoothstep(.8, 1., y));
        fragColor = vec4((mix(tint, vec3(1.), .10) * rim * 1.35 + tint * glow) * k.g, (core * .98 + rim * .8) * k.g);
    } else if (k.b > .57) { // the web: one net of cracks running out through the ground
        vec2 p = u * 2. - 1.;
        float r = length(p), a = atan(p.y, p.x) / 6.28318 * 13., cell = floor(a), f = fract(a);
        float j0 = fract(sin(cell * 12.9898) * 43758.5), j1 = fract(sin(mod(cell + 14., 13.) * 12.9898) * 43758.5);
        float bend = sin(r * 13. + cell * 2.) * .10 * r, spoke = min(abs(f - bend), abs(1. - f + bend)) / 13. * 6.28318 * r;   // cracks outward
        float x = f * (1. - f) * 1.3, ringd = 1.;
        for (int i = 1; i < 6; i++) { float R = (float(i) + (j0 - .5) * .5) * .19; ringd = min(ringd, abs(r - R + x * .16 * float(i) * .5)); }          // and the threads between
        float thin = .012 + .014 * (1. - r), dist = min(spoke / 1.5, ringd * 1.25 + .004 * j1);
        float on = smoothstep(k.r + .02, k.r - .06, r) * smoothstep(1., .82, r), core = smoothstep(thin, thin * .4, dist), glow = exp(-dist * 26.), front = exp(-abs(r - k.r) * 22.) * step(k.r, .99);
        fragColor = vec4((tint * glow * .55 + mix(tint, vec3(1.), .30) * smoothstep(thin * 2.1, thin, dist) * (1. - core * .8) + tint * front * .5) * on * k.g, (core * .85 + glow * .22) * on * k.g);
    } else if (k.b > .4 && k.b < .55) { // four-point glint
        vec2 q = abs(u * 2. - 1.);
        float s = max(0., 1. - (q.x + q.y * 9.)) + max(0., 1. - (q.y + q.x * 9.)) + .25 * max(0., 1. - length(q) * 2.6);
        fragColor = vec4(hot * s * k.g * 1.3, 0.);
    } else if (k.b > .3 && k.b < .4) { // one straight cut: nothing in the middle, burning along both lips
        if (u.x > k.r) discard;
        float x = u.x * 2. - 1., w = pow(max(0., 1. - abs(x)), .42) * k.a, y = abs(u.y * 2. - 1.) / max(w, .001);
        y += (sin(u.x * 47.) + sin(u.x * 121. + 2.)) * .010;
        float core = smoothstep(.26, .12, y), edge = exp(-abs(y - .24) * 15.), glow = exp(-y * 3.2) * smoothstep(1., .5, y);
        fragColor = vec4((mix(tint, vec3(1.), .50) * edge * 1.15 + tint * glow * .75) * k.g, (core * .92 + edge * .35 + glow * .12) * k.g);
    } else if (k.b > .12) { // streak of force
        float x = u.x * 2. - 1., y = abs(u.y * 2. - 1.), w = pow(max(0., 1. - abs(x)), .7);
        float a = smoothstep(w, w * .35, y) * k.g;
        fragColor = vec4(mix(tint, vec3(1.), smoothstep(.5, .0, y)) * a * 1.25, a * .5);
    } else {
        if (u.x > k.r) discard; // a crescent, bowed the way the blade went
        float x = u.x * 2. - 1., w = .34 * pow(max(0., 1. - abs(x)), .75) * k.a;
        float d = (u.y * 2. - 1.) - (.62 - 1.35 * x * x), tail = smoothstep(.0, .5, u.x);
        float y = (d > 0. ? d * 2.1 : -d * .62) / max(w, .001) + sin(u.x * 61.) * .03 + sin(u.x * 143. + 2.) * .02;
        float core = smoothstep(.42, .10, y), edge = exp(-abs(y - .42) * 9.), glow = exp(-y * 1.7) * .6 * smoothstep(2.1, .9, y);
        fragColor = vec4((mix(tint, vec3(1.), .65) * edge * 1.2 + tint * glow * (1. - core * .7)) * k.g, (core * .62 + edge * .45) * k.g) * tail;
    }
}
