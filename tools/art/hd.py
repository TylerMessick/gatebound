"""Ramp-shaded painters for the 2x-density creature and gate textures. Every colour comes from a hand-picked ramp."""
import math, random


def _h(s): return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
def ramp(*c): return [_h(x) for x in c]


RAMPS = {  # dark -> light, hue shifted
    'fur': ramp('0c0c14', '161724', '222436', '31354c', '474d68', '6b7490'),
    'fur_d': ramp('08080e', '0f1019', '181a27', '232637', '33384d', '4b5269'),
    'mane': ramp('181926', '2a2d3f', '43495f', '666e86', '959fb3', 'c8d2dd'),
    'skull': ramp('33262a', '5c473f', '8f7659', 'bfa87e', 'e3d3a9', 'fbf4d8'),
    'tooth': ramp('5c473f', '9c8468', 'cbb88f', 'eadfbb', 'fbf5dd', 'ffffff'),
    'flesh': ramp('1c0612', '3b0b1f', '641630', '94283f', 'c14a55', 'e58278'),
    'dark': ramp('030308', '05060c', '080912', '0c0e19', '121523', '1a1e30'),
    'stone': ramp('12131c', '1e202d', '2e3243', '434960', '616a85', '8c97b0'),
    'shard': ramp('0b3f86', '0f64bd', '1690e2', '3dbdf8', '84e2ff', 'dcfaff'),
    'glare': ramp('5fd8ff', '8be8ff', 'b5f3ff', 'd8fbff', 'f2ffff', 'ffffff'),
    'obsid': ramp('05060d', '0b0e1c', '141a31', '22304f', '3a5480', '6a93c4'),
    'marble': ramp('191b26', '2b2f3e', '444a5c', '626a7d', '858d9f', 'aab1bf'),
    'basalt': ramp('0a0b12', '12141f', '1d2030', '2b3044', '3e455c', '565f79'),
    'porcelain': ramp('4a4654', '77727d', 'a39da2', 'cdc7c4', 'ebe6dd', 'ffffff'),
    'gilt': ramp('2e1c10', '5e3d1a', '946527', 'c8973c', 'ecc868', 'fff3bd'),
    'coat': ramp('0d1018', '171c2a', '232b3f', '323d57', '475471', '65748f'),
    'coat_d': ramp('090b11', '10131c', '191e2a', '252b3a', '343c4e', '4a5366'),
    'shirt': ramp('5a6070', '8a90a0', 'b4bac6', 'd6dbe2', 'eef1f4', 'ffffff'),
    'skin': ramp('5e3b30', '8a5a48', 'b57f64', 'd5a384', 'e9c2a2', 'f7dcc2'),
    'hair': ramp('2a2d38', '4a4f5e', '757c8d', 'a0a7b6', 'c6ccd6', 'e8ecf1'),
    'paper': ramp('5c4a36', '94805f', 'c4b18a', 'e2d4b0', 'f3ead0', 'fffaf0'),
    'onyx': ramp('020206', '07070f', '0f101c', '1c1e30', '34384f', '8e97b8'),
    'white': ramp('8c8c98', 'b0b0bc', 'd0d0da', 'e8e8ee', 'f8f8fb', 'ffffff'),
    'wood': ramp('1d120e', '35211a', '523528', '74503a', '946c4e', 'b48c68'),
    'linen': ramp('2c2620', '4a4034', '6e604e', '94836a', 'b8a688', 'd6c6a8'),
    'beard': ramp('2a120a', '4c2212', '74361c', '9c4f2a', 'c26e40', 'e09466'),
    'cape': ramp('140c28', '261646', '3c2470', '56379a', '7650be', '9c78dc'),
    'vein': ramp('1590dc', '3cc2fb', '86e4ff', 'c9f6ff', 'ffffff', 'ffffff'),
}
STYLE = {'fur': 'fur', 'fur_d': 'fur', 'mane': 'strand', 'skull': 'bone', 'tooth': 'tooth', 'flesh': 'flesh', 'dark': 'plain',
         'stone': 'stone', 'stone_v': 'stone', 'shard': 'facet', 'glare': 'plain', 'obsid': 'stone', 'obsid_v': 'stone', 'marble': 'stone', 'basalt': 'stone', 'basalt_v': 'stone', 'porcelain': 'bone', 'gilt': 'metal', 'coat': 'cloth', 'wood': 'cloth', 'linen': 'cloth', 'beard': 'strand', 'cape': 'cloth', 'coat_d': 'cloth', 'shirt': 'cloth', 'skin': 'soft', 'hair': 'strand', 'paper': 'soft', 'onyx': 'facet', 'white': 'facet'}
GLOWS = {'shard', 'glare', 'white'}
ALIAS = {'basalt_v': 'basalt', 'stone_v': 'stone', 'obsid_v': 'obsid'}


