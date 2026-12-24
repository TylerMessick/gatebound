"""The three curses: boxes -> packed texture sheet, painted textures, glow maps and the model file the game reads. python3 tools/curses.py [preview.jpg]"""
import json, math, os, sys, numpy as np, cv2
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/cursedflow/')
S = 128; rng = np.random.default_rng(7)
# part: name, parent, at, turn, [(material, x, y, z, w, h, d)]
def limb4(n, sx, z, a):
    return [(n, 'body', (sx * 3.6, -1, z), (0, a, sx * -112), [('flesh', -1.5, -1, -1.5, 3, 8, 3)]), (n + '2', n, (0, 6.5, 0), (0, 0, sx * 114), [('flesh', -1, -.5, -1, 2, 8, 2), ('hand', -2, 7, -3, 4, 2, 4)])]
WRETCH = [('body', '', (0, 16.5, 1), (0, 0, 0), [('flesh', -4, -2, -7, 8, 5, 14), ('maw', -3, -3, -6, 6, 1, 12), ('spine', -1, 2.4, -6, 2, 2, 11)]),
          ('jaw', 'body', (0, -2, 7), (0, 0, 0), [('lid', -4, -3, -14, 8, 3, 14), ('teethd', -3.5, 0, -13.5, 7, 2, 13)]),
          ('eye', 'body', (0, 0, -7), (8, 0, 0), [('flesh', -3, -2.5, -4, 6, 5, 4), ('eye', -2, -1.5, -5, 4, 4, 2)]),
          *limb4('fr', -1, -5, 12), *limb4('fl', 1, -5, -12), *limb4('br', -1, 5, -14), *limb4('bl', 1, 5, 14)]
GAUNT = [('legR', '', (-2.4, 6, 0), (0, 0, 2), [('bone', -1.5, 0, -1.5, 3, 9, 3)]), ('legL', '', (2.4, 6, 0), (0, 0, -2), [('bone', -1.5, 0, -1.5, 3, 9, 3)]),
         ('shinR', 'legR', (0, 9, 0), (0, 0, 0), [('bone', -1, 0, -1, 2, 9, 2), ('hand', -1.5, 8, -4, 3, 1, 5)]), ('shinL', 'legL', (0, 9, 0), (0, 0, 0), [('bone', -1, 0, -1, 2, 9, 2), ('hand', -1.5, 8, -4, 3, 1, 5)]),
         ('torso', '', (0, 6, 0), (8, 0, 0), [('rib', -4, -13, -2.5, 8, 8, 5), ('cloth', -3, -5, -2, 6, 6, 4), ('cloth', -4.5, -13.5, -3, 9, 3, 6), ('ragc', -4, 1, -2.4, 8, 8, 0), ('ragc', -4, 1, 2.4, 8, 7, 0)]),
         ('neck', 'torso', (0, -13, 0), (14, 0, 0), [('bone', -1.5, -6, -1.5, 3, 7, 3)]), ('neck2', 'neck', (0, -6, 0), (-10, 0, 0), [('bone', -1.5, -6, -1.5, 3, 7, 3)]),
         ('head', 'neck2', (0, -5, 0), (0, 0, 0), [('bell', -4.5, -5, -4.5, 9, 7, 9), ('bell', -3.5, -8, -3.5, 7, 3, 7), ('bell', -1, -10, -1, 2, 2, 2), ('rim', -5.5, 1, -5.5, 11, 2, 11), ('teethd', -4.5, 3, -4.5, 9, 2, 9)])]
for s, n in ((-1, 'R'), (1, 'L')):
    GAUNT += [('arm' + n, 'torso', (s * 5, -11.5, 0), (0, 0, s * -4), [('bone', -1.5, -1, -1.5, 3, 12, 3)]), ('fore' + n, 'arm' + n, (0, 10.5, 0), (0, 0, 0), [('bone', -1, 0, -1, 2, 10, 2), ('cloth', -1.5, 1, -1.5, 3, 5, 3)]),
              ('claw' + n, 'fore' + n, (0, 10, 0), (0, 0, 0), [('hand', -1.5, 0, -1.5, 3, 3, 3), ('nail', -1.5, 3, -1.5, 1, 6, 1), ('nail', 0.5, 3, -1.5, 1, 7, 1), ('nail', -.5, 3, .5, 1, 5, 1)])]
