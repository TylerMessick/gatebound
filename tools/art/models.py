"""Gatebound original creatures and props. Front = -Z."""
import math
from gen import Model

Z = [0, 0, 0]


def walk(tracks, legs, length, swing, lift=0.0):
    """Diagonal gait: legs = [(bone, phase)]."""
    for bone, ph in legs:
        keys = {}
        for i in range(9):
            a = 2 * math.pi * (i / 8 + ph)
            keys[round(length * i / 8, 3)] = [swing * math.sin(a), 0, 0]
        tracks.setdefault(bone, {})['r'] = keys


# ------------------------------------------------------------------ Gloomfang (pack hunter)
def gloomfang():
    m = Model('gloomfang')
    m.bone('root', (0, 0, 0))
    body = m.bone('body', (0, 10, 0), 'root')
    m.cube(body, 'hide', (8, 7, 9), (0, 10.5, -2))
    m.cube(body, 'hide', (6, 6, 7), (0, 10, 5.5))
    m.cube(body, 'belly', (6, 2, 14), (0, 6.5, 0.5))
    for i, (z, h) in enumerate([(-4, 5), (-1, 4), (2, 3), (5, 3)]):
        m.cube(body, 'crystal', (1, h, 2), (0, 14 + h / 2 - 1, z), rot=(28, 0, 0), pivot=(0, 13, z))
    neck = m.bone('neck', (0, 12, -6), 'body')
    m.cube(neck, 'hide', (5, 5, 5), (0, 12, -7.5), rot=(-18, 0, 0), pivot=(0, 12, -6))
    head = m.bone('head', (0, 13, -9), 'neck')
    m.cube(head, 'hide', (7, 5, 6), (0, 14, -11.5))
    m.cube(head, 'hide_d', (5, 3, 6), (0, 13, -17))
    m.cube(head, 'hide_d', (7, 1, 3), (0, 16.5, -13.5))
    for s in (-1, 1):
        m.cube(head, 'eye', (1, 1, 2), (s * 3.5, 15, -13))
        m.cube(head, 'bone', (1, 1, 5), (s * 2.5, 17, -8.5), rot=(25, s * 14, 0), pivot=(s * 2.5, 17, -10))
        for z in (-19, -17, -15.5):
            m.cube(head, 'claw', (1, 2, 1), (s * 2, 11, z))
    jaw = m.bone('jaw', (0, 12, -11), 'head')
    m.cube(jaw, 'mouth', (5, 1, 8), (0, 11, -15))
    m.cube(jaw, 'belly', (5, 1, 8), (0, 10, -15))
    for s in (-1, 1):
        m.cube(jaw, 'claw', (1, 2, 1), (s * 2, 12, -18))
    for name, x, z, front in (('leg_fl', 5, -4, True), ('leg_fr', -5, -4, True), ('leg_bl', 4, 6, False), ('leg_br', -4, 6, False)):
        leg = m.bone(name, (x, 10, z), 'body')
        m.cube(leg, 'hide', (3, 6, 4), (x, 8, z))
        low = m.bone(name + '_low', (x, 5, z), name)
        m.cube(low, 'hide_d', (2, 5, 2), (x, 3, z - (0 if front else -1)))
        m.cube(low, 'hide_d', (3, 2, 4), (x, 1, z - 1))
        for t in (-1, 0, 1):
            m.cube(low, 'claw', (1, 1, 1), (x + t, 0.5, z - 3.5))
    prev = 'body'
    z = 9
    for i, (w, ln) in enumerate([(4, 6), (3, 6), (2, 6)]):
        t = m.bone(f'tail{i + 1}', (0, 11, z), prev)
        m.cube(t, 'hide', (w, w, ln), (0, 11, z + ln / 2))
        if i == 2:
            m.cube(t, 'crystal', (1, 3, 5), (0, 11, z + ln + 2))
        prev, z = f'tail{i + 1}', z + ln

    idle = {'body': {'p': {0: Z, 1: [0, -0.5, 0], 2: Z}}, 'head': {'r': {0: Z, 0.7: [3, 8, 0], 1.4: [2, -8, 0], 2: Z}},
            'jaw': {'r': {0: [4, 0, 0], 1: [12, 0, 0], 2: [4, 0, 0]}}}
    for i in range(1, 4):
        idle[f'tail{i}'] = {'r': {0: [8, -8, 0], 1: [8, 8, 0], 2: [8, -8, 0]}}
    m.anim('idle', 2.0, True, idle)
    w = {'body': {'p': {0: Z, 0.15: [0, 0.8, 0], 0.3: Z, 0.45: [0, 0.8, 0], 0.6: Z}},
         'head': {'r': {0: [4, 0, 0], 0.3: [-2, 0, 0], 0.6: [4, 0, 0]}}}
    walk(w, [('leg_fl', 0), ('leg_br', 0), ('leg_fr', 0.5), ('leg_bl', 0.5)], 0.6, 36)
    walk(w, [('leg_fl_low', 0.25), ('leg_br_low', 0.25), ('leg_fr_low', 0.75), ('leg_bl_low', 0.75)], 0.6, 18)
    for i in range(1, 4):
        w[f'tail{i}'] = {'r': {0: [12, -10, 0], 0.3: [12, 10, 0], 0.6: [12, -10, 0]}}
    m.anim('walk', 0.6, True, w)
    # bite: wind-up (head back, jaw wide) 0.45s, snap, recovery
    m.anim('bite', 1.1, False, {
        'body': {'p': {0: Z, 0.45: [0, -1, 2], 0.55: [0, 0, -4], 0.8: [0, 0, -3], 1.1: Z}},
        'neck': {'r': {0: Z, 0.45: [-28, 0, 0], 0.55: [18, 0, 0], 0.8: [14, 0, 0], 1.1: Z}},
        'jaw': {'r': {0: Z, 0.45: [52, 0, 0], 0.55: [0, 0, 0], 0.8: [0, 0, 0], 1.1: Z}}})
    # pounce: long crouch 0.6s, airborne 0.4s
    m.anim('pounce', 1.5, False, {
        'body': {'r': {0: Z, 0.6: [8, 0, 0], 0.75: [-24, 0, 0], 1.0: [16, 0, 0], 1.5: Z},
                 'p': {0: Z, 0.6: [0, -3.5, 2], 0.75: [0, 2, -2], 1.0: [0, 0, -2], 1.15: [0, -2, 0], 1.5: Z}},
        'leg_fl': {'r': {0: Z, 0.6: [25, 0, 0], 0.75: [-60, 0, 0], 1.0: [-30, 0, 0], 1.5: Z}},
        'leg_fr': {'r': {0: Z, 0.6: [25, 0, 0], 0.75: [-60, 0, 0], 1.0: [-30, 0, 0], 1.5: Z}},
        'leg_bl': {'r': {0: Z, 0.6: [-35, 0, 0], 0.75: [55, 0, 0], 1.0: [25, 0, 0], 1.5: Z}},
        'leg_br': {'r': {0: Z, 0.6: [-35, 0, 0], 0.75: [55, 0, 0], 1.0: [25, 0, 0], 1.5: Z}},
        'jaw': {'r': {0: Z, 0.75: [45, 0, 0], 1.0: [0, 0, 0], 1.5: Z}}})
    m.anim('tail', 1.2, False, {
        'body': {'r': {0: Z, 0.45: [0, -35, 0], 0.65: [0, 120, 0], 0.85: [0, 150, 0], 1.2: [0, 0, 0]}},
        'tail1': {'r': {0: Z, 0.45: [10, -35, 0], 0.65: [0, 40, 0], 1.2: Z}},
        'tail2': {'r': {0: Z, 0.45: [10, -35, 0], 0.65: [0, 45, 0], 1.2: Z}},
        'tail3': {'r': {0: Z, 0.45: [10, -35, 0], 0.65: [0, 50, 0], 1.2: Z}}})
    m.anim('hurt', 0.3, False, {'head': {'r': {0: Z, 0.08: [-18, 12, 0], 0.3: Z}}, 'body': {'p': {0: Z, 0.08: [0, 0, 1.5], 0.3: Z}}})
    m.anim('death', 1.0, 'hold', {
        'root': {'r': {0: Z, 0.6: [0, 0, 88], 1.0: [0, 0, 90]}, 'p': {0: Z, 0.6: [0, 2, 0], 1.0: [0, 1, 0]}},
        'jaw': {'r': {0: Z, 0.5: [38, 0, 0], 1.0: [20, 0, 0]}}, 'head': {'r': {0: Z, 1.0: [-25, 0, 0]}}})
    return m