def grid_noise(seed, cell):
    rnd = random.Random(seed)
    lat = {}

    def at(x, y):
        gx, gy = x / cell, y / cell
        ix, iy = int(gx), int(gy)
        fx, fy = gx - ix, gy - iy
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)

        def g(a, b):
            if (a, b) not in lat:
                lat[(a, b)] = random.Random(f'{seed}:{a}:{b}').random()
            return lat[(a, b)]
        t = g(ix, iy) * (1 - fx) + g(ix + 1, iy) * fx
        b = g(ix, iy + 1) * (1 - fx) + g(ix + 1, iy + 1) * fx
        return t * (1 - fy) + b * fy
    return at


def cracks(seed, w, h, n):
    """Set of pixels on n branching cracks."""
    r = random.Random(seed)
    out = set()
    for _ in range(n):
        x, y = r.uniform(0, w), r.choice([0, h - 1, r.uniform(0, h)])
        a = math.atan2(h / 2 - y, w / 2 - x) + r.uniform(-.6, .6)
        for _ in range(int((w + h) * r.uniform(.4, .8))):
            out.add((int(x), int(y)))
            a += r.uniform(-.5, .5)
            x += math.cos(a) * .8
            y += math.sin(a) * .8
            if not (0 <= x < w and 0 <= y < h):
                break
    return out


