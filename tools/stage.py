"""Puts the box models on grass and lights them the way the game does. Used by hand to look before building."""
import json, math, os, sys, numpy as np, moderngl
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/cursedflow/')
def R(x, y, z):
    x, y, z = map(math.radians, (x, y, z)); cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z); m = np.eye(4)
    m[:3, :3] = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); return m
def Tr(x, y, z): m = np.eye(4); m[:3, 3] = x, y, z; return m
def Sc(k, b=None, c=None): return np.diag([k, k if b is None else b, k if c is None else c, 1.])
MOB = lambda x, y, z, yaw=0, s=1: Tr(x, y, z) @ R(0, yaw, 0) @ Sc(-s / 16, -s / 16, s / 16) @ Tr(0, -24, 0)      # feet at x y z, facing -z when yaw is 0
class Stage:
    def __init__(s, w=1280, h=720, sky=(.45, .60, .84)):
        s.c = moderngl.create_standalone_context(backend='egl'); s.w, s.h, s.sky = w, h, sky; s.f = s.c.framebuffer(s.c.renderbuffer((w, h), 4, samples=4), s.c.depth_renderbuffer((w, h), samples=4)); s.out = s.c.simple_framebuffer((w, h), 4); s.tex = {}; s.jobs = {}; s.model = {}
        s.p = s.c.program(vertex_shader='#version 330\nuniform mat4 V; in vec3 P; in vec2 U; in vec3 N; in vec4 C; out vec2 u; out vec3 n; out vec4 k; out float z; void main(){u=U;n=N;k=C;gl_Position=V*vec4(P,1);z=gl_Position.w;}',
         fragment_shader='#version 330\nuniform sampler2D T; uniform vec3 Sky; in vec2 u; in vec3 n; in vec4 k; in float z; out vec4 o; void main(){vec4 c=texture(T,u)*vec4(k.rgb,1); if(c.a<.1)discard; vec3 m=normalize(n); float l=k.a>1.5?1.:min(1.,.42+.6*max(0.,dot(m,normalize(vec3(.2,1,-.7))))+.6*max(0.,dot(m,normalize(vec3(-.2,1,.7))))); o=vec4(mix(c.rgb*l,Sky,smoothstep(40.,90.,z)),c.a);}')
        g = np.random.default_rng(3); q = g.integers(0, 5, (64, 64)); s._t('grass', np.array([(92, 140, 62), (84, 128, 56), (100, 150, 68), (78, 120, 52), (106, 156, 74)], 'u1')[q]); s._t('white', np.full((1, 1, 3), 255, 'u1'))
    def _t(s, n, a): t = s.c.texture(a.shape[1::-1], a.shape[2], a.astype('u1').tobytes()); t.filter = moderngl.NEAREST, moderngl.NEAREST; s.tex[n] = t
    def quad(s, tex, pts, uv, col=(1, 1, 1), lit=False):
        n = np.cross(pts[1] - pts[0], pts[3] - pts[0]); n = -n / (np.linalg.norm(n) + 1e-9); a = s.jobs.setdefault(tex, [])
        for i in (0, 1, 2, 0, 2, 3): a += [*pts[i], *uv[i], *n, *col, 2. if lit else 1.]
    def add(s, name, mat, turn={}, only=None, tint=(1, 1, 1), scale={}):
        if name not in s.model:
            s.model[name] = json.load(open(A + f'curses/{name}.json'))
            for g in ('', '_glow'): s._t(name + g, np.array(Image.open(A + f'textures/entity/{name}{g}.png').convert('RGBA')))
        m = s.model[name]; S = m['size']; W = {'': mat}; ok = {}
        for q in m['parts']:
            n, par = q['name'], q['parent']; ok[n] = only is None or n in only or ok.get(par, False)
            base = Tr(*q['at']) if (only is None or n not in only) else np.eye(4)
            W[n] = W[par] @ base @ R(*(np.array(q['turn'], float) + turn.get(n, (0, 0, 0)))) @ Sc(scale.get(n, 1))
            if not ok[n]: continue
            for u, v, x, y, z, w, h, d in q['boxes']:
                X, Y, Z = x + w, y + h, z + d
                F = [((d, 0, w, d), [(x, y, Z), (X, y, Z), (X, y, z), (x, y, z)]), ((d + w, 0, w, d), [(x, Y, z), (X, Y, z), (X, Y, Z), (x, Y, Z)]), ((0, d, d, h), [(x, y, Z), (x, y, z), (x, Y, z), (x, Y, Z)]), ((d, d, w, h), [(x, y, z), (X, y, z), (X, Y, z), (x, Y, z)]), ((d + w, d, d, h), [(X, y, z), (X, y, Z), (X, Y, Z), (X, Y, z)]), ((2 * d + w, d, w, h), [(X, y, Z), (x, y, Z), (x, Y, Z), (X, Y, Z)])]
                for (fx, fy, fw, fh), c in F:
                    if not fw or not fh: continue
                    flat = not (w and h and d)
                    if flat and (fx, fy) in ((2 * d + w, d), (d + w, 0)): continue                       # one side is enough, evenly lit
                    p = (np.array([(*k, 1) for k in c], float) @ W[n].T)[:, :3]; a, b, e, g = (u + fx) / S, (v + fy) / S, (u + fx + fw) / S, (v + fy + fh) / S; uv = [(a, b), (e, b), (e, g), (a, g)]
                    if np.linalg.det(W[n][:3, :3]) < 0: pass
                    ctr = p.mean(0); o = (np.array([(x + X) / 2, (y + Y) / 2, (z + Z) / 2, 1]) @ W[n].T)[:3]; n_ = np.cross(p[1] - p[0], p[3] - p[0])
                    if n_ @ (ctr - o) > 0: p, uv = p[[1, 0, 3, 2]], [uv[i] for i in (1, 0, 3, 2)]
                    s.quad(name, p, uv, tint, flat); s.quad(name + '_glow', p + (ctr - o) * .002, uv, (1, 1, 1), True)
        return W
    def man(s, v, mat, dim=1, blue=0):
        """the player, in the pose v of tools/rig.py"""
        import preview, rig
        o = rig.solve(v); q = []; add = lambda b, f, R_, p, cs: q.extend((b[list(i)] @ R_.T + p, c) for i, c in zip(f, cs))
        R_, p, _ = o['body']; add(*preview.box((-4, 0, -2), (4, 12, 2)), R_, p, [(58, 62, 88)] * 6)
        R_, p, _ = o['head']; add(*preview.box((-4, -8, -4), (4, 0, 4)), R_, p, [(204, 158, 128)] + [(40, 32, 40)] * 5)
        for x in (-3, 1): b, f = preview.box((x, -4.5, -4.1), (x + 2, -3.5, -4)); add(b, f[:1], R_, p, [(240, 240, 250)])
        for k in 'RL':
            R_, p, bd = o['arm' + k]; preview.limb(q, R_, p, (-2, -2, -2), (2, 10, 2), 4.6, 0, bd, -1, ((58, 62, 88), (204, 158, 128))); R_, p, bd = o['leg' + k]; preview.limb(q, R_, p, (-2, 0, -2), (2, 12, 2), 6, 0, bd, 1, ((38, 38, 52), (30, 28, 34)))
        for w, c in q:
            w = (np.c_[w, np.ones(len(w))] @ mat.T)[:, :3]; m = np.cross(w[1] - w[0], w[2] - w[0]); s.quad('white', w, [(0, 0)] * 4, tuple(i / 255 * dim * (1 + blue * g) for i, g in zip(c, (-.4, .1, .9))))
        return o
    def shot(s, eye, at, fov=50, floor=True):
        eye, at = np.array(eye, float), np.array(at, float); f = at - eye; f /= np.linalg.norm(f); r = np.cross(f, (0, 1, 0)); r /= np.linalg.norm(r); u = np.cross(r, f); V = np.eye(4); V[:3, :3] = r, u, -f; V[:3, 3] = -V[:3, :3] @ eye
        k = 1 / math.tan(math.radians(fov / 2)); P = np.array([[k * s.h / s.w, 0, 0, 0], [0, k, 0, 0], [0, 0, -1.001, -.1], [0, 0, -1, 0]])
        if floor:
            for i in range(-10, 10):
                for j in range(-10, 10): x, z = i * 8, j * 8; s.quad('grass', np.array([(x, 0, z), (x + 8, 0, z), (x + 8, 0, z + 8), (x, 0, z + 8)], float), [(0, 0), (2, 0), (2, 2), (0, 2)], lit=True)
        s.f.use(); s.f.clear(*s.sky); back = getattr(s, 'back', None)
        if back: back(eye, r, u, f, 1 / k, s)
        s.c.enable(moderngl.BLEND); s.c.blend_func = moderngl.SRC_ALPHA, moderngl.ONE_MINUS_SRC_ALPHA; s.c.enable(moderngl.DEPTH_TEST); s.p['V'].write((P @ V).T.astype('f4').tobytes()); s.p['Sky'].value = s.sky
        for n, d in sorted(s.jobs.items(), key=lambda q: q[0].startswith('tide')): s.tex[n].use(0); s.c.vertex_array(s.p, [(s.c.buffer(np.array(d, 'f4').tobytes()), '3f 2f 3f 4f', 'P', 'U', 'N', 'C')]).render()
        s.jobs = {}; s.c.copy_framebuffer(s.out, s.f); return Image.frombytes('RGB', (s.w, s.h), s.out.read()).transpose(Image.FLIP_TOP_BOTTOM)
