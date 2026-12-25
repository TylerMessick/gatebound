"""Everything alive that a technique makes or commands: boxes and pixels, one pixel to a unit, like any mob. python3 tools/beasts.py writes models, textures and glow maps."""
import json, os, zlib, numpy as np, cv2
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/cursedflow/')
C = lambda s: [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in s.split()]
# five tones each, dark to light, the shadows colder than the lights
RAMP = dict(skin=C('4a3f57 6d5d74 92808f b5a2a6 d3c3bb'), skinb=C('39404f 56606f 77838d 9aa6a8 bcc6bf'), sore=C('4b2438 72364a 9c5060 c0767a dba096'), bone=C('6f6358 978a74 bcae90 d9cda9 f0e8c8'), nail=C('1d1a22 332e38 504852 776c70 a59a94'),
            plate=C('1f2233 343a50 505a74 76839b a4b1c0'), plateb=C('2b1f33 4a3450 6d4f70 957592 bda0b2'), black=C('07060c 0f0c18 1a1527 2a2140 43345f'), shell=C('14171c 232a2c 37433d 526252 7a8a66'), rust=C('28130f 47201a 6d3426 965038 c07c50'),
            hide=C('101a24 1b2c39 2a4552 40666f 65908f'), pale=C('6b7470 8d9890 b0b9a9 cdd2bd e8ead6'), scale=C('78828c 9aa6ac bcc7c8 dae2de f6faf2'), belly=C('8c8478 b0a690 cfc6a8 e6dfc2 f8f4de'), mane=C('5e6a7c 8290a0 a9b7c0 cddadb f2fafa'), wing=C('30404a 4b6068 6d858a 97b0b0 c2d6d0'),
            flesh=C('3a0a16 5c1220 86202e b03a40 d4625a'), hand=C('3a3046 564a60 766879 968791 b5a6a6'), fish=C('1c3340 2f5563 4d7f88 7faea8 c2ddcf'), eel=C('16241c 263c2a 3f5c38 647f4a 9aa862'), shark=C('26333f 3c4e5e 586e80 7c92a2 a9bac4'), white=C('8f9a9c b2bcba d0d6d0 e6e9e2 f8f8f2'), sea=C('1d5c9c 2674b4 3190c8 49aed8 8fdcec'), foam=C('9fd4e6 c4e6f0 dcf2f6 eefafc ffffff'), horn=C('2a201c 48382c 6c573e 957d56 c4ad7a'), violet=C('150c26 28174a 432a74 6a47a4 9c78d8'))
