"""The skeleton. Same maths as client/Rig.java. Units are model pixels; author space is (side: + right, up: from the soles, fwd)."""
import numpy as np, math
rad = math.radians
def Rx(a): c, s = math.cos(a), math.sin(a); return np.array([[1,0,0],[0,c,-s],[0,s,c]])
def Ry(a): c, s = math.cos(a), math.sin(a); return np.array([[c,0,s],[0,1,0],[-s,0,c]])
def Rz(a): c, s = math.cos(a), math.sin(a); return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def M(p): return np.array([-p[0], 24 - p[1], -p[2]], float)          # author -> model
def D(p): return np.array([-p[0], -p[1], -p[2]], float)              # same, a direction
# channels: root(3) lean(pitch,yaw,roll) hips(yaw) head(pitch,yaw) | hands and feet (3 each) | elbows swing out (deg)
NAMES = 'rs ru rf lp ly lr hy hp hw RHs RHu RHf LHs LHu LHf RFs RFu RFf LFs LFu LFf re le'.split()
def ik(shoulder, target, a, b, pole, sign):
    """returns rotation matrix of the upper part (local +y down the limb, bends round local x) and the bend angle"""
    d = target - shoulder; L = np.linalg.norm(d); L = min(max(L, abs(a - b) + .3), a + b - .02); d = d / max(1e-6, np.linalg.norm(d))
    x = np.cross(pole, d); n = np.linalg.norm(x); x = x / n if n > 1e-5 else np.array([1., 0, 0]); x = x * sign
    A = math.acos(max(-1, min(1, (a*a + L*L - b*b) / (2*a*L)))); B = math.pi - math.acos(max(-1, min(1, (a*a + b*b - L*L) / (2*a*b))))
    # the joint goes toward the pole
    e = d * math.cos(A) + (pole - d * pole.dot(d)) / max(1e-6, np.linalg.norm(pole - d * pole.dot(d))) * math.sin(A)
    y = e; z = np.cross(x, y)
    return np.column_stack([x, y, z]), B
def solve(v):
    """v: dict of channels -> list of (name, matrix, pivot, bend, sign)"""
    H = np.array([0, 12., 0]); root = np.array([-v['rs'], -v['ru'], -v['rf']]); out = {}
    P = Ry(rad(v['hy'])); T = P @ Ry(rad(v['ly'])) @ Rx(rad(v['lp'])) @ Rz(-rad(v['lr']))
    hip = H + root
    out['body'] = (T, hip + T @ (-H), 0)
    out['head'] = (Ry(rad(v['hw'])) @ Rx(rad(v['hp'])), hip + T @ (-H), 0)
    for s, k in ((-1, 'R'), (1, 'L')):
        sh = hip + T @ (np.array([s * 5., 2, 0]) - H)
        t = M([v[k + 'Hs'], v[k + 'Hu'], v[k + 'Hf']]) + root
        e = rad(v['re' if s < 0 else 'le']); pole = T @ np.array([s * math.sin(e), math.cos(e), .55]); pole /= np.linalg.norm(pole)
        R, b = ik(sh, t, 4.6, 5.4, pole, -1); out['arm' + k] = (R, sh, b)
        hp = hip + P @ (np.array([s * 1.95, 12., 0]) - H)
        t = M([v[k + 'Fs'], v[k + 'Fu'], v[k + 'Ff']])
        pole = P @ np.array([s * .18, -.25, -1.]); pole /= np.linalg.norm(pole)
        R, b = ik(hp, t, 6., 6., pole, 1); out['leg' + k] = (R, hp, b)
    return out
def ease(u, k):
    return {'snap': 1 - (1 - u) ** 3, 'in': u * u, 'whip': u ** 3, 'out': 1 - (1 - u) ** 2, 'lin': u}.get(k, u * u * (3 - 2 * u))
def sample(keys, t):
    i = 0
    while i < len(keys) - 2 and keys[i + 1][0] <= t: i += 1
    a, b = keys[i], keys[i + 1]; u = max(0, min(1, (t - a[0]) / (b[0] - a[0]))); u = ease(u, b[1])
    return {n: a[2][n] + (b[2][n] - a[2][n]) * u for n in NAMES}
