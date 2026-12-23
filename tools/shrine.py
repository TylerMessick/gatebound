"""Builds the drowned shrine: every part is a box. Front faces +Z, water level is y=0. Writes assets/.../shrine.bin"""
import math, random, struct, sys, os, json
MATS = [('stone', (.40, .47, .62), 0), ('stone_d', (.22, .27, .40), 0), ('lacquer', (.15, .15, .36), 0), ('wood', (.10, .11, .20), 0), ('tile', (.13, .19, .33), 0),
        ('tile_h', (.27, .38, .60), 0), ('gold', (.74, .58, .32), 0), ('rope', (.70, .68, .62), 0), ('paper', (.62, .80, 1.0), 1), ('lamp', (1.0, .62, .26), 1),
        ('moon', (.45, .74, 1.0), 1), ('bronze', (.20, .36, .42), 0), ('screen', (.95, .60, .30), 1)]
M = {m[0]: i for i, m in enumerate(MATS)}
G = []


class Grp:
    def __init__(s, name, delay, x=0, z=0, tilt=0):
        s.name, s.delay, s.x, s.z, s.tilt, s.b = name, delay, x, z, tilt, []
        G.append(s)

    def box(s, m, w, h, d, x, y, z, rx=0, ry=0, rz=0):
        s.b.append((x, y, z, w, h, d, rx, ry, rz, M[m]))

    def seg(s, m, a, b, w, d=None):
        v = [b[i] - a[i] for i in range(3)]
        n = math.sqrt(sum(q * q for q in v))
        s.box(m, w, n + w * .3, d or w, *[(a[i] + b[i]) / 2 for i in range(3)], rx=math.degrees(math.asin(max(-1, min(1, v[2] / n)))), rz=-math.degrees(math.atan2(v[0], v[1])))


def roof(g, cx, cy, cz, W, D, H, n, lift, ridge=.42, step=.8):
    """Hipped roof with a concave slope, tile ribs and corners that sweep up."""
    for k in range(n):
        t = k / n
        w, d = W * ((1 - t) ** 1.55 * (1 - ridge) + ridge), D * ((1 - t) ** 1.55 * .93 + .07)
        y, h = cy + H * t, H / n + .1
        g.box('tile', 2 * w - 1.2, h, 2 * d - 1.2, cx, y, cz)
        up = lambda q: lift * abs(q) ** 3.2 * (1 - t) ** 2.4
        for half, other, turn in ((w, d, 0), (d, w, 1)):
            m = max(2, round(2 * half / step))
            for i in range(m + 1):
                u = -half + 2 * half * i / m
                rib = i % 2 == 0
                dy = up(u / half)
                for s in (-1, 1):
                    px, pz = (u, s * (other - .3)) if not turn else (s * (other - .3), u)
                    q = 2 * half / m + .03
                    size = (q if not turn else .9, h + (.13 if rib else 0), .9 if not turn else q)
                    g.box('tile_h' if rib else 'tile', *size, cx + px, y + dy, cz + pz)
                    if k == 0 and rib:  # round tile ends in gold
                        e = .5
                        g.box('gold', .34, .34, .34, cx + (u if not turn else s * (other + e - .3)), y + dy - .02, cz + (s * (other + e - .3) if not turn else u))
    for sx in (-1, 1):  # corner ribs
        for sz in (-1, 1):
            p = None
            for k in range(n + 1):
                t = k / n
                w, d = W * ((1 - min(t, .999)) ** 1.55 * (1 - ridge) + ridge), D * ((1 - min(t, .999)) ** 1.55 * .93 + .07)
                c = (cx + sx * (w - .1), cy + H * t + lift * (1 - t) ** 2.4 + .3, cz + sz * (d - .1))
                if p: g.seg('tile_h', p, c, .5)
                p = c
            tip = (cx + sx * (W + .1), cy + lift + .3, cz + sz * (D + .1))
            g.seg('gold', tip, (tip[0] + sx * 1.0, tip[1] + 1.1, tip[2] + sz * 1.0), .32)
    # ridge with upswept crescent finials
    top = cy + H + .2
    r = W * ridge
    g.box('tile_h', 2 * r + .4, .7, .9, cx, top, cz)
    g.box('gold', 2 * r + .8, .22, 1.05, cx, top + .42, cz)
    for s in (-1, 1):
        prev = (cx + s * r, top + .3, cz)
        for i in range(1, 7):
            a = i / 6
            c = (cx + s * (r + 1.5 * math.sin(a * 2.2)), top + .3 + 2.6 * a, cz)
            g.seg('gold', prev, c, .55 - .06 * i)
            prev = c


