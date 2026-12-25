"""The techniques drawn with the game's own models, poses, paths and timing, outside the game. reel.py sheet out.jpg | reel.py video out.mp4"""
import sys, math, colorsys, subprocess, numpy as np
from stage import *
import rig, moves
from PIL import Image, ImageDraw, ImageFont
ss = lambda a, b, x: (lambda u: u * u * (3 - 2 * u))(min(1, max(0, (x - a) / (b - a)))); cl = lambda x, a=0, b=1: min(b, max(a, x))
sn, cs = math.sin, math.cos; hs = lambda i: (sn(i * 12.9898) * 43758.547) % 1
def stand(p, yaw, pitch, roll, s): return Tr(*p) @ R(0, 180 - yaw, 0) @ R(-pitch, 0, 0) @ R(0, 0, roll) @ Sc(-s / 16, -s / 16, s / 16)
fw = lambda yaw, pitch=0: np.array([-sn(math.radians(yaw)) * cs(math.radians(pitch)), -sn(math.radians(pitch)), cs(math.radians(yaw)) * cs(math.radians(pitch))])
yp = lambda d: (math.degrees(math.atan2(-d[0], d[2])), -math.degrees(math.atan2(d[1], math.hypot(d[0], d[2]))))
def man(S, move, t, p=(0, 0, 0), yaw=0):
    k = moves.MOVES[move]['keys']; v = rig.sample(k, min(t, k[-1][0])); m = MOB(*p, 180 - yaw); o = S.man(v, m); return o, m
def palm(o, m, k='R', out=13): R_, p, b = o['arm' + k]; q = p + R_ @ (np.array([0, 4.6, 0]) + rig.Rx(-b) @ np.array([0, out - 4.6, 0])); return (m @ np.array([*q, 1]))[:3]
def path(kind, at, yaw, b, L, s):
    f = fw(yaw); side = np.array([-f[2], 0, f[0]]); u = s / L; i = cl(u); at = np.array(at, float)
    if kind == 0: return at + fw(yaw, b) * s + [0, 1.5 * sn(math.pi * i), 0] + side * .55 * sn(2 * math.pi * i)
    d, up = cl(u / .4), cl((u - .62) / .38); return at + f * s + [0, -b * d * d * (3 - 2 * d) + 7.5 * up * up, 0] + side * 1.9 * sn((u - .5) * 11) * sn(math.pi * i)
SPD, BODY = (1.55, 1.30), (5.6, 16.5)
def gate(S, at, yaw, pitch, size, t, life):
    k = (1 - (1 - cl(t / 5)) ** 2) * cl((life - t) / 5)
    if t > 0 and k > .02: S.add('relic', stand(at, yaw, pitch, round(t * .9) * 11.25, size / 1.7 * k), only=['gate'])
def serpent(S, kind, at, yaw, b, L, t):
    if t < 0: return
    n = 'dragon' if kind else 'worm'; size = 1.65 if kind else 1.2; gap = size * (8.4 if kind else 6.4) / 16; N = 18 if kind else 11; life = math.ceil((L + BODY[kind]) / SPD[kind]); sz = 3.4 if kind else 1.7
    gate(S, at, yaw, 12 if kind else b * .5, sz, t, life); e = path(kind, at, yaw, b, L, L); d = e - path(kind, at, yaw, b, L, L - .5); gate(S, e, *yp(d), sz, t - (int(L / SPD[kind]) - 4), int(BODY[kind] / SPD[kind]) + 8)
    for i in range(N + 1):
        a = t * SPD[kind] - (0 if i == 0 else (.10 if kind else -.08) + i * gap)
        if a < 0 or a > L: continue
        d = path(kind, at, yaw, b, L, a + .3) - path(kind, at, yaw, b, L, a - .3); M = stand(path(kind, at, yaw, b, L, a), *yp(d), sn(a * .35) * 10 if kind else sn(a * .7) * 8, size * cl(.35 + min(a, L - a) * .6))
        if i == 0:
            if kind: near = cl(1 - abs(a / L - .46) * 4.5); S.add(n, M, {'jaw': (6 + 34 * near, 0, 0), 'whiskR': (sn(t * .5) * 9, -(sn(t * .35) * 12 + 14), 0), 'whiskL': (sn(t * .5) * 9, sn(t * .35) * 12 + 14, 0)}, only=['head'])
            else: s = max(0, sn(t * .9)) * 26 + 8; S.add(n, M, {'fang0': (0, s, 0), 'fang1': (0, -s, 0), 'fang2': (-s, 0, 0), 'fang3': (s, 0, 0)}, only=['head'])
        else:
            c = colorsys.hsv_to_rgb((i / 17) % 1, .42, 1) if kind else (1, 1, 1); f = {} if kind else {'foot' + q: (0, sn(t * 1.6 - i * 1.1 + j) * 24, j * cs(t * 1.6 - i * 1.1 + j) * 14) for j, q in ((-1, 'R'), (1, 'L'))}
            S.add(n, M, f, only=['tail' if i == N else 'seg'], tint=c)
            if kind and i in (3, 11):
                for j, q in ((-1, 'R'), (1, 'L')): S.add(n, M @ Tr(j * 4, 2, 0), {'limb' + q: (sn(t * .45 + i + j) * 22, 0, 0)}, only=['limb' + q], tint=c)
def river(S, at, yaw, pitch, L, t, life, horde):
    if t < 0 or t > life: return
    out = 1 - (1 - cl(t / (12 if horde else 8))) ** (1.8 if horde else 2); gone = ss(life - 12, life, t); d = fw(yaw, pitch); side = np.array([-cs(math.radians(yaw)), 0, -sn(math.radians(yaw))]); up = np.cross(side, d); n = int((40 if horde else 22) + L * (3.2 if horde else 2.4)); tip = 11 if horde else 8
    for i in range(n + tip):
        fr = i >= n; u = 1 if fr else (i / n + t * .055) % 1; w = (.55 + 1.45 * u ** .7 if horde else .22 + .88 * u ** .65) * (.4 + .6 * out); a = i * 2.4 + u * (9 if horde else 5) + t * (.30 if horde else .17); r = w * (.25 + .55 * hs(i) if fr else .22 + .78 * hs(i))
        z = (1.5 if horde else 1.15) * (.55 + .65 * u) * (.75 + .5 * hs(i + 50)) * (1.35 if fr else 1) * (1 - gone) * min(1, u * 9 + .2); k = int(hs(i + 77) * (3 if fr else 5))
        S.add('horde' if horde else 'souls', stand(np.array(at) + d * (L * out * u + (hs(i + 9) * .6 if fr else 0)) + side * cs(a) * r + up * sn(a) * r, yaw + cs(a) * 24 + (hs(i) * 90 if k > 2 else 0), pitch - sn(a) * 24 + (80 if k > 2 else 0), a * 30 + hs(i + 3) * 90, z), only=[f'b{k}'])
def vortex(S, c, t, now):
    big = .25 + 1.05 * cl(t / 28); c = np.array(c) + [0, big * .9 + .35, 0]; big *= 1 - .35 * ss(26, 31, t); S.add('relic', stand(c, now * 14, 20, 0, big * 2.1), only=['orb'])
    for i in range(58):
        b = i * 22 / 58
        if t < b: break
        k = ss(b, b + 11, t); a = i * 2.4 + now * .34 + k * 5; r = 5.2 + (big * (.75 + .4 * hs(i)) - 5.2) * k; lat = (hs(i + 7) - .5) * 2.2
        S.add('horde', stand(c + [cs(a) * cs(lat) * r, sn(lat) * r * (.35 + .55 * k), sn(a) * cs(lat) * r], math.degrees(a), -lat * 30, i * 40, min(1, (t - b) / 3) * (.62 + .5 * hs(i + 21))), only=[f'b{int(hs(i + 77) * 5)}'])
