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
    # cast at a target: draw the hand back, thrust it out
    'cast_point': {'length': 13, 'layer': 'full', 'phases': {'contact': 5}, 'keys': [
        K(0),
        K(3, 'out', torso=S(yaw=16, lean=-4), chest=S(yaw=20, lean=-4), arm_r=A(hand=(0.34, -0.22, 0.05), pole=(0.7, -1, 0)), arm_l=A(hand=(-0.2, 0.34, -0.02), pole=(-1, -0.4, 0)),
          leg_r=L(foot=(0.16, -0.16, 0.0)), leg_l=L(foot=(-0.14, 0.1, 0.0))),
        K(5, 'snap', root=R(off=(0, 0.08, -0.08)), torso=S(yaw=-14, lean=10), chest=S(yaw=-22, lean=6), head=S(yaw=14, lean=-8),
          arm_r=A(hand=(0.08, 0.6, 0.06), pole=(0.6, -0.4, -1), stretch=1.05), arm_l=A(hand=(-0.44, -0.1, -0.2), pole=(-0.7, -1, 0)),
          leg_r=L(foot=(0.16, -0.24, 0.0)), leg_l=L(foot=(-0.15, 0.26, 0.0))),
        K(9, 'out', chest=S(yaw=-20, lean=5)),
        K(13, 'inout', root=R(off=(0, 0, 0)), torso=S(yaw=0, lean=0), chest=S(yaw=0, lean=0), head=S(yaw=0, lean=0),
          arm_r=A(hand=(0.40, -0.02, -0.285), pole=(0.25, -1, 0), roll=0, stretch=1), arm_l=A(hand=(-0.40, -0.02, -0.285), pole=(-0.25, -1, 0)),
          leg_r=L(foot=(0.125, 0, 0)), leg_l=L(foot=(-0.125, 0, 0))),
    ]},
    # call something up: gather low, throw both arms high
    'cast_raise': {'length': 20, 'layer': 'full', 'phases': {'contact': 9}, 'keys': [
        K(0),
        K(5, 'out', root=R(off=(0, 0, -0.16)), torso=S(lean=22), chest=S(lean=14), head=S(lean=10), arm_r=A(hand=(0.2, 0.26, -0.36), pole=(1, -0.6, 0)), arm_l=A(hand=(-0.2, 0.26, -0.36), pole=(-1, -0.6, 0)),
          leg_r=L(foot=(0.2, -0.16, 0.0)), leg_l=L(foot=(-0.2, 0.12, 0.0))),
        K(9, 'snap', root=R(off=(0, 0, 0)), torso=S(lean=-10), chest=S(lean=-14), head=S(lean=-20), arm_r=A(hand=(0.42, 0.12, 0.5), pole=(1, -0.6, -0.2), stretch=1.05), arm_l=A(hand=(-0.42, 0.12, 0.5), pole=(-1, -0.6, -0.2), stretch=1.05)),
        K(14, 'out', chest=S(lean=-12)),
        K(20, 'inout', torso=S(yaw=0, lean=0), chest=S(yaw=0, lean=0), head=S(yaw=0, lean=0),
          arm_r=A(hand=(0.40, -0.02, -0.285), pole=(0.25, -1, 0), roll=0, stretch=1), arm_l=A(hand=(-0.40, -0.02, -0.285), pole=(-0.25, -1, 0)),
          leg_r=L(foot=(0.125, 0, 0)), leg_l=L(foot=(-0.125, 0, 0))),
    ]},
    # wide horizontal cut
    'cleave': {'length': 16, 'layer': 'full', 'phases': {'contact': 7}, 'keys': [
        K(0),
        K(4, 'out', root=R(off=(0, -0.04, -0.12), yaw=30), torso=S(yaw=26, lean=8), chest=S(yaw=34), head=S(yaw=-40), arm_r=A(hand=(0.5, -0.24, 0.06), pole=(0.7, -1, 0)), arm_l=A(hand=(0.1, 0.32, 0.0), pole=(-1, -0.4, 0)),
          leg_r=L(foot=(0.24, -0.2, 0.0)), leg_l=L(foot=(-0.2, 0.18, 0.0))),
        K(7, 'snap', root=R(off=(0, 0.14, -0.14), yaw=-20), torso=S(yaw=-24, lean=14), chest=S(yaw=-34, lean=6), head=S(yaw=30, lean=-8), arm_r=A(hand=(0.1, 0.6, -0.04), pole=(0.6, -0.5, -1), stretch=1.06), arm_l=A(hand=(-0.46, -0.16, -0.12), pole=(-0.7, -1, 0)),
          leg_r=L(foot=(0.2, -0.3, 0.0)), leg_l=L(foot=(-0.2, 0.36, 0.0))),
        K(10, 'out', root=R(off=(0, 0.14, -0.13), yaw=-46), chest=S(yaw=-48, lean=6), arm_r=A(hand=(-0.4, 0.42, -0.06), pole=(0.5, -0.6, -1))),
        K(16, 'inout', root=R(off=(0, 0, 0), yaw=0), torso=S(yaw=0, lean=0), chest=S(yaw=0, lean=0), head=S(yaw=0, lean=0),
          arm_r=A(hand=(0.40, -0.02, -0.285), pole=(0.25, -1, 0), roll=0, stretch=1), arm_l=A(hand=(-0.40, -0.02, -0.285), pole=(-0.25, -1, 0)),
          leg_r=L(foot=(0.125, 0, 0)), leg_l=L(foot=(-0.125, 0, 0))),
    ]},
}