def eaves(g, cx, y, cz, W, D):
    """Rafters and brackets under a roof."""
    for i in range(int(2 * W / .9) + 1):
        for s in (-1, 1): g.box('lacquer', .28, .3, 1.7, cx - W + i * .9, y, cz + s * (D - .6))
    for i in range(int(2 * D / .9) + 1):
        for s in (-1, 1): g.box('lacquer', 1.7, .3, .28, cx + s * (W - .6), y, cz - D + i * .9)


def post(g, x, z, y0, y1, w=1.0):
    g.box('lacquer', w, y1 - y0, w, x, (y0 + y1) / 2, z); g.box('stone', w + .7, .5, w + .7, x, y0 + .25, z); g.box('gold', w + .16, .35, w + .16, x, y0 + .85, z); g.box('gold', w + .16, .35, w + .16, x, y1 - 1.0, z)
    for k, q in enumerate((.5, 1.1, 1.7)): g.box('wood', w + q, .3, w + q, x, y1 - .7 + k * .3, z)


def shide(g, x, y, z, s=1.0):
    """Folded paper streamer."""
    for i in range(4): g.box('paper', .5 * s, .55 * s, .06, x + (.2 if i % 2 else -.2) * s, y - i * .5 * s, z, rz=10 if i % 2 else -10)


def rope(g, a, b, sag, w, n=26, papers=5):
    p = None
    for i in range(n + 1):
        t = i / n
        c = [a[k] + (b[k] - a[k]) * t for k in range(3)]
        c[1] -= sag * math.sin(math.pi * t)
        th = w * (.55 + .75 * math.sin(math.pi * t))
        if p:
            g.seg('rope', p, c, th)
            g.box('gold' if i % 4 == 0 else 'rope', th * 1.25, th * .5, th * 1.25, *c, rz=38)
        p = c
    for j in range(papers):
        t = (j + 1) / (papers + 1)
        g_y = a[1] + (b[1] - a[1]) * t - sag * math.sin(math.pi * t) - w * .9
        shide(g, a[0] + (b[0] - a[0]) * t, g_y, a[2] + (b[2] - a[2]) * t, .8 + w * .35)