def curse(S, n, p, yaw, t=0, turn={}, s=1): S.add(n, Tr(*p) @ R(0, 180 - yaw, 0) @ Sc(-s / 16, -s / 16, s / 16) @ Tr(0, -24, 0), turn)
def body(S, kind, p, yaw, age, run, hit=-1, odd=0, g=1):
    n = ('stoop', 'lank', 'isomer')[kind]; inn = ss; b = inn(0, 3, hit) * (1 - inn(3, 5, hit)) if 0 < hit < 9 else 0; go = inn(3, 5, hit) * (1 - inn(6.5, 11, hit)) if 0 < hit < 11 else 0; w = age * .62; s, c = sn(w), cs(w); br = sn(age * .13); L = 38 if kind == 1 else 42; gn = 8 + br * 5 + b * 14 + go * 30
    T = {'legR': (s * L * run, 0, 0), 'legL': (-s * L * run, 0, 0), 'shinR': (max(0, -c) * 46 * run, 0, 0), 'shinL': (max(0, c) * 46 * run, 0, 0), 'jaw': (-gn if kind == 1 else gn, 0, sn(age * .31 + odd) * 3)}
    if kind == 0: T.update(body=(br * 2 - b * 22 + go * 24, b * 18 - go * 22, s * 7 * run), head=(b * 12 - go * 14, 0, sn(age * .09 + odd) * 7), armL=(-s * 14 * run - 150 * b - 58 * go, 0, b * -12 + go * 16), foreL=(b * -30 + go * 6 + 6 * run, 0, 0), armR=(s * 34 * run - go * 20, 0, br * 4), foreR=(-10 * run + br * 6, 0, 0))
    elif kind == 1: T.update(body=(10 * run - b * 14 + go * 26, b * 26 - go * 34, s * 4 * run), neck=(0, 0, sn(age * .11 + odd) * 8 - go * 20), head=(0, 0, sn(age * .17 + odd) * 12), armR=(-s * 30 * run + (-128 * b - 66 * go), 0, 4 + b * 34), foreR=(-46 * b + 14 * go - 8, 0, 0), armL=(s * 30 * run + .2 * (-128 * b - 66 * go), 0, -4), foreL=(-8, 0, 0), arm3=(sn(age * .23 + odd) * 14, 0, br * 8), fore3=(sn(age * .37 + odd) * 18, 0, 0))
    else: T.update(body=(14 * run - b * 12 + go * 20, b * 30 - go * 44, s * 5 * run), head=(-go * 14, 0, br * 3), head2=(sn(age * .19 + odd) * 8, sn(age * .11 + odd) * 16, sn(age * .16) * 10), armR=(-s * 32 * run + 52 * b - 92 * go, 0, b * 26 - go * 6 + br * 2), foreR=(-62 * b + 14 * go - 16 * run, 0, 0), armL=(s * 32 * run, 0, -br * 2), foreL=(-16 * run, 0, 0), **{a + q: (sn(age * f + j) * m, 0, sn(age * .29 + j * 2) * 10 if a == 'mini' else 0) for a, f, m in (('mini', .41, 14), ('minif', .53, 20)) for q, j in (('R', 1), ('L', -1))})
    curse(S, n, p, yaw, 0, T, (1.25 if kind == 2 else 1) * g)
# ---- scenes: name, caption, ticks, draw(S, t) -> eye, at, fov
def s_souls(S, t):
    for k, x in ((0, -2.6), (2, .2), (1, 3.0)): run = 1 - ss(38, 44, t); body(S, k, (x, 0, 3.6 - min(t, 41) * .10), 180 + x * -4, t, run, t - 48 - k * 4 if t < 66 else t - 68 - k * 4, k * 3)
    return (-.6 + t * .012, 1.9, -5.4), (.2, 1.15, 0), 52
def s_blade(S, t):
    o, m = man(S, 'armblade', t); g = ss(1, 6, t) * (1 - ss(12, 18, t))
    if g > .03: R_, p, b = o['armR']; Q = np.eye(4); Q[:3, :3] = R_; Q[:3, 3] = p; B_ = np.eye(4); B_[:3, :3] = rig.Rx(-b); S.add('armblade', m @ Q @ Tr(0, 4.6, 0) @ B_ @ Tr(0, 4.4, 0) @ R(0, 62, 0) @ Sc(.7 + .3 * g, .15 + 1.25 * g, .5 + .6 * g))
    return (-3.6, 2.0, 4.6), (0, 1.1, 1.2), 50
def s_eat(S, t):
    o, m = man(S, 'consume', t - 6) if t > 6 else man(S, 'stance', 0); q = t - 6
    if q < 5: k = cl(q / 5); S.add('gaunt', Tr(0, 0, 4.4) @ R(0, 0, 0) @ Sc(-(1 - .8 * k) / 16, -(1 - .5 * k) / 16, (1 - .8 * k) / 16) @ Tr(0, -24, 0), {'torso': (24, 0, 8), 'armR': (-20, 0, 10), 'head': (20, 0, 20)})
    q -= 4
    if 0 < q < 24: u = ss(0, 11, q); a = np.array([0, 1.4, 4.4]) * (1 - u * u) + palm(o, m) * u * u + [0, sn(u * math.pi) * .5, 0]; R_, p, _ = o['head']; w = ss(12, 18, q); a = a * (1 - w) + (m @ np.array([*(p + R_ @ [0, -2, -4.8]), 1]))[:3] * w; S.add('relic', stand(a, q * 22, q * 9, 0, cl(q / 3) * (1 - .58 * u) * (1 - ss(20, 23.5, q))), only=['orb'])
    k = ss(12, 24, t); return (-3.6 + 1.6 * k, 1.9, 4.0 - .9 * k), (0, 1.35, 2.0 - 1.9 * k), 46 - 8 * k
def s_release(S, t):
    man(S, 'release', t, (0, 0, -1.4)); run = ss(8, 14, t) * (1 - ss(44, 50, t))
    for i, (n, x, tall) in enumerate((('bellows', 0, 2.9), ('gaunt', -2.6, 3.0), ('wretch', 2.6, 1.4))):
        z = 1.0 + max(0, t - 8 - i * 2) * .05; gate(S, (x, tall / 2, .8), 0, 0, tall, t, 24)
        if t > 8 + i * 2: g = cl((t - 8 - i * 2) / 4, .3); w = t * .6; A = {'bellows': {'legR': (sn(w) * 34 * run, 0, 0), 'legL': (-sn(w) * 34 * run, 0, 0), 'body': (0, 0, sn(w) * 6 * run), 'armR': (-sn(w) * 20 * run, 0, 6), 'armL': (sn(w) * 20 * run, 0, -6), 'mouthA': (8 + 20 * ss(52, 58, t), 0, 0), 'mouthB': (6 + 16 * ss(53, 59, t), 0, 0)}, 'gaunt': {'legR': (sn(w) * 36 * run, 0, 0), 'legL': (-sn(w) * 36 * run, 0, 0), 'armR': (-sn(w) * 24 * run, 0, 3), 'armL': (sn(w) * 24 * run, 0, -3), 'head': (0, 0, sn(t * .1) * 14)}, 'wretch': {'fr': (sn(w) * 42 * run, 0, 0), 'fl': (-sn(w) * 42 * run, 0, 0), 'br': (-sn(w) * 42 * run, 0, 0), 'bl': (sn(w) * 42 * run, 0, 0), 'jaw': (-14, 0, 0)}}[n]; curse(S, n, (x, 0, z), 0, 0, A, g)
    return (3.2, 2.3, 8.6), (0, 1.3, 1), 50
def s_swarm(S, t):
    man(S, 'scatter', t); curse(S, 'gaunt', (0, 0, 8), 180)
    for g in (-1, 1): gate(S, (g * 1.25, 2.0, -.4), 0, 0, 1.0, t, 16)
    for i in range(6):
        a = np.array([-1.25 if i % 2 == 0 else 1.25, 2.0, 0]); to = np.array([0, 1.4, 8]); q = t - 3 - i; L = 6
        if 0 < q < L:
            d = to - a; sd = np.array([-d[2], 0, d[0]]) / np.linalg.norm(d); h = hs(i * 37) * 2 * math.pi; al = lambda u: a + d * u + (sd * cs(h) + [0, .4 + .6 * sn(h), 0]) * np.linalg.norm(d) * .16 * 4 * u * (1 - u); u = q / L; v = al(min(1, u + .05)) - al(max(0, u - .05)); S.add('flyer', stand(al(u), *yp(v), sn(q * .8) * 20, .95), {'wingR': (0, 0, -sn(q * 2.6) * 42), 'wingL': (0, 0, sn(q * 2.6) * 42), 'jaw': (10 + 26 * u, 0, 0)})
    return (-6.4, 2.6, 1.6), (0, 1.4, 4.0), 56
def s_worm(S, t):
    man(S, 'sic', t); curse(S, 'gaunt', (0 , 0, 7 + 2.5 * ss(10, 16, t)), 180, 0, {'torso': (-30 * ss(10, 14, t), 0, 0)}); serpent(S, 0, (-1.5, 1.35, .2), -12, 11, 11, t - 5); return (-8.0, 2.6, 4.4), (0, 1.2, 4.9), 56
