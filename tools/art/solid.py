"""Keeps models solid: no two faces in the same plane (flicker), and a report of parts that pass through each other in animations."""
import math
import numpy as np

D = math.pi / 180


def rot(v):
    x, y, z = -v[0] * D, -v[1] * D, v[2] * D
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Zm = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Zm @ Y @ X


def sample(keys, t, lin):
    ts = sorted(keys)
    if t <= ts[0]: return np.array(keys[ts[0]], float)
    if t >= ts[-1]: return np.array(keys[ts[-1]], float)
    i = 0
    while ts[i + 1] < t: i += 1
    u = (t - ts[i]) / (ts[i + 1] - ts[i])
    if not lin: u = (1 - math.cos(math.pi * u)) / 2
    a, b = np.array(keys[ts[i]], float), np.array(keys[ts[i + 1]], float)
    return a + (b - a) * u


def boxes(model, anim=None, t=0):
    """[(bone, cube, centre, 3x3 axes (columns, scaled by nothing), half)] in world space."""
    mats, out = {}, []
    tracks = model.anims[anim][2] if anim else {}
    M = np.array([-1, 1, 1.])
    piv = {b['name']: np.array(b['pivot'], float) * M for b in model.bones}
    for b in model.bones:
        p = piv[b['name']]
        c = tracks.get(b['name'], {})
        lin = c.get('lin', False)
        R, T, S = np.eye(3), np.zeros(3), np.ones(3)
        if 'r' in c: R = rot(sample(c['r'], t, lin))
        if 'p' in c: T = sample(c['p'], t, lin) * M
        if 's' in c: S = sample(c['s'], t, lin)
        A, o = R @ np.diag(S), p + T - R @ np.diag(S) @ p  # local: x -> A x + o
        if b['parent']:
            PA, po = mats[b['parent']]
            A, o = PA @ A, PA @ o + po
        mats[b['name']] = (A, o)
        for q in b['cubes']:
            if q['mat'].startswith('art:'): continue
            s = np.array(q['size'], float)
            at = (np.array(q['origin']) + s / 2) * M
            Q = rot(q['rot']) if 'rot' in q else np.eye(3)
            if 'rot' in q:
                pv = np.array(q['pivot'], float) * M
                at = Q @ (at - pv) + pv
            out.append((b['name'], q, A @ at + o, A @ Q, s / 2 + q.get('inflate', 0)))
    return out


def near_pairs(bx):
    c = np.array([b[2] for b in bx]); r = np.array([np.abs(b[3]) @ b[4] for b in bx]) + .05
    lo, hi = c - r, c + r
    for i in range(len(bx)):
        for j in np.nonzero(np.all((lo[i] <= hi) & (hi[i] >= lo), axis=1))[0]:
            if j > i: yield i, int(j)


def coplanar(a, b, eps=.085):
    """True when a face of a and a face of b point the same way in the same plane and overlap."""
    for i in range(3):
        na = a[3][:, i]
        for j in range(3):
            d = float(na @ b[3][:, j])
            if abs(d) < .9985: continue
            for sa in (-1, 1):
                sb = sa if d > 0 else -sa
                fa, fb = a[2] + na * sa * a[4][i], b[2] + b[3][:, j] * sb * b[4][j]
                if abs(float((fb - fa) @ na)) > eps: continue
                u, v = [k for k in range(3) if k != i]
                g = np.linspace(-.94, .94, 9)
                pts = np.array([fa + a[3][:, u] * a[4][u] * x + a[3][:, v] * a[4][v] * y for x in g for y in g])
                loc = (pts - b[2]) @ b[3]
                w = [k for k in range(3) if k != j]
                hit = (np.abs(loc[:, w[0]]) < b[4][w[0]] - .02) & (np.abs(loc[:, w[1]]) < b[4][w[1]] - .02)
                if hit.any() or _small(b, a, j, i, sb): return True
    return False


def _small(b, a, j, i, sb):
    u, v = [k for k in range(3) if k != j]
    fb = b[2] + b[3][:, j] * sb * b[4][j]
    g = np.linspace(-.9, .9, 5)
    pts = np.array([fb + b[3][:, u] * b[4][u] * x + b[3][:, v] * b[4][v] * y for x in g for y in g])
    loc = (pts - a[2]) @ a[3]
    w = [k for k in range(3) if k != i]
    return bool(((np.abs(loc[:, w[0]]) < a[4][w[0]] - .02) & (np.abs(loc[:, w[1]]) < a[4][w[1]] - .02)).any())


def settle(model):
    """Shrinks the smaller of two flickering cubes by a hair until no two faces share a plane."""
    first = None
    for it in range(40):
        bx = boxes(model)
        bad = [(i, j) for i, j in near_pairs(bx) if coplanar(bx[i], bx[j])]
        if first is None: first = len(bad)
        if not bad: break
        moved = set()
        for i, j in bad:
            k = i if np.prod(bx[i][4]) < np.prod(bx[j][4]) else j
            if k in moved or i in moved or j in moved: continue
            moved.add(k)
            q = bx[k][1]
            q['inflate'] = round(q.get('inflate', 0) - .09 if q.get('inflate', 0) > -.3 else .1 + .09 * (it % 4), 3)
    print(f'   {model.name}: shared planes {first} -> {len(bad)}')


def report(model, deep=1.3, top=14):
    """Parts from unconnected bones that sink into each other, worst first."""
    par = {b['name']: b['parent'] for b in model.bones}

    def chain(n):
        out = []
        while n: out.append(n); n = par[n]
        return out

    def close(a, b):
        return a == b or par[a] == b or par[b] == a
    worst = {}
    for an, (ln, _, _) in model.anims.items():
        for t in np.linspace(0, ln, 13):
            bx = boxes(model, an, float(t))
            for i, j in near_pairs(bx):
                a, b = bx[i], bx[j]
                mouth = {a[0], b[0]} == {'head', 'jaw'}
                if close(a[0], b[0]) and not (mouth and 'tooth' in (a[1]['mat'], b[1]['mat'])): continue
                g = np.linspace(-1, 1, 5)
                pts = np.array([a[2] + a[3] @ (a[4] * np.array([x, y, z])) for x in g for y in g for z in g])
                loc = np.abs((pts - b[2]) @ np.linalg.inv(b[3]).T)
                dep = (b[4] - loc).min(axis=1)
                n = (dep > (.3 if mouth else deep)).mean()
                if n > 0:
                    k = tuple(sorted((a[0], b[0])))
                    s = n * np.prod(a[4]) * 8
                    w = worst.setdefault(k, {}); w[(an, round(float(t), 2))] = w.get((an, round(float(t), 2)), 0) + s
    rows = sorted(((max(v.values()), k, max(v, key=v.get), v.get(('idle', 0.0), v.get(('dormant', 0.0), 0))) for k, v in worst.items()), reverse=True)
    for s, k, at, rest in rows[:top]:
        print(f'   {model.name} {k[0]} x {k[1]}: {s:.0f}px3 at {at}, at rest {rest:.0f}')


if __name__ == '__main__':
    import os, sys
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    from models import ALL
    for m in ALL:
        if m.name not in ('gate', 'bolt', 'eval_stone'): report(m)