def hall():
    g = Grp('hall', .0)
    for y, w, d, m in ((-1, 40, 28, 'stone_d'), (1.0, 38, 26, 'stone'), (2.6, 35, 23, 'stone_d')): g.box(m, w, 2.0 if y < 2 else 1.4, d, 0, y, -11)
    rnd = random.Random(5)
    for i in range(90):  # block courses on the plinth
        s = rnd.choice((-1, 1)); g.box(rnd.choice(('stone', 'stone_d')), rnd.uniform(1, 2.6), .7, .3, rnd.uniform(6.5, 18) * s, rnd.uniform(.2, 1.8), 2.1)
    for i in range(9): g.box('stone' if i % 2 else 'stone_d', 12, .4, .9, 0, .2 + i * .37, 6.6 - i * .8)
    for s in (-1, 1):
        g.box('stone', 1.4, 1.2, 9, s * 6.7, 1.9, 2.8, rx=-24); g.box('gold', .5, 1.4, .5, s * 6.7, 4.4, -1.0)
    F = 3.3
    g.box('wood', 33, .3, 21, 0, F + .1, -11)
    for x in range(-15, 16, 1): g.box('lacquer', .9, .06, 20.6, x, F + .27, -11)
    for x in (-14, -8.6, -4.6, 4.6, 8.6, 14): post(g, x, -2.2, F, 12.4, 1.1)
    for x in (-14, -7, 7, 14): post(g, x, -19.6, F, 12.4, 1.1)
    for z in (-8, -14): post(g, -14, z, F, 12.4, 1.1); post(g, 14, z, F, 12.4, 1.1)
    g.box('lacquer', 31, .9, .9, 0, 11.4, -2.2); g.box('gold', 31.2, .16, 1.0, 0, 11.9, -2.2); g.box('lacquer', 31, .7, .7, 0, 10.0, -2.2)
    for x in [i * 1.1 for i in range(-13, 14)]: g.box('wood', .24, .8, .3, x, 10.7, -2.2)
    g.box('wood', 28, 8, .5, 0, 7.4, -19.4)
    for s in (-1, 1):  # paper screens between the outer posts and along the sides
        for cx, w in ((11.3, 4.2),):
            g.box('screen', w, 5.6, .12, s * cx, 6.4, -2.4)
            for k in range(6): g.box('wood', .14, 5.7, .26, s * cx - w / 2 + k * w / 5, 6.4, -2.35)
            for k in range(6): g.box('wood', w, .14, .26, s * cx, 3.7 + k * 1.08, -2.35)
        for z in (-5.1, -11, -16.8):
            g.box('screen', .12, 5.4, 4.6, s * 14, 6.4, z)
            for k in range(6): g.box('wood', .26, 5.5, .14, s * 14, 6.4, z - 2.3 + k * .92)
            for k in range(5): g.box('wood', .26, .14, 4.6, s * 14, 3.9 + k * 1.2, z)
    # veranda rail
    for s in (-1, 1):
        for y in (4.4, 5.0): g.box('lacquer', 10, .2, .2, s * 11.6, y, -.4)
        for k in range(6): g.box('lacquer', .3, 1.6, .3, s * (6.9 + k * 1.9), 4.4, -.4); g.box('gold', .36, .2, .36, s * (6.9 + k * 1.9), 5.3, -.4)
    eaves(g, 0, 12.7, -11, 17.4, 12.6)
    roof(g, 0, 13.0, -11, 20.5, 15.4, 6.2, 17, 2.6, .52)
    # second storey
    g.box('wood', 19, 5.4, 11, 0, 19.6, -11)
    for x in range(-9, 10, 3):
        for z in (-5.4, -16.6): g.box('lacquer', .7, 5.0, .5, x, 20.2, z)
    for x in range(-7, 8, 3): g.box('screen', 2.0, 2.6, .14, x + .5, 20.6, -5.45); g.box('wood', .14, 2.7, .3, x + .5, 20.6, -5.4); g.box('wood', 2.0, .14, .3, x + .5, 20.6, -5.4)
    for y in (18.6, 19.2): g.box('gold' if y > 19 else 'lacquer', 22, .18, .2, 0, y, -3.8)
    for k in range(13): g.box('lacquer', .26, 1.5, .26, -11 + k * 1.83, 18.6, -3.8)
    eaves(g, 0, 22.8, -11, 12.4, 9.2)
    roof(g, 0, 23.1, -11, 15.2, 11.4, 6.6, 17, 2.4, .5)
    rope(g, (-8.6, 11.0, -1.0), (8.6, 11.0, -1.0), 2.1, 1.25, 30, 5)
    # the bell, lit from inside
    for k, w in enumerate((1.4, 2.6, 3.2, 3.5, 3.7, 3.9, 4.2, 4.8)): g.box('moon' if k == 5 else 'bronze', w, .62, w, 0, 9.6 - k * .6, -10); g.box('bronze', w * .72, .62, w * 1.18, 0, 9.6 - k * .6, -10); g.box('bronze', w * 1.18, .62, w * .72, 0, 9.6 - k * .6, -10)
    for i in range(12): a = i * math.pi / 6; g.box('gold', .3, .3, .3, math.sin(a) * 1.95, 7.8, -10 + math.cos(a) * 1.95)
    g.box('moon', 2.2, .9, 2.2, 0, 4.7, -10); g.box('wood', 1, 2.6, 1, 0, 11.2, -10); g.box('screen', 5, 6.4, .1, 0, 7, -18.9); g.box('screen', 5, 6.4, .1, -8, 7, -18.9); g.box('screen', 5, 6.4, .1, 8, 7, -18.9)
    for x in (-11.4, -6.6, 6.6, 11.4): lamp(g, x, 9.4, -1.0, .9)
    # stacked roof seal
    for i in range(16): a = i * math.pi / 8; g.box('gold', .95, .3, .3, math.sin(a) * 1.9, 21.1 + 5.0 + math.cos(a) * 1.9, 1.2 - .1, rz=-math.degrees(a))
    g.box('moon', 1.9, 1.9, .3, 0, 26.1, .9, rz=45); g.box('lacquer', 5.2, 5.2, .4, 0, 26.1, .6); g.box('lacquer', 1, 4, 4, 0, 25.5, -1.4)


def lamp(g, x, y, z, s=1.0):
    g.box('wood', .1, 1.4 * s, .1, x, y + 1.2 * s, z); g.box('lamp', .9 * s, 1.15 * s, .9 * s, x, y, z)
    for q in (-.62, .62): g.box('wood', 1.1 * s, .16, 1.1 * s, x, y + q * s, z)
    for a in (-1, 1):
        for b in (-1, 1): g.box('wood', .12, 1.2 * s, .12, x + a * .46 * s, y, z + b * .46 * s)
    g.box('gold', .14, .7 * s, .14, x, y - 1.0 * s, z)