def s_ray(S, t):
    w = t * .16; y = 2.4 + sn(w - 1.4) * .06; z = t * .16 - 5; bank = sn(t * .05) * 14; U = {f'{a}{q}': (0, 0, j * sn(w - o) * m) for a, o, m in (('wing', 0, 20), ('wing2', .9, 24), ('wing3', 1.8, 28)) for q, j in (('R', 1), ('L', -1))}; U.update(tail=(sn(w - 1) * 5, sn(w * .6) * 6, 0), tail2=(sn(w - 1.8) * 8, sn(w * .6 - .8) * 10, 0), tail3=(sn(w - 2.6) * 10, sn(w * .6 - 1.6) * 14, 0))
    M = Tr(0, y, z) @ R(0, 180, 0) @ R(0, 0, bank); S.add('ray', M @ Sc(-1.35 / 16, -1.35 / 16, 1.35 / 16) @ Tr(0, -24, 0), U)
    v = dict(rig.sample(moves.MOVES['stance']['keys'], 0)); v.update(lp=0, ly=0, hy=0, ru=-9, RFf=9, LFf=9, RFs=3, LFs=-3, RFu=11, LFu=11, RHs=5, LHs=-5, RHu=11, LHu=11, RHf=7, LHf=7); S.man(v, M @ Tr(0, .12, 0) @ Sc(-1 / 16, -1 / 16, 1 / 16) @ Tr(0, -24, 0)); return (-4.2, y + 1.6, z + 5.2), (0, y + .4, z), 52
def s_dragon(S, t):
    man(S, 'command', t); hit = 12 + 14 / 1.3
    for i, (x, z) in enumerate(((-.9, 10.4), (1.2, 11.4))): k = ss(hit - 2 + i, hit + 12 + i, t); curse(S, 'gaunt', (x, 3.2 * sn(k * math.pi), z + 7 * k), 180, 0, {'torso': (-40 * k, 0, 30 * k)})
    serpent(S, 1, (0, 6.5, -3), 0, 5.0, 28, t - 12); k = ss(20, 40, t); return (-11.5, 3.8, 4 + 6 * k), (0, 2.8 + 1.8 * k, 6.2 + 7 * k), 64
def s_uzumaki(S, t):
    o, m = man(S, 'uzumaki', t); curse(S, 'bellows', (0, 0, 13 + 7 * ss(36, 42, t)), 180, 0, {'body': (-30 * ss(36, 40, t), 0, 0)})
    if t < 32: vortex(S, palm(o, m, 'R', 12), t, t)
    river(S, (0, 1.6, 1.6), 0, 1, 17, t - 32, 40, True); k = ss(28, 38, t); return (-7.4 - 4.6 * k, 2.8 + 1.2 * k, 5.0 + 3 * k), (0, 2.2 - .4 * k, .6 + 8.4 * k), 56
def s_repel(S, t):
    man(S, 'repel', t); curse(S, 'gaunt', (0, 0, 9 + 4 * ss(18, 24, t)), 180, 0, {'torso': (-40 * ss(17, 21, t), 0, 0)}); river(S, (0, 1.2, .9), 0, 0, 12, t - 14, 30, False); return (-9.0, 3.0, 4.6), (0, 1.2, 6), 58
# ---- Dagon
reach = lambda t: 24 * (1 - (1 - cl(t / 34)) ** 1.35); tallw = lambda t: 5.2 * cl(t / 7) * (1 - cl((t - 14) / 26) ** 1.6)
def cube(S, p, yaw, pitch, roll, w, h, d, foam=False):
    if w > .02 and h > .02: S.add('tide', stand(p, yaw, pitch, roll, 1) @ Sc(w, h, d), only=['foam' if foam else 'sea'])
def pool(S, p, size, t, life):
    k = (1 - (1 - cl(t / 5)) ** 2) * cl((life - t) / 5)
    if t > 0 and k > .02: S.add('tide', stand(np.array(p) + [0, .07, 0], 0, -90, round(t * .9) * 11.25, size / 1.7 * k), only=['pool'])
def fishy(S, a, to, t, life, seed, shark=False):
    if not 0 < t < life: return
    a, to = np.array(a, float), np.array(to, float); d = to - a; L = np.linalg.norm(d); sd = np.array([-d[2], 0, d[0]]); sd /= np.linalg.norm(sd) + 1e-9; h = hs(seed) * 2 * math.pi; al = lambda u: a + d * u + (sd * cs(h) + [0, .4 + .6 * sn(h), 0]) * L * .16 * 4 * u * (1 - u); u = t / life; v = al(min(1, u + .05)) - al(max(0, u - .05))
    S.add('shark' if shark else 'fish', stand(al(u), *yp(v), sn(t * .8 + seed) * 20, (1.6 if shark else 1.15) * min(1, .4 + t * .3)), {'jaw': (10 + 26 * u, 0, 0), 'tail': (0, sn(t * 1.9 + seed) * 30, 0), 'tail2': (0, sn(t * 1.9 + seed - .9) * 26, 0)})
def wavew(S, z0, t, life=42):
    fr, tl = reach(t), tallw(t) * cl((life - t) / 5)
    if t < 0 or tl < .05: return
    half = 5 + int(fr * .09)
    for r in range(6):
        for i in range(-half, half + 1):
            b = fr - r * .98
            if b < -.5: continue
            e = 1 - (abs(i) / (half + 1)) ** 3; ch = .86 + .14 * sn(i * 1.3 + t * .55 + r) + .08 * sn(i * 2.9 - t * .8); sh = .8 if r == 0 else 1. if r == 1 else .7 ** (r - 1); h = max(.12, round(tl * sh * e * ch * 8) / 8); z = z0 + b; n = math.ceil(h)
            for k in range(n):
                top = k == n - 1; pt = min(1, h - k)
                if r > 1 and k < n - 2 and r < 5 and abs(i) < half: continue
                cube(S, (-i, k + pt / 2, z), 0, 0, 0, 1, pt, 1)
            if r < 2:
                cube(S, (-i, h + .08, z + (.55 if r == 0 else .12)), 0, 0, 0, 1.02, .42 + .22 * hs(i * 7 + r), 1.02, True)
                if r == 0 and tl > 1.5: cube(S, (-i, h - .34 - .2 * hs(i + 31), z + 1.15), 0, 0, 0, .86, .5, .5, True)
            elif r == 5: cube(S, (-i, .05, z - .7), 0, 0, 0, 1, .10, .35 + .75 * hs(i * 5 + int(t / 4)), True)
    for i in range(22):
        a = (t * .07 + hs(i)) % 1; q = .16 + .22 * hs(i + 80); y = tl * .9 + 1.5 * a - 3.4 * a * a
        if y > 0: cube(S, (-(hs(i + 40) - .5) * 2 * half, y, z0 + fr + .6 + a * 1.8), i * 40, a * 200, 0, q, q, q, True)
def s_shoal(S, t):
    man(S, 'scatter', t); curse(S, 'gaunt', (0, 0, 9), 180); pool(S, (0, 0, 1.7), 2.6, t, 20)
    for i in range(7): fishy(S, (-(i % 3 - 1) * .6, .2, 1.7), (0, 1.4, 9), t - 3 - i, 6, i * 37 + 5, i == 6)
    return (-7.2, 2.6, 2.6), (0, 1.4, 4.8), 54
def s_jet(S, t):
    o, m = man(S, 'jet', t); q = t - 7; far = 7.4; curse(S, 'gaunt', (0, 0, 8.6 + .8 * ss(10, 20, t)), 180, 0, {'torso': (-24 * ss(9, 12, t) * (1 - ss(22, 26, t)), 0, 0)})
    if 0 < q < 14:
        a = np.array([0, 1.22, 1.0]); to = min(far, q * 4.5); fr = max(0, (q - 10) * 4.5); x = fr
        while x < to: w = .34 + .1 * sn(x * 2.1 - q * 2.4); cube(S, a + [0, 0, x], 0, 0, x * 24 - q * 30, w, w, .66); x += .62
        for i in range(9):
            r = (q * .21 + i * .37) % 1; g = i * 2.4; z = .3 * (1 - r) + .06
            if to > fr: cube(S, a + [cs(g) * r * 1.1, sn(g) * r * 1.1, to - r * 1.2], i * 33, 0, i * 50, z, z, z, True)
    return (-6.6, 2.4, 2.4), (0, 1.3, 4.6), 54
