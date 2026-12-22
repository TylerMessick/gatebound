"""Player clips (see ef_anim.py for the spec format)."""
from ef_anim import K, S, R, A, L

CLIPS = {
    # heavy: coil low with the blade drawn back, lunge and drive it through
    'fang_strike': {'length': 16, 'layer': 'full', 'phases': {'contact': 7}, 'keys': [
        K(0),
        K(4, 'out', root=R(off=(0, -0.08, -0.14), yaw=18), torso=S(yaw=22, lean=16), chest=S(yaw=26),
          arm_r=A(hand=(0.42, -0.30, -0.05), pole=(0.6, -1, 0.1)), arm_l=A(hand=(-0.12, 0.42, -0.02), pole=(-1, -0.2, -0.3)),
          leg_r=L(foot=(0.2, -0.34, 0.0)), leg_l=L(foot=(-0.16, 0.22, 0.0))),
        K(7, 'snap', root=R(off=(0, 0.22, -0.2), yaw=-12), torso=S(yaw=-20, lean=24), chest=S(yaw=-30, lean=8), head=S(yaw=18, lean=-14),
          arm_r=A(hand=(0.05, 0.62, -0.08), pole=(0.5, -0.3, -1), roll=-30, stretch=1.08), arm_l=A(hand=(-0.45, -0.18, -0.22), pole=(-0.6, -1, 0)),
          leg_r=L(foot=(0.16, -0.46, 0.04)), leg_l=L(foot=(-0.18, 0.5, 0.0))),
        K(11, 'out', root=R(off=(0, 0.2, -0.18), yaw=-14), chest=S(yaw=-34, lean=8)),
        K(16, 'inout', root=R(off=(0, 0, 0), yaw=0), torso=S(yaw=0, lean=0), chest=S(yaw=0, lean=0), head=S(yaw=0, lean=0),
          arm_r=A(hand=(0.40, -0.02, -0.285), pole=(0.25, -1, 0), roll=0, stretch=1), arm_l=A(hand=(-0.40, -0.02, -0.285), pole=(-0.25, -1, 0)),
          leg_r=L(foot=(0.125, 0, 0)), leg_l=L(foot=(-0.125, 0, 0))),
    ]},
    # dodge: drop, slide, recover
    'shadow_step': {'length': 9, 'layer': 'full', 'phases': {'contact': 2}, 'keys': [
        K(0),
        K(2, 'snap', root=R(off=(0, 0, -0.3)), torso=S(lean=30), chest=S(lean=14), head=S(lean=-24),
          arm_r=A(hand=(0.46, -0.28, -0.16), pole=(0.7, -1, 0)), arm_l=A(hand=(-0.46, -0.28, -0.16), pole=(-0.7, -1, 0)),
          leg_r=L(foot=(0.2, -0.36, 0.0)), leg_l=L(foot=(-0.18, 0.32, 0.0))),
        K(6, 'out', root=R(off=(0, 0, -0.26))),
        K(9, 'inout', root=R(off=(0, 0, 0)), torso=S(lean=0), chest=S(lean=0), head=S(lean=0),
          arm_r=A(hand=(0.40, -0.02, -0.285), pole=(0.25, -1, 0)), arm_l=A(hand=(-0.40, -0.02, -0.285), pole=(-0.25, -1, 0)),
          leg_r=L(foot=(0.125, 0, 0)), leg_l=L(foot=(-0.125, 0, 0))),
    ]},
}