def torii(name, delay, x, z, s, tilt=0, ropey=True):
    g = Grp(name, delay, x, z, tilt)
    q = lambda *v: [k * s for k in v]
    for a in (-1, 1):
        g.seg('lacquer', q(a * 6.4, -3, 0), q(a * 5.6, 9.6, 0), 1.15 * s); g.box('stone_d', 2.2 * s, 1.6 * s, 2.2 * s, *q(a * 6.3, 0, 0)); g.box('wood', 1.5 * s, 1.2 * s, 1.5 * s, *q(a * 6.2, 1.4, 0)); g.box('gold', 1.36 * s, .3 * s, 1.36 * s, *q(a * 6.15, 2.2, 0)); g.box('gold', 1.3 * s, .24 * s, 1.3 * s, *q(a * 5.72, 8.2, 0))
    g.box('lacquer', 14.6 * s, .95 * s, .8 * s, *q(0, 7.4, 0))
    for a in (-1, 1): g.box('gold', .3 * s, 1.05 * s, .9 * s, *q(a * 7.3, 7.4, 0)); g.box('wood', .5 * s, 1.3 * s, .3 * s, *q(a * 6.7, 7.5, .3))
    n = 19
    for i in range(n):
        u = (i - (n - 1) / 2) / ((n - 1) / 2); lift = 1.15 * abs(u) ** 2.6
        g.box('lacquer', .98 * s, .9 * s, 1.1 * s, *q(u * 8.4, 9.9 + lift, 0), rz=u * abs(u) * 14); g.box('tile_h' if i % 2 else 'tile', .98 * s, .55 * s, 1.75 * s, *q(u * 8.6, 10.6 + lift, 0), rz=u * abs(u) * 14)
    g.box('wood', 1.7 * s, 2.0 * s, .5 * s, *q(0, 8.7, .1)); g.box('gold', 1.9 * s, .16, .6 * s, *q(0, 9.7, .1)); g.box('moon', .8 * s, .8 * s, .14, *q(0, 8.7, .42), rz=45)
    if ropey: rope(g, q(-5.6, 7.0, .6), q(5.6, 7.0, .6), 1.3 * s, .62 * s, 20, 4)


def lantern(name, delay, x, z, tilt):
    g = Grp(name, delay, x, z, tilt)
    g.box('stone_d', 1.7, .7, 1.7, 0, .1, 0); g.box('stone', 1.2, .3, 1.2, 0, .6, 0); g.box('stone', .6, 1.7, .6, 0, 1.5, 0); g.box('stone_d', .8, .2, .8, 0, 1.6, 0); g.box('stone', 1.5, .35, 1.5, 0, 2.45, 0)
    g.box('lamp', .72, .8, .72, 0, 3.0, 0)
    for a in (-1, 1):
        for b in (-1, 1): g.box('stone', .24, .9, .24, a * .46, 3.0, b * .46)
    for k, w in enumerate((2.1, 1.6, 1.0, .5)): g.box('stone' if k % 2 else 'stone_d', w, .28, w, 0, 3.55 + k * .26, 0)


def hare(name, delay, x, z, s):
    """Moon hare guardian, seated, one paw on a disc."""
    g = Grp(name, delay, x, z, 0)
    b = lambda m, w, h, d, px, py, pz, **k: g.box(m, w, h, d, px, py, pz, **k)
    b('stone_d', 6.4, 2, 6.4, 0, .4, 0); b('stone', 5.6, .8, 5.6, 0, 1.7, 0); b('gold', 5.8, .2, 5.8, 0, 2.15, 0)
    b('stone', 3.6, 3.2, 4.2, 0, 3.8, -.3); b('stone', 3.0, 3.4, 3.0, 0, 6.2, .3, rx=-10)
    for a in (-1, 1):
        b('stone', 1.3, 2.6, 3.0, a * 1.9, 3.6, -.2); b('stone_d', 1.1, .8, 2.6, a * 1.7, 2.6, 1.5); b('stone', .9, 3.4, .9, a * 1.0, 4.4, 1.9, rx=-8)
        b('stone', .8, 3.9, .7, a * .85, 11.5, -.8, rx=-20, rz=a * -7); b('stone_d', .4, 3.0, .3, a * .85, 11.5, -.45, rx=-20, rz=a * -7)
        b('moon', .3, .42, .5, a * 1.26, 8.9, 1.5)
    b('stone', 2.5, 2.4, 2.8, 0, 8.6, .8); b('stone', 1.6, 1.2, 1.2, 0, 8.1, 2.4); b('stone_d', .5, .3, .2, 0, 8.5, 3.05)
    b('rope', 3.4, .5, 3.4, 0, 7.3, .5); shide(g, 0, 6.9, 2.2, .8); b('moon', 1.1, 1.1, .3, s * .2, 3.4, 2.8, rz=45); b('stone', 1.4, 1.4, 1.2, 0, 3.6, -2.7)


