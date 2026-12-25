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
SC = [('MAHITO  Stored Souls and Soul Isomer', 92, s_souls), ('MAHITO  Arm Blade', 24, s_blade), ('MAHITO  Body Repel', 48, s_repel), ('GETO  Absorb Curse', 44, s_eat), ('GETO  Release Curses', 66, s_release), ('GETO  Curse Swarm', 24, s_swarm), ('GETO  Devouring Worm', 30, s_worm), ('GETO  Flying Ray', 60, s_ray), ('GETO  Rainbow Dragon', 58, s_dragon), ('GETO  Maximum: Uzumaki', 74, s_uzumaki)]
F = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 24)
def frame(S, sc, t): im = S.shot(*sc[2](S, t)); d = ImageDraw.Draw(im); d.text((28, S.h - 52), sc[0], font=F, fill='white', stroke_width=3, stroke_fill=(20, 18, 28)); return im
if __name__ == '__main__':
    S = Stage(1280, 720)
    if sys.argv[1] == 'sheet':
        fr = {0: (20, 53, 72), 1: (5, 9), 2: (10, 24), 3: (4, 18, 28), 4: (12, 60), 5: (8,), 6: (12, 17), 7: (30,), 8: (22, 30, 42), 9: (16, 29, 40, 56)}; c = [frame(S, SC[i], t).resize((640, 360), Image.LANCZOS) for i, q in fr.items() for t in q]; w = 4; o = Image.new('RGB', (640 * w, 360 * math.ceil(len(c) / w)))
        for i, a in enumerate(c): o.paste(a, (i % w * 640, i // w * 360))
        o.save(sys.argv[2], quality=90)
    else:
        for i, sc in enumerate(SC):
            if len(sys.argv) > 3 and str(i) not in sys.argv[3].split(','): continue
            slow = 1.0 if i in (0, 4, 7) else .7; n = int(sc[1] / 20 / slow * 30); p = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '1280x720', '-r', '30', '-i', '-', '-c:v', 'libx264', '-crf', '17', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', f'/tmp/seg{i}.mp4'], stdin=subprocess.PIPE)
            for f in range(n): p.stdin.write(frame(S, sc, f / 30 * 20 * slow).tobytes())
            p.stdin.close(); p.wait()
        open('/tmp/segs.txt', 'w').write(''.join(f"file '/tmp/seg{i}.mp4'\n" for i in range(len(SC)))); subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', '/tmp/segs.txt', '-c', 'copy', '-movflags', '+faststart', sys.argv[2]], check=True)