# ------------------------------------------------------------------ Hollowmaw (den alpha)
def hollowmaw():
    m = Model('hollowmaw')
    m.bone('root', (0, 0, 0))
    hips = m.bone('hips', (0, 20, 8), 'root')
    m.cube(hips, 'hide', (14, 12, 12), (0, 20, 9))
    m.cube(hips, 'belly', (10, 3, 10), (0, 14, 9))
    chest = m.bone('chest', (0, 22, 4), 'hips')
    m.cube(chest, 'hide', (22, 18, 16), (0, 27, -3))
    m.cube(chest, 'belly', (14, 12, 3), (0, 24, -12))
    m.cube(chest, 'hide_d', (18, 8, 14), (0, 38, -1))
    for x, z, h, tilt in [(0, -2, 15, 0), (-6, -1, 11, -22), (6, -1, 11, 22), (0, 4, 11, 0), (-9, 3, 7, -38), (9, 3, 7, 38), (0, -8, 8, 0)]:
        m.cube(chest, 'crystal', (3, h, 3), (x, 40 + h / 2, z), rot=(24, 0, tilt), pivot=(x, 40, z))
    head = m.bone('head', (0, 30, -11), 'chest')
    m.cube(head, 'hide', (14, 11, 10), (0, 31, -16))
    m.cube(head, 'hide_d', (10, 6, 9), (0, 30, -25))
    m.cube(head, 'hide_d', (15, 3, 6), (0, 37, -19))
    m.cube(head, 'mouth', (8, 1, 8), (0, 27, -25))
    for s in (-1, 1):
        m.cube(head, 'eye', (3, 2, 1), (s * 4, 34, -21.5))
        m.cube(head, 'bone', (4, 4, 9), (s * 8, 37, -13), rot=(18, s * 38, 0), pivot=(s * 6, 37, -15))
        m.cube(head, 'bone', (3, 3, 8), (s * 12.5, 40, -8), rot=(38, s * 12, 0), pivot=(s * 11, 39, -10))
        for z, h in [(-29, 4), (-26, 3), (-23, 2)]:
            m.cube(head, 'claw', (1, h, 1), (s * 4, 27 - h / 2, z))
    jaw = m.bone('jaw', (0, 27, -17), 'head')
    m.cube(jaw, 'hide', (10, 4, 13), (0, 23, -23))
    m.cube(jaw, 'mouth', (8, 1, 11), (0, 25, -24))
    for s in (-1, 1):
        m.cube(jaw, 'claw', (2, 5, 2), (s * 4, 27, -28))
        m.cube(jaw, 'claw', (1, 2, 1), (s * 3, 26, -24))
    for s, n in ((1, 'l'), (-1, 'r')):
        x = s * 14
        arm = m.bone('arm_' + n, (s * 12, 32, -4), 'chest')
        m.cube(arm, 'hide', (9, 17, 9), (x, 25, -4))
        m.cube(arm, 'hide_d', (11, 7, 11), (x, 34, -4))
        m.cube(arm, 'crystal', (2, 8, 2), (s * 18, 39, -3), rot=(0, 0, s * 30), pivot=(s * 17, 35, -3))
        fore = m.bone('fore_' + n, (x, 17, -4), 'arm_' + n)
        m.cube(fore, 'hide', (8, 14, 8), (x, 10, -5))
        m.cube(fore, 'belly', (9, 7, 9), (x, 8, -5))
        hand = m.bone('hand_' + n, (x, 3, -5), 'fore_' + n)
        m.cube(hand, 'hide_d', (11, 5, 12), (x, 2.5, -7))
        for t in (-4, 0, 4):
            m.cube(hand, 'claw', (2, 3, 5), (x + t, 1.5, -15))
        leg = m.bone('leg_' + n, (s * 8, 19, 10), 'hips')
        m.cube(leg, 'hide', (7, 12, 9), (s * 9, 14, 10))
        low = m.bone('shin_' + n, (s * 9, 9, 12), 'leg_' + n)
        m.cube(low, 'hide_d', (5, 9, 5), (s * 9, 5.5, 13))
        m.cube(low, 'hide_d', (7, 3, 10), (s * 9, 1.5, 9))
        for t in (-2, 2):
            m.cube(low, 'claw', (1, 2, 3), (s * 9 + t, 1, 3))
    prev, z = 'hips', 15
    for i, (w, ln) in enumerate([(6, 9), (4, 9), (3, 8)]):
        t = m.bone(f'tail{i + 1}', (0, 22, z), prev)
        m.cube(t, 'hide', (w, w, ln), (0, 22, z + ln / 2))
        m.cube(t, 'crystal', (1, 4, 3), (0, 22 + w / 2 + 1, z + ln / 2), rot=(28, 0, 0))
        prev, z = f'tail{i + 1}', z + ln

    idle = {'chest': {'r': {0: Z, 1.25: [3, 0, 0], 2.5: Z}, 's': {0: [1, 1, 1], 1.25: [1.03, 1.03, 1.02], 2.5: [1, 1, 1]}},
            'head': {'r': {0: Z, 0.8: [4, 10, 0], 1.7: [2, -10, 0], 2.5: Z}},
            'jaw': {'r': {0: [6, 0, 0], 1.25: [16, 0, 0], 2.5: [6, 0, 0]}}}
    for i in range(1, 4):
        idle[f'tail{i}'] = {'r': {0: [-6, -9, 0], 1.25: [-6, 9, 0], 2.5: [-6, -9, 0]}}
    m.anim('idle', 2.5, True, idle)
    w = {'hips': {'p': {0: Z, 0.25: [0, 1.5, 0], 0.5: Z, 0.75: [0, 1.5, 0], 1.0: Z}},
         'chest': {'r': {0: [0, 5, 3], 0.5: [0, -5, -3], 1.0: [0, 5, 3]}},
         'head': {'r': {0: [2, -4, 0], 0.5: [2, 4, 0], 1.0: [2, -4, 0]}}}
    walk(w, [('arm_l', 0), ('leg_r', 0), ('arm_r', 0.5), ('leg_l', 0.5)], 1.0, 30)
    walk(w, [('fore_l', 0.3), ('fore_r', 0.8), ('shin_r', 0.3), ('shin_l', 0.8)], 1.0, 16)
    m.anim('walk', 1.0, True, w)
    # claw: right swipe (contact 0.7) then left swipe (contact 1.3)
    m.anim('claw', 2.0, False, {
        'chest': {'r': {0: Z, 0.55: [-8, -30, 0], 0.7: [12, 28, 0], 1.15: [-6, 36, 0], 1.3: [14, -26, 0], 1.6: [10, -22, 0], 2.0: Z}},
        'arm_r': {'r': {0: Z, 0.55: [-110, -20, 25], 0.7: [-55, 40, -20], 1.0: [-20, 30, -10], 2.0: Z}},
        'fore_r': {'r': {0: Z, 0.55: [-55, 0, 0], 0.7: [-10, 0, 0], 2.0: Z}},
        'arm_l': {'r': {0: Z, 0.9: [-40, 0, -10], 1.15: [-110, 20, -25], 1.3: [-55, -40, 20], 1.6: [-20, -30, 10], 2.0: Z}},
        'fore_l': {'r': {0: Z, 1.15: [-55, 0, 0], 1.3: [-10, 0, 0], 2.0: Z}},
        'jaw': {'r': {0: Z, 0.55: [30, 0, 0], 0.8: [8, 0, 0], 1.15: [30, 0, 0], 2.0: Z}}})
    # charge: paw the ground 0.9s, then run head-down until 1.9
    ch = {'chest': {'r': {0: Z, 0.8: [14, 0, 0], 1.9: [24, 0, 0], 2.4: Z}},
          'head': {'r': {0: Z, 0.8: [22, 0, 0], 1.9: [14, 0, 0], 2.4: Z}},
          'arm_r': {'r': {0: Z, 0.2: [-50, 0, 0], 0.4: [30, 0, 0], 0.55: [-50, 0, 0], 0.75: [30, 0, 0], 0.9: Z,
                          1.05: [-55, 0, 0], 1.2: [45, 0, 0], 1.35: [-55, 0, 0], 1.5: [45, 0, 0], 1.65: [-55, 0, 0], 1.8: [45, 0, 0], 2.4: Z}},
          'arm_l': {'r': {0: Z, 0.9: Z, 1.05: [45, 0, 0], 1.2: [-55, 0, 0], 1.35: [45, 0, 0], 1.5: [-55, 0, 0], 1.65: [45, 0, 0], 1.8: [-55, 0, 0], 2.4: Z}},
          'leg_r': {'r': {0: Z, 0.9: Z, 1.05: [30, 0, 0], 1.35: [-30, 0, 0], 1.65: [30, 0, 0], 2.4: Z}},
          'leg_l': {'r': {0: Z, 0.9: Z, 1.05: [-30, 0, 0], 1.35: [30, 0, 0], 1.65: [-30, 0, 0], 2.4: Z}},
          'jaw': {'r': {0: Z, 0.8: [26, 0, 0], 2.0: [34, 0, 0], 2.4: Z}}}
    m.anim('charge', 2.4, False, ch)
    m.anim('howl', 2.2, False, {
        'chest': {'r': {0: Z, 0.5: [18, 0, 0], 0.9: [-26, 0, 0], 1.7: [-24, 0, 0], 2.2: Z},
                  's': {0: [1, 1, 1], 0.9: [1.1, 1.08, 1.05], 1.7: [1.08, 1.06, 1.04], 2.2: [1, 1, 1]}},
        'head': {'r': {0: Z, 0.5: [20, 0, 0], 0.9: [-40, 0, 0], 1.7: [-36, 0, 0], 2.2: Z}},
        'jaw': {'r': {0: Z, 0.9: [58, 0, 0], 1.05: [46, 0, 0], 1.2: [58, 0, 0], 1.7: [50, 0, 0], 2.2: Z}},
        'arm_r': {'r': {0: Z, 0.9: [-10, 0, -34], 1.7: [-10, 0, -34], 2.2: Z}},
        'arm_l': {'r': {0: Z, 0.9: [-10, 0, 34], 1.7: [-10, 0, 34], 2.2: Z}}})
    # leap slam: crouch 0.8, airborne to 1.4 (impact)
    m.anim('leap', 2.3, False, {
        'root': {'p': {0: Z, 0.8: Z, 1.1: [0, 22, 0], 1.4: Z, 2.3: Z}},
        'hips': {'p': {0: Z, 0.8: [0, -5, 0], 1.1: [0, 0, 0], 1.4: [0, -6, 0], 1.9: [0, -4, 0], 2.3: Z}},
        'chest': {'r': {0: Z, 0.8: [20, 0, 0], 1.1: [-24, 0, 0], 1.4: [30, 0, 0], 1.9: [22, 0, 0], 2.3: Z}},
        'arm_r': {'r': {0: Z, 0.8: [25, 0, 0], 1.1: [-160, 0, 0], 1.4: [-40, 0, 0], 2.3: Z}},
        'arm_l': {'r': {0: Z, 0.8: [25, 0, 0], 1.1: [-160, 0, 0], 1.4: [-40, 0, 0], 2.3: Z}},
        'leg_r': {'r': {0: Z, 0.8: [-30, 0, 0], 1.1: [40, 0, 0], 1.4: [-30, 0, 0], 2.3: Z}},
        'leg_l': {'r': {0: Z, 0.8: [-30, 0, 0], 1.1: [40, 0, 0], 1.4: [-30, 0, 0], 2.3: Z}},
        'jaw': {'r': {0: Z, 1.1: [40, 0, 0], 1.4: [5, 0, 0], 2.3: Z}}})
    m.anim('death', 2.0, 'hold', {
        'hips': {'p': {0: Z, 0.7: [0, -5, 0], 1.5: [0, -11, 0], 2.0: [0, -11, 0]}},
        'chest': {'r': {0: Z, 0.6: [-22, 0, 0], 1.5: [34, 0, 0], 2.0: [34, 0, 0]}},
        'head': {'r': {0: Z, 0.6: [-36, 0, 0], 1.5: [20, 12, 0], 2.0: [20, 12, 0]}},
        'jaw': {'r': {0: Z, 0.6: [50, 0, 0], 2.0: [22, 0, 0]}},
        'arm_r': {'r': {0: Z, 1.5: [-62, 0, -30], 2.0: [-62, 0, -30]}},
        'arm_l': {'r': {0: Z, 1.5: [-62, 0, 30], 2.0: [-62, 0, 30]}},
        'leg_r': {'r': {0: Z, 1.5: [-55, 0, 0], 2.0: [-55, 0, 0]}},
        'leg_l': {'r': {0: Z, 1.5: [-55, 0, 0], 2.0: [-55, 0, 0]}}})
    return m


