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
    } else if (k.b > .65) { // black lightning with a colored rim
        float y = abs(u.y * 2. - 1.);
        float core = smoothstep(.40, .30, y), rim = smoothstep(.66, .44, y) * (1. - core), glow = exp(-y * 2.6) * (1. - core) * .55 * (1. - smoothstep(.8, 1., y));
        fragColor = vec4((mix(tint, vec3(1.), .35) * rim * 1.5 + tint * glow) * k.g, (core * .98 + rim * .8) * k.g);
    } else if (k.b > .4) { // four-point glint
        vec2 q = abs(u * 2. - 1.);
        float s = max(0., 1. - (q.x + q.y * 9.)) + max(0., 1. - (q.y + q.x * 9.)) + .25 * max(0., 1. - length(q) * 2.6);
        fragColor = vec4(hot * s * k.g * 1.3, 0.);
    } else if (k.b > .12) { // streak of force
        float x = u.x * 2. - 1., y = abs(u.y * 2. - 1.), w = pow(max(0., 1. - abs(x)), .7);
        float a = smoothstep(w, w * .35, y) * k.g;
        fragColor = vec4(mix(tint, vec3(1.), smoothstep(.5, .0, y)) * a * 1.25, a * .5);
    } else {
        if (u.x > k.r) discard;
        float x = u.x * 2. - 1., w = pow(max(0., 1. - abs(x)), .5);
        float jag = (sin(u.x * 61.) * .5 + sin(u.x * 143. + 2.) * .3 + sin(u.x * 311.) * .2) * .045;
        float y = abs(u.y * 2. - 1.) / max(w, .001) + jag;
        float core = smoothstep(.30, .22, y), edge = smoothstep(.52, .34, y) * (1. - core), glow = exp(-y * 3.) * (1. - core) * .6;
        fragColor = vec4((mix(tint, vec3(1.), .7) * edge * 1.45 + tint * glow) * k.g, (core * .97 + edge) * k.g);
    }
}
