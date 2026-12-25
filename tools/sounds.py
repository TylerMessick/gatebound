"""Synthesises every Cursed Flow sound (no samples used)."""
import json, os, subprocess, wave
import numpy as np
A = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/cursedflow')
SR = 44100
rng = np.random.default_rng(4)

def t(d): return np.arange(int(SR * d)) / SR
def env(n, a=0.005, p=2.0):
    x = np.linspace(0, 1, n); return np.minimum(1, x / max(a, 1e-4)) * (1 - x) ** p
def tone(f, d, p=2.0, a=0.005):
    x = t(d); return np.sin(2 * np.pi * f * x) * env(len(x), a / d, p)
def sweep(f0, f1, d, p=1.5, a=0.01):
    x = t(d); f = f0 * (f1 / f0) ** (x / d); return np.sin(2 * np.pi * np.cumsum(f) / SR) * env(len(x), a / d, p)
def noise(d, lo, hi, p=2.0, a=0.005):
    n = int(SR * d); s = np.fft.rfft(rng.standard_normal(n)); f = np.fft.rfftfreq(n, 1 / SR)
    s[(f < lo) | (f > hi)] = 0; y = np.fft.irfft(s, n); return y / (np.abs(y).max() + 1e-9) * env(n, a / d, p)
def mix(*parts):
    n = max(int(o * SR) + len(s) for o, s in parts); out = np.zeros(n)
    for o, s in parts:
        i = int(o * SR); out[i:i + len(s)] += s
    return out
def verb(s, d=1.4, wet=0.35):
    n = int(SR * d); ir = rng.standard_normal(n) * np.exp(-np.linspace(0, 6.5, n)); k = len(s) + n
    ir = np.convolve(ir, np.ones(5) / 5, 'same')
    w = np.fft.irfft(np.fft.rfft(s, k) * np.fft.rfft(ir, k), k); w /= np.abs(w).max() + 1e-9
    return np.concatenate([s, np.zeros(n)]) * (1 - wet) + w * wet * np.abs(s).max()
def sat(s, g=2.5): s = s / (np.abs(s).max() + 1e-9); return np.tanh(s * g) / np.tanh(g)
def rev(s): return s[::-1].copy()
def bell(f, d): return mix(*[(0, tone(f * m, d / (1 + i * 0.45), 1.4) * g) for i, (m, g) in enumerate([(0.5, .7), (1, 1), (1.19, .55), (1.5, .4), (2.0, .5), (2.74, .3), (3.76, .2), (5.1, .12)])])
def ring(f, d): return sum(tone(f * m, d, 3) * g for m, g in ((1, 1), (1.51, .6), (2.32, .45), (3.17, .3)))
boom = lambda f0, f1, d: sweep(f0, f1, d, 1.5, 0.003)
def crackle(d, n, lo=1500, hi=12000):
    o = [(0, np.zeros(int(SR * d)))]
    for i in range(n): o.append((rng.uniform(0, d * .85), noise(.03 + rng.uniform(0, .04), lo, hi, 3, .001) * rng.uniform(.3, 1)))
    return mix(*o)
def growl(f, d, wob=9, rough=.8):
    x = t(d); ph = 2 * np.pi * np.cumsum(f * (1 + .12 * np.sin(2 * np.pi * wob * x) + .05 * np.sin(2 * np.pi * 23 * x))) / SR
    y = np.sign(np.sin(ph)) * .5 + np.sin(ph * 1.5) * .4 + np.sin(ph * 2.02) * .3
    y = y * (1 - rough * .5 + rough * .5 * np.sin(2 * np.pi * 31 * x)); s = np.fft.rfft(y); fr = np.fft.rfftfreq(len(y), 1 / SR); s *= np.exp(-((fr - 620) / 520) ** 2) + .6 * np.exp(-((fr - 1500) / 380) ** 2)
    return np.fft.irfft(s, len(y)) * env(len(y), .12, 1.1)
smack = lambda g=1: mix((0, noise(.06, 900, 9000, 3, .001) * g), (0, noise(.13, 180, 1500, 3, .001) * 1.1), (0, boom(210, 55, .22) * 1.5))
def pluck(f, d, br=.5):                                                 # a bright synth note
    x = t(d); y = sum(np.sin(2 * np.pi * f * k * x + .3 * k) * np.exp(-x * (3 + k * 2.2)) / k for k in range(1, 7)); return y * np.minimum(1, x / .004) * np.minimum(1, (d - x) / .01) * br
def lead(f, d):
    x = t(d); ph = 2 * np.pi * np.cumsum(f * (1 + .004 * np.sin(2 * np.pi * 5.6 * x) * np.minimum(1, x * 4))) / SR
    y = sum(np.sin(ph * k * det) / k for k in range(1, 8) for det in (1, 1.004)) * .4; return y * np.minimum(1, x / .012) * np.minimum(1, (d - x) / .03) * (.75 + .25 * np.exp(-x * 5))