def s_shell(S, t):
    man(S, 'release', t); up, out = ss(0, 7, t), ss(45, 52, t)
    for r in range(5):
        rad = (1.45, 1.55, 1.45, 1.15, .62)[r] * (1 + out * .7); y = .25 + r * .52; sz = .58 * (1 - out); n = 5 if r == 4 else 9 if r == 3 else 12
        if y > up * 2.7: continue
        for i in range(n): a = i * 2 * math.pi / n + (1 if r % 2 == 0 else -1) * t * .085; w = sz * (.82 + .25 * sn(t * .4 + i * 1.7 + r)); cube(S, (cs(a) * rad, y + .06 * sn(t * .3 + i), sn(a) * rad), math.degrees(a), 0, 0, w * .45, w, w * 1.1, (i * 5 + r * 3) % 13 == 0)
    return (-3.6, 2.5, 4.2), (0, 1.25, 0), 50
def s_eel(S, t):
    man(S, 'sic', t); L = 9.; q = t - 5; k = ss(9, 13, q); curse(S, 'gaunt', (0, -1.2 * k * 0, 8.6), 180, 0, {'torso': (30 * k, 0, 0)}); life = math.ceil((L + 9.5) / 1.45)
    if q < 0: return (-9.0, 3.2, 3.4), (0, 1.8, 5.4), 56
    pt = lambda s: np.array([-.9 * sn(2.5 * math.pi * cl(s / L)), 4.4 * sn(math.pi * cl(s / L)) * (1 - .45 * cl(s / L)), 2.2 + s]); pool(S, pt(0), 3.4, q, life); pool(S, pt(L), 3.4, q - (int(L / 1.45) - 4), int(9.5 / 1.45) + 8)
    for i in range(17):
        a = q * 1.45 - (0 if i == 0 else -.12 + i * 1.5 * 6.0 / 16)
        if a < 0 or a > L: continue
        d = pt(a + .3) - pt(a - .3); S.add('eel', stand(pt(a), *yp(d), sn(a * .7) * 8, 1.5 * cl(.6 + min(a, L - a) * .6)), {'jaw': (8 + 34 * cl(1.3 - abs(a / L - .62) * 5), 0, 0)}, only=['head' if i == 0 else 'tail' if i == 16 else 'seg'])
    return (-9.0, 3.2, 3.4), (0, 1.8, 5.4), 56
def s_tow(S, t):
    man(S, 'haul', t); g, sh, go = ss(0, 5, t), ss(12, 20, t), ss(20, 24, t)
    for i, (x, z) in enumerate(((-2.6, 9), (1.8, 7.4), (.2, 10.4))): k = ss(4 + i, 17, t); j = ss(21, 25, t); curse(S, 'gaunt', (x * (1 - k * .75), 1.2 * j * (1 - ss(28, 34, t)), z + (1.9 + i * .4 - z) * k), 180, 0, {'torso': (24 * k * (1 - j), 0, 0)}, .8)
    for r in range(13):
        run = (r / 13 - t * .075) % 1 * 12.5 + 1.2
        if run > 1.6 + 12.5 * g * (1 - sh * .9): continue
        for i in range(-1 - int(run * .36), 2 + int(run * .36)): h = (.22 + .26 * sn(run * 1.1 + i * .8) * sn(run * .5) + .28 * (1 - run / 14)) * (1 - go); cube(S, (-i, h / 2, run), 0, 0, 0, 1, max(.1, h), 1, (r * 5 + i * 3) % 13 == 0) if go < 1 else None
    lu = ss(10, 19, t) * (1 - go)
    for i in range(16):
        if lu > .03: a = i * 2.4 + t * .4; y = i % 4 * .55; w = (1.35 - abs(y - .8) * .5) * (1.7 - .7 * lu); cube(S, (cs(a) * w, .35 + y, 1.9 + sn(a) * w), math.degrees(a), 0, 0, .8 * lu, .7 * lu, .8 * lu, i % 5 == 0)
    return (-7.6, 4.4, .8), (0, .9, 4.4), 56
def s_wave(S, t):
    man(S, 'tide', t); q = t - 12
    for i, (x, z) in enumerate(((-2.4, 9), (2.2, 10), (0, 12))): f = 1.6 + reach(max(0, q)); h = next((k for k in range(60) if 1.6 + reach(k) > z), 60); a = max(0, q - h); k = cl(a / 6); curse(S, 'gaunt', (x, 1.6 * k * cl((34 - q) / 6), z + (min(f, 25) - z - .6) * (k if q > h else 0)), 180, 0, {'torso': (-46 * k, 0, 30 * k)})
    wavew(S, 1.6, q); k = ss(14, 40, t); return (-12.5, 5.2, 3 + 9 * k), (0, 2.2, 6.5 + 9 * k), 60
BEACH = []
def beach(eye, r, u, f, w, S):
    if not BEACH:
        src = open(A + 'shaders/core/domain.fsh').read(); src = src[:src.index('void main() {')] + 'in vec2 q; uniform vec3 X, Y, Z, E; uniform float W; void main(){ vec3 d = normalize(Z + X * q.x * W * 1.77778 + Y * q.y * W); fragColor = vec4(d.y < 0. ? beachFloor(E + d * (E.y / -d.y), E, d) : beachSky(E, d), 1.); }'
        p = S.c.program(vertex_shader='#version 150\nin vec2 P; out vec2 q; out vec2 uv; void main(){q=P;uv=P;gl_Position=vec4(P,0,1);}', fragment_shader=src); n = np.random.default_rng(11).integers(0, 256, (256, 256), dtype=np.uint8); T = S.c.texture((256, 256), 4, np.dstack([n, np.roll(np.roll(n, -17, 0), -37, 1), n, np.full_like(n, 255)]).tobytes()); T.filter = (moderngl.LINEAR,) * 2; BEACH.extend([p, T, S.c.vertex_array(p, [(S.c.buffer(np.array([-1, -1, 3, -1, -1, 3], 'f4').tobytes()), '2f', 'P')])])
    p, T, v = BEACH; loc = lambda a: (-a[0], a[1], -a[2]); T.use(5); p['Sampler5'].value = 5; p['X'].value, p['Y'].value, p['Z'].value, p['E'].value, p['W'].value, p['Time'].value = loc(r), loc(u), loc(f), loc(eye), w, S.now / 20; S.c.disable(moderngl.DEPTH_TEST | moderngl.BLEND); v.render()
def s_beach(S, t):
    S.back = beach; S.now = t; man(S, 'command', t - 30) if t > 30 else man(S, 'stance', t % 20); foes = ((-2.4, 6.6), (2.6, 7.6), (.2, 9))
    for i, (x, z) in enumerate(foes): curse(S, 'gaunt', (x, 0, z), 180, 0, {'torso': (12 * sn(t * .9 + i * 2), 0, 14 * sn(t * .7 + i)), 'armR': (-60 + 40 * sn(t * .6 + i), 0, 10)})
    for i, (x, z) in enumerate(foes):
        for n in range(26):
            st = n * (9 / 2) - 4 if n < 14 else 38 + n - 14; sk = n % 6 == 5; a = hs(n * 3 + i * 50) * 6.283; r = 6.5 if sk else 4.5; fishy(S, (x + cs(a) * r, .8 + hs(n + i * 9) * 3, z + sn(a) * r), (x, 1.5, z), t - st, 8 if sk else 6, n * 11 + i, sk)
    k = t / 66; return (-5.4 + 2.2 * k, 3.0, -6.2), (0, 2.1, 5), 62
def surge(S, t, L=17, life=34):
    out = 1 - (1 - cl(t / 17)) ** 2; rad = 1.4 + (L - 1.6) * out; tl = 6.2 * cl(t / 4) * (1 - ss(16, life, t))
    if t < 0 or tl < .08: return
    for r in range(3):
        at = rad - r * .95
        if at < .6: continue
        n = max(6, math.ceil(2 * math.pi * at / 1.02))
        for i in range(n):
            a = i * 2 * math.pi / n; h = max(.12, round(tl * (1, .62, .3)[r] * (.8 + .2 * sn(a * 9 + t * .7) + .1 * sn(a * 23 - t)) * 8) / 8); w = math.ceil(h); y = math.degrees(a) + 90
            for k in range(w):
                if r and k < w - 2: continue
                q = min(1, h - k); cube(S, (cs(a) * at, k + q / 2, sn(a) * at), y, 0, 0, 1.03, q, 1)
            if r < 2: cube(S, (cs(a) * (at + .45), h + .1, sn(a) * (at + .45)), y, 0, 0, 1.03, .35 + .25 * hs(i * 3 + r), 1.05, True)
    for i in range(36): a = hs(i) * 6.283; u = (t * .05 + hs(i + 60)) % 1; z = .16 + .24 * hs(i + 90); at = rad + .4 + u * 1.4; cube(S, (cs(a) * at, tl + 1.8 * u - 4 * u * u, sn(a) * at), i * 40, u * 200, 0, z, z, z, True)