KEY = {'#': (13, 9, 17), 'o': (238, 230, 208), 'w': (250, 247, 236), 't': (222, 208, 172), 'T': (176, 156, 122), 'm': (70, 10, 24), 'M': (116, 24, 38), 'r': (206, 40, 46), 'y': (255, 204, 84), 'v': (150, 96, 255), 'b': (134, 170, 255), 'g': (160, 255, 150), 'k': (34, 24, 40)}
LIT = 'yvbgR'; KEY['R'] = (255, 64, 58)
# faces, drawn. A dot leaves the skin as it is, a digit is a tone of it.
ART = {
 ('face', 'n'): '3333333.|3##33333|3#b#3##3|3b#b3#b#|33#33.#3|1kkkkkk1|kmMMMMmk|tktkttkt',
 ('faceb', 'n'): '1kk1kk|tMtMtM|kmMMmk|1kkkk1|3#33##|3b33#b',
 ('facec', 'n'): '33333333|3###3333|3#bb#3##|3#bb#3b#|33##3333|1kkkkkk1|kTkTkTkT|mMMMMMMm',
 ('faced', 'n'): '333333|##33##|b#33#b|3.33.3|kktktk|kMMMMk',
 ('gash', 'n'): '...11...|..1kk1..|.1tMt1..|.1kMmk1.|..tmMt1.|.1kMMk1.|.1tMmt1.|..kMk1..|..1t1...|...1....',
 ('jaw', 'n'): 'TtTtTtT|kkkkkkk|1222221', ('jaw', 't'): 'mMMMMMm|' * 6 + 'mMMMMMm',
 ('eyeball', 'n'): '1ooo1|oyyyo|oy#yo|oyyyo|1ooo1', ('mask', 'n'): '433334|4#33#4|#R44R#|4#44#4|444444|4kTtk4|44kk44',
 ('snap', 'n'): '1222221|2y#2#y2|kkkkkkk|tkTktkT|kTMMMTk', ('bug', 'n'): '1#33#1|#R##R#|#RR#R#|3#33#3|kTtTtk',
 ('wormface', 'n'): '1kkkkkkk1|kTkTkTkTk|kkMmmmMkk|TMmr#rmMT|kMm#k#mMk|TMmr#rmMT|kkMmmmMkk|1kTkTkTk1',
 ('dragface', 'n'): '2333333332|3444444443|3433333343|3333333333|2333333332|2222222222|2222222222|1111111111',
 ('dragface', 'e'): '222333333333|234444433333|2344#yy#3333|2344##y#3333|233334443333|223333333332|222222333322|122222222221',
 ('snout', 'n'): '33333333|3#3333#3|33333333|tkkkkkkt|tkTkkTkt', ('snout', 'e'): '3333333|3333333|3333333|kkkkkkk|TkTkTkT',
 ('djaw', 'n'): 'tkTkkTkt|22222222|11111111', ('djaw', 't'): 'MmMMMMmM|' * 6 + 'MmMMMMmM', ('djaw', 'e'): 'TkTkTkT|2222222|1111111',
 ('fishface', 'n'): '1333|#33#|R33R|kkkk|tkTt', ('sharkface', 'n'): '23333332|33333333|#R3333R#|33333333|tTkttkTt|kmMMMMmk',
 ('eelface', 'n'): '2333332|3333333|y#333#y|3333333|kkkkkkk|tkTkTkt',
 ('rayface', 'n'): '2333333332|3#g3333g#3|22kkkkkk22',
}
ART['dragface', 'w'] = '|'.join(r[::-1] for r in ART['dragface', 'e'].split('|'))
for k in ('snout', 'djaw'): ART[k, 'w'] = '|'.join(r[::-1] for r in ART[k, 'e'].split('|'))
BASE = dict(face='skin', faceb='skinb', facec='skin', faced='skinb', gash='skinb', jaw='skin', eyeball='hide', mask='bone', snap='shell', bug='shell', wormface='rust', dragface='scale', snout='scale', djaw='scale', rayface='hide', fishface='fish', sharkface='shark', eelface='eel', spots='eel', seam='skin', seamb='skinb', ridge='plate', ridgeb='plateb', chitin='rust', fur='mane', back='hide', scaleb='scale')
def smooth(rng, h, w, k):
    a = rng.random((h // k + 2, w // k + 2)).astype(np.float32); return cv2.resize(a, (w + k, h + k), interpolation=cv2.INTER_LINEAR)[:h, :w]
def paint(mat, side, w, h, rng):
    img = np.zeros((h, w, 4), np.uint8); glow = img.copy()
    if mat.startswith('teeth'):
        for x in range(w):
            ln = [h, max(1, h - 1), 0][x % 3]
            for y in range(ln): img[y if mat == 'teethd' else h - 1 - y, x] = (*KEY['tT'[x % 3 == 1]], 255)
        return (img * 0, glow) if side in 'tb' else (img, glow)
    if mat == 'gate':                                                       # a hole in the air, eaten out pixel by pixel
        c = (w - 1) / 2; yy, xx = np.mgrid[0:h, 0:w]; r = np.hypot(xx - c, yy - c) / (w / 2); a = np.arctan2(yy - c, xx - c); e = .78 + .13 * np.sin(a * 5 + 1) + .09 * np.sin(a * 11) + rng.normal(0, .035, (h, w)); s = np.sin(a * 3 + r * 9)
        for y in range(h):
            for x in range(w):
                d = r[y, x] / e[y, x]
                if d < 1: img[y, x] = (*RAMP['violet'][4 if d > .93 else 3 if d > .84 else 2 if d > .72 and s[y, x] > -.2 else 1 if s[y, x] > .55 and d > .35 else 0], 255)
                if .84 < d < 1: glow[y, x] = (*RAMP['violet'][3 if d > .92 else 2], 255)
        return img, glow
    if mat in ('fin', 'webw', 'whisk'):
        t = RAMP['mane' if mat != 'webw' else 'wing']
        for x in range(w):
            for y in range(h):
                if mat == 'fin' and y < (x * 5 % 7) % max(1, h // 2 + 1): continue
                if mat == 'webw' and (side in 'tb') and (x in (0, w - 1) and y in (0, h - 1)): continue
                v = 1 + (x % 3 == 0) * 2 + int(rng.random() < .3) + (y > h // 2) * -1; img[y, x] = (*t[max(0, min(4, v))], 255)
        return img, glow
    if mat in ('sea', 'foam', 'pool'):                                      # water: see-through, brighter where it breaks
        t = RAMP['foam' if mat == 'foam' else 'sea']; v = smooth(rng, h, w, 8) * .6 + smooth(rng, h, w, 4) * .3 + rng.random((h, w)) * .12
        if mat != 'pool' and side not in 'tb': v += np.linspace(.22, -.16, h)[:, None]
        if side == 't': v += .10
        q = np.clip(v * 5, 0, 4.99).astype(int); c = (w - 1) / 2
        for y in range(h):
            for x in range(w):
                img[y, x] = (*t[q[y, x]], 235 if mat == 'foam' else 200 if q[y, x] < 4 else 232)
                if mat == 'pool':
                    r = np.hypot(x - c, y - c) / (w / 2) / (.88 + .08 * np.sin(np.arctan2(y - c, x - c) * 5)); img[y, x] = (0, 0, 0, 0) if r > 1 else (*(RAMP['foam'][3] if r > .90 else RAMP['sea'][q[y, x] // 2 if r < .6 else q[y, x]]), 240)
        return img, glow
    t = RAMP[BASE.get(mat, mat)]; v = smooth(rng, h, w, 4) * .50 + smooth(rng, h, w, 2) * .38 + rng.random((h, w)) * .10
    v += .16 if side == 't' else -.24 if side == 'b' else np.linspace(.14, -.14, h)[:, None]
    if mat == 'spots':
        for _ in range(w * h // 9): v[int(rng.integers(0, h)), int(rng.integers(0, w))] -= .5
    if mat in ('fur',):
        for x in range(w): v[:, x] += (-.22, .16, .02)[x % 3]
    if mat in ('chitin', 'shell', 'ridge', 'ridgeb') and side not in 'tb' and h > 3: v[h // 2] -= .30; v[h // 2 + 1 if h // 2 + 1 < h else h - 1] += .18
    if mat in ('scale', 'scaleb', 'dragface') and side != 'b':
        for y in range(h):
            for x in range(w): v[y, x] += .16 if (x + (y // 2 % 2) * 2) % 4 < 2 and y % 2 == 0 else -.10 if y % 2 else 0
    if side in ('b',) and mat in ('scale', 'scaleb'): t = RAMP['belly']; v = v * .4 + .5; v[::3] -= .25
    q = np.clip(v * 5, 0, 4.99).astype(int)
    if h > 2 and side not in 'tb': q[0] = np.minimum(4, q[0] + 1); q[-1] = np.maximum(0, q[-1] - 1)
    if w > 4 and side not in 'tb': q[:, 0] = np.maximum(0, q[:, 0] - 1); q[:, -1] = np.maximum(0, q[:, -1] - 1)
    for y in range(h):
        for x in range(w): img[y, x] = (*t[q[y, x]], 255)
    if mat in ('skin', 'skinb', 'seam', 'seamb', 'face', 'faceb', 'facec', 'faced', 'gash') and w * h > 20:   # a sore place, a vein
        for _ in range(w * h // 45):
            x, y = int(rng.integers(0, w - 2)), int(rng.integers(0, h - 1))
            for a, b in ((0, 0), (1, 0), (0, 1), (1, 1), (2, 0))[:int(rng.integers(3, 6))]:
                if x + a < w and y + b < h: img[y + b, x + a, :3] = RAMP['sore'][min(4, q[y + b, x + a])]
        x, y = int(rng.integers(1, w - 1)), 1
        while y < h - 1: img[y, x, :3] = RAMP['skin'][0] if q[y, x] < 3 else (120, 100, 150); y += 1; x = int(np.clip(x + rng.integers(-1, 2), 0, w - 1))
    if mat in ('seam', 'seamb') and h > 3 and side not in 'tb':              # sewn shut
        y = h // 2
        for x in range(w): img[y, x, :3] = KEY['k']; 
        for x in range(1, w, 3): img[y - 1, x, :3] = img[y + 1, x, :3] = (32, 22, 34)
    if mat == 'black' and w > 3:
        for _ in range(w * h // 9): img[int(rng.integers(0, h)), int(rng.integers(0, w)), :3] = RAMP['violet'][int(rng.integers(1, 4))]
    if mat == 'back' and side == 't':
        for _ in range(w * h // 26):
            x, y = int(rng.integers(1, w - 2)), int(rng.integers(1, h - 2)); img[y:y + 2, x:x + 2, :3] = RAMP['pale'][3]; img[y + 1, x + 1, :3] = RAMP['pale'][1]
    a = ART.get((mat, side))
    if a:
        for y, r in enumerate(a.split('|')[:h]):
            for x, k in enumerate(r[:w]):
                if k == '.': continue
                img[y, x, :3] = t[int(k)] if k.isdigit() else KEY[k]
                if k in LIT: glow[y, x] = (*KEY[k], 255)
    return img, glow
def two(f): return [p for s, n in ((-1, 'R'), (1, 'L')) for p in f(s, n)]
B = lambda m, x, y, z, w, h, d: (m, x, y, z, w, h, d)
M = {}
# ---- what Mahito makes of people
M['stoop'] = [*two(lambda s, n: [('leg' + n, '', (s * 3, 15, 2), (0, 0, 0), [B('skin', -2, 0, -2, 4, 5, 4)]), ('shin' + n, 'leg' + n, (0, 5, 0), (0, 0, 0), [B('seam', -1.5, 0, -1.5, 3, 4, 3), B('hand', -2, 3, -4, 4, 1, 6)])]),
 ('body', '', (0, 16, 2), (30, 0, 0), [B('seam', -5, -12, -3, 10, 12, 7), B('skinb', -4, -15, -1, 8, 6, 7), B('bone', -1, -14, 6, 2, 3, 3), B('bone', -1, -9, 4, 2, 2, 3), B('bone', -1, -5, 4, 2, 2, 2)]),
 ('head', 'body', (-1, -12, -3), (-24, 0, 7), [B('face', -4, -5, -7, 8, 8, 8), B('skin', 1, -7, -4, 3, 2, 4)]), ('jaw', 'head', (0, 3, 0), (10, 0, 0), [B('jaw', -3.5, 0, -7, 7, 3, 7)]),
 ('armL', 'body', (5, -10, 0), (-30, 0, -7), [B('skinb', 0, -2, -3, 5, 10, 6)]), ('foreL', 'armL', (2.5, 8, 0), (-14, 0, 0), [B('seamb', -3, 0, -3, 6, 9, 6), B('bone', 2, 1, 0, 2, 2, 2), B('bone', 2, 5, -1, 2, 2, 2)]),
 ('fistL', 'foreL', (0, 9, 0), (0, 0, 0), [B('hand', -3.5, 0, -3.5, 7, 4, 7), B('nail', -3.5, 4, -3.5, 2, 4, 2), B('nail', -1, 4, -3.5, 2, 5, 2), B('nail', 1.5, 4, -3.5, 2, 4, 2), B('nail', -1, 4, 1.5, 2, 3, 2)]),
 ('armR', 'body', (-5, -10, 0), (-30, 0, 10), [B('skin', -2, -1, -1, 2, 7, 2)]), ('foreR', 'armR', (-1, 6, 0), (-30, 0, 0), [B('skin', -1, 0, -1, 2, 6, 2), B('nail', -1, 6, -1, 1, 3, 1), B('nail', 0, 6, 0, 1, 2, 1)])]
M['lank'] = [*two(lambda s, n: [('leg' + n, '', (s * 2.5, 9, 0), (-16, 0, 0), [B('skinb', -1.5, 0, -1.5, 3, 8, 3)]), ('shin' + n, 'leg' + n, (0, 8, 0), (30, 0, 0), [B('skinb', -1, 0, -1, 2, 8, 2), B('hand', -1.5, 7, -4, 3, 1, 5)])]),
 ('body', '', (0, 9, 0), (10, 0, 0), [B('gash', -4, -11, -2.5, 8, 11, 5), B('seamb', -3, 0, -2, 6, 3, 4), B('bone', -3.5, -12, 1.5, 7, 2, 2)]),
 ('neck', 'body', (0, -11, -.5), (0, 0, 34), [B('sore', -1, -6, -1, 2, 7, 2)]), ('head', 'neck', (0, -5, 0), (0, 0, 26), [B('faceb', -3, -5, -4, 6, 6, 6), B('skin', -2, 1, -2, 1, 4, 1), B('skin', 1, 1, -1, 1, 3, 1)]), ('jaw', 'head', (0, -5, 2), (0, 0, 0), [B('skinb', -2.5, -2, -6, 5, 2, 6)]),
 *two(lambda s, n: [('arm' + n, 'body', (s * 4.5, -10, 0), (-10, 0, s * -7), [B('skinb', -1, -1, -1, 2, 10, 2)]), ('fore' + n, 'arm' + n, (0, 9, 0), (-24, 0, 0), [B('seamb', -1, 0, -1, 2, 9, 2), B('bone', -.5, 7, -2, 1, 9, 2), B('bone', -.5, 16, -2, 1, 3, 1)])]),
 ('arm3', 'body', (2, -11, 2), (150, 0, 24), [B('skin', -1, 0, -1, 2, 6, 2)]), ('fore3', 'arm3', (0, 6, 0), (46, 0, 0), [B('skin', -1, 0, -1, 2, 5, 2), B('nail', -1, 5, 0, 1, 2, 1), B('nail', 0, 5, -1, 1, 3, 1)])]
M['isomer'] = [*two(lambda s, n: [('leg' + n, '', (s * 4, 11, 1), (-10, 0, 0), [B('skin' if s < 0 else 'skinb', -2.5, 0, -2.5, 5, 7, 5)]), ('shin' + n, 'leg' + n, (0, 7, 0), (20, 0, 0), [B('seam' if s < 0 else 'seamb', -2, 0, -2, 4, 7, 4), B('hand', -2.5, 5, -5, 5, 2, 7)])]),
 ('body', '', (0, 12, 1), (16, 0, 0), [B('skin', -5, -6, -3, 5, 7, 6), B('skinb', 0, -6, -3, 5, 7, 6), B('skin', -9, -16, -4.5, 9, 10, 10), B('skinb', 0, -16, -4.5, 9, 10, 10), B('sore', -1, -16, -5, 2, 16, 1), *[B('k' if 0 else 'nail', -2, -15 + i * 3, -5.4, 4, 1, 1) for i in range(5)], *[B('bone', x, y, 5, 2, 2, l) for x, y, l in ((-6, -14, 5), (3, -15, 6), (-3, -10, 4), (5, -9, 3))]]),
 ('head', 'body', (-4, -16, -3), (-14, 8, -6), [B('facec', -4, -7, -5, 8, 8, 8), B('bone', -4, -9, -2, 2, 2, 2)]), ('jaw', 'head', (0, 1, 0), (16, 0, 0), [B('jaw', -3.5, 0, -5, 7, 3, 7)]), ('head2', 'body', (5, -15, -4), (-10, -14, 14), [B('faced', -3, -5, -4, 6, 6, 6), B('skinb', -2.5, 1, -3.5, 5, 2, 5)]),
 *two(lambda s, n: [('arm' + n, 'body', (s * 9, -13, 0), (-14, 0, s * -9), [B('skin' if s < 0 else 'skinb', -3 + s * 2, -3, -3.5, 6, 11, 7), B('bone', -1 + s * 3, -7, -1, 2, 5, 2), B('bone', -.5 + s * 3.5, -10, -.5, 1, 3, 1)]), ('fore' + n, 'arm' + n, (s * 2, 8, 0), (-24, 0, 0), [B('seam' if s < 0 else 'seamb', -3.5, 0, -3.5, 7, 9, 7), B('bone', -1, 1, 3, 2, 2, 4), B('bone', -1, 5, 3, 2, 2, 3)]), ('fist' + n, 'fore' + n, (0, 9, 0), (0, 0, 0), [B('hand', -4, 0, -4, 8, 5, 8), B('nail', -4, 3, -5, 2, 3, 1), B('nail', -1, 3, -5, 2, 3, 1), B('nail', 2, 3, -5, 2, 3, 1)]),
                          ('mini' + n, 'body', (s * 5, -7, -4), (-52, 0, s * -10), [B('skinb' if s < 0 else 'skin', -1, 0, -1, 2, 6, 2)]), ('minif' + n, 'mini' + n, (0, 6, 0), (-40, 0, 0), [B('skinb' if s < 0 else 'skin', -1, 0, -1, 2, 5, 2), B('nail', -1, 5, -1, 2, 2, 1)])])]
# ---- his own body. y runs down the arm from the hand; the edge is toward -z
M['armblade'] = [('blade', '', (0, 0, 0), (0, 0, 0), [B('seam', -2.5, -7, -2.5, 5, 8, 5), B('skin', -2, 1, -3.5, 4, 5, 7), *[b for y, z, d, h, w in ((6, -5, 7, 7, 3), (13, -7, 7, 7, 3), (20, -10, 7, 7, 2), (27, -13, 6, 6, 2), (33, -16, 5, 4, 1)) for b in (B('skinb', -w / 2, y, z + 2, w, h, d - 2), B('bone', -.5 if w < 3 else -1, y, z, 1 if w < 3 else 2, h + 1, 2))], B('bone', -1, 4, 3, 2, 3, 5), B('bone', -1, 12, 0, 2, 2, 4), B('eyeball', -2.6, -5, -3, 5, 5, 1)])]
M['plates'] = [('chest', '', (0, 0, 0), (0, 0, 0), [B('ridge', -4.5, .5, -3.5, 9, 7, 2), B('ridgeb', -3.5, 7, -3, 7, 4, 2), B('ridge', -4.5, .5, 1.5, 9, 6, 2), *[B('bone', -1, 1 + i * 3, 3, 2, 2, 4 - i) for i in range(4)]]),
 *two(lambda s, n: [('shoulder' + n, '', (0, 0, 0), (0, 0, 0), [B('ridge', -3 + s, -3, -3, 6, 5, 6), B('bone', -1 + s * 3, -7, -1, 2, 5, 2), B('bone', -.5 + s * 4.5, -11, -.5, 1, 5, 1)]), ('fore' + n, '', (0, 0, 0), (0, 0, 0), [B('ridgeb', -2.5 + s, 5.2, -2.5, 5, 5, 5), B('bone', -.5 + s, 5, 2, 1, 3, 3), B('bone', -.5 + s, 3, 4, 1, 3, 3), B('bone', -.5 + s, 0, 6, 1, 4, 2)]), ('leg' + n, '', (0, 0, 0), (0, 0, 0), [B('ridge', -2.5, 5, -2.8, 5, 5, 3), B('bone', -.5, 4, -4, 1, 3, 2)])]),
 ('tail', '', (0, 10, 2), (-34, 0, 0), [B('ridge', -2, -2, 0, 4, 4, 7)]), ('tail2', 'tail', (0, 0, 7), (18, 0, 0), [B('ridgeb', -1.5, -1.5, 0, 3, 3, 7)]), ('tail3', 'tail2', (0, 0, 7), (22, 0, 0), [B('ridge', -1, -1, 0, 2, 2, 6), B('bone', -.5, -2, 5, 1, 3, 5)])]
M['souls'] = [('b0', '', (0, 0, 0), (0, 0, 0), [B('face', -4, -4, -4, 8, 8, 8)]), ('b1', '', (0, 0, 0), (0, 0, 0), [B('faced', -3, -3, -3, 6, 6, 6), B('skinb', -2, 3, -2, 4, 3, 4)]), ('b2', '', (0, 0, 0), (0, 0, 0), [B('seamb', -3, -5, -2, 6, 10, 4), B('skin', 3, -4, -1, 5, 2, 2), B('skin', -6, 0, -1, 3, 2, 2)]),
 ('b3', '', (0, 0, 0), (0, 0, 0), [B('skin', -1, -6, -1, 2, 10, 2), B('hand', -2, 4, -2, 4, 2, 4), B('nail', -2, 6, -2, 1, 2, 1), B('nail', 1, 6, -2, 1, 2, 1), B('nail', 0, 6, 1, 1, 2, 1)]), ('b4', '', (0, 0, 0), (0, 0, 0), [B('seam', -4, -3, -4, 8, 7, 7), B('skinb', -2, -5, -1, 5, 4, 5)])]
# ---- what Geto keeps
M['horde'] = [('b0', '', (0, 0, 0), (0, 0, 0), [B('hide', -3, -3, -2, 6, 6, 6), B('eyeball', -2.5, -2.5, -3, 5, 5, 2)]), ('b1', '', (0, 0, 0), (0, 0, 0), [B('snap', -3.5, -3, -4, 7, 5, 7), B('shell', -3, 2, -3, 6, 2, 6), B('horn', -3, -5, 0, 1, 2, 1), B('horn', 2, -5, 0, 1, 2, 1)]),
 ('b2', '', (0, 0, 0), (0, 0, 0), [B('mask', -3, -4, -3, 6, 7, 5), B('horn', -4, -7, -1, 1, 5, 1), B('horn', 3, -7, -1, 1, 5, 1), B('black', -2.5, 2, -1, 5, 5, 4)]), ('b3', '', (0, 0, 0), (0, 0, 0), [B('chitin', -2, -7, -2, 4, 7, 4), B('chitin', -1.5, 0, -1.5, 3, 6, 3), B('nail', -1, 6, -1, 2, 3, 2)]),
 ('b4', '', (0, 0, 0), (0, 0, 0), [B('black', -4, -3, -4, 8, 6, 8), B('violet', -2, -5, -2, 4, 2, 4), B('nail', 4, -1, -2, 4, 1, 1), B('nail', -8, 0, 0, 4, 1, 1)])]
M['flyer'] = [('body', '', (0, 0, 0), (0, 0, 0), [B('shell', -2, -2, 1, 4, 4, 6), B('chitin', -1.5, -1, 7, 3, 3, 3), B('nail', -.5, 0, 10, 1, 1, 3)]), ('head', 'body', (0, 0, 1), (0, 0, 0), [B('bug', -3, -3, -4, 6, 5, 5), B('horn', -3, -5, -1, 1, 2, 1), B('horn', 2, -5, -1, 1, 2, 1)]), ('jaw', 'head', (0, 2, 0), (18, 0, 0), [B('shell', -2.5, 0, -4, 5, 1, 4), B('teethu', -2, -1, -4, 4, 1, 1)]),
 *two(lambda s, n: [('wing' + n, 'body', (s * 2, -2, 3), (0, s * -16, 0), [B('webw', 0 if s > 0 else -9, 0, -1, 9, 0, 5)]), ('wingb' + n, 'body', (s * 2, -1, 5), (0, s * -40, 0), [B('webw', 0 if s > 0 else -6, 0, -1, 6, 0, 4)]), ('leg' + n, 'body', (s * 1.5, 2, 3), (20, 0, s * -16), [B('nail', -.5, 0, -.5, 1, 4, 1)])])]
M['worm'] = [('head', '', (0, 0, 0), (0, 0, 0), [B('wormface', -4.5, -4, -8, 9, 8, 8), B('chitin', -5, -5, -4, 10, 2, 5)]), *[(f'fang{i}', 'head', p, (0, 0, 0), [B('horn', *a), B('nail', *b)]) for i, (p, a, b) in enumerate((((-4.5, 0, -7), (-2, -1, -5, 2, 3, 5), (-1, 0, -9, 2, 2, 4)), ((4.5, 0, -7), (0, -1, -5, 2, 3, 5), (-1, 0, -9, 2, 2, 4)), ((0, -4, -7), (-1, -2, -4, 3, 2, 4), (-.5, -1, -7, 2, 2, 3)), ((0, 4, -7), (-1, 0, -4, 3, 2, 4), (-.5, -1, -7, 2, 2, 3))))],
 ('seg', '', (0, 0, 0), (0, 0, 0), [B('chitin', -4.5, -4, -4, 9, 7, 7), B('rust', -3.5, 3, -3, 7, 1, 6), B('horn', -1, -6, -1, 2, 2, 3)]), *two(lambda s, n: [('foot' + n, 'seg', (s * 4, 1, 0), (0, 0, s * 18), [B('horn', 0 if s > 0 else -5, -1, -1, 5, 1, 2), B('nail', 4 if s > 0 else -5, 0, -1, 1, 5, 1)])]),
 ('tail', '', (0, 0, 0), (0, 0, 0), [B('chitin', -3, -3, -4, 6, 5, 7), B('rust', -2, -2, 3, 4, 3, 5), B('nail', -2, -1, 8, 1, 1, 6), B('nail', 1, -1, 8, 1, 1, 6)])]
M['dragon'] = [('head', '', (0, 0, 0), (0, 0, 0), [B('dragface', -5, -6, -10, 10, 8, 12), B('snout', -4, -3, -17, 8, 5, 7), B('fur', -6, -8, 0, 12, 3, 5), B('fur', -7, -5, 0, 2, 8, 6), B('fur', 5, -5, 0, 2, 8, 6)]), ('jaw', 'head', (0, 2, -3), (12, 0, 0), [B('djaw', -4, 0, -14, 8, 3, 7), B('scale', -4, 0, -7, 8, 3, 8), B('fur', -2, 3, -10, 4, 4, 3)]),
 *two(lambda s, n: [('horn' + n, 'head', (s * 3, -6, 0), (-34, s * 14, 0), [B('horn', -1, -8, -1, 2, 8, 2), B('horn', -1, -8, 1, 2, 2, 4), B('horn', -.5, -13, -.5, 1, 5, 1)]), ('whisk' + n, 'head', (s * 4, 0, -15), (0, s * -28, 0), [B('mane', 0 if s > 0 else -1, 0, 0, 1, 1, 12), B('mane', 0 if s > 0 else -1, -1, 12, 1, 1, 8)])]),
 ('seg', '', (0, 0, 0), (0, 0, 0), [B('scaleb', -4, -4, -4.5, 8, 8, 9), B('fur', -1.5, -7, -4, 3, 3, 7), B('fur', -.5, -9, -1, 1, 2, 4)]), *two(lambda s, n: [('limb' + n, '', (s * 4, 2, 0), (20, 0, s * -26), [B('scale', -1.5, 0, -1.5, 3, 6, 3), B('fur', -1.5, 0, 1, 3, 4, 3)]), ('claw' + n, 'limb' + n, (0, 6, 0), (-50, 0, 0), [B('scale', -1, 0, -1, 2, 5, 2), B('horn', -2, 5, -3, 1, 1, 4), B('horn', -.5, 5, -3, 1, 1, 4), B('horn', 1, 5, -3, 1, 1, 4)])]),
 ('tail', '', (0, 0, 0), (0, 0, 0), [B('scaleb', -3, -3, -4.5, 6, 6, 9), B('scaleb', -2, -2, 4, 4, 4, 8), B('fur', -1, -6, 4, 2, 4, 12), B('fur', -3, -1, 11, 6, 2, 8), B('fur', -1, 1, 8, 2, 4, 9)])]
M['ray'] = [('body', '', (0, 18, 0), (0, 0, 0), [B('back', -7, -2, -9, 14, 4, 18), B('pale', -6, 2, -8, 12, 1, 15), B('rayface', -5, -1, -12, 10, 3, 3), B('back', -4, -3, -6, 8, 1, 12)]), *two(lambda s, n: [('wing' + n, 'body', (s * 7, 0, 0), (0, 0, 0), [B('back', 0 if s > 0 else -8, -1.5, -8, 8, 3, 15)]), ('wing2' + n, 'wing' + n, (s * 8, 0, 0), (0, 0, 0), [B('back', 0 if s > 0 else -7, -1, -6, 7, 2, 11)]), ('wing3' + n, 'wing2' + n, (s * 7, 0, 0), (0, 0, 0), [B('back', 0 if s > 0 else -6, -.5, -3, 6, 1, 6)]), ('lobe' + n, 'body', (s * 3.5, 0, -12), (0, s * 8, 0), [B('hide', -1, -1, -5, 2, 2, 5)])]),
 ('tail', 'body', (0, 0, 9), (0, 0, 0), [B('back', -2, -1.5, 0, 4, 3, 7)]), ('tail2', 'tail', (0, 0, 7), (0, 0, 0), [B('hide', -1, -1, 0, 2, 2, 9)]), ('tail3', 'tail2', (0, 0, 9), (0, 0, 0), [B('hide', -.5, -.5, 0, 1, 1, 10), B('horn', -.5, -2, 3, 1, 2, 4)])]
M['relic'] = [('orb', '', (0, 0, 0), (0, 0, 0), [B('black', -3, -3, -3, 6, 6, 6), B('black', -4, -2, -2, 8, 4, 4), B('black', -2, -4, -2, 4, 8, 4), B('black', -2, -2, -4, 4, 4, 8)]), ('gate', '', (0, 0, 0), (0, 0, 0), [B('gate', -16, -16, 0, 32, 32, 0)])]
# ---- what lives in Dagon's water, and the water
M['fish'] = [('body', '', (0, 0, 0), (0, 0, 0), [B('fishface', -2, -3, -4, 4, 5, 5), B('fish', -1.5, -2.5, 1, 3, 4, 3), B('fin', -.5, -5, -1, 1, 2, 4)]), ('jaw', 'body', (0, 2, 0), (14, 0, 0), [B('fish', -2, 0, -5, 4, 1, 5), B('teethu', -2, -1, -5, 4, 1, 1)]), ('tail', 'body', (0, 0, 4), (0, 0, 0), [B('fish', -1, -1.5, 0, 2, 2, 2), B('fin', -.5, -4, 2, 1, 6, 3)]),
 *two(lambda s, n: [('fin' + n, 'body', (s * 2, 1, 0), (0, s * 30, s * 20), [B('fin', 0 if s > 0 else -3, 0, 0, 3, 1, 2)])])]
M['shark'] = [('body', '', (0, 0, 0), (0, 0, 0), [B('sharkface', -4, -3, -9, 8, 6, 9), B('white', -3, 3, -7, 6, 1, 7), B('shark', -4, -4, 0, 8, 7, 8), B('white', -3, 3, 0, 6, 1, 7), B('shark', -1, -9, 1, 2, 5, 4), B('shark', -1, -7, 5, 2, 3, 2)]), ('jaw', 'body', (0, 3, -2), (16, 0, 0), [B('white', -3, 0, -6, 6, 2, 6), B('teethu', -3, -2, -6, 6, 2, 1)]),
 *two(lambda s, n: [('fin' + n, 'body', (s * 4, 1, 1), (0, s * 26, s * 22), [B('shark', 0 if s > 0 else -7, 0, 0, 7, 1, 4)])]), ('tail', 'body', (0, -1, 8), (0, 0, 0), [B('shark', -3, -2, 0, 6, 5, 6)]), ('tail2', 'tail', (0, 0, 6), (0, 0, 0), [B('shark', -1.5, -1, 0, 3, 3, 5), B('shark', -.5, -8, 3, 1, 8, 4), B('shark', -.5, 1, 3, 1, 4, 3)])]
M['eel'] = [('head', '', (0, 0, 0), (0, 0, 0), [B('eelface', -3.5, -4, -10, 7, 6, 11), B('spots', -4, -5, -4, 8, 8, 6), B('fin', -.5, -8, -5, 1, 4, 7)]), ('jaw', 'head', (0, 2, -2), (14, 0, 0), [B('eel', -3, 0, -8, 6, 2, 9), B('teethu', -3, -2, -8, 6, 2, 1), B('teethu', -3, -2, -6, 6, 2, 1)]),
 ('seg', '', (0, 0, 0), (0, 0, 0), [B('spots', -3.5, -4, -4.5, 7, 8, 9), B('fin', -.5, -8, -4.5, 1, 4, 9), B('fin', -.5, 4, -4.5, 1, 2, 9)]), ('tail', '', (0, 0, 0), (0, 0, 0), [B('spots', -2.5, -3, -4.5, 5, 6, 9), B('spots', -1.5, -2, 4, 3, 4, 7), B('fin', -.5, -7, -4, 1, 4, 18), B('fin', -.5, 2, 2, 1, 4, 12)])]
M['tide'] = [('sea', '', (0, 0, 0), (0, 0, 0), [B('sea', -8, -8, -8, 16, 16, 16)]), ('foam', '', (0, 0, 0), (0, 0, 0), [B('foam', -8, -8, -8, 16, 16, 16)]), ('pool', '', (0, 0, 0), (0, 0, 0), [B('pool', -16, -16, 0, 32, 32, 0)])]
def pack(parts):
    boxes = sorted(((int(2 * (np.ceil(b[4]) + np.ceil(b[6]))), int(b[5] + np.ceil(b[6])), pi, bi) for pi, p in enumerate(parts) for bi, b in enumerate(p[4])), key=lambda q: -q[1])
    for S in (64, 128, 256):
        x = y = row = 0; at = {}
        for w, h, pi, bi in boxes:
            if x + w > S: x, y, row = 0, y + row, 0
            at[pi, bi] = (x, y); x += w; row = max(row, h)
        if y + row <= S and max(b[0] for b in boxes) <= S: return at, S
def make(name, parts):
    at, S = pack(parts); rng = np.random.default_rng(zlib.crc32(name.encode())); T = np.zeros((S, S, 4), np.uint8); G = T.copy(); out = []
    for pi, (n, par, p, r, bs) in enumerate(parts):
        q = []
        for bi, (mat, x, y, z, w, h, d) in enumerate(bs):
            assert all(float(v).is_integer() for v in (w, h, d)), (name, n, mat); w, h, d = int(w), int(h), int(d); u, v = at[pi, bi]; q.append([u, v, x, y, z, w, h, d])
            for side, fx, fy, fw, fh in (('t', d, 0, w, d), ('b', d + w, 0, w, d), ('e', 0, d, d, h), ('n', d, d, w, h), ('w', d + w, d, d, h), ('s', 2 * d + w, d, w, h)):
                if fw and fh: T[v + fy:v + fy + fh, u + fx:u + fx + fw], G[v + fy:v + fy + fh, u + fx:u + fx + fw] = paint(mat, side, fw, fh, rng)
        out.append({'name': n, 'parent': par, 'at': p, 'turn': r, 'boxes': q})
    return {'size': S, 'parts': out}, T, G
if __name__ == '__main__':
    for n, p in M.items():
        j, T, G = make(n, p); json.dump(j, open(OUT + f'curses/{n}.json', 'w'), separators=(',', ':'))
        for a, s in ((T, ''), (G, '_glow')): cv2.imwrite(OUT + f'textures/entity/{n}{s}.png', cv2.cvtColor(a, cv2.COLOR_RGBA2BGRA))
        print(n, j['size'], sum(len(q['boxes']) for q in j['parts']), 'boxes')
