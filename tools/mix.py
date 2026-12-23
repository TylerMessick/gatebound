"""film.mp4 + cues.json -> finished clip with the mod's own sounds."""
import json, sys, subprocess, numpy as np
d, out = sys.argv[1], sys.argv[2]; SR = 44100; c = json.load(open(d + '/cues.json')); n = int((c['length'] + .2) * SR); mixd = np.zeros((n, 2)); lib = {}
rng = np.random.default_rng(1)
for t, name, vol, pitch in c['cues']:
    if name not in lib: lib[name] = np.frombuffer(subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', f'src/main/resources/assets/drownedmoon/sounds/{name}.ogg', '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-'], capture_output=True).stdout, np.float32)
    s = lib[name]; s = np.interp(np.arange(0, len(s) - 1, pitch), np.arange(len(s)), s) * min(vol, 1.6) * {'drone': .35, 'storm': .55, 'windup': .5, 'orb': .5}.get(name, .8)
    i = int(t * SR); s = s[:max(0, n - i)]; pan = rng.uniform(-.35, .35) if name == 'storm' else 0
    mixd[i:i + len(s), 0] += s * (1 - pan); mixd[i:i + len(s), 1] += s * (1 + pan)
marks = [m[1] for m in c['marks'][1:]]
for m in marks:  # no tails across a cut
    i = int(m * SR); k = int(.12 * SR); mixd[i - k:i] *= np.linspace(1, 0, k)[:, None]
mixd = np.tanh(mixd * 1.1) * .95; print('peak', np.abs(mixd).max(), 'rms', np.sqrt((mixd ** 2).mean()))
mixd.astype(np.float32).tofile('/tmp/mix.f32')
subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', d + '/film.mp4', '-f', 'f32le', '-ar', str(SR), '-ac', '2', '-i', '/tmp/mix.f32', '-c:v', 'libx264', '-crf', '18', '-preset', 'medium', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', '-c:a', 'aac', '-b:a', '192k', '-shortest', out], check=True)