def song():
    """Our own tune: 16 bars, loops without a seam. Four chords, a busy bass, a hook that climbs."""
    beat = 60 / 152; bar = beat * 4; n = int(SR * bar * 16); out = np.zeros(n); N = lambda m: 440 * 2 ** ((m - 69) / 12)
    def put(at, s, g):
        i = int(at * SR); idx = (np.arange(len(s)) + i) % n; np.add.at(out, idx, s * g)
    ch = [(65, 69, 72), (67, 71, 74), (64, 67, 71), (69, 72, 76), (65, 69, 72), (67, 71, 74), (60, 64, 67), (64, 68, 71)]
    A = [(0, 76, 1), (1, 79, .5), (1.5, 81, 1), (2.5, 79, .5), (3, 76, 1), (4, 74, 1), (5, 76, .5), (5.5, 79, 1.5), (7, 74, 1), (8, 71, 1), (9, 74, .5), (9.5, 76, 1), (10.5, 74, .5), (11, 71, 1), (12, 72, 1.5), (13.5, 76, .5), (14, 81, 2)]
    B = [(0, 81, .75), (.75, 81, .75), (1.5, 84, .5), (2, 83, 1), (3, 79, 1), (4, 79, .75), (4.75, 79, .75), (5.5, 83, .5), (6, 81, 1), (7, 78 + 1, 1), (8, 76, .75), (8.75, 79, .75), (9.5, 84, .5), (10, 83, 1), (11, 79, 1), (12, 80, 1.5), (13.5, 83, .5), (14, 88, 1.75)]
    for b in range(16):
        c = ch[b % 8]; at = b * bar
        for i in range(8): put(at + i * beat / 2, sat(tone(N(c[0] - 24 + (12 if i % 2 else 0)), beat * .46, .8, .004), 1.8), .34)
        for i in (0, 1.5, 2.5, 3.5):
            for m in c: put(at + i * beat, pluck(N(m), beat * .9), .13)
        for i in range(16): put(at + i * beat / 4, pluck(N(c[i % 3] + 12 + (12 if i % 8 > 5 else 0)), beat * .3), .055)
        for i in range(4):
            put(at + i * beat, boom(150, 44, .20), .62)
            put(at + (i + .5) * beat, noise(.07, 6000, 15000, 3, .001), .17)
        for i in (1, 3): put(at + i * beat, mix((0, noise(.16, 900, 9000, 2.6, .001)), (0, tone(210, .12, 3))), .30)
        if b % 8 == 7:
            for i in range(8): put(at + (2 + i / 4) * beat, noise(.10, 700, 7000, 2.6, .001), .10 + .03 * i)
    for k, tune in enumerate((A, B)):
        for rep in range(2):
            for a, m, d in tune:
                put((k * 8 + rep * 4) * bar + a * beat, lead(N(m), d * beat * .94), .135)
                if k: put((k * 8 + rep * 4) * bar + a * beat, lead(N(m - 12), d * beat * .94), .06)
    return np.tanh(out / np.abs(out).max() * 1.7)
def wet(d, k, lo=180, hi=2600):                                         # something soft being moved
    return mix((0, np.zeros(int(SR * d))), *[(rng.uniform(0, d * .8), sweep(rng.uniform(160, 420), rng.uniform(60, 150), rng.uniform(.05, .14), 1.6, .01) * rng.uniform(.4, 1)) for _ in range(k)], *[(rng.uniform(0, d * .8), noise(rng.uniform(.04, .12), lo, hi, 1.8, .012) * rng.uniform(.2, .7)) for _ in range(k)])