# ------------------------------------------------------------------ Gatewarden (shrine guardian)
def warden():
    """The approved knight. Authored facing +Z (as in the concept), mirrored to -Z on the way in."""
    m = Model('gatewarden')
    pos = {}

    def bone(name, rel, parent=None):
        base = pos.get(parent, (0, 0, 0))
        p = (base[0] + rel[0], base[1] + rel[1], base[2] + rel[2])
        pos[name] = p
        m.bone(name, (p[0], p[1], -p[2]), parent)
        return name

    def box(b, mat, w, h, d, x, y, z, rx=0, ry=0, rz=0):
        p = pos[b]
        at = (p[0] + x, p[1] + y, -(p[2] + z))
        rot = None
        if rx or ry or rz:
            rot = (math.degrees(rx), -math.degrees(ry), -math.degrees(rz))
        bb = next(q for q in m.bones if q['name'] == b)
        m.cube(bb, mat, (max(1, round(w)), max(1, round(h)), max(1, round(d))), at, rot=rot)

    root = bone('root', (0, 0, 0))
    hips = bone('hips', (0, 46, 0), root)
    box(hips, 'iron_d', 22, 9, 14, 0, 0, 0); box(hips, 'leather', 24, 4, 16, 0, 4, 0)
    box(hips, 'gold', 8, 7, 2, 0, 3, 8.5); box(hips, 'glow', 3, 3, 1, 0, 3, 10)
    skirt = bone('skirt', (0, -1, 8), hips)
    box(skirt, 'cloth', 12, 24, 2, 0, -12, 0); box(skirt, 'gold', 12, 2, 2, 0, -23, 0.5)
    for s in (-1, 1):
        box(hips, 'iron', 9, 15, 3, s * 11, -7, 6, -.08, 0, s * .14); box(hips, 'iron', 4, 13, 13, s * 13, -6, -1, 0, 0, s * .18)
    for s, n in ((-1, 'r'), (1, 'l')):
        leg = bone('leg_' + n, (s * 8, -2, 0), hips)
        box(leg, 'iron_d', 10, 20, 11, 0, -9, 0); box(leg, 'iron', 11, 13, 4, 0, -9, 5)
        shin = bone('shin_' + n, (0, -20, 0), leg)
        box(shin, 'steel', 11, 8, 8, 0, 0, 4); box(shin, 'gold', 5, 5, 2, 0, 0, 9, 0, 0, math.pi / 4)
        box(shin, 'iron', 12, 19, 12, 0, -11, 0); box(shin, 'steel', 4, 17, 2, 0, -11, 6.5); box(shin, 'iron_d', 14, 4, 14, 0, -18, 0)
        box(shin, 'iron', 13, 7, 18, 0, -21, 2); box(shin, 'steel', 10, 5, 4, 0, -22, 12)
    chest = bone('chest', (0, 6, 0), hips)
    box(chest, 'iron_d', 18, 10, 12, 0, 3, 0)
    for i in range(3):
        box(chest, 'iron', 17 - i, 3, 13, 0, i * 3.4, .3)
    box(chest, 'iron', 34, 22, 20, 0, 19, 0); box(chest, 'steel', 28, 7, 4, 0, 26, 10); box(chest, 'steel', 22, 9, 3, 0, 16, 10.5)
    box(chest, 'gold', 36, 3, 22, 0, 9, 0); box(chest, 'glow', 5, 5, 1, 0, 21, 12.4, 0, 0, math.pi / 4)
    box(chest, 'iron_d', 26, 8, 18, 0, 32, -1); box(chest, 'iron_d', 12, 12, 6, 0, 20, -12); box(chest, 'glow', 6, 6, 2, 0, 20, -15.5)
    prev = chest
    for i in range(4):
        c = bone(f'cape{i + 1}', (0, 32, -12) if i == 0 else (0, -15, 0), prev)
        box(c, 'cloth', 30 + i * 3, 16, 1, 0, -7.5, -0.4 * i)
        prev = c
    head = bone('head', (0, 34, 2), chest)
    box(head, 'iron', 15, 15, 15, 0, 8, 0); box(head, 'iron_d', 17, 4, 17, 0, 15, 0); box(head, 'steel', 13, 5, 3, 0, 2, 8)
    box(head, 'gold', 2, 14, 3, 0, 9, 8.5); box(head, 'iron_d', 13, 2, 1, 0, 10, 8)
    for s in (-1, 1):
        box(head, 'eye', 5, 2, 1, s * 4, 10, 8.6)
        box(head, 'bone', 8, 5, 5, s * 11, 12, -1, 0, 0, s * .3)
        box(head, 'bone', 4, 9, 4, s * 16, 17, -1, 0, 0, -s * .35)
        box(head, 'bone', 3, 8, 3, s * 18, 24, -1)
    for i in range(-2, 3):
        box(head, 'gold', 2, 9 if i == 0 else 5 if abs(i) == 1 else 7, 2, i * 3.6, 21 if i == 0 else 19 if abs(i) == 1 else 20, 6)
    for s, n in ((-1, 'r'), (1, 'l')):
        a = bone('arm_' + n, (s * 22, 28, 0), chest)
        box(a, 'iron', 20, 11, 22, s * 3, 4, 0); box(a, 'gold', 22, 3, 24, s * 3, -1, 0); box(a, 'steel', 16, 6, 18, s * 4, 11, 0)
        for i in (-1, 0, 1):
            box(a, 'bone', 3, 12 if i == 0 else 8, 3, s * (8 + abs(i)), 18 if i == 0 else 15, i * 6, 0, 0, -s * .45)
        box(a, 'iron_d', 9, 16, 10, s * 2, -10, 0)
        f = bone('fore_' + n, (s * 2, -20, 0), a)
        box(f, 'steel', 11, 7, 11, 0, 1, 0); box(f, 'iron', 13, 18, 13, 0, -9, 0); box(f, 'gold', 14, 3, 14, 0, -3, 0); box(f, 'glow', 3, 11, 1, 0, -10, 7)
        hd = bone('hand_' + n, (0, -20, 0), f)
        box(hd, 'iron_d', 12, 10, 12, 0, -3, 0)
    sword = bone('sword', (0, -4, 0), 'hand_r')
    box(sword, 'leather', 4, 4, 18, 0, 0, 1); box(sword, 'gold', 6, 6, 5, 0, 0, -10); box(sword, 'gold', 6, 22, 5, 0, 0, 12)
    box(sword, 'glow', 4, 4, 7, 0, 0, 12); box(sword, 'steel', 3, 13, 50, 0, 0, 40); box(sword, 'iron_d', 4, 3, 48, 0, 0, 39)
    for i in range(6):
        box(sword, 'glow', 5, 1, 4, 0, 0, 21 + i * 8)
    box(sword, 'steel', 3, 9, 6, 0, 0, 68); box(sword, 'steel', 3, 5, 5, 0, 0, 73.5)
    sh = bone('shield', (9, -12, 3), 'fore_l')
    box(sh, 'iron_d', 4, 46, 28, 0, 0, 0); box(sh, 'iron', 2, 40, 22, 2.6, 0, 0); box(sh, 'gold', 3, 48, 3, 0, 0, 14.5); box(sh, 'gold', 3, 48, 3, 0, 0, -14.5)
    box(sh, 'gold', 3, 3, 30, 0, 23.5, 0); box(sh, 'iron_d', 4, 8, 18, 0, -27, 0); box(sh, 'gold', 2, 12, 12, 4, 3, 0, math.pi / 4); box(sh, 'glow', 2, 6, 6, 5, 3, 0, math.pi / 4)

    def pose(p):
        """Concept pose (radians, +Z facing) -> animation rotation in degrees."""
        return [math.degrees(p[0]), -math.degrees(p[1]), -math.degrees(p[2])]

    GUARD = dict(arm_r=[-.12, 0, -.16], fore_r=[-.55, 0, 0], hand_r=[.95, 0, 0], arm_l=[-.1, 0, .17], fore_l=[-.35, 0, 0],
                 leg_r=[0, 0, -.04], leg_l=[0, 0, .04], head=[.05, 0, 0], chest=[0, 0, 0], shin_r=[0, 0, 0], shin_l=[0, 0, 0])
    KNEEL = dict(GUARD, chest=[.3, 0, 0], head=[.55, 0, 0], arm_r=[-.75, 0, -.12], fore_r=[-.55, 0, 0], hand_r=[1.25, 0, 0],
                 arm_l=[-.2, 0, .2], leg_r=[-1.45, 0, -.04], shin_r=[1.5, 0, 0], leg_l=[.1, 0, .04], shin_l=[1.55, 0, 0])

    def clip(name, length, loop, keys):
        tracks = {}
        for t, (p, y) in keys.items():
            for b, v in p.items():
                tracks.setdefault(b, {}).setdefault('r', {})[t] = pose(v)
            tracks.setdefault('hips', {}).setdefault('p', {})[t] = [0, y, 0]
        for i in range(1, 5):
            tracks[f'cape{i}'] = {'r': {0: [-6, 0, 0], round(length / 2, 3): [-11 - i, 0, 0], length: [-6, 0, 0]}}
        m.anim(name, length, loop, tracks)

    g = lambda **o: dict(GUARD, **o)
    clip('dormant', 4.0, True, {0: (KNEEL, -19), 2.0: (dict(KNEEL, chest=[.33, 0, 0]), -19.6), 4.0: (KNEEL, -19)})
    clip('rise', 2.5, False, {0: (KNEEL, -19), 0.6: (dict(KNEEL, head=[-.2, 0, 0]), -19), 1.8: (g(chest=[.15, 0, 0]), -3), 2.5: (GUARD, 0)})
    clip('idle', 3.2, True, {0: (GUARD, 0), 1.6: (g(chest=[.04, 0, 0], head=[.1, .22, 0]), -1.4), 3.2: (GUARD, 0)})
    up = g(chest=[-.3, -.25, 0], head=[-.15, .15, 0], arm_r=[-2.75, 0, -.2], fore_r=[-.7, 0, 0], hand_r=[.2, 0, 0], arm_l=[-.5, 0, .5])
    down = g(chest=[.55, .15, 0], head=[-.3, 0, 0], arm_r=[-1.05, 0, -.06], fore_r=[-.1, 0, 0], hand_r=[1.14, 0, 0], arm_l=[.35, 0, .45],
             leg_r=[-.55, 0, -.06], shin_r=[.75, 0, 0], leg_l=[.3, 0, .06], shin_l=[.35, 0, 0])
    clip('slam', 2.8, False, {0: (GUARD, 0), 0.95: (up, 2), 1.15: (up, 2), 1.35: (down, -8), 2.05: (down, -8), 2.8: (GUARD, 0)})
    return m