BELLOWS = [('legR', '', (-6, 15, 0), (0, 0, 0), [('hide', -3.5, 0, -3.5, 7, 9, 7)]), ('legL', '', (6, 15, 0), (0, 0, 0), [('hide', -3.5, 0, -3.5, 7, 9, 7)]),
           ('body', '', (0, 16, 0), (0, 0, 0), [('hide', -11, -22, -7, 22, 23, 14), ('hole', -9, -21, -7.6, 18, 20, 1), ('hide', -8, -25, -5, 16, 3, 11), ('hide', -9, -19, 7, 18, 15, 3)]),
           ('mouthA', 'body', (0, -14, -7.4), (0, 0, 0), [('door', -8, -7, -1.4, 16, 7, 2), ('teethu', -7, -9, -.8, 14, 2, 1)]), ('mouthB', 'body', (-1, -7, -7.4), (0, 0, 0), [('door', -7, -6, -1.4, 14, 6, 2), ('teethu', -6, -8, -.8, 12, 2, 1)]), ('mouthC', 'body', (1, -1, -7.4), (0, 0, 0), [('door', -6, -5, -1.4, 12, 5, 2), ('teethu', -5, -7, -.8, 10, 2, 1)])]
for s, n in ((-1, 'R'), (1, 'L')):
    BELLOWS += [('arm' + n, 'body', (s * 12, -18, 0), (0, 0, 0), [('hide', -3, -3, -3.5, 6, 14, 7)]), ('fist' + n, 'arm' + n, (0, 11, 0), (0, 0, 0), [('hide', -2.5, 0, -2.5, 5, 6, 5), ('door', -4.5, 5, -4.5, 9, 8, 9)]),
                ('stalk' + n, 'body', (s * 4.5, -25, -1), (0, 0, s * 9), [('hide', -1, -7, -1, 2, 7, 2), ('eye', -2, -11, -2, 4, 4, 4)])]
TONES = {'wretch': dict(flesh=[(24, 18, 30), (42, 31, 50), (62, 46, 70), (86, 64, 92)], lid=[(28, 20, 34), (50, 36, 58), (74, 54, 80), (104, 78, 104)], spine=[(150, 136, 110), (190, 174, 142), (214, 200, 168), (232, 222, 194)], hand=[(18, 13, 22), (32, 23, 38), (48, 35, 54), (66, 49, 72)]),
         'gaunt': dict(bone=[(112, 104, 96), (150, 140, 128), (184, 174, 160), (212, 204, 190)], rib=[(96, 86, 82), (140, 128, 118), (182, 170, 156), (214, 206, 190)], cloth=[(38, 12, 20), (62, 18, 30), (88, 28, 42), (112, 42, 54)], ragc=[(34, 10, 18), (56, 16, 28), (80, 25, 38), (104, 38, 50)], bell=[(40, 44, 38), (66, 72, 58), (96, 100, 76), (134, 132, 94)], rim=[(30, 32, 28), (54, 56, 46), (84, 84, 62), (122, 116, 82)], hand=[(84, 76, 74), (118, 108, 102), (150, 140, 130), (176, 166, 154)], nail=[(26, 22, 26), (44, 38, 42), (68, 60, 62), (98, 88, 86)]),
         'bellows': dict(hide=[(34, 42, 36), (52, 64, 52), (72, 86, 68), (96, 110, 86)], door=[(52, 32, 24), (80, 50, 34), (106, 70, 46), (134, 94, 62)])}