SOUNDS = {
    'vow': verb(sat(mix((0, rev(noise(.5, 90, 1500, 1.3)) * .8), (0, growl(46, 1.1, 5, 1)), (.1, sweep(520, 300, .9, .9, .15) * .18), (.1, sweep(780, 455, .9, .9, .15) * .12), (.35, boom(90, 34, .6) * .8)), 1.6), 1.4, .4),
    'rika': verb(sat(mix((0, growl(62, 1.6, 9, 1) * 1.4), (.03, growl(127, 1.4, 14, 1) * .9), (.05, sweep(980, 520, 1.1, .8, .08) * .35), (.05, sweep(1040, 500, 1.1, .8, .08) * .30), (0, noise(1.3, 300, 4500, 1.3, .06) * .45), (0, boom(80, 30, 1.0))), 2.2), 1.6, .32),
    'word': verb(sat(mix((0, growl(110, .5, 30, .5) * .9), (0, sweep(300, 170, .42, .9, .02) * .9), (0, sweep(606, 338, .40, 1.0, .02) * .4), (.02, noise(.3, 900, 5000, 1.6, .02) * .4), (0, boom(130, 40, .5) * 1.2)), 2.0), 1.5, .45),
    'ice': verb(sat(mix((0, noise(.05, 2000, 15000, 2, .0005) * 1.4), (0, crackle(.9, 70, 2500, 14000) * 1.0), *[(rng.uniform(0, .5), ring(rng.uniform(1800, 4200), .5) * .16) for _ in range(12)], (0, boom(210, 26, 1.1) * 1.8), (.04, noise(.5, 80, 1200, 1.8, .003) * .8)), 2.0), 1.6, .32),
    'beam_charge': verb(mix((0, sweep(110, 660, 1.3, .3, .9) * .7), (0, sweep(165, 990, 1.3, .3, .9) * .35), (0, rev(noise(1.2, 600, 8000, 1.7)) * .5), *[(.1 * i, tone(440 * 1.0595 ** (i * 2), .4, 2) * .09) for i in range(12)]), .8, .3),
    'beam': verb(sat(mix((0, boom(240, 20, 2.2) * 2), (0, noise(1.5, 200, 7000, .9, .03) * 1.0), (0, noise(1.4, 40, 500, .9, .02) * 1.2), (0, tone(330, 1.5, .8, .02) * .3), (0, tone(495, 1.5, .8, .02) * .2)), 2.4), 1.8, .3),
    'ladder': verb(mix((0, rev(noise(.45, 1500, 9000, 1.6)) * .5), *[(.42 + i * .03, bell(f, 2.6) * .4) for i, f in enumerate((523, 659, 784, 1047))], (.45, boom(120, 32, 1.0) * 1.2), (.45, noise(.8, 2500, 11000, 1.6, .01) * .4)), 2.2, .45),
    'swords': verb(mix(*[(i * .045 + rng.uniform(0, .03), mix((0, ring(rng.uniform(1500, 3000), .5) * .22), (0, noise(.05, 1500, 9000, 3, .001) * .5), (0, boom(190, 70, .1) * .5))) for i in range(18)], (0, boom(110, 28, 1.2) * 1.3)), 1.6, .35),
    'wood': verb(sat(mix((0, noise(.5, 60, 900, 1.3, .03) * 1.1), *[(rng.uniform(0, .5), mix((0, noise(rng.uniform(.02, .07), 300, 3200, 3, .001)), (0, boom(rng.uniform(160, 340), rng.uniform(70, 120), .07) * .8))) for _ in range(26)], (0, boom(105, 30, .7) * 1.3), (.05, growl(70, .5, 34, 1) * .4)), 2.0), .8, .22),
    'bud': verb(mix((0, noise(.05, 700, 5000, 3, .001) * .7), (0, sweep(260, 620, .10, .8, .005) * .6), (.05, wet(.22, 7) * .7), (.03, growl(300, .16, 40, 1) * .35)), .4, .2),
    'bloom': verb(mix(*[(i * .10, tone(392 * 2 ** (m / 12), 1.4, 1.6, .06) * .26) for i, m in enumerate((0, 4, 7, 11, 14, 19))], (0, noise(1.4, 1800, 8000, 1.2, .5) * .16), (0, noise(1.0, 120, 900, 1.2, .3) * .4)), 1.8, .45),
    'splash': verb(mix((0, noise(.5, 500, 7000, 2.2, .01)), (0, boom(130, 50, .3) * .7), (.08, crackle(.6, 26, 900, 5000) * .35)), .6, .22),
    'jet': verb(mix((0, noise(.9, 900, 9000, 1.0, .05)), (0, noise(.9, 150, 900, 1.0, .05) * .6), (0, sweep(190, 120, .8, .8, .05) * .3)), .5, .2),
    'wave': verb(sat(mix((0, noise(2.6, 40, 900, .9, .5) * 1.3), (.1, noise(2.4, 700, 6000, 1.0, .7) * .7), (0, boom(80, 24, 2.0) * 1.2), (.5, crackle(1.8, 60, 700, 6000) * .4)), 1.8), 1.4, .28),
    'undertow': verb(mix((0, rev(noise(1.0, 120, 3000, 1.1))), (0, sweep(160, 60, 1.0, .5, .3) * .8), (.8, wet(.3, 10) * .8), (.95, boom(110, 34, .5) * 1.2)), .8, .28),
    'surf': verb(mix((0, noise(2.4, 200, 5000, 1.0, 1.0) * .8), (.2, noise(2.0, 60, 500, 1.0, .8) * .6)), .8, .3),
    'shade': verb(mix((0, rev(noise(.45, 60, 1200, 1.2)) * .9), (0, sweep(120, 38, .7, .9, .1) * 1.1), (.15, noise(.4, 2000, 8000, 2, .15) * .12)), 1.0, .4),
    'dogs': verb(sat(mix(*[(q, mix((0, growl(f, .22, 26, 1) * 1.1), (0, sweep(f * 5, f * 2.4, .16, 1.6, .01) * .6))) for q, f in ((0, 120), (.24, 148), (.44, 112))]), 1.8), .8, .26),
    'owl': verb(mix((0, sweep(1900, 900, .55, 1.0, .03) * .5), (.02, sweep(2850, 1300, .5, 1.1, .03) * .3), (0, noise(.6, 1500, 6000, 1.4, .05) * .3), (.1, sweep(1500, 700, .5, 1.1, .04) * .3)), 1.2, .35),
    'thunder': verb(sat(mix((0, noise(.05, 2000, 15000, 2, .0005) * 1.5), (0, crackle(.35, 40, 1500, 14000) * 1.2), (0, boom(180, 24, 1.6) * 1.6), (.04, noise(1.3, 50, 700, 1.4, .01))), 2.4), 1.8, .32),
    'toad': verb(sat(mix((0, growl(78, .5, 22, 1) * 1.2), (.05, sweep(140, 300, .3, .8, .05) * .5), (.3, wet(.3, 9) * .7)), 1.8), .6, .24),
    'elephant': verb(sat(mix((0, growl(230, 1.5, 7, .7)), (0, sweep(380, 620, 1.2, .7, .2) * .7), (.05, sweep(570, 930, 1.1, .8, .2) * .4), (0, noise(1.3, 600, 4000, 1.2, .1) * .25)), 2), 1.6, .32),
    'hooves': verb(mix(*[(i * .085, mix((0, boom(110, 45, .16) * (.7 + .06 * i)), (0, noise(.05, 300, 2500, 3, .001) * .6))) for i in range(12)]), .5, .18),
    'wheel': verb(mix((0, bell(196, 3.2)), (0, bell(294, 2.6) * .5), (0, ring(1470, .8) * .3), (0, noise(.12, 400, 4000, 2.6, .001) * .8), (0, boom(90, 40, .6) * .7)), 2.4, .4),
    'general': verb(sat(mix((0, growl(38, 2.8, 4, 1) * 1.5), (.1, growl(57, 2.5, 6, 1)), (0, boom(70, 20, 2.4) * 1.3), (0, noise(2.2, 60, 900, 1.1, .2) * .7), (.2, bell(98, 2.6) * .5)), 2.2), 2.6, .36),
    'heal': verb(mix(*[(i * .09, tone(660 * 1.122 ** (i * 2), .9, 2) * .3) for i in range(6)], (0, noise(.8, 3000, 9000, 1.6, .2) * .12)), 1.6, .45),
    'gate': verb(mix((0, rev(noise(.35, 120, 2600, 1.4)) * .8), (0, sweep(210, 60, .5, 1.2, .08)), (.12, growl(52, .5, 8, 1) * .5)), 1.0, .4),
    'swarm': verb(mix(*[(i * .045, growl(rng.uniform(190, 330), .34, rng.uniform(24, 40), 1) * .4) for i in range(7)], (0, noise(.4, 1200, 6000, 1.4, .08) * .35)), .5, .2),
    'bite': verb(sat(mix((0, noise(.03, 1200, 9000, 2, .001)), (.05, noise(.04, 700, 7000, 2, .001) * 1.1), (.05, boom(170, 50, .25) * 1.2), (.06, wet(.25, 8) * .5)), 2), .4, .18),
    'gulp': verb(mix((0, sweep(260, 95, .16, .8, .02)), (.13, sweep(120, 210, .12, 1.0, .02) * .8), (.02, wet(.3, 7) * .5), (.24, boom(70, 32, .5) * .9)), .5, .2),
    'dragon': verb(sat(mix((0, growl(58, 2.0, 4, 1) * 1.3), (.05, growl(117, 1.8, 6, .9) * .8), (.1, sweep(420, 190, 1.5, 1.2, .2) * .4), (.1, sweep(633, 281, 1.4, 1.3, .2) * .25), (0, noise(1.7, 90, 1500, 1.2, .1) * .5)), 2), 2.0, .38),
    'wings': verb(mix(*[(i * .34, noise(.32, 60, 700, 1.2, .1)) for i in range(3)], (0, sweep(70, 48, .9) * .5)), .5, .2),
    'uzumaki': verb(mix((0, rev(noise(1.6, 80, 2200, 1.2))), (0, sweep(38, 150, 1.6, .25, .6) * 1.1), *[(i * .10, growl(70 + 14 * i, .5, 9 + i, 1) * (.08 + .035 * i)) for i in range(14)]), .8, .3),
    'uzumaki_go': verb(sat(mix((0, boom(240, 14, 2.6) * 2.2), (0, noise(.08, 400, 10000, 2, .001)), (0, noise(1.9, 40, 1000, 1.2, .02) * 1.2), *[(.02 + i * .05, growl(rng.uniform(50, 210), rng.uniform(.6, 1.3), rng.uniform(5, 15), 1) * .32) for i in range(18)]), 2.6), 2.2, .3),
    'soul_touch': verb(mix((0, noise(.05, 300, 4000, 3, .001) * .8), (0, boom(150, 46, .4) * 1.2), (.03, sweep(660, 1320, .5, 1.6, .06) * .25), (.03, sweep(664, 1290, .5, 1.6, .06) * .25), (.05, wet(.4, 8) * .7)), 1.2, .4),
    'soul_break': verb(sat(mix((0, boom(210, 22, 1.2) * 1.8), (0, wet(.7, 20) * 1.1), (.04, sweep(1500, 180, .8, 1.3) * .30), (.04, sweep(1423, 170, .8, 1.3) * .30), (0, rev(noise(.3, 500, 7000, 1.6)) * .5), (.1, growl(96, .7, 12, 1) * .35)), 2.0), 1.6, .35),
    'flesh': verb(sat(mix((0, wet(.55, 22)), (0, sweep(90, 210, .4, .8, .1) * .6), (.3, noise(.08, 1500, 9000, 2.6, .004) * .3)), 1.8), .5, .18),
    'repel_wind': verb(mix((0, rev(noise(.75, 90, 1500, 1.5))), (0, sweep(60, 250, .72, .3, .5) * .9), *[(i * .08, growl(120 + 30 * i, .3, 14, 1) * (.12 + .05 * i)) for i in range(8)], (.1, wet(.6, 18) * .7)), .5, .25),
    'repel': verb(sat(mix((0, boom(200, 18, 2.0) * 2), (0, noise(.07, 500, 9000, 2, .001)), (0, noise(1.4, 50, 900, 1.3, .02) * 1.1), *[(.02 + i * .05, growl(rng.uniform(80, 260), rng.uniform(.4, .9), rng.uniform(7, 17), 1) * .30) for i in range(12)], (0, wet(1.1, 40) * .8)), 2.5), 1.8, .28),
    'palms': verb(sat(mix((0, boom(130, 17, 2.6) * 2), (0, noise(2.2, 30, 420, 1.0, .3)), (.15, wet(1.6, 46) * .6), *[(.2 + i * .16, boom(100 - i * 4, 30, .5) * .7) for i in range(9)], (.3, sweep(400, 90, 2.0, 1, .5) * .22), (.3, sweep(423, 95, 2.0, 1, .5) * .22)), 2.0), 2.8, .4),
    'heart': verb(mix((0, boom(84, 38, .26) * 1.3), (.24, boom(72, 34, .30))), .5, .22),
    'song': song(),
    'ball': verb(mix((0, ring(2650, .22) * .5), (0, noise(.03, 1500, 9000, 3, .0005) * .7), (0, boom(300, 120, .06) * .5)), .25, .15),
    'ball_hit': verb(sat(mix((0, noise(.05, 600, 9000, 3, .0005)), (0, boom(260, 60, .24) * 1.6), (0, ring(1880, .5) * .32)), 2.1), .5, .18),
    'ball_shot': verb(mix((0, noise(.05, 1500, 11000, 3, .001)), (0, sweep(420, 1500, .12) * .4), (0, boom(230, 80, .16)), (.01, ring(2200, .35) * .25)), .4, .18),
    'payout': verb(mix(*[(i * .031 + rng.uniform(0, .012), ring(rng.uniform(2100, 3600), .10) * rng.uniform(.15, .5)) for i in range(34)], (0, sweep(300, 900, .5) * .15)), .7, .25),
    'scrape': verb(sat(mix((0, noise(.16, 1800, 8000, 1.4, .01) * (.55 + .45 * np.sign(np.sin(2 * np.pi * 74 * t(.16))))), (0, noise(.12, 300, 1500, 2) * .5)), 2.4), .3, .14),
    'door': verb(mix((0, noise(.34, 180, 2400, 1.2, .06) * .8), (0, sweep(90, 160, .32) * .5), (.30, noise(.05, 300, 4000, 3, .001)), (.30, boom(140, 50, .3) * 1.2)), .6, .22),
    'door_hit': verb(sat(mix((0, noise(.05, 300, 5000, 3, .001)), (0, boom(170, 60, .3) * 1.4), (0, ring(330, .5) * .4), (0, ring(517, .4) * .25)), 2), .6, .2),
    'door_slam': verb(sat(mix((0, noise(.06, 400, 9000, 2.6, .0005) * 1.3), (0, boom(190, 28, .9) * 2), (0, ring(240, .9) * .45), (.05, crackle(.4, 12, 900, 7000) * .35), (.09, noise(.06, 500, 5000, 3, .001) * .5)), 2.6), 1.1, .25),
    'machine': verb(sat(mix((0, boom(220, 34, .9) * 1.5), (.02, sweep(120, 880, .7, .6, .3) * .4), *[(.12 + i * .07, pluck(440 * 2 ** (m / 12), .5)) for i, m in enumerate((0, 4, 7, 12, 16, 19, 24))], (.1, noise(.8, 2500, 11000, 1.4, .2) * .16)), 1.7), 1.4, .3),
    'reels': mix(*[(i * .062, mix((0, noise(.02, 1500, 8000, 3, .0005) * .5), (0, pluck(880 if i % 4 else 1175, .06) * .3))) for i in range(40)]),
    'riichi': verb(mix(*[(i * .085, pluck(440 * 2 ** (m / 12), .8) * 1.1) for i, m in enumerate((3, 10, 15, 22, 15, 22, 27))], (0, sweep(200, 1200, .6, .4, .4) * .18), (.0, boom(160, 50, .4) * .8)), 1.2, .3),
    'tension': verb(mix((0, boom(110, 52, .26) * 1.3), (.02, pluck(622, .3) * .7), (.02, pluck(659, .3) * .5)), .3, .2),
    'fail': verb(mix((0, pluck(392, .4)), (.16, pluck(370, .4)), (.32, pluck(349, .4)), (.48, lead(294, .7) * .35), (.48, boom(120, 40, .6) * .8)), .9, .25),
    'jackpot': verb(sat(mix((0, boom(240, 26, 1.4) * 1.7), (0, noise(.08, 1500, 14000, 2, .0005)), *[(i * .06, pluck(523.25 * 2 ** (m / 12), 1.2) * 1.2) for i, m in enumerate((0, 4, 7, 12, 16, 19, 24, 28, 31))], (.54, lead(1046.5, 1.3) * .35), (.54, lead(1318.5, 1.3) * .28), (.54, lead(1568, 1.3) * .25), *[(.5 + i * .04 + rng.uniform(0, .015), ring(rng.uniform(2200, 3800), .10) * rng.uniform(.1, .35)) for i in range(40)]), 1.6), 1.8, .3),
    'whoosh': noise(.20, 500, 4200, 1.6, .07) * .8,
    'whoosh_heavy': mix((0, noise(.36, 200, 2600, 1.6, .13)), (.04, sweep(240, 70, .3) * .5)),
    'hit': verb(sat(smack(), 2.2), .35, .12),
    'hit_heavy': verb(sat(mix((0, smack(1.3)), (0, boom(150, 30, .7) * 1.6), (.02, noise(.5, 50, 600, 2.4) * .6)), 2.6), .8, .2),
    'divergent': verb(sat(mix((0, boom(120, 26, .6) * 1.8), (0, noise(.4, 90, 1400, 2.2, .004)), (0, crackle(.45, 14) * .5), (0, sweep(900, 120, .22) * .35)), 2.4), .9, .24),
    'black_flash': verb(sat(mix((0, noise(.05, 1000, 15000, 2, .0005) * 1.6), (0, boom(300, 20, 1.7) * 2), (.01, crackle(.9, 46, 1200, 14000) * 1.1), (.02, noise(.9, 40, 900, 1.8)), (.05, noise(.35, 2200, 9000, 2.2) * .6), (.0, ring(620, 1.1) * .12)), 2.8), 2.2, .32),
    'ignite': verb(mix((0, noise(.7, 160, 2200, 1.4, .10)), (0, sweep(60, 210, .55, .9, .2) * .8), (.06, noise(.5, 2000, 8000, 1.8, .1) * .25), (.05, crackle(.5, 9) * .25)), .9, .22),
    'fade': mix((0, rev(noise(.35, 200, 2400, 1.8)) * .6), (0, sweep(190, 60, .4) * .5)),
    'block': verb(mix((0, noise(.08, 300, 3500, 3, .001)), (0, boom(170, 80, .2)), (0, ring(520, .25) * .2)), .3, .15),
    'parry': verb(mix((0, noise(.05, 2500, 14000, 3, .001)), (0, ring(1680, .8) * .5), (0, boom(240, 70, .25))), .9, .28),
    'step': mix((0, noise(.18, 300, 5200, 1.6, .03)), (0, noise(.10, 80, 700, 2) * .7)),
    'slam': verb(sat(mix((0, boom(140, 26, .9) * 1.8), (0, noise(.6, 30, 1300, 2.4, .002)), (.04, noise(.5, 1000, 6000, 3.4) * .4))), 1.1, .22),
    'cut': verb(mix((0, noise(.18, 1900, 12500, 2.8, .012)), (0, ring(1900, .5) * .14), (0, noise(.2, 400, 2000, 2.4) * .5)), .6, .2),
    'level': verb(mix(*[(i * .09, bell(f, 1.5) * .5) for i, f in enumerate((220, 277, 330, 440))], (0, noise(.8, 300, 3000, 1.2, .3) * .2)), 1.6, .35),
    'curse_idle': verb(mix((0, growl(64, .9, 5)), (.25, growl(83, .6, 11) * .6), (.1, crackle(.7, 7, 500, 3000) * .15)), .9, .3),
    'curse_hurt': verb(mix((0, growl(150, .34, 17, 1)), (0, noise(.2, 900, 5000, 2.4) * .35)), .5, .22),
    'curse_die': verb(mix((0, growl(120, 1.0, 13, 1)), (.2, rev(noise(.7, 400, 6000, 1.4)) * .5), (.3, crackle(.7, 18, 800, 7000) * .3)), 1.4, .35),
    'curse_roar': verb(sat(mix((0, growl(48, 1.4, 6, 1) * 1.4), (0, growl(71, 1.3, 9, 1)), (0, noise(1.2, 120, 1600, 1.2, .1) * .5))), 1.6, .3),
    'windup': mix((0, rev(noise(0.42, 250, 2600, 2.2))), (0, rev(boom(95, 40, 0.42)) * 0.7)),
    'dash': verb(mix((0, noise(0.34, 500, 8000, 1.8, 0.06)), (0, sweep(720, 90, 0.30, 1.6) * 0.5), (0.05, boom(130, 40, 0.4) * 0.8)), 0.7, 0.25),
    'still': verb(mix((0, sat(boom(110, 26, 1.3)) * 1.2), (0, rev(noise(0.5, 60, 900, 1.5)) * 0.5), (0.3, tone(41, 2.0, 0.8, 0.5) * 0.7)), 1.5, 0.3),
    'orb': mix((0, sweep(60, 330, 1.45, 0.25, 0.8)), (0, sweep(90, 497, 1.45, 0.25, 0.9) * 0.5), (0, noise(1.45, 400, 5000, 0.3, 1.3) * 0.5)),
    'ring': verb(sat(mix((0, boom(240, 22, 2.0) * 2), (0, noise(1.6, 50, 1500, 2.0, 0.003)), (0, noise(0.35, 2000, 12000, 3, 0.001)), (0.15, noise(1.5, 700, 5000, 1.4, 0.5) * 0.35))), 2.2, 0.35),
    'rise': verb(sat(mix((0, noise(3.0, 28, 260, 0.6, 0.6) * 1.2), *[(0.55 + i * 0.13, boom(120 - i * 2, 27, 0.7) * (0.5 + (i * 7 % 5) * 0.12)) for i in range(16)], *[(0.5 + i * 0.17, noise(0.25, 300, 3800, 3) * 0.28) for i in range(13)], (0, noise(3.2, 1500, 7000, 0.9, 0.8) * 0.16)), 1.7), 1.6, 0.25),
    'bell': verb(mix((0, bell(98, 5.5)), (0, noise(0.05, 300, 4000, 3) * 0.6), (0, boom(80, 40, 0.8) * 0.8)), 2.6, 0.35),
    'storm': verb(mix(*[(o, noise(0.16, 1400, 11000, 2.8, 0.002) * g) for o, g in ((0, 1), (0.055, .7), (0.12, .9), (0.17, .6))], (0, boom(180, 42, 0.32) * 1.2), (0.12, boom(150, 40, 0.3))), 0.6, 0.2),
    'silence': mix((0, rev(noise(0.75, 200, 6000, 1.6)) * 0.8), (0, sweep(3000, 3000, 0.9, 0.3, 0.6) * 0.05)),
    'last': verb(mix((0, noise(0.5, 2500, 14000, 3.2, 0.001)), (0, ring(1180, 2.2) * 0.34), (0, sat(boom(260, 20, 2.0)) * 1.5), (0, noise(1.4, 60, 900, 2.0) * 0.6)), 2.4, 0.35),
    'drone': mix(*[(0, tone(f, 8.5, 0.35, 1.0) * g) for f, g in ((49, 1), (49.4, .8), (73.4, .5), (98.2, .3), (116.5, .16))], (0, noise(8.5, 120, 600, 0.4, 1.5) * 0.22)),
    'slice': verb(mix((0, noise(.16, 2200, 14000, 3, .001)), (0, noise(.24, 400, 2400, 2.6) * .6), (0, boom(190, 50, .26) * .8), (.01, ring(2300, .5) * .10)), .7, .2),
    'cleave': verb(sat(mix((0, boom(180, 28, .8) * 1.7), (0, noise(.14, 2400, 13000, 3, .001)), (.03, noise(.12, 2000, 12000, 3, .001) * .8), (.07, noise(.16, 1600, 11000, 3, .001) * .8), (.02, noise(.7, 40, 500, 2) * .7))), 1.1, .25),
    'web': verb(sat(mix((0, crackle(1.0, 60, 700, 9000)), (0, boom(130, 26, 1.0) * 1.4), (.05, noise(.8, 200, 2600, 1.8) * .5)), 2), 1.2, .25),
    'fire_draw': verb(mix((0, noise(1.4, 90, 900, .5, .7)), (0, sweep(45, 170, 1.35, .3, .9) * .9), (.2, crackle(1.1, 22) * .3), (.5, noise(.9, 1500, 6000, .6, .6) * .22)), .9, .2),
    'fire_loose': verb(sat(mix((0, boom(260, 60, .5) * 1.4), (0, noise(.6, 300, 5000, 1.6, .01)), (.02, sweep(900, 200, .4) * .3)), 2), 1.0, .24),
    'fire_blast': verb(sat(mix((0, boom(120, 17, 2.4) * 2.2), (0, noise(2.0, 30, 900, 1.5, .004) * 1.2), (0, noise(.3, 1200, 9000, 2.6, .001)), (.2, crackle(1.8, 60, 900, 7000) * .4), (.3, noise(1.8, 100, 700, 1.0, .5) * .6)), 2.6), 2.4, .3),
    'chant': verb(mix(*[(i * .9, mix((0, tone(f, 1.5, 1.0, .25)), (0, tone(f * 1.5, 1.4, 1.2, .3) * .4), (0, tone(f * 2.01, 1.2, 1.4, .3) * .25), (0, noise(1.2, 200, 900, 1, .4) * .12))) for i, f in enumerate((73, 82, 69))]), 2.0, .45),
    'blue': verb(mix((0, rev(noise(1.1, 120, 1800, 1.6))), (0, sweep(300, 46, 1.6, .7, .05) * .9), (0, sweep(452, 69, 1.5, .8, .05) * .4), (.7, noise(1.0, 90, 900, .8, .3) * .5)), 1.0, .3),
    'blue_end': verb(sat(mix((0, rev(noise(.16, 400, 6000, 2)) * .8), (.14, boom(170, 24, .9) * 1.9), (.14, noise(.4, 60, 1200, 2.2)), (.15, crackle(.4, 16) * .4)), 2.2), 1.0, .26),
    'blue_max': verb(sat(mix((0, noise(4.0, 40, 420, .5, .5) * 1.1), (0, sweep(220, 38, 4.0, .4, .2) * .9), (0, sweep(331, 57, 3.8, .5, .2) * .4), *[(.3 + i * .27, rev(noise(.24, 500, 4200, 1.6)) * .32) for i in range(12)], (.2, crackle(3.4, 50, 500, 5000) * .22)), 1.6), 1.2, .25),
    'red_charge': verb(mix((0, sweep(180, 1250, .55, .3, .4) * .6), (0, sweep(271, 1880, .55, .4, .4) * .3), (0, rev(noise(.55, 900, 9000, 1.8)) * .5), (0, crackle(.5, 12, 2000, 9000) * .3)), .5, .25),
    'red': verb(sat(mix((0, noise(.08, 1200, 14000, 2.4, .001)), (0, boom(420, 60, .5) * 1.5), (0, sweep(1900, 260, .35) * .4)), 2.2), .7, .22),
    'red_blast': verb(sat(mix((0, noise(.07, 900, 15000, 2, .0005) * 1.5), (0, boom(230, 19, 1.7) * 2.1), (.01, noise(1.2, 40, 1300, 1.9, .002)), (.03, crackle(.9, 34, 900, 9000) * .6), (.03, boom(120, 30, .8))), 2.7), 1.9, .3),
    'purple_charge': verb(mix((0, sweep(70, 210, 1.65, .25, 1.2) * .9), (0, sweep(105, 317, 1.65, .25, 1.2) * .5), (0, tone(1244, 1.6, .5, 1.2) * .10), (0, tone(1318, 1.6, .5, 1.3) * .10), (.2, rev(noise(1.4, 300, 6000, 1.7)) * .6), (.5, crackle(1.1, 26, 1500, 10000) * .3)), .8, .3),
    'purple': verb(sat(mix((0, noise(.06, 800, 15000, 2, .0005) * 1.4), (0, boom(260, 15, 3.0) * 2.2), (0, noise(2.6, 30, 700, 1.1, .01) * 1.1), (.02, sweep(620, 80, 1.6, 1.2) * .35), (.02, ring(311, 2.6) * .22), (.05, crackle(2.0, 60, 900, 9000) * .35)), 2.5), 3.0, .36),
    'infinity': verb(mix((0, ring(830, 1.6) * .35), (0, ring(1245, 1.3) * .2), (0, rev(noise(.4, 1500, 9000, 2)) * .25), (0, boom(90, 44, .6) * .6)), 1.8, .45),
    'ripple': verb(mix((0, sweep(1500, 330, .30, 1.6, .004) * .45), (0, sweep(980, 210, .42, 1.6, .004) * .4), (0, noise(.10, 1200, 6000, 3, .002) * .35), (0, boom(120, 60, .2) * .5)), 1.2, .45),
    'blink': verb(mix((0, rev(noise(.10, 1200, 12000, 2.4))), (.09, noise(.10, 600, 9000, 3, .001) * .8), (.09, boom(260, 60, .24)), (.05, sweep(2400, 300, .2) * .22)), .6, .25),
    'void': verb(mix((0, sat(boom(200, 18, 2.6)) * 1.5), (0, rev(noise(.9, 600, 12000, 1.2)) * .7), (.6, bell(311, 4.0) * .35), (.62, bell(466, 3.6) * .25), (.5, noise(2.6, 2000, 11000, 1.0, .8) * .2)), 3.4, .5),
    'void_hum': mix(*[(0, tone(f, 8.5, .4, 1.2) * g) for f, g in ((55, 1), (55.6, .8), (110.4, .45), (165, .3), (831, .05), (1247, .04), (1663, .03))], *[(rng.uniform(.4, 7), rev(noise(rng.uniform(.3, .9), 1200, 7000, 1.4)) * .10) for _ in range(16)], (0, noise(8.5, 200, 1200, .5, 1.5) * .12)),
    'staff': verb(sat(mix((0, noise(.05, 700, 8000, 3, .001)), (0, boom(330, 70, .20) * 1.4), (0, ring(410, .35) * .35), (.02, boom(120, 34, .5)))), .6, .2),
    'undo': verb(mix((0, ring(1960, 1.1) * .5), (0, ring(1312, 1.0) * .35), (0, rev(noise(.18, 2000, 12000, 2)) * .5), (.18, noise(.12, 400, 5000, 3, .001) * .7), (.18, boom(150, 40, .4))), 1.3, .4),
    'links': verb(mix(*[(i * .028 + rng.uniform(0, .008), ring(rng.uniform(1500, 3400), .09) * rng.uniform(.2, .6)) for i in range(26)], (0, noise(.7, 1800, 9000, 1.2, .1) * .3)), .5, .18),
    'swap': verb(mix((0, noise(.07, 900, 7000, 3, .001) * .6), (.05, ring(1720, .4) * .35), (.05, noise(.14, 2500, 12000, 2.4, .02) * .5)), .5, .2),
    'world': verb(sat(mix((0, noise(.05, 1500, 16000, 2, .0005) * 1.6), (0, boom(320, 16, 2.6) * 2.1), (.02, noise(1.8, 50, 1100, 1.7)), (0, ring(980, 2.4) * .22), (.05, noise(.5, 3000, 14000, 2.6) * .7)), 2.4), 2.8, .35),
}
os.makedirs(A + '/sounds', exist_ok=True)
for name, s in SOUNDS.items():
    s = s / (np.abs(s).max() + 1e-9) * 0.88
    w = f'/tmp/dm_{name}.wav'
    with wave.open(w, 'wb') as f:
        f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes((s * 32767).astype(np.int16).tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '5', f'{A}/sounds/{name}.ogg'], check=True)
SUB = {'whoosh_heavy': 'whoosh', 'hit_heavy': 'hit'}
json.dump({n: {'subtitle': 'subtitles.cursedflow.' + SUB.get(n, n), 'sounds': [{'name': 'cursedflow:song', 'stream': True, 'attenuation_distance': 32} if n == 'song' else f'cursedflow:{n}']} for n in SOUNDS}, open(A + '/sounds.json', 'w'))
print(len(SOUNDS), 'sounds')