def dark(eye, r, u, f, w, S): S.f.clear(.004, .008, .02)
def s_open(S, t):
    v = rig.sample(moves.MOVES['reef']['keys'], min(t, 54)); m = MOB(0, 0, 0, 180); S.now = t
    if t < 30:
        S.back = dark; g = ss(3, 14, t); o = S.man(v, m, .10 + .75 * g, .8); c = (palm(o, m, 'R', 11) + palm(o, m, 'L', 11)) / 2 + [0, 0, .25]; k = ss(12, 28, t)
        for i in range(10): a = i * 2.4 + t * .5; w = .42 - .10 * k; z = .05 + .06 * k; cube(S, c + [cs(a) * w, (i % 5 - 2) * .10, sn(a) * w], math.degrees(a), 0, t * 14, z, z, z, i % 5 == 0)
        return (.25 * (1 - t / 30), 1.45, 4.4 - .9 * ss(0, 30, t)), (0, 1.3, 0), 34 - 6 * ss(0, 28, t)
    S.back = beach; S.man(v, m); q = t - 30; foes = ((-2.4, 6.6), (2.6, 7.6), (.2, 9))
    for i, (x, z) in enumerate(foes): curse(S, 'gaunt', (x, 0, z), 180, 0, {'torso': (6 * sn(t * .3 + i), 0, 0)})
    surge(S, q); k = ss(0, 26, q); return (-1.5 - 5.5 * k, 2.2 + 3.4 * k, -3.4 - 6.0 * k), (0, 1.8 + .6 * k, 3.5), 68 - 4 * k
# ---- Ten Shadows
def dusk(S, p, size, t, life):
    k = (1 - (1 - cl(t / 5)) ** 2) * cl((life - t) / 5)
    if t > 0 and k > .02: S.add('shade', stand(np.array(p) + [0, .05, 0], 0, -90, round(t * .9) * 11.25, size / 1.7 * k), only=['pool'])
def foot(p, yaw, s): return Tr(*p) @ R(0, 180 - yaw, 0) @ Sc(-s / 16, -s / 16, s / 16) @ Tr(0, -24, 0)
def gait(w, much, knee, gal):
    ph = (0, .5, math.pi + .4, math.pi + .9) if gal else (0, math.pi, math.pi, 0); T = {}
    for i, n in enumerate(('fr', 'fl', 'br', 'bl')): T[n] = (sn(w + ph[i]) * much, 0, 0); T[n + '2'] = (max(0, (1 if i < 2 else -1) * cs(w + ph[i])) * (knee if i < 2 else -knee), 0, 0)
    return T
def hunter(S, n, p, yaw, age, run, q=-9, s=1.12, up=1):
    b = ss(0, 2.5, q) * (1 - ss(2.5, 4.5, q)) if q < 9 else 0; g = ss(2.5, 4.5, q) * (1 - ss(6, 11, q)) if q < 11 else 0; w = age * .75; T = gait(w, 50 * run, 44 * run, True); br = sn(age * .12)
    for k in ('fr', 'fl'): T[k] = (T[k][0] + b * 24 - g * 30, 0, 0)
    for k in ('br', 'bl'): T[k] = (T[k][0] - b * 18 + g * 20, 0, 0)
    T.update(body=(sn(w + .6) * 8 * run - b * 6 + g * 12, 0, 0), neck=(-b * 16 + g * 22 - sn(w + .6) * 6 * run, 0, 0), head=(-g * 12, 0, sn(age * .07) * 4 + g * 10), jaw=(3 + br * 3 + b * 34 + g * 6 + run * 5, 0, 0), tail=(br * 3 - run * 10, sn(age * .23) * 14, 0), tail2=(0, sn(age * .23 - .9) * 18, 0)); S.add(n, foot((p[0], p[1] - 2.4 * (1 - up) + .1 * abs(sn(w)) * run, p[2]), yaw, s), T)
LANDS, ENDS = (0, 13, 18, 17, 24), (0, 26, 34, 32, 40)
def click(q): u = cl((q - 1) / 7); return 1 + .07 * math.exp(-(q - 8) * .5) * cs((q - 8) * 1.4) if u >= 1 else u ** 3 * 1.07
def general(S, p, yaw, age, run=0, act=0, t=0, wheel=0, wq=99, up=1):
    L, E = LANDS[act], ENDS[act]; b = ss(0, L - 5, t) * (1 - ss(L - 4, L, t)) if act else 0; g = ss(L - 4, L, t) * (1 - ss(L + 5, E, t)) if act else 0; w = age * .28; s, c = sn(w), cs(w); br = sn(age * .07); rise = 1 - ss(22, 46, age); T = {'legR': [s * 32 * run, 0, 0], 'legL': [-s * 32 * run, 0, 0], 'shinR': [max(0, -c) * 38 * run, 0, 0], 'shinL': [max(0, c) * 38 * run, 0, 0]}
    tr = 0; le = 6 * run + br
    if act == 1: tr = -46 * b + 58 * g; le += 8 * g
    elif act == 2: le += -16 * b + 34 * g
    elif act == 3: le += -10 * b + 40 * g; tr = 24 * b - 26 * g
    T['body'] = [le + 24 * rise, tr, s * 3 * run]; T['head'] = [-le * .5 + 26 * rise, -tr * .7, br * 1.5]; idle = 1 - max(b, g); R_, L_, fR, fL = [0, 0, 0], [0, 0, 0], [0, 0, 0], [0, 0, 0]
    if act == 1: R_ = [-62 * b - 84 * g, -30 * b + 24 * g, 78 * b - 26 * g]; fR[0] = -40 * b + 10 * g
    elif act == 2: R_ = [-186 * b - 58 * g, 0, 8 * b]; fR[0] = -36 * b + 12 * g; L_[0] = -30 * b + 20 * g
    elif act == 3: L_ = [-172 * b - 44 * g, 0, -10 * b]; fL[0] = -50 * b + 14 * g; R_ = [30 * g, 0, 20 * g]
    R_[0] += -s * 22 * run * idle; R_[2] += 4 * idle; L_[0] += s * 22 * run * idle; L_[2] -= 4 * idle; fR[0] -= 10 * run * idle; fL[0] -= 18 * run * idle; st = 0 if wheel == 0 else wheel - 1 + (click(wq) if wq >= 0 else 0); pop = 1 + .22 * sn(cl(wq / 14) * math.pi) if 0 <= wq < 14 else 1
    T.update(armR=R_, armL=L_, foreR=fR, foreL=fL, wheel=[0, 0, st * 45]); S.add('general', Tr(p[0], p[1] - 6.4 * (1 - up) - .1 * abs(c) * run, p[2]) @ R(0, 180 - yaw, 0) @ Sc(-1.45 / 16, -1.45 / 16, 1.45 / 16) @ Tr(0, -24, 0), T, scale={'wheel': pop})
def bolt(S, a, z, seed, n, th):
    a, z = np.array(a, float), np.array(z, float); wd = np.linalg.norm(z - a) * .13; l = a
    for i in range(1, n + 1):
        x = a + (z - a) * i / n
        if i < n: x = x + [(hs(seed + i * 3) - .5) * 2 * wd, (hs(seed + i * 5) - .5) * wd, (hs(seed + i * 7) - .5) * 2 * wd]
        d = x - l; S.add('shade', stand((l + x) / 2, *yp(d), 0, 1) @ Sc(th, th, np.linalg.norm(d) * 1.06), only=['spark']); l = x
