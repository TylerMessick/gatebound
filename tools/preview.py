"""Draws moves with a plain painter's renderer. python3 tools/preview.py out.jpg cols move:tick[:yaw] ..."""
import sys, math, numpy as np
sys.path.insert(0, __file__.rsplit('/', 1)[0])
import cv2, rig, moves
SKIN, SHIRT, PANTS, SHOE, HAIR, GLOVE = (196,148,118), (46,52,72), (34,36,48), (70,70,78), (52,36,28), (120,170,255)
def box(lo, hi): 
    x0,y0,z0 = lo; x1,y1,z1 = hi
    v = np.array([[x0,y0,z0],[x1,y0,z0],[x1,y1,z0],[x0,y1,z0],[x0,y0,z1],[x1,y0,z1],[x1,y1,z1],[x0,y1,z1]], float)
    return v, [(0,1,2,3),(5,4,7,6),(4,0,3,7),(1,5,6,2),(4,5,1,0),(3,2,6,7)]
def limb(quads, R, p, lo, hi, joint, back, bend, sgn, cols):
    """two halves; the lower turns round the joint, on the side that opens"""
    x0,y0,z0 = lo; x1,y1,z1 = hi
    v, f = box((x0,y0,z0),(x1,joint,z1)); v = v @ R.T + p; quads += [(v[list(q)], cols[0]) for q in f]
    piv = np.array([0, joint, 0.]); B = rig.Rx(sgn * bend)
    v, f = box((x0+.02,joint,z0+.02),(x1-.02,y1,z1-.02)); w = (v - piv) @ B.T + piv
    # keep the skin closed on the outside of the joint
    w = w @ R.T + p; quads += [(w[list(q)], cols[1]) for q in f]
    k = 2.0; v, f = box((x0+.04,joint-k*.8,z0+.3),(x1-.04,joint+k*.8,z1-.3)); H = rig.Rx(sgn * bend / 2); v = ((v - piv) @ H.T + piv) @ R.T + p; quads += [(v[list(q)], cols[0]) for q in f]
def draw(v, yaw=-35, size=300, glow=()):
    o = rig.solve(v); q = []
    R, p, _ = o['body']; b, f = box((-4,0,-2),(4,12,2)); b = b @ R.T + p; q += [(b[list(i)], SHIRT) for i in f]
    R, p, _ = o['head']; b, f = box((-4,-8,-4),(4,0,4)); b = b @ R.T + p; q += [(b[list(i)], SKIN if n == 0 else HAIR) for n, i in enumerate(f)]
    for x in (-2, 1): b, f = box((x, -4.5, -4.1), (x + 1, -3.5, -4)); b = b @ R.T + p; q += [(b[list(f[0])], (240,240,250))]
    for k in 'RL':
        R, p, bd = o['arm' + k]; limb(q, R, p, (-2,-2,-2), (2,10,2), 4.6, 0, bd, -1, (SHIRT, GLOVE if k in glow else SKIN))
        R, p, bd = o['leg' + k]; limb(q, R, p, (-2,0,-2), (2,12,2), 6, 0, bd, 1, (PANTS, GLOVE if k.lower() in glow else SHOE))
    img = np.zeros((size, size, 3), np.uint8); img[:] = (92, 104, 96); cam = rig.Rx(rad(14)) @ rig.Ry(rad(yaw)); s = size / 52
    for g in range(-24, 25, 8):
        for a, c in (((g,24,-24),(g,24,24)), ((-24,24,g),(24,24,g))):
            A, C = cam @ (np.array(a, float) - [0,14,0]), cam @ (np.array(c, float) - [0,14,0])
            cv2.line(img, (int(size/2 - A[0]*s), int(size*.52 + A[1]*s)), (int(size/2 - C[0]*s), int(size*.52 + C[1]*s)), (80, 92, 84), 1, cv2.LINE_AA)
    todo = []
    for quad, col in q:
        w = (quad - [0,14,0]) @ cam.T; n = np.cross(w[1]-w[0], w[2]-w[0]); n = n / (np.linalg.norm(n) + 1e-9)
        l = .62 + .38 * abs(n @ np.array([.35, -.75, -.55])); todo.append((w[:,2].mean(), w, tuple(int(c * l) for c in col)))
    for z, w, col in sorted(todo, key=lambda a: -a[0]):
        pts = np.stack([size/2 - w[:,0]*s, size*.52 + w[:,1]*s], 1); cv2.fillConvexPoly(img, (pts*16).astype(np.int32), col, cv2.LINE_AA, 4)
    return img
rad = math.radians
if __name__ == '__main__':
    out, cols = sys.argv[1], int(sys.argv[2]); cells = []
    for a in sys.argv[3:]:
        n, t, *y = a.split(':'); m = moves.MOVES[n]; im = draw(rig.sample(m['keys'], float(t)), float(y[0]) if y else -35, 300, m.get('glow', ()))
        cv2.putText(im, f'{n} {t}', (6, 16), cv2.FONT_HERSHEY_SIMPLEX, .45, (255,255,255), 1, cv2.LINE_AA); cells.append(im)
    while len(cells) % cols: cells.append(np.zeros_like(cells[0]))
    cv2.imwrite(out, np.vstack([np.hstack(cells[i:i+cols]) for i in range(0, len(cells), cols)])[:, :, ::-1])
