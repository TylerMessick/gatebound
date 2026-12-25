"""Everything alive that a technique makes or commands: boxes and pixels, one pixel to a unit, like any mob. python3 tools/beasts.py writes models, textures and glow maps."""
import json, os, zlib, numpy as np, cv2
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/cursedflow/')
C = lambda s: [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in s.split()]
# five tones each, dark to light, the shadows colder than the lights
RAMP = dict(skin=C('4a3f57 6d5d74 92808f b5a2a6 d3c3bb'), skinb=C('39404f 56606f 77838d 9aa6a8 bcc6bf'), sore=C('4b2438 72364a 9c5060 c0767a dba096'), bone=C('6f6358 978a74 bcae90 d9cda9 f0e8c8'), nail=C('1d1a22 332e38 504852 776c70 a59a94'),
            plate=C('1f2233 343a50 505a74 76839b a4b1c0'), plateb=C('2b1f33 4a3450 6d4f70 957592 bda0b2'), black=C('07060c 0f0c18 1a1527 2a2140 43345f'), shell=C('14171c 232a2c 37433d 526252 7a8a66'), rust=C('28130f 47201a 6d3426 965038 c07c50'),
            hide=C('101a24 1b2c39 2a4552 40666f 65908f'), pale=C('6b7470 8d9890 b0b9a9 cdd2bd e8ead6'), scale=C('78828c 9aa6ac bcc7c8 dae2de f6faf2'), belly=C('8c8478 b0a690 cfc6a8 e6dfc2 f8f4de'), mane=C('5e6a7c 8290a0 a9b7c0 cddadb f2fafa'), wing=C('30404a 4b6068 6d858a 97b0b0 c2d6d0'),
            flesh=C('3a0a16 5c1220 86202e b03a40 d4625a'), hand=C('3a3046 564a60 766879 968791 b5a6a6'), fish=C('1c3340 2f5563 4d7f88 7faea8 c2ddcf'), eel=C('16241c 263c2a 3f5c38 647f4a 9aa862'), shark=C('26333f 3c4e5e 586e80 7c92a2 a9bac4'), white=C('8f9a9c b2bcba d0d6d0 e6e9e2 f8f8f2'), sea=C('1d5c9c 2674b4 3190c8 49aed8 8fdcec'), foam=C('9fd4e6 c4e6f0 dcf2f6 eefafc ffffff'), ink=C('0a0c14 141826 20283c 2f3b58 47587c'), chalk=C('878d9c a9afba c9ced3 e3e6e6 f8f8f4'), stone=C('23262b 363b42 50575e 6f777c 979d9c'), brass=C('3f2b12 6b4a1c 99702a c79c42 eccf78'), rope=C('5e4a2c 84693f ac8e58 cfb27c ebd7a6'), toadg=C('1d2a20 2f4632 4a6a48 6f9264 a3bd8a'), storm=C('2a2233 43374f 64546f 8f7d92 c0afba'), tigerc=C('3a1d12 6a3318 9c5322 c97c34 e8b06a'), oxc=C('1b1214 31201f 4b3230 6b4a42 8f6b5c'), eleph=C('2b3038 434b56 626d79 87949e b3bdc2'), deerc=C('4a3426 6e503a 947356 bb9a78 dcc3a2'), snakew=C('6d7470 909890 b4bbaf d5d9cb f0f1e4'), ivory=C('b4b4b8 d0d0d3 e6e6e8 f6f6f7 ffffff'), coal=C('050506 0d0d0f 18181b 27272b 3e3e44'), sun=C('c88f08 eab30c ffd21a ffe440 fff48c'), horn=C('2a201c 48382c 6c573e 957d56 c4ad7a'), bark=C('2a1c14 412c1e 5c412b 7a593a 9a7650'), barkl=C('5a4530 7a6143 9b8059 baa076 d8c49a'), thorn=C('6a5a44 8f7d5e b5a27c d6c6a0 f0e6ca'), leaf=C('20401c 2f5c27 437c34 5f9e45 88c062'), petal=C('b04a78 d06a94 e88fb2 f6b6cd ffdfe8'), petalb=C('b8b4c8 d2cede e6e3ee f6f4fa ffffff'), pollen=C('c07a10 dc9a1c f2ba2e ffd658 fff0a0'), steel=C('5a6270 818a98 a9b2be cfd6de f6f9fc'), fang=C('c4c0ca dedbe4 f0eef4 fafafc ffffff'), porc=C('aaa6b2 cbc7d2 e4e1ea f4f2f7 ffffff'), cordr=C('6a0e1c 941626 bc2434 da4450 f07a80'), wine=C('0c0814 171022 2a1b40 46306c 6c4da0'), violet=C('150c26 28174a 432a74 6a47a4 9c78d8'))