IRIS = {'wretch': (255, 196, 70), 'gaunt': (255, 70, 60), 'bellows': (190, 255, 110)}
def noise(h, w, k):
    a = rng.random((max(2, h // k + 2), max(2, w // k + 2))).astype(np.float32); return cv2.resize(a, (w, h), interpolation=cv2.INTER_CUBIC)
def face(kind, mat, side, w, h):
    """one painted face, RGBA, and what of it glows"""
    img = np.zeros((h, w, 4), np.uint8); glow = np.zeros((h, w, 4), np.uint8); img[..., 3] = 255
    if mat in ('teethd', 'teethu'):
        img[:] = 0
        if side in ('t', 'b'): return img, glow
        for x in range(w):
            k = x % 3; ln = h if k == 0 else h - 1 if k == 1 else 0
            for y in range(ln):
                img[y if mat == 'teethd' else h - 1 - y, x] = (*[(236, 226, 196), (206, 190, 154)][k], 255)
        return img, glow
    if mat == 'maw' or mat == 'hole':
        v = noise(h, w, 3)
        for y in range(h):
            for x in range(w):
                img[y, x, :3] = [(58, 6, 18), (96, 12, 28), (142, 26, 40)][min(2, int(v[y, x] * 3))]
        if mat == 'hole' and side == 'n':
            img[::7, :, :3] = (20, 4, 8)
        return img, glow
    if mat == 'eye':
        img[..., :3] = (226, 216, 196)
        img[0, :, :3] = img[-1, :, :3] = (150, 116, 110)
        if side == 'n':
            c = IRIS[kind]; img[1:3, 0:w, :3] = (238, 230, 214); img[0:h, w // 2 - 1:w // 2 + 1, :3] = c; img[1:h - 1, w // 2 - 1:w // 2 + 1, :3] = (12, 8, 14); glow[0, w // 2 - 1:w // 2 + 1] = glow[h - 1, w // 2 - 1:w // 2 + 1] = (*c, 255)
            glow[1:h - 1, max(0, w // 2 - 2)] = glow[1:h - 1, min(w - 1, w // 2 + 1)] = (*[int(q * .7) for q in c], 255); img[1:h - 1, max(0, w // 2 - 2), :3] = c
        return img, glow
    t = TONES[kind][mat]; g = np.linspace(.18, -.16, h)[:, None] if side not in ('t', 'b') else np.full((h, 1), .16 if side == 't' else -.24)
    v = noise(h, w, 4) * .55 + noise(h, w, 2) * .35 + .12 + g
    if mat == 'door':                                           # planks, a frame, iron
        for x in range(0, w): v[:, x] += (-.34 if x % 4 == 3 else 0) + rng.normal(0, .05)
    if mat == 'bell' or mat == 'rim':
        for x in range(w): v[:, x] += math.sin(x * 1.9) * .07
    if mat in ('cloth', 'ragc'):
        for x in range(w): v[:, x] += math.sin(x * 1.5 + 1) * .16
    idx = np.clip(v * 4, 0, 3.99).astype(int)
    for y in range(h):
        for x in range(w): img[y, x, :3] = t[idx[y, x]]
    if h > 3 and w > 3:                                         # the light catches the top edge, the bottom one is lost
        for x in range(w): img[0, x, :3] = t[min(3, idx[0, x] + 1)]; img[-1, x, :3] = t[max(0, idx[-1, x] - 1)]
    if mat == 'rib' and side in 'ns':
        for y in range(1, h, 2): img[y, 1:w - 1, :3] = (58, 40, 42)
        img[:, w // 2, :3] = t[3]
    if mat == 'ragc':
        for x in range(w): img[h - int(rng.integers(0, 5)):, x] = 0
    if mat == 'bell' and side == 'n' and h > 5:                 # a crack, and something looking out of it
        for i, x in enumerate((3, 4, 4, 5, 4)): img[1 + i, x, :3] = (14, 10, 12)
        c = IRIS[kind]; img[3, 3:6, :3] = c; img[3, 4, :3] = (255, 220, 200); glow[3, 3:6] = (*c, 255)
    if mat == 'door' and w >= 9:
        img[:, 0, :3] = img[:, -1, :3] = (44, 44, 48)
        if side == 'n' and h > 4: img[h // 2, 1:w - 1, :3] = (58, 58, 62); img[h // 2, 2, :3] = img[h // 2, w - 3, :3] = (130, 126, 120)
    if mat == 'hide' and min(w, h) > 8:                         # stitches and boils
        for _ in range(w * h // 70):
            x, y = int(rng.integers(1, w - 2)), int(rng.integers(1, h - 2)); img[y:y + 2, x:x + 2, :3] = (118, 96, 82); img[y, x, :3] = (168, 130, 104)
    if mat == 'flesh' and w > 5 and side in 'tew':
        for x in range(1, w - 1, 3): img[1:h - 1:2, x, :3] = t[3]
    return img, glow
def pack(parts):
    boxes = [(int(2 * (b[4] + b[6])), int(b[5] + b[6]), pi, bi) for pi, p in enumerate(parts) for bi, b in enumerate(p[4])]
    x = y = row = 0; at = {}
    for w, h, pi, bi in sorted(boxes, key=lambda q: -q[1]):
        if x + w > S: x, y, row = 0, y + row, 0
        at[pi, bi] = (x, y); x += w; row = max(row, h)
    assert y + row <= S, y + row
    return at
def make(kind, parts):
    at = pack(parts); T = np.zeros((S, S, 4), np.uint8); G = T.copy(); out = []; faces = []
    for pi, (n, par, p, r, bs) in enumerate(parts):
        q = []
        for bi, (mat, x, y, z, w, h, d) in enumerate(bs):
            u, v = at[pi, bi]; q.append([u, v, x, y, z, w, h, d])
            for side, fx, fy, fw, fh in (('t', d, 0, w, d), ('b', d + w, 0, w, d), ('e', 0, d, d, h), ('n', d, d, w, h), ('w', d + w, d, d, h), ('s', 2 * d + w, d, w, h)):
                if fw and fh:
                    a, g = face(kind, mat, side, fw, fh); T[v + fy:v + fy + fh, u + fx:u + fx + fw] = a; G[v + fy:v + fy + fh, u + fx:u + fx + fw] = g; faces.append((n, side, (x, y, z, w, h, d), a))
        out.append({'name': n, 'parent': par, 'at': p, 'turn': r, 'boxes': q})
    os.makedirs(OUT + 'curses', exist_ok=True); os.makedirs(OUT + 'textures/entity', exist_ok=True)
    json.dump({'size': S, 'parts': out}, open(OUT + f'curses/{kind}.json', 'w'), separators=(',', ':'))
    for a, s in ((T, ''), (G, '_glow')): cv2.imwrite(OUT + f'textures/entity/{kind}{s}.png', cv2.cvtColor(a, cv2.COLOR_RGBA2BGRA))
    return faces
def R(r):
    x, y, z = [math.radians(a) for a in r]; cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
def show(parts, faces, yaw, turn={}, size=420):
    M = {'': (np.eye(3), np.zeros(3))}
    for n, par, p, r, _ in parts:
        A, o = M[par]; r = np.array(r, float) + turn.get(n, (0, 0, 0)); M[n] = (A @ R(r), A @ np.array(p, float) + o)
    cam = R((-14, 0, 0)) @ R((0, yaw, 0)); img = np.full((size, size, 3), (96, 104, 92), np.uint8); s = size / 54; todo = []
    for n, side, (x, y, z, w, h, d), a in faces:
        X, Y, Z = x + w, y + h, z + d
        c = {'n': [(x, y, z), (X, y, z), (X, Y, z), (x, Y, z)], 's': [(X, y, Z), (x, y, Z), (x, Y, Z), (X, Y, Z)], 'e': [(x, y, Z), (x, y, z), (x, Y, z), (x, Y, Z)], 'w': [(X, y, z), (X, y, Z), (X, Y, Z), (X, Y, z)], 't': [(x, y, Z), (X, y, Z), (X, y, z), (x, y, z)], 'b': [(x, Y, z), (X, Y, z), (X, Y, Z), (x, Y, Z)]}[side]
        A, o = M[n]; q = (np.array(c, float) @ A.T + o - [0, 6, 0]) @ cam.T; nn = np.cross(q[1] - q[0], q[3] - q[0]); 
        if nn[2] > 0 and min(w, d): pass
        l = .62 + .38 * max(0, (nn / (np.linalg.norm(nn) + 1e-9)) @ np.array([.3, -.8, -.5])); todo.append((q[:, 2].mean(), q, a, l))
    for _, q, a, l in sorted(todo, key=lambda k: -k[0]):
        h, w = a.shape[:2]; dst = np.stack([size / 2 + q[:, 0] * s, size * .55 + q[:, 1] * s], 1).astype(np.float32)
        k = 6; big = cv2.resize(a, (w * k, h * k), interpolation=cv2.INTER_NEAREST); m = cv2.getPerspectiveTransform(np.float32([[0, 0], [w * k, 0], [w * k, h * k], [0, h * k]]), dst)
        if abs(cv2.contourArea(dst)) < 2: continue
        o = cv2.warpPerspective(big, m, (size, size), flags=cv2.INTER_NEAREST); on = o[..., 3] > 127; img[on] = (o[on][:, :3] * l).astype(np.uint8)
    return img
if __name__ == '__main__':
    rows = []
    for k, p, t in (('wretch', WRETCH, {'jaw': (-58, 0, 0), 'body': (50, 0, 0)}), ('gaunt', GAUNT, {'armR': (-150, 0, 12), 'foreR': (-30, 0, 0), 'neck': (-20, 0, 0)}), ('bellows', BELLOWS, {'mouthA': (40, 0, 0), 'mouthB': (34, 0, 0), 'mouthC': (36, 0, 0), 'armR': (0, 0, 60), 'armL': (0, 0, -60)})):
        f = make(k, p); rows.append(np.hstack([show(p, f, a) for a in (0, 35, 150)] + [show(p, f, 30, t)]))
    if len(sys.argv) > 1: cv2.imwrite(sys.argv[1], np.vstack(rows)[:, :, ::-1])
