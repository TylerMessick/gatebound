"""frames + client.log -> silent 30 fps film at true game speed, plus the sound cue sheet."""
import re, sys, json, subprocess, bisect, os
run, out = sys.argv[1], sys.argv[2]
F, S = [], []
for l in open(sys.argv[3], errors='ignore'):
    m = re.search(r'FRAME (\d+) (\d+) ([\d.]+) (\d+)', l)
    if m: F.append((int(m[2]), float(m[3]) / 20, int(m[1]), int(m[4])))
    m = re.search(r'FILMSND (\d+) (\w+) ([\d.]+) ([\d.]+)', l)
    if m: S.append((int(m[1]), m[2], float(m[3]), float(m[4])))
t0, names, marks, cues = 0.0, [], [], []
for seg in sorted({f[0] for f in F}):
    fs = sorted(f for f in F if f[0] == seg); ts = [f[1] for f in fs]; n = int((ts[-1] - ts[0]) * 30)
    marks.append([seg, t0, len(fs), ts[-1] - ts[0]])
    for i in range(n):
        t = ts[0] + i / 30; k = bisect.bisect(ts, t); k = min((j for j in (k - 1, k) if 0 <= j < len(ts)), key=lambda j: abs(ts[j] - t)); names.append(fs[k][2])
    for ns, name, v, p in S:
        if fs[0][3] <= ns <= fs[-1][3]:
            f = min(fs, key=lambda q: abs(q[3] - ns)); cues.append([round(t0 + f[1] - ts[0], 3), name, v, p])
    t0 += n / 30
os.makedirs('/tmp/seq', exist_ok=True)
for i, n in enumerate(names): os.symlink(os.path.abspath(f'{run}/frames/{n:05d}.png'), f'/tmp/seq/{i:05d}.png')
json.dump({'length': t0, 'marks': marks, 'cues': cues}, open(out + '/cues.json', 'w'))
subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-framerate', '30', '-i', '/tmp/seq/%05d.png', '-c:v', 'libx264', '-crf', '15' if len(names) < 2200 else '21', '-preset', 'slow', '-pix_fmt', 'yuv420p', out + '/film.mp4'], check=True)
subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', out + '/film.mp4', '-vf', "fps=3,scale=426:-1,tile=8x14", '-frames:v', '1', '-q:v', '3', out + '/sheet.jpg'], check=True)
print(marks, len(names), 'frames')
