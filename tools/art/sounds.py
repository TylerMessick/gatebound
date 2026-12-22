"""Synthesises every Gatebound sound (no samples used)."""
import json, os, subprocess, wave
import numpy as np
A = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/gatebound')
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
def growl(d, f, p=1.2):
    x = t(d); wob = 1 + 0.12 * np.sin(2 * np.pi * 11 * x) + 0.05 * np.sin(2 * np.pi * 27 * x)
    ph = 2 * np.pi * np.cumsum(f * wob) / SR
    saw = sum(np.sin(k * ph) / k for k in range(1, 12))
    return saw * env(len(x), 0.08, p) * (0.7 + 0.3 * np.sin(2 * np.pi * 23 * x)) + noise(d, 200, 1800, p, 0.05) * 0.5

def boss_theme():
    d, beat = 32.0, 0.5
    out = np.zeros(int(SR * d))
    def put(o, s, g):
        i = int(o * SR); j = min(len(out), i + len(s)); out[i:j] += s[:j - i] * g
    roots = [55.0, 55.0, 43.65, 49.0]
    for bar in range(16):
        r = roots[bar % 4]
        for b in range(4):
            at = bar * 2 + b * beat
            put(at, sweep(120, 42, 0.35), 0.9)
            if b % 2 == 1: put(at, noise(0.22, 800, 7000, 3), 0.28)
            for h in (0, 0.25): put(at + h, noise(0.06, 6000, 14000, 3), 0.1)
            for h in (0, 0.25): put(at + h, tone(r * (2 if h else 1), 0.24, 1.0) + tone(r * 3, 0.24, 1.5) * 0.3, 0.45)
        for m in (1, 1.1892, 1.4983):
            put(bar * 2, tone(r * 4 * m, 2.0, 0.6, 0.4) + tone(r * 4.02 * m, 2.0, 0.6, 0.4), 0.07)
        if bar >= 8:
            for k, m in enumerate([4, 4.757, 5.993, 4.757]):
                put(bar * 2 + k * beat, tone(r * 2 * m, 0.45, 1.2, 0.02) + tone(r * 4 * m, 0.45, 2, 0.02) * 0.4, 0.16)
    return out

SOUNDS = {
    'chime': mix((0, tone(880, 0.9, 3)), (0.09, tone(1318.5, 1.0, 3)), (0.18, tone(1760, 1.2, 3) * 0.7)),
    'level_up': mix((0, tone(523, 0.5)), (0.1, tone(659, 0.5)), (0.2, tone(784, 0.5)), (0.3, tone(1046, 1.0)), (0.3, noise(0.9, 5000, 12000, 2, 0.1) * 0.2)),
    'gate_open': mix((0, sweep(60, 520, 1.4, 0.8, 0.5)), (0, noise(1.6, 150, 2500, 1.2, 0.9) * 0.7), (1.25, tone(70, 0.8) * 1.4)),
    'gate_hum': mix((0, tone(72, 2.6, 0.7, 0.8)), (0, tone(108.5, 2.6, 0.7, 0.8) * 0.5), (0, noise(2.6, 300, 900, 0.7, 0.8) * 0.15)),
    'swing': noise(0.22, 700, 5000, 2.0, 0.07),
    'hit': mix((0, noise(0.12, 200, 3500, 3)), (0, sweep(190, 70, 0.16, 2.5))),
    'dodge': noise(0.28, 250, 2200, 1.5, 0.09),
    'growl': growl(0.7, 92),
    'hurt': growl(0.28, 165, 1.8),
    'death': mix((0, growl(1.1, 84)), (0.25, sweep(180, 40, 1.0, 1.0) * 0.8)),
    'roar': mix((0, growl(1.8, 64, 0.9) * 1.4), (0, noise(1.8, 80, 700, 1, 0.2) * 0.8)),
    'slam': mix((0, sweep(130, 28, 1.0, 1.6) * 1.5), (0, noise(0.8, 30, 900, 2.5)), (0.04, noise(0.5, 1500, 6000, 4) * 0.4)),
    'cast': mix((0, sweep(320, 1100, 0.3, 2)), (0, noise(0.35, 1500, 7000, 2, 0.08) * 0.5)),
    'flame': mix((0, noise(0.9, 90, 1400, 2, 0.04)), (0, sweep(150, 45, 0.6, 2) * 0.9)),
    'frost': mix(*[(i * 0.035, tone(1500 + 310 * ((i * 7) % 6), 0.35, 4) * 0.5) for i in range(9)], (0, noise(0.5, 3000, 11000, 3) * 0.5)),
    'heal': mix((0, tone(523, 1.1, 2, 0.1)), (0.08, tone(784, 1.1, 2, 0.1)), (0.16, tone(1046, 1.2, 2, 0.1) * 0.7)),
    'summon': mix((0, sweep(70, 210, 1.1, 1.2, 0.3)), (0, noise(1.2, 200, 1600, 1.4, 0.5) * 0.6), (0.7, growl(0.5, 110) * 0.4)),
    'measure': mix((0, sweep(110, 880, 3.2, 0.5, 1.5)), (0, sweep(165, 1320, 3.2, 0.5, 1.5) * 0.4), (3.1, tone(1318, 1.2, 3)), (3.1, tone(659, 1.4, 3))),
    'boss_theme': boss_theme(),
}
os.makedirs(A + '/sounds', exist_ok=True)
for name, s in SOUNDS.items():
    s = s / (np.abs(s).max() + 1e-9) * 0.85
    w = f'/tmp/{name}.wav'
    with wave.open(w, 'wb') as f:
        f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes((s * 32767).astype(np.int16).tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '4', f'{A}/sounds/{name}.ogg'], check=True)
json.dump({n: {'sounds': [{'name': f'gatebound:{n}', 'stream': n == 'boss_theme'}]} for n in SOUNDS}, open(A + '/sounds.json', 'w'))
print(len(SOUNDS), 'sounds')