# ------------------------------------------------------------------ Gate
def gate():
    m = Model('gate')
    m.bone('root', (0, 0, 0))
    disc = m.bone('disc', (0, 28, 0), 'root')
    for w, h, z, mat in [(20, 46, 0, 'gate'), (30, 36, 0.3, 'gate'), (36, 22, 0.6, 'gate'), (14, 52, 0.9, 'gate')]:
        m.cube(disc, mat, (w, h, 1), (0, 28, z))
    core = m.bone('core', (0, 28, -1), 'root')
    m.cube(core, 'gate_c', (12, 24, 1), (0, 28, -1.2))
    m.cube(core, 'gate_c', (18, 14, 1), (0, 28, -0.9))
    for ring, (n, rx, ry, sz) in enumerate([(14, 24, 31, 5), (9, 29, 38, 3)]):
        b = m.bone(f'ring{ring}', (0, 28, 0), 'root')
        for i in range(n):
            a = 2 * math.pi * i / n + ring * 0.3
            x, y = math.cos(a) * rx, 28 + math.sin(a) * ry
            m.cube(b, 'rock' if ring == 0 else 'crystal', (sz, sz + 3 * (i % 2), sz - 1), (x, y, ring * 1.5),
                   rot=(0, 0, math.degrees(a) - 90))
    spin = {'ring0': {'p': {0: Z, 1: [0, 1.2, 0], 2: Z, 3: [0, -1.2, 0], 4: Z}},
            'ring1': {'r': {0: Z, 2: [0, 0, 4], 4: Z}, 'p': {0: Z, 1: [0, -1.5, 0], 3: [0, 1.5, 0], 4: Z}},
            'disc': {'s': {0: [1, 1, 1], 2: [1.05, 0.97, 1], 4: [1, 1, 1]}},
            'core': {'s': {0: [1, 1, 1], 1: [1.18, 1.1, 1], 2: [0.92, 0.95, 1], 3: [1.12, 1.06, 1], 4: [1, 1, 1]}}}
    m.anim('idle', 4.0, True, spin)
    zero, one = [0.02, 0.02, 1], [1, 1, 1]
    m.anim('open', 1.2, 'hold', {'disc': {'s': {0: zero, 0.5: zero, 1.0: [1.15, 1.15, 1], 1.2: one}},
                                 'core': {'s': {0: zero, 0.3: zero, 0.8: [1.4, 1.4, 1], 1.2: one}},
                                 'ring0': {'s': {0: [0, 0, 0], 0.6: [1.12, 1.12, 1.12], 0.9: one}},
                                 'ring1': {'s': {0: [0, 0, 0], 0.4: [0, 0, 0], 1.1: one}}})
    return m


ALL = [gloomfang(), hollowmaw(), warden(), gate()]