def bolts(S, p, t, hi=9, r=3.2, life=12):
    if not 0 <= t < life: return
    f = 1 - ss(3, life, t); q = int(t / 2) * 31 + 5; p = np.array(p, float)
    for i in range(3): bolt(S, p + [(hs(q + i) - .5) * 3, hi, (hs(q + i + 9) - .5) * 3], p + [(hs(q + i + 4) - .5) * 1.2, 0, (hs(q + i + 5) - .5) * 1.2], q + i * 17, 7, (1.5 if i == 0 else .8) * f)
    for i in range(7): w = i * .9 + hs(q + i) * .7; k = r * (.5 + .5 * hs(q + i + 20)) * min(1, t / 3); bolt(S, p + [0, .25, 0], p + [cs(w) * k, .15 + .5 * hs(q + i + 30), sn(w) * k], q + i * 13, 4, .55 * f)
def owlat(t, far, dr):
    if t < 10: u = t / 10; return -2 + 2.5 * u * u, -1.5 + 7.5 * (1 - (1 - u) ** 2)
    if t < 18: e = ((t - 10) / 8) ** 2; return .5 + (far - .5) * e, 6 + (1.2 + dr - 6) * e
    u = t - 18; return far + u * .85, 1.2 + dr + .055 * u * u
def owl(S, p, yaw, far, dr, t, life=38):
    if not 0 < t < life: return
    f = fw(yaw); a, q, o = owlat(t, far, dr), owlat(t + .4, far, dr), owlat(max(0, t - .4), far, dr); pi = -math.degrees(math.atan2(q[1] - o[1], max(.01, q[0] - o[0]))); dv = ss(10, 14, t) * (1 - ss(17, 20, t)); fl = (1 - dv) * sn(t * .85); at = np.array(p, float) + f * a[0] + [0, a[1] + .8, 0]; T = {'tail': (-fl * 12 + dv * 10, 0, 0), 'head': (cl(-pi * .4, -30, 30), 0, 0)}
    for i, s in ((-1, 'R'), (1, 'L')): T['wing' + s] = (0, -i * dv * 44, i * (fl * 46 - dv * 24)); T['wing2' + s] = (0, -i * dv * 30, i * ((1 - dv) * sn(t * .85 - .9) * 40 + dv * 14)); T['claw' + s] = (60 - 96 * ss(14, 18, t) * (1 - ss(19, 23, t)), 0, 0)
    S.add('owl', stand(at, yaw, cl(pi, -70, 75), 0, 1.75 * cl(t / 4) * (1 - ss(life - 7, life, t))), T)
    if 9 < t < 24:
        for i in range(4): n = int(t); bolt(S, at, at + [(hs(i + n * 7) - .5) * 3.4, (hs(i + n * 11) - .5) * 1.6, (hs(i + n * 13) - .5) * 3.4], i + n * 5, 3, .45)
def snake(S, at, yaw, t, L=9.5):
    if t < 0: return
    f = fw(yaw); sd = np.array([-f[2], 0, f[0]]); at = np.array(at, float); life = math.ceil((L + 8.5) / 1.0); pt = lambda s: at + f * s * .62 + [0, 6.2 * sn(math.pi * cl(s / L)) - .4 * cl(s / L), 0] + sd * .7 * sn(2 * math.pi * cl(s / L)); dusk(S, at, 4.2, t, life); dusk(S, pt(L), 4.2, t - (int(L) - 4), 16)
    for i in range(17):
        a = t - (0 if i == 0 else -.12 + i * 1.75 * 5.4 / 16)
        if 0 <= a <= L: d = pt(a + .3) - pt(a - .3); S.add('snake', stand(pt(a), *yp(d), sn(a * .7) * 8, 1.75 * cl(.6 + min(a, L - a) * .6)), {'jaw': (8 + 34 * cl(1.3 - abs(a / L - .4) * 5), 0, 0)}, only=['head' if i == 0 else 'tail' if i == 16 else 'seg'])
def hitg(S, p, k, lift=2): curse(S, 'gaunt', (p[0], p[1] + lift * sn(k * math.pi), p[2]), 180, 0, {'torso': (-40 * k, 0, 24 * k)})
def s_dogs(S, t):
    man(S, 'signdog', t); r = ss(18, 24, t) * (1 - ss(38, 44, t)); z = 2 + 4.0 * ss(18, 42, t)
    for n, x, o in (('houndw', -1.3, 6), ('houndk', 1.3, 8)): dusk(S, (x, 0, 2), 2.4, t, 30); (t > o) and hunter(S, n, (x * (1 - .35 * ss(20, 42, t)), 0, z), 0, t + o, r, (t - 46 - o) % 17, up=1 - (1 - cl((t - o) / 10)) ** 2)
    curse(S, 'gaunt', (0, 0, 8.4), 180, 0, {'torso': (10 * sn(t * .8) * ss(46, 50, t), 0, 10 * sn(t * .6) * ss(46, 50, t))}); return (-5.2, 2.2, 6.6 - .02 * t), (0, 1.0, 3.6), 54
def s_nue(S, t): man(S, 'signbird', t); hitg(S, (0, 0, 9), 0); dusk(S, (0, 0, -1.8), 3.2, t, 24); owl(S, (0, 0, 0), 0, 9, 0, t); bolts(S, (0, 0, 9), t - 18); return (-9.4, 3.2, 3.0), (0, 2.6, 4.6), 58
def s_toad(S, t):
    man(S, 'signlow', t); a = np.array([-1.8, 0, .6]); k = ss(14, 21, t); g = np.array([0, 0, 10 - 7.8 * k]); curse(S, 'gaunt', g + [0, .4 * sn(k * math.pi), 0], 180, 0, {'torso': (30 * sn(k * math.pi), 0, 0)}); dusk(S, a, 2.8, t, 40); up = 1 - (1 - cl(t / 6)) ** 2; go = ss(31, 40, t); op = ss(7, 10, t) * (1 - ss(21, 24, t)); out = ss(9, 13, t) * (1 - ss(14, 21, t)); to = np.array([0, 1.35, 10.]); d = to - a - [0, .9, 0]; yw = yp(d)[0]
    S.add('toad', foot(a - [0, 2.2 * (1 - up) + 2.2 * go, 0], yw, 1.25) @ Tr(0, 16, 2), {'body': (-10 * op, 0, 0), 'head': (-22 * op, 0, 0), 'jaw': (40 * op, 0, 0)}, only=['body'])
    if out > .02:
        m = a + fw(yw) + [0, 1, 0]; v = (to - m) * out; L = np.linalg.norm(v); n = max(1, math.ceil(L / 1.2))
        for i in range(n): S.add('toad', stand(m + v * i / n, *yp(v), 0, 1.2) @ Sc(1, 1, L / n / 1.2 * 1.04), only=['tongue'])
        S.add('toad', stand(m + v, *yp(v), 0, 1.3), only=['tip'])
    return (-7.6, 2.8, 2.6), (0, 1.0, 4.6), 56
def s_serp(S, t): man(S, 'signlow', t); k = ss(11, 20, t); hitg(S, (0, 0, 7), k, 4.4); snake(S, (0, 0, 4.8), 0, t - 9); return (-9.0, 3.4, 2.8), (0, 2.9, 5), 58
def s_rabbit(S, t):
    if t < 5: man(S, 'release', t)
    dusk(S, (0, 0, 0), 3.6, t, 20)
    for i in range(62):
        q = t - hs(i) * 12
        if q < 0: continue
        f = .13 + .11 * hs(i + 30); pc = .55 + .2 * hs(i + 11); h = abs(sn(q * pc * .8 + i)); a = i * 2.39996 + .5 * hs(i + 70) + q * .035 * (hs(i + 90) - .5); r = .4 + q * f; dr = cs(q * pc * .8 + i); sg = 1 if sn(q * pc * .8 + i) >= 0 else -1; up = cl(q / 4)
        S.add('rabbit', Tr(cs(a) * r, h * (.42 + .35 * hs(i + 44)) - .9 * (1 - up), sn(a) * r) @ R(0, 180 - math.degrees(a) + 90, 0) @ R(sg * dr * 20, 0, 0) @ Sc(-(.85 + .35 * hs(i + 21)) / 16, -(.85 + .35 * hs(i + 21)) / 16, (.85 + .35 * hs(i + 21)) / 16) @ Tr(0, -24, 0), {'hind': (h * 50, 0, 0), 'fore': (-h * 44, 0, 0)}, tint=(.3, .33, .42) if i % 9 == 0 else (1, 1, 1))
    for x, z in ((-3, 4), (3.2, 3.4)): curse(S, 'gaunt', (x * (1 + .012 * t), 0, z * (1 + .012 * t)), 200, 0, {'torso': (8 * sn(t * .5 + x), 0, 14 * sn(t * .4 + x))})
    return (-5.4, 4.0, -6.0), (0, .6, .8), 56