def paint(img, glow, x0, y0, w, h, mat, face, seed, level):
    """level: 0..1 height of the cube on the creature, used for soft ambient shading."""
    r = random.Random(seed)
    rp = RAMPS[ALIAS.get(mat, mat)]
    style = STYLE[mat]
    side = face not in ('up', 'down')
    big, fine = grid_noise(seed + 'b', 9), grid_noise(seed + 'f', 3)
    face_v = {'up': .74, 'down': .16, 'north': .56, 'south': .46}.get(face, .5)
    amb = -.16 * (1 - level)
    crack = cracks(seed + 'c', w, h, max(1, w * h // 260)) if style in ('stone', 'bone') and w * h > 60 else set()
    veins = cracks(seed + 'v', w, h, max(2, w * h // 160)) if mat.endswith('_v') else set()
    offs = [r.random() for _ in range(w + 2)]
    tw = 6
    for y in range(h):
        for x in range(w):
            fy = y / max(1, h - 1)
            v = face_v + amb + (.13 - .28 * fy if side else 0) + (big(x, y) - .5) * .22
            edge = min(x, y, w - 1 - x, h - 1 - y) == 0 and min(w, h) > 3
            if style == 'fur':
                row = y // 7
                lx = ((x + (row % 2) * tw // 2 + int(offs[row % len(offs)] * 2)) % tw - tw / 2 + .5) / (tw / 2)
                ly = (y % 7) / 6
                tip = 1 - .62 * abs(lx)
                v += .1 * (1 - ly) if ly < tip else -.13
                if abs(ly - tip) < .1:
                    v += .1
                v += (fine(x, y) - .5) * .12
                if edge and side and y == 0:
                    v += .1
            elif style == 'strand':
                o = offs[x]
                v += (o - .5) * .24 + (.1 if (y + int(o * 9)) % 9 < 5 else -.03)
                v += .26 * fy - .13 if side else 0
            elif style == 'bone':
                v += .2 + (fine(x // 2, y) - .5) * .2
                if edge:
                    v += .1 if y == 0 or x == 0 else -.2
                if (x, y) in crack:
                    v -= .42
            elif style == 'tooth':
                v += .3 - .35 * (1 - fy)
            elif style == 'flesh':
                v += (.12 if (x // 2) % 2 else -.06) + (fine(x, y) - .5) * .2
            elif style == 'stone':
                f = big(x * 1.7 + 40, y * 1.7 + 11)
                v += (math.floor(f * 4) / 4 - .4) * .5 + (fine(x, y) - .5) * .1
                if edge:
                    v += .2 if y == 0 or x == 0 else -.16
                if (x, y) in crack:
                    v -= .3
            elif style == 'cloth':
                v += .05 * math.sin(x * .9 + big(x, y) * 5) + (fine(x, y) - .5) * .06
                if edge:
                    v += .12 if y == 0 or x == 0 else -.12
            elif style == 'soft':
                v += .16 + (fine(x, y) - .5) * .06
            elif style == 'metal':
                v += .1 + .16 * math.sin((x + y * 1.6) * .35 + big(x, y) * 3)
                if edge:
                    v += .2 if y == 0 or x == 0 else -.26
            elif style == 'facet':
                v -= .06
                k = (x * 1.0 + y * .55) / max(3, w * .5)
                v = [.36, .66, .22, .5][int(k) % 4] + (.12 - .4 * fy * .6 if side else .2)
                if edge or k % 1 < .14:
                    v += .24
            hard = v * len(rp)
            i = int(hard)
            if hard - i > .72 and (x + y) % 2:  # one step of dither between ramp colours
                i += 1
            col = rp[max(0, min(len(rp) - 1, i))]
            lit = mat in GLOWS
            if (x, y) in veins:
                col, lit = RAMPS['vein'][r.choice((0, 1, 1, 2, 3))], True
            img.putpixel((x0 + x, y0 + y), col + (255,))
            if lit:
                glow.putpixel((x0 + x, y0 + y), col + (255,))


# ---------------------------------------------------------------- gate art (planes with alpha)
VOID = ramp('02030c', '050a22', '0a1a4a', '1238a0', '1f6cf0', '4ab4ff', '9be6ff', 'f2ffff')


def _pick(v, a, x, y):
    k = max(0, min(len(VOID) - 1.001, v * (len(VOID) - 1)))
    i = int(k)
    if k - i > .5 + .25 * ((x + y) % 2):
        i += 1
    return VOID[i] + (max(0, min(255, int(a * 255))),)


def smooth(a, b, x):
    t = max(0, min(1, (x - a) / (b - a)))
    return t * t * (3 - 2 * t)


def art(name, w, h):
    """rows of RGBA pixels"""
    rnd = random.Random(name)
    n1, n2 = grid_noise(name + '1', 10), grid_noise(name + '2', 4)
    out = [[(0, 0, 0, 0)] * w for _ in range(h)]
    stars = {(rnd.randrange(w), rnd.randrange(h)) for _ in range(w * h // 130)}
    bolt = {}
    if name.startswith('bolt'):
        def walk(x, y, a, n, p):
            for _ in range(n):
                for dx, dy, q in ((0, 0, 1), (0, 1, .35), (0, -1, .35)):
                    k = (int(x) + dx, int(y) + dy)
                    bolt[k] = max(bolt.get(k, 0), p * q)
                a += rnd.uniform(-.75, .75)
                a *= .86
                x += math.cos(a)
                y += math.sin(a)
                if rnd.random() < .09 and p > .5:
                    walk(x, y, a + rnd.choice((-.9, .9)), n // 3, p * .7)
        walk(0, h / 2, 0, w - 2, 1)
    crk = {}
    if name == 'ground':
        for i in range(15):
            a, x, y = i * math.tau / 15 + rnd.uniform(-.2, .2), w / 2, h / 2
            L = rnd.uniform(.55, .98)
            for s in range(int(w * .5 * L)):
                x += math.cos(a)
                y += math.sin(a) * h / w
                a += rnd.uniform(-.28, .28)
                p = 1 - s / (w * .5 * L)
                for d in range(3 if p > .72 else 2 if p > .4 else 1):
                    crk[(int(x), int(y) + d)] = max(crk.get((int(x), int(y) + d), 0), p if d != 2 else p * .6)
    for y in range(h):
        for x in range(w):
            if bolt:
                p = bolt.get((x, y), 0)
                if p:
                    out[y][x] = _pick(.55 + .45 * p, min(1, p * 1.1), x, y)
                continue
            if crk:
                p = crk.get((x, y), 0)
                gl = 1 - math.hypot((x - w / 2) / (w / 2), (y - h / 2) / (h / 2))
                if p:
                    out[y][x] = _pick(.45 + .5 * p, .35 + .65 * p, x, y)
                elif gl > .25:
                    out[y][x] = _pick(.5, (gl - .25) * .45, x, y)
                continue
            dx, dy = (x + .5 - w / 2) / (w / 2), (y + .5 - h / 2) / (h / 2)
            r, a = math.hypot(dx, dy), math.atan2(dy, dx)
            wob = (n1(x, y) - .5)
            if name == 'void':  # deep centre: black well, thin white-hot arms
                if r > .8:
                    continue
                arm = .5 + .5 * math.sin(3 * a + 13 * r ** .75 + wob * 2.6)
                v = .04 + .42 * smooth(.1, .8, r) + .55 * arm ** 5 * smooth(.02, .25, r) + (.5 if (x, y) in stars and r < .5 else 0)
                v += .7 * smooth(.11, .0, r)
                out[y][x] = _pick(v, 1, x, y)
            elif name == 'inner':
                arm = .5 + .5 * math.sin(4 * a + 10 * r + wob * 3)
                m = smooth(.2, .42, r) * smooth(.9, .72, r)
                q = arm ** 2.2 * m
                if q > .13:
                    out[y][x] = _pick(.34 + .6 * q + (n2(x, y) - .5) * .16, .25 + q, x, y)
            elif name == 'outer':
                arm = .5 + .5 * math.sin(5 * a + 8 * r + wob * 4)
                m = smooth(.5, .72, r) * smooth(1.0, .88, r)
                q = (arm * .75 + .25) * m
                if q > .15:
                    out[y][x] = _pick(.26 + .5 * q + (n2(x, y) - .5) * .2, .3 + .75 * q, x, y)
            elif name == 'rim':  # ragged burning edge
                fl = .86 + .1 * math.sin(9 * a + wob * 5) * .6 + .07 * math.sin(17 * a + 1.3)
                fl += (n2(x, y) - .5) * .1
                fl = min(.97, fl)
                if .7 < r < fl:
                    k = (r - .7) / (fl - .7)
                    v = .98 - abs(k - .32) * .85
                    out[y][x] = _pick(v, smooth(0, .22, k), x, y)
    return out
