"""Phase-2 Hollowmaw: every glowing pixel turns red. Run after gen.py."""
import os
from PIL import Image
T = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/gatebound/textures/entity')
base = Image.open(T + '/hollowmaw.png').convert('RGBA')
glow = Image.open(T + '/hollowmaw_glowmask.png').convert('RGBA')
b, g = base.load(), glow.load()
for y in range(base.height):
    for x in range(base.width):
        if g[x, y][3] == 0: continue
        for p in (b, g):
            r, gr, bl, a = p[x, y]
            top = max(r, gr, bl)
            p[x, y] = (min(255, int(top * 1.15)), int(gr * 0.28), int(r * 0.35), a)
base.save(T + '/hollowmaw_rage.png')
glow.save(T + '/hollowmaw_rage_glowmask.png')