def s_eleph(S, t):
    man(S, 'signbird', min(t, 27)); q = t - 10; c = np.array([0, 0, 8.]); k = ss(19, 34, t); hitg(S, (-3.0 - k, 0, 9.4 + 1.6 * k), k, 1.6); hitg(S, (2.0 + k, 0, 13 + 3 * ss(34, 46, t)), ss(34, 46, t) * .6, .5); w = (1 - (1 - cl(t / 5)) ** 2) * cl((24 - t) / 5)
    if w > .02: S.add('shade', stand(c + [0, 11, 0], 0, 90, 0, 7 / 1.7 * w), only=['pool'])
    if q > 0:
        fa = cl(q / 9); h = 0 if q < 9 else sn(cl((q - 9) / 6) * math.pi); go = ss(46, 58, q); re = ss(14, 19, q) * (1 - ss(34, 40, q)); T = {}
        for n in ('fr', 'fl', 'br', 'bl'): z = n[0] == 'f'; T[n] = ((1 - fa) * (-34 if z else 30) + h * (-16 if z else 16), 0, 0); T[n + '2'] = ((1 - fa) * (26 if z else -24) + h * (30 if z else -30), 0, 0)
        sk = sn(q * 1.9) * 4 * re; T.update(neck=(h * 14 - re * 16, 0, 0), head=(h * 10 - re * 14, 0, 0), trunk=(-64 * re + 20 * h + sn(q * .14) * 6, 0, sk), trunk2=(-20 * re, 0, sk), trunk3=(24 * re, 0, 0), earR=(0, (1 - fa) * 60 + 18 * sn(q * .35) + re * 26, 0), earL=(0, -((1 - fa) * 60 + 18 * sn(q * .35) + re * 26), 0), tail=(0, sn(q * .3) * 18, 0)); S.add('elephant', foot(c + [0, 10.5 * (1 - fa * fa) - 6 * go * go, 0], 0, 2.05) @ Tr(0, 24, 0) @ Sc(1 + .1 * h, 1 - .12 * h, 1 + .1 * h) @ Tr(0, -24, 0), T)
        for i in range(60):
            u = (i / 60 + q * .075) % 1; bn = q - u / .075
            if 20 <= bn <= 36: cube(S, c + [-(hs(i) - .5) * 2 * u * 3.2, max(.15, 4.4 + 1.6 * u - 6.4 * u * u + (hs(i + 40) - .5) * .8), 5.4 + 9.5 * u], i * 30, u * 70, i * 20, *([.34 + .42 * u] * 3), i % 5 == 0)
    return (-15.0, 5.4, 6.0), (0, 3.4, 9.4), 60
def s_deer(S, t):
    man(S, 'release', min(t, 27)); a = np.array([1.8, 0, .4]); dusk(S, a, 3, t, 34); up = 1 - (1 - cl(t / 9)) ** 2; b = ss(10, 18, t); S.add('deer', foot(a - [0, 3 * (1 - up), 0], 0, 1.35), {'neck': (b * 26 + sn(t * .08) * 3, sn(t * .05) * 10, 0), 'head': (b * 8, 0, 0), 'fr': (-16 * b * max(0, sn(t * .1)), 0, 0), 'fr2': (26 * b * max(0, sn(t * .1)), 0, 0)})
    for i in range(34):
        u = (i * .137 + t * .016) % 1; r = .8 + 4.8 * hs(i); w = i * 2.4 + t * .02; z = .13 * sn(u * math.pi) * b; cube(S, a + [cs(w) * r, .1 + u * 2.6, sn(w) * r], t * 6 + i * 40, 0, 0, z, z, z, True)
    return (-3.0, 2.2, 6.0), (.8, 1.4, 0), 50
def s_ox(S, t):
    man(S, 'signdog', t); x = min(34, 0 if t < 10 else .75 * (t - 10) + .03 * (t - 10) ** 2); h = next(q / 4 for q in range(40, 200) if .75 * (q / 4 - 10) + .03 * (q / 4 - 10) ** 2 > 10); k = ss(h, h + 10, t); hitg(S, (.4, 0, 13.4 + 10 * k), k, 3); dusk(S, (0, 0, 2), 4, t, 28); up = 1 - (1 - cl(t / 6)) ** 2; pw = ss(5, 7, t) * (1 - ss(9, 11, t)); r = ss(10, 13, t); w = x * .85; T = gait(w, 50 * r, 56 * r, True); T['fr'] = (T['fr'][0] - pw * 40 * sn(t * 2.4), 0, 0); T.update(body=(r * sn(w + .7) * 7 + pw * 4, 0, 0), neck=(pw * 16 + r * 26, 0, 0), head=(pw * 14 + r * 4, 0, 0), tail=(r * 44, sn(t * .5) * 16, 0)); S.add('ox', foot((0, -2.8 * (1 - up) + r * .16 * abs(sn(w)), 2 + x), 0, 1.25), T); c = min(16, x * .8); return (-7.4, 2.6, 5.0 + c), (0, 1.2, 4 + c), 56
def s_total(S, t):
    man(S, 'signdog', t); r = ss(18, 23, t) * (1 - ss(33, 38, t)); dusk(S, (0, 0, 2), 3.8, t, 30); (t > 6) and hunter(S, 'totality', (0, 0, 2 + 3.4 * ss(18, 37, t)), 0, t, r, (t - 38) % 17 if t > 38 else -9, 1.18, 1 - (1 - cl((t - 6) / 10)) ** 2); curse(S, 'bellows', (0, 0, 9.0), 180); return (-5.4, 2.4, 6.4), (0, 1.2, 4.4), 56
def s_tiger(S, t):
    man(S, 'signlow', t); r = ss(18, 23, t) * (1 - ss(33, 38, t)); dusk(S, (0, 0, 2), 3.8, t, 30); (t > 6) and hunter(S, 'tiger', (0, 0, 2 + 3.8 * ss(18, 37, t)), 0, t, r, (t - 38) % 19 if t > 38 else -9, 1.08, 1 - (1 - cl((t - 6) / 10)) ** 2); curse(S, 'gaunt', (0, 0, 8.2), 180, 0, {'torso': (12 * sn(t) * ss(40, 44, t), 0, 0)}); return (-4.8, 1.9, 6.4), (0, 1.0, 4.4), 54
def night(eye, r, u, f, w, S): S.f.clear(.10, .12, .19)
def s_ritual(S, t):
    S.sky = (.10, .12, .19); man(S, 'treasure', min(t, 84)); at = (0, 0, -4.2); dusk(S, at, 11, t - 16, 92); q = t - 48
    if q > 0: u = cl(q / 44); u = u * u * (3 - 2 * u); general(S, at, 0, q, 0, wheel=1 if q > 58 else 0, wq=q - 58, up=u)
    k = ss(30, 80, t); return (-2.6 - 1.2 * k, 1.5 + .3 * k, 4.6 + 6.0 * k), (0, 1.3 + 2.7 * k, -1.2 - 1.8 * k), 50
def s_general(S, t):
    S.sky = (.10, .12, .19); a, q = (0, 0) if t < 14 else (1, t - 14) if t < 40 else (2, t - 40) if t < 74 else (3, t - 74) if t < 106 else (0, 0); w = 1 if t > 52 else 0; w = 2 if t > 104 else w; wq = t - 104 if t > 104 else t - 52; general(S, (0, 0, 1.6 * ss(0, 14, t) - 1.6), 0, 60 + t, 1 - ss(10, 15, t) if t < 15 else 0, a, q, w, wq)
    for i, (x, z, h) in enumerate(((-2.2, 4.0, 27), (.2, 4.6, 58), (2.4, 4.0, 91))): k = ss(h, h + 11, t); curse(S, 'gaunt', (x * (1 + k), (2.6 * sn(k * math.pi)), z + 5 * k), 180, 0, {'torso': (-46 * k, 0, 34 * k)})
    return (-7.4 + .014 * t, 2.6, 7.4), (0, 2.9, .8), 58
