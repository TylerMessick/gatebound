"""Synthesises every Drowned Moon sound (no samples used)."""
import json, os, subprocess, wave
import numpy as np
A = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/drownedmoon')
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
SOUNDS = {
    'windup': mix((0, rev(noise(0.42, 250, 2600, 2.2))), (0, rev(boom(95, 40, 0.42)) * 0.7)),
    'cut': verb(mix((0, noise(0.20, 1800, 12000, 3, 0.002)), (0, noise(0.30, 300, 2200, 2.4) * 0.8), (0, boom(170, 45, 0.35)), (0.01, ring(1450, 0.7) * 0.16)), 0.8, 0.22),
    'heavy': verb(sat(mix((0, boom(190, 30, 0.75) * 1.7), (0, noise(0.32, 120, 2600, 2.6, 0.002)), (0, noise(0.12, 2500, 13000, 3, 0.001) * 0.8), (0.03, noise(0.7, 40, 420, 2) * 0.7))), 1.1, 0.25),
    'dash': verb(mix((0, noise(0.34, 500, 8000, 1.8, 0.06)), (0, sweep(720, 90, 0.30, 1.6) * 0.5), (0.05, boom(130, 40, 0.4) * 0.8)), 0.7, 0.25),
    'sheathe': verb(mix((0, noise(0.16, 2600, 9000, 1.0, 0.1) * 0.35), (0.15, ring(2100, 0.9) * 0.5), (0.15, noise(0.05, 700, 5000, 3) * 0.9)), 1.0, 0.3),
    'still': verb(mix((0, sat(boom(110, 26, 1.3)) * 1.2), (0, rev(noise(0.5, 60, 900, 1.5)) * 0.5), (0.3, tone(41, 2.0, 0.8, 0.5) * 0.7)), 1.5, 0.3),
    'orb': mix((0, sweep(60, 330, 1.45, 0.25, 0.8)), (0, sweep(90, 497, 1.45, 0.25, 0.9) * 0.5), (0, noise(1.45, 400, 5000, 0.3, 1.3) * 0.5)),
    'ring': verb(sat(mix((0, boom(240, 22, 2.0) * 2), (0, noise(1.6, 50, 1500, 2.0, 0.003)), (0, noise(0.35, 2000, 12000, 3, 0.001)), (0.15, noise(1.5, 700, 5000, 1.4, 0.5) * 0.35))), 2.2, 0.35),
    'rise': verb(sat(mix((0, noise(3.0, 28, 260, 0.6, 0.6) * 1.2), *[(0.55 + i * 0.13, boom(120 - i * 2, 27, 0.7) * (0.5 + (i * 7 % 5) * 0.12)) for i in range(16)], *[(0.5 + i * 0.17, noise(0.25, 300, 3800, 3) * 0.28) for i in range(13)], (0, noise(3.2, 1500, 7000, 0.9, 0.8) * 0.16)), 1.7), 1.6, 0.25),
    'slam': verb(sat(mix((0, boom(150, 24, 1.1) * 1.8), (0, noise(0.7, 30, 1100, 2.4, 0.002)), (0.03, noise(0.6, 1200, 6500, 3.5) * 0.4))), 1.3, 0.25),
    'bell': verb(mix((0, bell(98, 5.5)), (0, noise(0.05, 300, 4000, 3) * 0.6), (0, boom(80, 40, 0.8) * 0.8)), 2.6, 0.35),
    'storm': verb(mix(*[(o, noise(0.16, 1400, 11000, 2.8, 0.002) * g) for o, g in ((0, 1), (0.055, .7), (0.12, .9), (0.17, .6))], (0, boom(180, 42, 0.32) * 1.2), (0.12, boom(150, 40, 0.3))), 0.6, 0.2),
    'silence': mix((0, rev(noise(0.75, 200, 6000, 1.6)) * 0.8), (0, sweep(3000, 3000, 0.9, 0.3, 0.6) * 0.05)),
    'last': verb(mix((0, noise(0.5, 2500, 14000, 3.2, 0.001)), (0, ring(1180, 2.2) * 0.34), (0, sat(boom(260, 20, 2.0)) * 1.5), (0, noise(1.4, 60, 900, 2.0) * 0.6)), 2.4, 0.35),
    'drone': mix(*[(0, tone(f, 8.5, 0.35, 1.0) * g) for f, g in ((49, 1), (49.4, .8), (73.4, .5), (98.2, .3), (116.5, .16))], (0, noise(8.5, 120, 600, 0.4, 1.5) * 0.22)),
}
os.makedirs(A + '/sounds', exist_ok=True)
for name, s in SOUNDS.items():
    s = s / (np.abs(s).max() + 1e-9) * 0.88
    w = f'/tmp/dm_{name}.wav'
    with wave.open(w, 'wb') as f:
        f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes((s * 32767).astype(np.int16).tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '5', f'{A}/sounds/{name}.ogg'], check=True)
json.dump({n: {'sounds': [f'drownedmoon:{n}']} for n in SOUNDS}, open(A + '/sounds.json', 'w'))
print(len(SOUNDS), 'sounds')
