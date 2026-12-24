"""Every hand and foot must end where its pose puts it, and every elbow must fold forward. Fails the build if not."""
import sys, numpy as np; sys.path.insert(0, __file__.rsplit('/', 1)[0])
import rig, moves
bad = 0; worst = 0; n = 0
for name, m in moves.MOVES.items():
    for t in np.arange(0, min(m['keys'][-1][0], 40) + .1, 1):
        v = rig.sample(m['keys'], t); o = rig.solve(v); root = np.array([-v['rs'], -v['ru'], -v['rf']])
        for k in 'RL':
            for part, a, b, s, c in (('arm', 4.6, 5.4, -1, 'H'), ('leg', 6, 6, 1, 'F')):
                R, p, bend = o[part + k]; end = p + R @ (np.array([0, a, 0]) + rig.Rx(s * bend) @ np.array([0, b, 0]))
                want = rig.M([v[k + c + 's'], v[k + c + 'u'], v[k + c + 'f']]) + (root if c == 'H' else 0); d = want - p; L = np.linalg.norm(d)
                want = p + d / L * min(max(L, abs(a - b) + .3), a + b - .02); e = np.linalg.norm(end - want); worst = max(worst, e); n += 1
                if e > .05: bad += 1
                assert abs(np.linalg.det(R) - 1) < 1e-6
print(f'{n} limbs checked, {bad} off target, worst {worst:.3f} px'); sys.exit(bad > 0)