def garden(eye, r, u, f, w, S):
    if not hasattr(S, 'gp'):
        src = open(A + 'shaders/core/domain.fsh').read(); src = src[:src.index('void main() {')] + 'in vec2 q; uniform vec3 X, Y, Z, E; uniform float W; void main(){ vec3 d = normalize(Z + X * q.x * W * 1.77778 + Y * q.y * W); fragColor = vec4(d.y < 0. ? gardenFloor(E + d * (E.y / -d.y), E, d) : gardenSky(E, d), 1.); }'
        p = S.c.program(vertex_shader='#version 150\nin vec2 P; out vec2 q; out vec2 uv; void main(){q=P;uv=P;gl_Position=vec4(P,0,1);}', fragment_shader=src); n = np.random.default_rng(11).integers(0, 256, (256, 256), dtype=np.uint8); T = S.c.texture((256, 256), 4, np.dstack([n, np.roll(np.roll(n, -17, 0), -37, 1), n, np.full_like(n, 255)]).tobytes()); T.filter = (moderngl.LINEAR,) * 2; S.gp = p, T, S.c.vertex_array(p, [(S.c.buffer(np.array([-1, -1, 3, -1, -1, 3], 'f4').tobytes()), '2f', 'P')])
    p, T, v = S.gp; loc = lambda a: (-a[0], a[1], -a[2]); T.use(5); p['Sampler5'].value = 5; p['X'].value, p['Y'].value, p['Z'].value, p['E'].value, p['W'].value, p['Time'].value = loc(r), loc(u), loc(f), loc(eye), w, S.now / 20; S.c.disable(moderngl.DEPTH_TEST | moderngl.BLEND); v.render()
def spikes(S, p, t, life=18):
    if not 0 < t < life: return
    up = cl(t / 3) * (1 - ss(9, life, t))
    for i in range(9):
        w = i * 2.4; r = 0 if i == 0 else .35 + .75 * hs(i + 3); h = (3.0 if i == 0 else 1.2 + 1.5 * hs(i + 12)) * up; le = 0 if i == 0 else 16 + 12 * hs(i)
        for j in range(4): y = h * (j + .5) / 4; o = r + y * math.tan(math.radians(le)) * .5; S.add('shade', stand((p[0] + cs(w) * o, y, p[2] + sn(w) * o), math.degrees(w) + 90, 0, 0, 1.6 * (1 - j * .23)) @ Sc(1, max(.01, h), 1), only=['drop'], tint=(.62, .69, .94) if j == 3 else (.33, .38, .54))
def s_garden(S, t):
    S.now = t; foes = ((-2.6, 6.4), (2.8, 7.4), (.2, 9.4))
    if t < 30: v = rig.sample(moves.MOVES['garden']['keys'], t); S.back = dark; S.man(v, MOB(0, 0, 0, 180), .10 + .75 * ss(3, 14, t), .8); return (.25 * (1 - t / 30), 1.45, 4.4 - .9 * ss(0, 30, t)), (0, 1.3, 0), 34 - 6 * ss(0, 28, t)
    S.back = garden; man(S, 'garden', min(t, 55)); q = t - 30
    for i, (x, z) in enumerate(foes): k = max(sn(cl((q - b) / 12) * math.pi) for b in (30, 58, 86)); curse(S, 'gaunt', (x, 1.6 * k, z), 180, 0, {'torso': (-20 * k, 0, 10 * sn(t * .5 + i))})
    n = sum(map(len, S.jobs.values())); surge(S, q)
    if 'tide' in S.jobs: a = np.array(S.jobs['tide'], 'f4').reshape(-1, 12); a[:, 8:11] = (.13, .16, .26); S.jobs['tide'] = a.ravel().tolist()
    for i, (x, z) in enumerate(foes):
        for b in (30, 58, 86, 100): spikes(S, (x, 0, z), q - b)
        snake(S, (x, 0, z - 2.2), 0, q - 26) if i == 1 else None
        if i != 1: owl(S, (x, 0, z - 6), 0, 6, 0, q - 40); bolts(S, (x, 0, z), q - 58, 9, 2, 10)
    k = ss(0, 40, q); return (-1.5 - 5.5 * k, 2.2 + 1.8 * k, -3.4 - 4.4 * k), (0, 2.0 + .8 * k, 4.5), 66
SC = [('MAHITO  Stored Souls and Soul Isomer', 92, s_souls), ('MAHITO  Arm Blade', 24, s_blade), ('MAHITO  Body Repel', 48, s_repel), ('GETO  Absorb Curse', 44, s_eat), ('GETO  Release Curses', 66, s_release), ('GETO  Curse Swarm', 24, s_swarm), ('GETO  Devouring Worm', 30, s_worm), ('GETO  Flying Ray', 60, s_ray), ('GETO  Rainbow Dragon', 58, s_dragon), ('GETO  Maximum: Uzumaki', 74, s_uzumaki), ('DAGON  Shikigami Shoal', 24, s_shoal), ('DAGON  Water Jet', 28, s_jet), ('DAGON  Water Shell', 54, s_shell), ('DAGON  Giant Eel', 32, s_eel), ('DAGON  Undertow', 36, s_tow), ('DAGON  Disaster Tides', 54, s_wave), ('DAGON  Horizon of the Captivating Skandha', 66, s_beach), ('DAGON  Horizon of the Captivating Skandha', 72, s_open), ('TEN SHADOWS  Divine Dogs', 72, s_dogs), ('TEN SHADOWS  Nue', 36, s_nue), ('TEN SHADOWS  Toad', 38, s_toad), ('TEN SHADOWS  Great Serpent', 36, s_serp), ('TEN SHADOWS  Rabbit Escape', 48, s_rabbit), ('TEN SHADOWS  Max Elephant', 64, s_eleph), ('TEN SHADOWS  Round Deer', 60, s_deer), ('TEN SHADOWS  Piercing Ox', 40, s_ox), ('TEN SHADOWS  Divine Dog: Totality', 58, s_total), ('TEN SHADOWS  Tiger Funeral', 58, s_tiger), ('TEN SHADOWS  With this treasure, I summon...', 124, s_ritual), ('TEN SHADOWS  Divine General Mahoraga', 124, s_general), ('TEN SHADOWS  Chimera Shadow Garden', 140, s_garden)]
F = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 24)
def frame(S, sc, t):
    S.back = None; a = sc[2](S, t); im = S.shot(*a, floor=not S.back); d = ImageDraw.Draw(im); d.text((28, S.h - 52), sc[0], font=F, fill='white', stroke_width=3, stroke_fill=(20, 18, 28)); return im
if __name__ == '__main__':
    S = Stage(1280, 720)
    if sys.argv[1] == 'sheet':
        fr = {0: (20, 53, 72), 1: (5, 9), 2: (10, 24), 3: (4, 18, 28), 4: (12, 60), 5: (8,), 6: (12, 17), 7: (30,), 8: (22, 30, 42), 9: (16, 29, 40, 56), 10: (8,), 11: (12,), 12: (20,), 13: (10, 15), 14: (8, 19), 15: (16, 24, 32), 16: (26, 50), 17: (6, 18, 28, 33, 38, 44, 52, 66), 18: (14, 32, 52), 19: (8, 15, 20), 20: (13, 18), 21: (14, 20), 22: (22,), 23: (17, 32, 38), 24: (40,), 25: (9, 24), 26: (30, 42), 27: (43,), 28: (30, 70, 118), 29: (24, 28, 56, 60, 88, 112), 30: (38, 62, 90)}; only = [int(q) for q in sys.argv[3].split(',')] if len(sys.argv) > 3 else list(fr); fr = {k: fr[k] for k in only}; c = [frame(S, SC[i], t).resize((640, 360), Image.LANCZOS) for i, q in fr.items() for t in q]; w = 4; o = Image.new('RGB', (640 * w, 360 * math.ceil(len(c) / w)))
        for i, a in enumerate(c): o.paste(a, (i % w * 640, i // w * 360))
        o.save(sys.argv[2], quality=90)
    else:
        for i, sc in enumerate(SC):
            if len(sys.argv) > 3 and str(i) not in sys.argv[3].split(','): continue
            slow = 1.0 if i in (0, 4, 7) else .7; n = int(sc[1] / 20 / slow * 30); p = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '1280x720', '-r', '30', '-i', '-', '-c:v', 'libx264', '-crf', '17', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', f'/tmp/seg{i}.mp4'], stdin=subprocess.PIPE)
            for f in range(n): p.stdin.write(frame(S, sc, f / 30 * 20 * slow).tobytes())
            p.stdin.close(); p.wait()
        open('/tmp/segs.txt', 'w').write(''.join(f"file '/tmp/seg{i}.mp4'\n" for i in (map(int, sys.argv[3].split(',')) if len(sys.argv) > 3 else range(len(SC))))); subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', '/tmp/segs.txt', '-c', 'copy', '-movflags', '+faststart', sys.argv[2]], check=True)