def pagoda(name, delay, x, z):
    g = Grp(name, delay, x, z, 0)
    g.box('stone_d', 13, 3, 13, 0, 0, 0); g.box('stone', 11.6, 1, 11.6, 0, 1.8, 0)
    y = 2.3
    for i, w in enumerate((4.2, 3.5, 2.9)):
        g.box('wood', 2 * w, 4.4, 2 * w, 0, y + 2.2, 0)
        for a in (-1, 1):
            for b in (-1, 0, 1): g.box('lacquer', .6, 4.4, .6, b * w, y + 2.2, a * w); g.box('lacquer', .6, 4.4, .6, a * w, y + 2.2, b * w)
            for b in (-.5, .5): g.box('screen', w * .62, 2.2, .1, b * w, y + 2.4, a * (w + .04)); g.box('screen', .1, 2.2, w * .62, a * (w + .04), y + 2.4, b * w)
        roof(g, 0, y + 4.5, 0, w + 3.0, w + 3.0, 2.6, 7, 1.3, .2, .9)
        y += 6.6
    for k in range(9): g.box('gold', .5 if k % 2 else 1.3 - k * .1, .5, .5 if k % 2 else 1.3 - k * .1, 0, y + .8 + k * .5, 0)


def ring():
    """Broken moon ring standing behind the hall."""
    g = Grp('ring', .35, 0, -27)
    for i in range(72):
        if i in (9, 10, 11, 12, 30, 31, 55): continue
        a = 2 * math.pi * i / 72
        x, y = math.sin(a) * 27, 19 + math.cos(a) * 27
        g.box('gold' if i % 6 == 0 else 'stone_d', 2.42, 1.9 if i % 6 else 2.6, 1.6, x, y, 0, rz=-math.degrees(a)); g.box('moon', 2.3, .22, 1.7, math.sin(a) * 25.9, 19 + math.cos(a) * 25.9, 0, rz=-math.degrees(a))
        if i % 6 == 0:
            L = 5 if i % 12 == 0 else 3
            g.box('gold', .7, L, .7, math.sin(a) * (28.5 + L / 2), 19 + math.cos(a) * (28.5 + L / 2), 0, rz=-math.degrees(a))
    for i, (a, r) in enumerate(((50, 30), (57, 33), (152, 31))): t = math.radians(a); g.box('stone_d', 2.4, 1.9, 1.6, math.sin(t) * r, 19 + math.cos(t) * r, i, rz=a, rx=30)


ring(); hall()
torii('gate_b', .30, 0, 9.0, .74, 0); torii('gate_a', .46, 0, 17.5, .88, -2.0)
for i in range(6):
    for s in (-1, 1): lantern(f'lan{i}{s}', .5 + i * .06, s * (6.6 + i * .35), 8 + i * 3.3, s * (2 + (i * 7) % 5))
hare('hare_l', .24, -12.5, 5.5, 1); hare('hare_r', .24, 12.5, 5.5, -1)
pagoda('pag_l', .18, -30, -8); pagoda('pag_r', .22, 31, -13)
for i, (x, z, t) in enumerate(((-24, 10, 9), (25, 12, -11), (-38, 4, -6), (40, 6, 8), (-19, -34, 4), (22, -38, -5))): torii(f'far{i}', .5 + i * .05, x, z, .62 + (i % 3) * .1, t, False)

if __name__ == '__main__':
    out = bytearray(struct.pack('>i', len(MATS)))
    for n, c, e in MATS: out += struct.pack('>4f', *c, e)
    out += struct.pack('>i', len(G))
    for g in G:
        out += struct.pack('>4fi', g.delay, g.x, g.z, g.tilt, len(g.b))
        for b in g.b: out += struct.pack('>9fb', *b[:9], b[9])
    os.makedirs('src/main/resources/assets/drownedmoon', exist_ok=True)
    open('src/main/resources/assets/drownedmoon/shrine.bin', 'wb').write(out)
    json.dump({'mats': MATS, 'g': [{'d': g.delay, 'x': g.x, 'z': g.z, 't': g.tilt, 'b': [[round(v, 3) for v in b] for b in g.b]} for g in G]}, open('/tmp/shrine.json', 'w'))
    print(len(G), 'groups', sum(len(g.b) for g in G), 'boxes', len(out) // 1024, 'KB')