KEY = {'#': (13, 9, 17), 'o': (238, 230, 208), 'w': (250, 247, 236), 't': (222, 208, 172), 'T': (176, 156, 122), 'm': (70, 10, 24), 'M': (116, 24, 38), 'r': (206, 40, 46), 'y': (255, 204, 84), 'v': (150, 96, 255), 'b': (134, 170, 255), 'g': (160, 255, 150), 'k': (34, 24, 40)}
LIT = 'yvbgRS'; KEY['K'] = (10, 7, 16); KEY['S'] = (255, 255, 255); KEY['R'] = (255, 64, 58)
# faces, drawn. A dot leaves the skin as it is, a digit is a tone of it.
SPR = dict(flwa='...rRr....|..rRwRr...|..RwyyRr..|..rRyywR..|...rwRr...|....gR....|....g.....|..ggg.g...|...gggg...|....gg....|....g.....|....g.....', flwb='..........|...w.w....|..wwoww...|...oyo.w..|..wwoww.w.|...w.wwow.|....g..wy.|....g..g..|.gg.g.g...|..ggggg...|....gg....|....g.....', flwc='..b.......|.bbb..v...|.bvb.vvv..|..b...vbv.|..g..b.v..|..g.bbbg..|..g..bg...|.gggg.g...|..g.ggg.g.|..gg.gg.g.|...gggg...|....gg....')
SPK = dict(r=(216, 92, 138), R=(246, 160, 190), w=(255, 246, 248), y=(255, 214, 88), o=(255, 176, 60), g=(74, 132, 58), b=(120, 150, 246), v=(170, 120, 236))
ART = {
 ('budf', 'n'): '23332|3y3y3|3#3#3|kkkkk|tMkMt', ('maskr', 'n'): '23333333333332|33333333333333|33333333333333|3333#v33v#3333|33333333333333|3kkkkkkkkkkkk3|kkkkkkkkkkkkkk|kkkkkkkkkkkkkk|kkkkkkkkkkkkkk|kkkkkkkkkkkkkk|kkkkkkkkkkkkkk|kkkkkkkkkkkkkk',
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
 ('houndw', 'n'): '4333334|3#333#3|3#b3b#3|3333333|2333332', ('houndk', 'n'): '2333332|3o333o3|3oR3Ro3|3333333|1222221', ('totalw', 'n'): '43333kkk1|33#33k2k2|3b#33kR#k|333333kkk|33333kkk2|2333k2221',
 ('muzzle', 'n'): '2##2|2222|tkkt', ('muzzleb', 'n'): '2##2|2222|tkkt', ('owlface', 'n'): '4oooooo4|oo#oo#oo|oy#oo#yo|oo#oo#oo|4ooToo44|34oTo433', ('toadface', 'n'): '2333333332|3333333333|3333333333|kkkkkkkkkk|tkkkttkkkt|4444444444', ('toadeye', 'n'): 'yyy|y#y|yyy',
 ('snakeface', 'n'): '3333333|3#333#3|3R#3#R3|3333333|2kkkkk2|2tkkkt2', ('bunny', 'n'): '4444|#44#|4rr4', ('elephf', 'n'): '2333333332|3333333333|3#333333#3|3y#3333#y3|3333333333|2333333332|2222222222|1222222221', ('deerf', 'n'): '34443|#444#|g444g|34443|23332',
 ('oxf', 'n'): '1222221|2333332|R#333#R|2333332|2333332|12#2#21', ('tigerf', 'n'): '3#434#3|4#4#4#4|y#434#y|4444444|34###43|3ooooo3', ('genface', 'n'): '33333333|2##33##2|#SS##SS#|2#S33S#2|33#33#33|3#3333#3|#w#ww#w#|2#w##w#2|3######3',
 ('fishface', 'n'): '1333|#33#|R33R|kkkk|tkTt', ('sharkface', 'n'): '23333332|33333333|#R3333R#|33333333|tTkttkTt|kmMMMMmk',
 ('eelface', 'n'): '2333332|3333333|y#333#y|3333333|kkkkkkk|tkTkTkt',
 ('rayface', 'n'): '2333333332|3#g3333g#3|22kkkkkk22',
}
ART['dragface', 'w'] = '|'.join(r[::-1] for r in ART['dragface', 'e'].split('|'))
for k in ('snout', 'djaw'): ART[k, 'w'] = '|'.join(r[::-1] for r in ART[k, 'e'].split('|'))
BASE = dict(budf='leaf', maskr='porc', weave='barkl', grain='bark', face='skin', faceb='skinb', facec='skin', faced='skinb', gash='skinb', jaw='skin', eyeball='hide', mask='bone', snap='shell', bug='shell', wormface='rust', dragface='scale', snout='scale', djaw='scale', rayface='hide', houndw='chalk', houndk='ink', totalw='chalk', muzzle='chalk', muzzleb='ink', owlface='storm', toadface='toadg', toadeye='toadg', snakeface='snakew', bunny='chalk', elephf='eleph', deerf='deerc', oxf='oxc', tigerf='tigerc', genface='ivory', ivtile='ivory', stripes='tigerc', feather='storm', warts='toadg', tile='stone', shadefur='ink', whitefur='chalk', fishface='fish', sharkface='shark', eelface='eel', spots='eel', seam='skin', seamb='skinb', ridge='plate', ridgeb='plateb', chitin='rust', fur='mane', back='hide', scaleb='scale')
def smooth(rng, h, w, k):
    a = rng.random((h // k + 2, w // k + 2)).astype(np.float32); return cv2.resize(a, (w + k, h + k), interpolation=cv2.INTER_LINEAR)[:h, :w]
def paint(mat, side, w, h, rng):
    img = np.zeros((h, w, 4), np.uint8); glow = img.copy()
    if mat.startswith('teeth'):
        for x in range(w):
            ln = [h, max(1, h - 1), 0][x % 3]
            for y in range(ln): img[y if mat == 'teethd' else h - 1 - y, x] = (*KEY['tT'[x % 3 == 1]], 255)
        return (img * 0, glow) if side in 'tb' else (img, glow)
    if mat == 'ragbw':
        for x in range(w):
            ln = h - int(rng.integers(0, max(2, h // 3)))
            for y in range(ln): img[y, x] = (*C('c4c4c8 dcdcdf eeeef0 fafafa')[(x % 3 + (rng.random() < .3)) % 4], 255)
            if ln > 3: img[ln - 2, x, :3] = (20, 20, 22)
        return img, glow
    if mat == 'ragc':
        t = RAMP['violet' if False else 'rope']
        for x in range(w):
            ln = h - int(rng.integers(0, max(2, h // 3)))
            for y in range(ln): img[y, x] = (*C('16181f 23262f 343a47 4a5264')[(x % 3 + (rng.random() < .3)) % 4], 255)
            if ln > 3: img[ln - 2, x, :3] = RAMP['brass'][3]
        return img, glow
    if mat == 'bolt': img[:] = (*KEY['b'], 255); img[h // 2:, :, :3] = (225, 235, 255); return img, img.copy()
    if mat in SPR:
        for y, r in enumerate(SPR[mat].split('|')[:h]):
            for x, k in enumerate(r[:w]):
                if k != '.': img[y, x] = (*[min(255, int(c * (.92 + .16 * rng.random()))) for c in SPK[k]], 255)
        return img, glow
    if mat in ('lightw', 'lightp', 'lightg', 'ice'):                         # light, and the sky when it breaks
        a, b, al = dict(lightw=((255, 250, 252), (255, 236, 244), 235), lightp=((255, 120, 178), (226, 70, 150), 120), lightg=((255, 226, 120), (240, 180, 60), 120), ice=((214, 240, 255), (150, 196, 236), 150))[mat]; v = rng.random((h, w))
        for y in range(h):
            for x in range(w):
                e = mat == 'ice' and (x in (0, w - 1) or y in (0, h - 1) or x == y or x + y == w); img[y, x] = (*(a if e or v[y, x] < .55 else b), 235 if e else al); glow[y, x] = (*[int(c * (.9 if mat == 'lightw' else .30 if mat == 'ice' else .42)) for c in (a if e else b)], 255)
        return img, glow
    if mat == 'veil':                                                       # lace: thin, patterned, torn along the hem
        for x in range(w):
            ln = h - int(rng.integers(0, max(2, h // 4)))
            for y in range(ln):
                if y > 3 and (x + y) % 4 == 0 and (x - y) % 4 == 2: continue
                img[y, x] = (*RAMP['porc'][4 if (x + y) % 4 == 1 or y >= ln - 1 else 3 if rng.random() < .7 else 2], 255)
        return img, glow
    if mat == 'cord':
        for y in range(h):
            for x in range(w): img[y, x] = (*(RAMP['cordr'] if ((x if w > h else y) // 3) % 2 else RAMP['porc'])[int(rng.integers(2, 5))], 255)
        return img, glow
    if mat == 'dusk':                                                       # a shadow with nothing to cast it
        c = (w - 1) / 2; yy, xx = np.mgrid[0:h, 0:w]; a = np.arctan2(yy - c, xx - c); d = np.hypot(xx - c, yy - c) / (w / 2) / (.84 + .10 * np.sin(a * 6 + 2) + .05 * np.sin(a * 13) + rng.normal(0, .02, (h, w)))
        for y in range(h):
            for x in range(w):
                if d[y, x] < 1: img[y, x] = (*RAMP['ink'][2 if d[y, x] > .92 else 1 if d[y, x] > .80 or rng.random() < .05 else 0], 255)
        return img, glow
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
    if mat == 'stripes' and side != 'b':
        for x in range(w):
            for y in range(h):
                if (x * 2 + (y // 2) * 3 + int(rng.random() < .2)) % 9 < 3: v[y, x] = -.2
    if mat == 'feather':
        for y in range(h):
            for x in range(w): v[y, x] += (-.26 if (y + (x % 4 < 2) * 2) % 4 == 3 else .06)
    if mat in ('grain', 'bark', 'barkl') and side not in 'tb':
        for y in range(h):
            for x in range(w): k = (y if w >= h else x); v[y, x] += (-.24, .06, .14, -.02)[(k + int((x if w >= h else y) * .2)) % 4]
    if mat == 'weave':
        for y in range(h):
            for x in range(w): v[y, x] += -.42 if (x + y) % 6 == 0 or (x - y) % 6 == 0 else .10
    if mat in ('petal', 'petalb') and h > 3: v += np.linspace(.22, -.30, h)[:, None]
    if mat == 'warts':
        for _ in range(w * h // 12): v[int(rng.integers(0, h)), int(rng.integers(0, w))] += .5
    if mat in ('tile', 'ivtile') and side not in 'tb':
        for y in range(h):
            for x in range(w): v[y, x] += -.34 if y % 3 == 2 or (x + (y // 3 % 2) * 2) % 4 == 3 else .10
    if mat in ('shadefur', 'whitefur'):
        for x in range(w): v[:, x] += (-.14, .12, .02)[x % 3]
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
# ---- the ten shadows
def beast(skin, leg, foot, W, H, L, lw, up, low, neck, head, jaw, tail, extra=(), headat=(0, 0, 0), belly=None):
    """a four-legged body: chest, haunch, four legs in two pieces, neck, head, jaw, tail"""
    top = 24 - up - low; hf = L // 2 + 1; hb = L - hf + 1
    P = [('body', '', (0, top, 0), (0, 0, 0), [B(skin, -W / 2, -H + 2, -hf, W, H, hf), B(skin, -W / 2 + .5 if W % 2 else -W / 2 + 1, -H + 3, 0, W - (1 if W % 2 else 2), H - 1, hb), *([B(belly, -W / 2 + 1, 2, -hf + 1, W - 2, 1, L - 2)] if belly else []), *extra])]
    for a, z in (('f', -hf + lw / 2 + .5), ('b', hb - lw / 2 - .5)):
        for s_, n in ((-1, 'r'), (1, 'l')): P += [(a + n, 'body', (s_ * (W / 2 - lw / 2 + .3), 0, z), (0, 0, 0), [B(leg, -lw / 2, -1, -lw / 2, lw, up + 1, lw)]), (a + n + '2', a + n, (0, up, 0), (0, 0, 0), [B(leg, -lw / 2 + (.5 if lw > 2 else 0), 0, -lw / 2 + (.5 if lw > 2 else 0), max(1, lw - (1 if lw > 2 else 0)), low, max(1, lw - (1 if lw > 2 else 0))), B(foot, -lw / 2, low - 1, -lw / 2 - 1, lw, 1, lw + 1)])]
    P += [('neck', 'body', (0, -H + 4, -hf + 1), neck[0], neck[1]), ('head', 'neck', headat, head[0], head[1])]
    if jaw: P += [('jaw', 'head', jaw[0], (8, 0, 0), jaw[1])]
    if tail: P += [('tail', 'body', (0, -H + 4, hb - 1), tail[0], tail[1]), ('tail2', 'tail', tail[2], tail[3], tail[4])]
    return P
def hound(f, m, fur, foot, eye):
    return beast(fur, fur, foot, 6, 7, 13, 2, 5, 5, ((-28, 0, 0), [B(fur, -2.5, -3, -5, 5, 6, 6), B('mane' if fur == 'whitefur' else 'ink', -1, -5, -4, 2, 3, 6)]), ((28, 0, 0), [B(f, -3.5, -3, -5, 7, 5, 6), B(m, -2, -1, -9, 4, 3, 4), B(fur, -3.5, -6, -1, 2, 3, 1), B(fur, 1.5, -6, -1, 2, 3, 1), B(eye, -1, -4, -4, 2, 1, 4)]), ((0, 2, -2), [B(fur, -1.5, 0, -6, 3, 1, 6), B('teethu', -1.5, -1, -6, 3, 1, 1)]), ((-30, 0, 0), [B(fur, -1.5, -1, 0, 3, 3, 6)], (0, 0, 6), (20, 0, 0), [B(fur, -1, -1, 0, 2, 2, 6)]), headat=(0, 0, -5))
M['houndw'] = hound('houndw', 'muzzle', 'whitefur', 'chalk', 'ink')
M['houndk'] = hound('houndk', 'muzzleb', 'shadefur', 'ink', 'chalk')
M['totality'] = beast('whitefur', 'shadefur', 'nail', 11, 12, 20, 4, 7, 7, ((-34, 0, 0), [B('shadefur', -4.5, -5, -8, 9, 10, 9), B('whitefur', -3, -8, -6, 6, 4, 9)]), ((34, 0, 0), [B('totalw', -4.5, -4, -7, 9, 6, 8), B('muzzleb', -3, -1, -13, 6, 4, 6), B('shadefur', -5, -9, -1, 3, 6, 2), B('whitefur', 2, -9, -1, 3, 6, 2), B('teethd', -3, 3, -13, 6, 1, 1)]), ((0, 3, -3), [B('shadefur', -2.5, 0, -9, 5, 2, 9), B('teethu', -2.5, -1, -9, 5, 1, 1)]), ((-26, 0, 0), [B('shadefur', -2.5, -2, 0, 5, 5, 9)], (0, 0, 9), (24, 0, 0), [B('whitefur', -2, -1.5, 0, 4, 4, 10), B('shadefur', -1, -.5, 10, 2, 2, 5)]),
 extra=[B('shadefur', -5.5, -10.5, -12, 11, 4, 13), *[B('bone', -1, -13, -9 + i * 5, 2, 3, 2) for i in range(4)]], headat=(0, 0, -8))
M['tiger'] = beast('stripes', 'stripes', 'nail', 9, 9, 18, 3, 5, 6, ((-14, 0, 0), [B('stripes', -4, -4, -5, 8, 8, 6)]), ((14, 0, 0), [B('tigerf', -3.5, -4, -6, 7, 6, 7), B('white', -2.5, -1, -8, 5, 3, 2), B('stripes', -4.5, -6, -2, 3, 3, 1), B('stripes', 1.5, -6, -2, 3, 3, 1), B('teethd', -2.5, 2, -8, 5, 2, 1)]), ((0, 2, -2), [B('white', -2, 0, -5, 4, 2, 5)]), ((-40, 0, 0), [B('stripes', -1, -1, 0, 2, 2, 9)], (0, 0, 9), (50, 0, 0), [B('stripes', -1, -1, 0, 2, 2, 8), B('ink', -1.5, -1.5, 7, 3, 3, 3)]),
 extra=[B('rope', -5, -7.5, -5, 10, 10, 2), B('brass', -2, -9, -5.5, 4, 3, 3), B('ragc', -5, 2, -5, 10, 6, 0)], headat=(0, 0, -5), belly='white')
M['ox'] = beast('oxc', 'oxc', 'nail', 13, 13, 22, 4, 6, 6, ((4, 0, 0), [B('oxc', -5, -5, -5, 10, 11, 6), B('shadefur', -5.5, -7, -4, 11, 6, 6)]), ((10, 0, 0), [B('oxf', -3.5, -3, -9, 7, 7, 9), B('horn', -9, -3, -6, 6, 3, 3), B('horn', 3, -3, -6, 6, 3, 3), B('bone', -10, -5, -13, 2, 3, 9), B('bone', 8, -5, -13, 2, 3, 9), B('nail', -10, -5, -17, 2, 2, 4), B('nail', 8, -5, -17, 2, 2, 4), B('brass', -1.5, 3, -10, 3, 2, 1)]), None, ((-64, 0, 0), [B('oxc', -.5, -.5, 0, 1, 1, 8)], (0, 0, 8), (0, 0, 0), [B('shadefur', -1, -1, 0, 2, 2, 4)]),
 extra=[B('shadefur', -5, -14, -11, 10, 4, 12), B('chitin', -6.5, -9.5, -12, 13, 5, 2), B('chitin', -6.5, -9.5, -6, 13, 5, 2)], headat=(0, 1, -5))
M['deer'] = beast('deerc', 'deerc', 'nail', 7, 8, 16, 2, 7, 8, ((36, 0, 0), [B('deerc', -2, -10, -2, 4, 12, 4), B('white', -1.5, -8, -3, 3, 9, 1)]), ((-36, 0, 0), [B('deerf', -2.5, -4, -4, 5, 5, 6), B('deerc', -1.5, -2, -8, 3, 3, 4), B('deerc', -5.5, -4, 0, 3, 2, 1), B('deerc', 2.5, -4, 0, 3, 2, 1), *[b for q in (-1, 1) for b in (B('bone', q * 2.5 - .5, -10, 0, 1, 6, 1), B('bone', min(q * 2.5, q * 7.5), -11, 0, 5, 1, 1), B('bone', q * 7 - .5, -17, 0, 1, 7, 1), B('bone', min(q * 7, q * 11), -14, 0, 4, 1, 1), B('bone', q * 10.5 - .5, -18, 0, 1, 5, 1), B('bone', q * 4.5 - .5, -15, -1, 1, 5, 1))]]), None, ((-50, 0, 0), [B('white', -1.5, -1, 0, 3, 3, 4)], (0, 0, 4), (0, 0, 0), [B('white', -1, -.5, 0, 2, 2, 1)]),
 extra=[B('chalk', -3.5, -6.5, -3, 7, 2, 3), B('chalk', -3.5, -6.5, 3, 7, 1, 2)], headat=(0, -9, 0), belly='white')
M['elephant'] = [*beast('eleph', 'eleph', 'nail', 20, 19, 26, 6, 7, 7, ((6, 0, 0), [B('eleph', -6, -6, -3, 12, 13, 5)]), ((-6, 0, 0), [B('elephf', -5, -8, -8, 10, 12, 9), B('eleph', -4, -11, -6, 8, 3, 7), B('bone', -6, 3, -12, 2, 2, 8), B('bone', 4, 3, -12, 2, 2, 8), B('bone', -6, 1, -14, 2, 2, 3), B('bone', 4, 1, -14, 2, 2, 3), B('brass', -3, -8.4, -8.4, 6, 3, 1)]), None, ((-70, 0, 0), [B('eleph', -1, -1, 0, 2, 2, 9)], (0, 0, 9), (0, 0, 0), [B('ink', -1.5, -1.5, 0, 3, 3, 2)]),
  extra=[B('tile', -9, -18, -8, 18, 2, 16), B('rope', -10.5, -12, -3, 21, 14, 2)], headat=(0, 0, -3)), ('trunk', 'head', (0, 1, -7), (8, 0, 0), [B('eleph', -2, 0, -3, 4, 8, 4)]), ('trunk2', 'trunk', (0, 8, -1), (-14, 0, 0), [B('eleph', -1.5, 0, -1.5, 3, 7, 3)]), ('trunk3', 'trunk2', (0, 7, 0), (-20, 0, 0), [B('eleph', -1, 0, -1, 2, 6, 2)]), *two(lambda s, n: [('ear' + n, 'head', (s * 5, -5, -2), (0, s * -24, 0), [B('eleph', 0 if s > 0 else -9, -3, 0, 9, 12, 1)])])]
M['owl'] = [('body', '', (0, 0, 0), (0, 0, 0), [B('feather', -4, -4, -5, 8, 8, 9), B('feather', -3, -3, 4, 6, 6, 5), B('white', -3, 3, -4, 6, 2, 7)]), ('head', 'body', (0, -2, -5), (0, 0, 0), [B('owlface', -4, -5, -5, 8, 8, 6), B('horn', -1, 0, -8, 2, 3, 3), B('feather', -5, -8, -3, 2, 4, 2), B('feather', 3, -8, -3, 2, 4, 2)]), ('tail', 'body', (0, 0, 8), (-6, 0, 0), [B('feather', -4, -.5, 0, 8, 1, 10), B('ink', -3, 0, 9, 6, 1, 3)]),
 *two(lambda s, n: [('wing' + n, 'body', (s * 4, -3, -2), (0, 0, 0), [B('feather', 0 if s > 0 else -12, -1, -2, 12, 2, 4), B('feather', 0 if s > 0 else -12, 0, 2, 12, 1, 8)]), ('wing2' + n, 'wing' + n, (s * 12, 0, 0), (0, 0, 0), [B('feather', 0 if s > 0 else -13, -1, -2, 13, 1, 3), B('feather', 0 if s > 0 else -13, 0, 1, 13, 1, 9), B('ink', 0 if s > 0 else -11, 0, 10, 11, 1, 4)]), ('claw' + n, 'body', (s * 2, 4, 1), (30, 0, 0), [B('horn', -1, 0, -1, 2, 4, 2), B('nail', -1.5, 4, -3, 1, 2, 3), B('nail', .5, 4, -3, 1, 2, 3)])])]
M['toad'] = [('body', '', (0, 16, 2), (-16, 0, 0), [B('warts', -7, -6, -6, 14, 11, 13), B('white', -6, 0, -7, 12, 5, 2), B('rope', -7.5, -2, 2, 15, 2, 6)]), ('head', 'body', (0, -4, -5), (16, 0, 0), [B('toadface', -5, -3, -7, 10, 6, 8), B('warts', -6, -4, -4, 12, 4, 6), B('toadeye', -6, -7, -5, 3, 4, 4), B('toadeye', 3, -7, -5, 3, 4, 4)]), ('jaw', 'head', (0, 3, 0), (6, 0, 0), [B('white', -5, 0, -7, 10, 2, 8), B('flesh', -4, -1, -6, 8, 1, 6)]), ('tongue', '', (0, 0, 0), (0, 0, 0), [B('flesh', -1, -1, -16, 2, 2, 16)]), ('tip', '', (0, 0, 0), (0, 0, 0), [B('flesh', -2, -2, -3, 4, 4, 4)]),
 *two(lambda s, n: [('leg' + n, 'body', (s * 7, 2, 4), (16, s * -20, 0), [B('warts', -2 if s < 0 else -1, -2, -4, 3, 6, 8)]), ('foot' + n, 'leg' + n, (0, 4, 1), (0, 0, 0), [B('warts', -2, 0, -7, 4, 2, 8), B('nail', -2, 1, -8, 4, 1, 1)]), ('arm' + n, 'body', (s * 6, 2, -5), (16, 0, s * -8), [B('warts', -1.5, 0, -1.5, 3, 7, 3), B('warts', -2.5, 6, -4, 5, 1, 5)])])]
M['snake'] = [('head', '', (0, 0, 0), (0, 0, 0), [B('snakeface', -3.5, -4, -10, 7, 6, 6), B('snakew', -5, -4.5, -5, 10, 7, 7), B('ink', -2, -5, -4, 4, 1, 5)]), ('jaw', 'head', (0, 2, -3), (16, 0, 0), [B('snakew', -3, 0, -7, 6, 2, 8), B('flesh', -2, -.5, -6, 4, 1, 6)]), ('fang', 'head', (0, 2, -9), (0, 0, 0), [B('bone', -3, 0, 0, 1, 4, 1), B('bone', 2, 0, 0, 1, 4, 1)]),
 ('seg', '', (0, 0, 0), (0, 0, 0), [B('snakew', -4.5, -4.5, -4.5, 9, 8, 9), B('belly', -3.5, 3.5, -4.5, 7, 1, 9), B('ink', -1.5, -5, -3, 3, 1, 5)]), ('tail', '', (0, 0, 0), (0, 0, 0), [B('snakew', -3, -3, -4.5, 6, 6, 9), B('snakew', -1.5, -1.5, 4, 3, 3, 9)])]
M['rabbit'] = [('body', '', (0, 21, 1), (0, 0, 0), [B('whitefur', -2, -3, -3, 4, 5, 7), B('chalk', -1, -1, 4, 2, 2, 1)]), ('head', 'body', (0, -2, -3), (0, 0, 0), [B('bunny', -2, -3, -3, 4, 4, 4), B('whitefur', -2, -8, -1, 1, 5, 1), B('whitefur', 1, -8, -1, 1, 5, 1), B('ink', -1, -4, -2, 2, 1, 2)]), ('fore', 'body', (0, 1, -2), (0, 0, 0), [B('whitefur', -2, 0, -1, 1, 2, 1), B('whitefur', 1, 0, -1, 1, 2, 1)]), ('hind', 'body', (0, 0, 3), (0, 0, 0), [B('whitefur', -3, 0, -3, 1, 3, 4), B('whitefur', 2, 0, -3, 1, 3, 4)])]
# the one nobody has tamed: a temple guardian of black stone, and the wheel that learns
M['general'] = [('body', '', (0, 0, 0), (0, 0, 0), [B('ivory', -8, -18, -5, 16, 13, 10), B('coal', -6, -5, -4, 12, 6, 8), B('ivtile', -7, -17, -6, 14, 6, 1), B('ivory', -6, -11, -6, 12, 3, 1), B('ivory', -4, -8, -6, 8, 3, 1), B('ivory', -8.5, -4, -5, 17, 2, 10), B('coal', -8, -2, -4.5, 16, 1, 9), B('ivory', -2, -5, -6, 4, 4, 2), B('coal', -1, -4, -6.5, 2, 2, 1), B('ivory', -2, -15, -7, 4, 4, 1), B('coal', -1, -14, -7.5, 2, 2, 1), B('ragbw', -5, -2, -5.4, 10, 12, 0), B('ragbw', -5, -2, 5.2, 10, 11, 0), B('coal', -4, -20, -3, 8, 3, 6), B('ivory', -6, -20, -4, 12, 2, 8), *[B('ivory', -1.5, -17 + 4 * q, 4.5, 3, 3, 2) for q in range(3)]]),
 ('head', 'body', (0, -19, -1), (0, 0, 0), [B('genface', -4, -8, -5, 8, 9, 8), B('ivtile', -5, -11, -5, 10, 3, 9), B('ivory', -3, -13, -3, 6, 2, 6), B('coal', -.5, -14, -4, 1, 4, 8), B('ivory', -4, -8, -6, 3, 1, 1), B('ivory', 1, -8, -6, 3, 1, 1), B('ivory', -2, -7, -6, 4, 1, 1), B('ivory', -.5, -6, -6.5, 1, 3, 2), B('ivory', -1, -4, -6.5, 2, 1, 2), B('ivory', -5, -5, -6, 2, 5, 4), B('ivory', 3, -5, -6, 2, 5, 4), B('coal', -5.2, -3, -4, 1, 1, 2), B('coal', 4.2, -3, -4, 1, 1, 2),
   B('ivory', -3, -2, -6.4, 1, 3, 1), B('ivory', 2, -2, -6.4, 1, 3, 1), B('ivory', -2, 1, -6, 4, 2, 2), B('ivory', -1, 3, -5.6, 2, 3, 1), B('ivory', -5.6, -10, -1, 1, 9, 4), B('ivory', 4.6, -10, -1, 1, 9, 4), B('ivory', -6, -13, 1, 1, 6, 2), B('ivory', 5, -13, 1, 1, 6, 2), B('coal', -1, -10, -5.6, 2, 2, 1)]),
 *two(lambda s, n: [('arm' + n, 'body', (s * 10, -15, 0), (0, 0, s * -5), [B('ivory', -2.5, -2, -3, 5, 13, 6), B('ivtile', -4 + s, -5, -4.5, 8, 4, 9), B('coal', -3.5 + s, -1, -4, 7, 1, 8), B('ivtile', -3.5 + s, 0, -4, 7, 3, 8), B('ivory', -1 + s * 4, -7, -1, 2, 4, 2)]), ('fore' + n, 'arm' + n, (0, 11, 0), (-14, 0, 0), [B('ivory', -3, 0, -3, 6, 11, 6), B('ivtile', -3.5, 1, -3.5, 7, 6, 7), B('coal', -3.2, 8, -3.2, 6, 1, 6), *([B('ivory', -3, 11, -3, 6, 4, 6), B('coal', -3.2, 13, -3.2, 6, 1, 1)] if s > 0 else [B('ivory', -3, 11, -3, 6, 3, 6), B('ivory', -1, 4, -5, 2, 9, 2), B('coal', -1, 13, -5, 2, 13, 3), B('ivory', -.5, 13, -8, 1, 14, 3), B('ivory', -1, 26, -6, 2, 4, 4), B('ivory', -.5, 30, -6, 1, 3, 2)])]),
  ('leg' + n, '', (s * 4.5, 1, 0), (0, 0, 0), [B('ivory', -3.5, -1, -3.5, 7, 12, 7), B('ivtile', -4 + s * .5, -1, -4.5, 8, 7, 9)]), ('shin' + n, 'leg' + n, (0, 11, 0), (0, 0, 0), [B('ivory', -3, 0, -3, 6, 12, 6), B('ivory', -2, -1, -4.5, 4, 4, 2), B('coal', -1, 0, -5, 2, 2, 1), B('ivtile', -3.5, 4, -3.5, 7, 5, 7), B('coal', -3.2, 9, -3.2, 6, 1, 6), B('ivory', -3.5, 10, -6, 7, 2, 10)])]),
 ('wheel', '', (0, -33, 5), (0, 0, 0), [B('sun', -2, -2, -1.5, 4, 4, 3), B('sun', -1, -13, -.5, 2, 26, 1), B('sun', -13, -1, -.5, 26, 2, 1), *[B('sun', x - 1, y - 1, -1, 3 if x else 2, 3 if y else 2, 2) for x, y in ((0, -15), (0, 13), (-15, 0), (13, 0))]]), ('wheelb', 'wheel', (0, 0, 0), (0, 0, 45), [B('sun', -1, -13, -.5, 2, 26, 1), B('sun', -13, -1, -.5, 26, 2, 1), B('sun', -1, -16, -1, 2, 3, 2), B('sun', -1, 13, -1, 2, 3, 2), B('sun', -16, -1, -1, 3, 2, 2), B('sun', 13, -1, -1, 3, 2, 2)]),
 *[(f'rim{i}', 'wheel', (0, 0, 0), (0, 0, i * 45), [B('sun', -5, -12, -1, 10, 2, 2)]) for i in range(8)]]
M['shade'] = [('pool', '', (0, 0, 0), (0, 0, 0), [B('dusk', -16, -16, 0, 32, 32, 0)]), ('drop', '', (0, 0, 0), (0, 0, 0), [B('ink', -2, -2, -2, 4, 4, 4)]), ('spark', '', (0, 0, 0), (0, 0, 0), [B('bolt', -1, -1, -8, 2, 2, 16)])]
# ---- what grows for Hanami
Z = (0, 0, 0)
def plane(n, m, w=10, h=12): return [(n, '', Z, Z, [B(m, -w / 2, -h, 0, w, h, 0)]), (n + '2', n, Z, (0, 90, 0), [B(m, -w / 2, -h, 0, w, h, 0)])]
M['plant'] = [('root', '', Z, Z, [B('bark', -3, -3, -8, 6, 6, 16), B('barkl', -4, -1, -5, 2, 3, 8), B('bark', 2, -4, -1, 2, 3, 8), B('barkl', -1, 2, -7, 3, 2, 10)]), ('thorn', '', Z, Z, [B('bark', -2, -2, -8, 4, 4, 16), B('thorn', -1, -5, -3, 1, 3, 1), B('thorn', 1, -4, 3, 1, 2, 1), B('thorn', 2, -1, -5, 3, 1, 1), B('barkl', -3, 0, 0, 1, 2, 6)]),
 ('tip', '', Z, Z, [B('bark', -2.5, -2.5, -2, 5, 5, 10), B('barkl', -1.5, -1.5, -9, 3, 3, 7), B('thorn', -.5, -.5, -15, 1, 1, 6), B('thorn', -4, -.5, 1, 2, 1, 1), B('thorn', 2, 0, 3, 2, 1, 1)]), ('ball', '', Z, Z, [B('weave', -6, -6, -6, 12, 12, 12), B('grain', -8, -4, -4, 16, 8, 8), B('grain', -4, -8, -4, 8, 16, 8), B('grain', -4, -4, -8, 8, 8, 16), B('weave', -7, -7, -3, 14, 14, 6), B('leaf', 3, -9, 1, 4, 2, 3), B('leaf', -8, 4, -2, 2, 3, 4)]),
 ('spike', '', Z, Z, [B('barkl', -1.5, -1.5, -7, 3, 3, 8), B('thorn', -.5, -.5, -15, 1, 1, 8)]), ('bud', '', Z, Z, [B('budf', -2.5, -2.5, -3, 5, 5, 5), B('leaf', -3.5, -1, -1, 7, 2, 4), B('petal', -1.5, -4, -1, 3, 2, 3), B('leaf', -.5, -.5, 2, 1, 1, 5)]), ('fleck', '', Z, Z, [B('petal', -1.5, -.5, -1.5, 3, 1, 3)]), ('fleckw', '', Z, Z, [B('petalb', -1.5, -.5, -1.5, 3, 1, 3)]), ('leafb', '', Z, Z, [B('leaf', -3, -.5, -6, 6, 1, 12), B('leaf', -1, -1, -8, 2, 1, 14)]),
 *plane('flwa', 'flwa'), *plane('flwb', 'flwb'), *plane('flwc', 'flwc')]
# the flower on his arm. y runs out of the hand
M['bloom'] = [('wrap', '', Z, Z, [B('bark', -3, 1, -3, 6, 2, 6), B('barkl', -2.6, 4, -2.6, 5, 2, 5), B('bark', -3, 7, -3, 6, 3, 6), B('thorn', 3, 2, -1, 2, 1, 1), B('leaf', -5, 5, -1, 3, 1, 3)]), ('cup', '', (0, 10, 0), Z, [B('barkl', -3, 0, -3, 6, 2, 6), B('leaf', -4, 1, -4, 8, 1, 8), B('pollen', -2, 2, -2, 4, 3, 4)]), *[q for i in range(8) for q in ((f'hub{i}', 'cup', (0, 2, 0), (0, i * 45, 0), []), (f'pet{i}', f'hub{i}', (0, 0, 2 + i % 2), Z, [B('petal' if i % 2 else 'petalb', -2, 0, 0, 4, 9, 1), B('petal', -1, 8, 0, 2, 2, 1)]))]]
# ---- Rika, as she is here: a mask of porcelain, a veil, four arms, and a knot nobody can undo
M['rika'] = [('body', '', (0, -1, 0), Z, [B('wine', -7, -16, -5, 14, 12, 10), B('porc', -7.5, -14, -5.5, 15, 2, 11), B('porc', -7.5, -10, -5.5, 15, 2, 11), B('wine', -5, -4, -4, 10, 8, 8), B('porc', -5.5, -2, -4.5, 11, 2, 9), B('violet', -6, 2, -5, 12, 2, 10), *[B('porc', -1, -15 + 4 * q, 4.5, 2, 2, 3) for q in range(4)], B('veil', -7, 4, -4.6, 14, 14, 0), B('veil', -7, 4, 4.6, 14, 18, 0), B('veil', -6.6, 4, -4, 0, 16, 8), B('veil', 6.6, 4, -4, 0, 16, 8)]),
 ('tail', 'body', (0, 4, 0), Z, [B('wine', -4, 0, -3, 8, 9, 6)]), ('tail2', 'tail', (0, 9, 0), Z, [B('wine', -3, 0, -2, 6, 8, 4), B('veil', -4, 0, 2.2, 8, 12, 0)]), ('tail3', 'tail2', (0, 8, 0), Z, [B('wine', -1.5, 0, -1, 3, 8, 2)]),
 ('head', 'body', (0, -17, -1), Z, [B('wine', -6, -10, -3, 12, 9, 8), B('maskr', -7, -12, -7, 14, 12, 4), B('porc', -7.5, -13, -6, 15, 2, 11), B('porc', -8, -11, -5, 1, 5, 7), B('porc', 7, -11, -5, 1, 5, 7), *[b for q, x in enumerate((-7, -4, -1, 2, 5)) for b in (B('fang', x, -7, -8, 2, 3 if q % 2 else 2, 1), B('fang', x + (q < 2), -4 if q % 2 else -5, -8, 1, 2 + (q % 2) * 2 + (q == 2), 1))], *[b for x in (-8, 7) for z, l in ((-6, 4), (-3, 3), (0, 2)) for b in (B('fang', x, -6, z, 1, 1, 2), B('fang', x, -5, z, 1, l, 1))], B('veil', -8, -13, 5.6, 16, 25, 0), B('veil', -8.2, -12, 0, 0, 18, 6), B('veil', 8.2, -12, 0, 0, 18, 6)]),
 ('jaw', 'head', (0, 0, 1), Z, [B('porc', -7, 0, -9, 14, 3, 10), B('black', -6, -1, -7, 12, 1, 7), *[b for q, x in enumerate((-5.5, -2.5, .5, 3.5)) for b in (B('fang', x, -2, -9.4, 2, 2, 1), B('fang', x + (q < 2), -5 + q % 2, -9.4, 1, 3 - q % 2, 1))], *[B('fang', x, -3, z, 1, 3, 1) for x in (-7.4, 6.4) for z in (-6, -3)], B('porc', -4, 2, -9.6, 8, 2, 2)]),
 *two(lambda s, n: [('arm' + n, 'body', (s * 9, -13, 0), (0, 0, s * -10), [B('wine', -2.5, -2, -2.5, 5, 13, 5), B('porc', -4 + s * .5, -4, -3.5, 7, 5, 7), B('porc', -3, 7, -3, 6, 2, 6)]), ('fore' + n, 'arm' + n, (0, 11, 0), (-26, 0, 0), [B('wine', -2.5, 0, -2.5, 5, 4, 5), B('porc', -3, 3, -3, 6, 10, 6), B('violet', -3.4, 4, -3.4, 7, 1, 7)]), ('hand' + n, 'fore' + n, (0, 13, 0), Z, [B('porc', -3.5, 0, -2.5, 7, 5, 5), *[B('nail', -3 + q * 2, 5, -2.5, 1, 7, 2) for q in range(4)], B('nail', s * -4 - .5, 2, -2, 1, 6, 2), *([B('violet', .8, 5, -2.8, 2, 1, 3)] if s > 0 else [])]),
  ('lim' + n, 'body', (s * 7, -6, 0), (-30, 0, s * -30), [B('wine', -1.5, 0, -1.5, 3, 9, 3)]), ('lom' + n, 'lim' + n, (0, 9, 0), (-70, 0, s * 40), [B('porc', -1.5, 0, -1.5, 3, 8, 3), B('porc', -2, 8, -2, 4, 3, 4), B('nail', -1.5, 11, -2, 1, 4, 1), B('nail', .5, 11, -2, 1, 4, 1)])])]
# what comes out of her side without the rest of her, the sword, the knots; fingers point toward -z and close downward
M['vow'] = [('hand', '', Z, Z, [B('porc', -6, -2, -6, 12, 5, 11), B('porc', -4, -3, 3, 8, 6, 5), B('violet', -4.5, -3.5, 6, 9, 7, 2), B('porc', -5, -3, -5, 10, 1, 8)]), *[q for i in range(4) for q in ((f'f{i}', 'hand', (-4.5 + 3 * i, 0, -6), (0, (1.5 - i) * 5, 0), [B('porc', -1.5, -1.5, -7, 3, 3, 7)]), (f'g{i}', f'f{i}', (0, 0, -7), Z, [B('porc', -1, -1.5, -6, 2, 3, 6), *([B('violet', -1.5, -2, -2, 3, 4, 1)] if i == 1 else [])]), (f'h{i}', f'g{i}', (0, 0, -6), Z, [B('nail', -1, -1, -7, 2, 2, 7), B('nail', -.5, 0, -9, 1, 1, 2)]))], ('th', 'hand', (6, 1, 0), (0, -50, 0), [B('porc', -1.5, -1.5, -7, 3, 3, 7)]), ('ti', 'th', (0, 0, -7), (0, 34, 0), [B('nail', -1, -1, -7, 2, 2, 7)]),
 ('seg', '', Z, Z, [B('wine', -3.5, -3.5, -8, 7, 7, 16), B('porc', -4, -4, -2, 8, 8, 3), B('porc', -4, -4, 4, 8, 8, 1)]), ('grave', '', Z, Z, [B('steel', -1, -15, -.5, 2, 17, 1), B('sun', -2, -16, -2, 4, 1, 4), B('ink', -1, -23, -1, 2, 7, 2), B('cordr', -1, -24, -1, 2, 1, 2), B('cordr', 1, -23, -.5, 1, 5, 1)]), ('sword', '', Z, Z, [B('ink', -1, -1, -3, 2, 2, 8), B('cordr', -1, -1, 5, 2, 2, 1), B('sun', -2, -2, -4, 4, 4, 1), B('steel', -.5, -1.5, -20, 1, 3, 16), B('steel', -.5, -1, -26, 1, 2, 6)]), ('cord', '', Z, Z, [B('cord', -1.5, -1.5, -8, 3, 3, 16)])]
M['light'] = [('core', '', Z, Z, [B('lightw', -8, -8, -8, 16, 16, 16)]), ('pink', '', Z, Z, [B('lightp', -8, -8, -8, 16, 16, 16)]), ('gold', '', Z, Z, [B('lightg', -8, -8, -8, 16, 16, 16)]), ('ice', '', Z, Z, [B('ice', -8, -8, -1, 16, 16, 2)])]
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
