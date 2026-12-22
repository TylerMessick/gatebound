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
    m = Model('gloomfang', tex=2)
    m.bone('root', (0, 0, 0))
    body = m.bone('body', (0, 12, 0), 'root')
    m.cube(body, 'fur', (9, 9, 9), (0, 12.4, -4), rot=(-8, 0, 0))
    m.cube(body, 'fur_d', (7, 3, 8), (0, 7.4, -4.4), rot=(-10, 0, 0))
    m.cube(body, 'fur', (8, 5, 7), (0, 17, -4.4), rot=(-12, 0, 0))
    m.cube(body, 'fur_d', (6, 6, 7), (0, 13, 2.8), rot=(6, 0, 0))
    m.cube(body, 'fur', (8, 8, 7), (0, 13, 7.6), rot=(12, 0, 0))
    for s in (-1, 1):  # exposed ribs on the starved waist
        for z in (1, 3, 5):
            m.cube(body, 'skull', (1, 5, 1), (s * 3.1, 12.4, z), rot=(14, 0, s * -10))
        m.cube(body, 'mane', (1, 6, 7), (s * 4.7, 15, -4), rot=(-14, 0, s * -14))
    for i, (z, y, w, h) in enumerate([(-8, 19.6, 6, 6), (-5.6, 20.4, 8, 6), (-3, 19.8, 7, 6), (-0.4, 17.8, 5, 5), (6, 17.4, 5, 4), (8.6, 17, 4, 4)]):
        m.cube(body, 'mane', (w, h, 1), (0, y, z), rot=(-58, 0, 0))
    for z, y, ln, w in [(-6.5, 19, 7, 3), (-3.4, 19, 9, 3), (-.2, 17.5, 7, 3), (3, 15.5, 5, 2), (6.4, 16.4, 5, 2)]:
        m.spike(body, 'shard', (0, y, z), (0, 1, .75), ln, w)
    neck = m.bone('neck', (0, 14.5, -7), 'body')
    m.cube(neck, 'fur', (6, 7, 7), (0, 14.8, -9), rot=(22, 0, 0))
    for s in (-1, 1):
        m.cube(neck, 'mane', (1, 8, 6), (s * 3.8, 14, -8.4), rot=(-10, s * 16, s * -12))
    m.cube(neck, 'mane', (5, 6, 1), (0, 10.4, -10.6), rot=(-16, 0, 0))
    head = m.bone('head', (0, 16, -11), 'neck')
    m.cube(head, 'fur', (7, 6, 6), (0, 16.2, -13.2))
    m.cube(head, 'skull', (6, 2, 7), (0, 20, -13.4))
    m.cube(head, 'skull', (4, 2, 7), (0, 17.4, -19.6))
    m.cube(head, 'skull', (2, 1, 5), (0, 18.8, -19.6))
    m.cube(head, 'fur_d', (3, 3, 6), (0, 15, -19))
    m.cube(head, 'dark', (2, 1, 1), (0, 17.4, -23))
    for s in (-1, 1):
        m.cube(head, 'skull', (1, 3, 5), (s * 3.8, 14.8, -13.8))
        m.cube(head, 'skull', (3, 1, 3), (s * 2.9, 19.4, -17.6), rot=(0, 0, s * -20))
        m.cube(head, 'dark', (2, 2, 1), (s * 2.9, 17.6, -16.2))
        m.cube(head, 'glare', (2, 1, 1), (s * 3.1, 17.7, -16.7), rot=(0, 0, s * -18))
        m.cube(head, 'glare', (1, 1, 1), (s * 3.3, 17.8, -15.6))
        m.seg(head, 'fur', (s * 2.8, 18.5, -11.4), (s * 4.4, 22.5, -8.6), 3, 2)
        m.seg(head, 'fur_d', (s * 4.2, 22, -9), (s * 4.9, 25, -5.8), 2, 1)
        for z, h in ((-21.4, 2), (-19.8, 1), (-18.2, 2), (-16.8, 1)):
            m.cube(head, 'tooth', (1, h, 1), (s * 1.3, 13.8 - h / 2, z))
    jaw = m.bone('jaw', (0, 14, -14), 'head')
    m.cube(jaw, 'fur_d', (4, 2, 7), (0, 11, -17.4))
    m.cube(jaw, 'flesh', (1, 1, 6), (0, 12.2, -17.4))
    m.cube(jaw, 'skull', (3, 2, 2), (0, 10.9, -21.4))
    m.cube(jaw, 'mane', (3, 3, 1), (0, 9, -16.2), rot=(-20, 0, 0))
    for s in (-1, 1):
        m.cube(jaw, 'tooth', (1, 4, 1), (s * 2.3, 13, -20.6))
        m.cube(jaw, 'tooth', (1, 1, 1), (s * 2.2, 12.3, -18.6))
    for name, s, front in (('leg_fl', 1, True), ('leg_fr', -1, True), ('leg_bl', 1, False), ('leg_br', -1, False)):
        if front:
            x = s * 4.9
            leg = m.bone(name, (s * 4.4, 12.5, -5), 'body')
            m.cube(leg, 'fur', (4, 8, 6), (x, 10.6, -4.6), rot=(14, 0, 0))
            m.cube(leg, 'mane', (1, 5, 5), (s * 6.7, 12, -4.4), rot=(-10, 0, s * -10))
            low = m.bone(name + '_low', (x, 7, -4), name)
            m.cube(low, 'fur_d', (3, 9, 3), (x, 3, -4), rot=(-6, 0, 0))
            m.cube(low, 'mane', (1, 4, 2), (x, 5, -2), rot=(20, 0, 0))
            foot, fz = m.bone(name + '_foot', (x, -1, -4.4), name + '_low'), -5.4
        else:
            x = s * 4.4
            leg = m.bone(name, (s * 3.8, 13.5, 7.4), 'body')
            m.cube(leg, 'fur', (4, 9, 7), (x, 11, 6.8), rot=(-20, 0, 0))
            low = m.bone(name + '_low', (x, 7.4, 5), name)
            m.cube(low, 'fur_d', (3, 9, 3), (x, 4, 7.6), rot=(34, 0, 0))
            foot, fz = m.bone(name + '_foot', (x, .4, 10), name + '_low'), 4.4 + 3.4
            m.cube(foot, 'fur_d', (2, 5, 2), (x, .2, 9.6), rot=(-14, 0, 0))
        m.cube(foot, 'fur', (4, 2, 5), (x, -2, fz))
        for t in (-1.3, 0, 1.3):
            m.cube(foot, 'tooth', (1, 1, 2), (x + t, -2.3, fz - 3.2), rot=(14, 0, 0))
    prev, z = 'body', 10
    for i, (w, ln) in enumerate([(4, 7), (3, 7), (2, 7)]):
        t = m.bone(f'tail{i + 1}', (0, 14.5, z), prev)
        m.cube(t, 'fur', (w, w, ln), (0, 14.5, z + ln / 2))
        m.cube(t, 'mane', (w + 1, 5 - i, 1), (0, 14.5 + w / 2, z + ln * .6), rot=(-64, 0, 0))
        m.cube(t, 'mane', (1, 4 - i, 5), (0, 14.5 - w / 2 - 1, z + ln * .5))
        if i == 2:
            m.cube(t, 'shard', (1, 5, 4), (0, 14.5, z + ln + 1))
            m.cube(t, 'shard', (1, 3, 4), (0, 14.9, z + ln + 4.4))
            m.cube(t, 'shard', (1, 1, 3), (0, 15.4, z + ln + 7.4))
            for s in (-1, 1):
                m.spike(t, 'shard', (0, 14.5, z + ln - 1), (s * .8, .2, 1), 5, 2)
        prev, z = f'tail{i + 1}', z + ln
    for b in m.bones[1:]:  # stand it up on the longer legs
        b['pivot'][1] += 3
        for c in b['cubes']:
            c['origin'][1] += 3
            if 'pivot' in c:
                c['pivot'] = [c['pivot'][0], c['pivot'][1] + 3, c['pivot'][2]]

    idle = {'body': {'p': {0: Z, 1: [0, -0.5, 0], 2: Z}}, 'head': {'r': {0: Z, 0.7: [3, 8, 0], 1.4: [2, -8, 0], 2: Z}},
            'jaw': {'r': {0: [4, 0, 0], 1: [12, 0, 0], 2: [4, 0, 0]}}}
    for i in range(1, 4):
        idle[f'tail{i}'] = {'r': {0: [8, -8, 0], 1: [8, 8, 0], 2: [8, -8, 0]}}
    m.anim('idle', 2.0, True, idle)
    w = {'body': {'p': {0: Z, 0.15: [0, 0.8, 0], 0.3: Z, 0.45: [0, 0.8, 0], 0.6: Z}},
         'head': {'r': {0: [4, 0, 0], 0.3: [-2, 0, 0], 0.6: [4, 0, 0]}}}
    walk(w, [('leg_fl', 0), ('leg_br', 0), ('leg_fr', 0.5), ('leg_bl', 0.5)], 0.6, 30)
    walk(w, [('leg_fl_low', 0.25), ('leg_br_low', 0.25), ('leg_fr_low', 0.75), ('leg_bl_low', 0.75)], 0.6, 18)
    for leg in ('leg_fl', 'leg_fr', 'leg_bl', 'leg_br'):  # paws stay level with the ground
        a, b = w[leg]['r'], w[leg + '_low']['r']
        w[leg + '_foot'] = {'r': {t: [-.85 * (a[t][0] + b[t][0]), 0, 0] for t in a}}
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
        'leg_fl': {'r': {0: Z, 0.6: [25, 0, 0], 0.75: [-52, 0, 0], 1.0: [-30, 0, 0], 1.5: Z}},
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
    YO, YI = 46, 14  # claw: arm held wide of the head, then across the front
    m = Model('hollowmaw', tex=2)
    m.bone('root', (0, 0, 0))
    hips = m.bone('hips', (0, 20, 8), 'root')
    m.cube(hips, 'fur', (15, 13, 13), (0, 21, 10.5), rot=(10, 0, 0))
    m.cube(hips, 'fur_d', (12, 12, 11), (0, 21.5, 2))
    m.cube(hips, 'fur_d', (9, 3, 16), (0, 15, 5))
    for s in (-1, 1):
        for i, z in enumerate((-1.5, 1.5, 4.5)):
            m.cube(hips, 'skull', (1, 9 - i, 2), (s * 6.4, 21.6, z), rot=(10, 0, s * -9))
    for z, y in ((7, 28.4), (11, 27.6), (15, 25.4)):
        m.cube(hips, 'mane', (10, 7, 1), (0, y, z), rot=(-62, 0, 0))
    chest = m.bone('chest', (0, 22, 4), 'hips')
    m.cube(chest, 'fur', (22, 18, 16), (0, 29, -4), rot=(-6, 0, 0))
    m.cube(chest, 'fur_d', (16, 12, 4), (0, 24.6, -12.2), rot=(-10, 0, 0))
    m.cube(chest, 'fur', (19, 9, 14), (0, 40, -2.4), rot=(-14, 0, 0))
    m.cube(chest, 'fur_d', (13, 5, 10), (0, 45, -.6), rot=(-20, 0, 0))
    for rad, z, w, h, mat, lean in ((15, -7, 6, 12, 'fur', -30), (12.5, -11.4, 6, 11, 'mane', -22)):  # two-layer ruff
        for i, a in enumerate(range(-132, 133, 24)):
            q = math.radians(a)
            m.cube(chest, mat, (w, h, 1), (math.sin(q) * rad, 31 + math.cos(q) * rad, z + (i % 2) * 1.5), rot=(lean, 0, a))
    for x, y, z, d, ln, w in [(0, 45, -1, (0, 1, .55), 19, 6), (-5, 44, -3, (-.5, 1, .4), 14, 5), (5, 44, -3, (.5, 1, .4), 15, 5),
                              (-3, 44, 4, (-.3, 1, 1), 13, 4), (4, 43, 5, (.4, 1, 1.1), 12, 4), (-9, 42, 0, (-1, .9, .4), 10, 4),
                              (9, 42, 0, (1, .9, .4), 9, 4), (0, 37, 7, (0, .8, 1), 9, 3)]:
        m.spike(chest, 'shard', (x, y, z), d, ln, w)
    head = m.bone('head', (0, 31, -12), 'chest')
    m.cube(head, 'fur', (13, 11, 10), (0, 31.4, -17))
    m.cube(head, 'skull', (12, 3, 10), (0, 38.3, -17.4))
    m.cube(head, 'skull', (8, 2, 7), (0, 40.7, -15.4))
    m.cube(head, 'skull', (8, 4, 11), (0, 33, -26.5))      # snout
    m.cube(head, 'skull', (4, 1, 9), (0, 35.4, -26))       # nose ridge
    m.cube(head, 'skull', (6, 3, 1), (0, 33.2, -32.4))     # nose tip
    m.cube(head, 'skull', (7, 2, 9), (0, 30.1, -26.4))     # upper jaw
    m.cube(head, 'flesh', (5, 1, 8), (0, 28.8, -26.2))
    m.cube(head, 'tooth', (1, 2, 1), (0, 28.3, -30.2))
    for s in (-1, 1):
        m.cube(head, 'dark', (2, 2, 1), (s * 1.6, 33.1, -32.7))
        m.cube(head, 'skull', (2, 5, 8), (s * 7.2, 30, -18))
        m.cube(head, 'skull', (2, 3, 5), (s * 5.1, 30.6, -24.2))
        m.cube(head, 'dark', (4, 4, 1), (s * 6, 34.4, -22.3))
        m.cube(head, 'glare', (3, 2, 1), (s * 5.8, 34.3, -22.8), rot=(0, 0, s * -16))
        m.cube(head, 'skull', (6, 2, 3), (s * 4.6, 37.5, -23.9), rot=(0, 0, s * -16))
        for i, z in enumerate((-28.2, -26.4, -24.6, -22.8)):
            h = (3, 2, 3, 2)[i]
            m.cube(head, 'tooth', (1, h, 1), (s * 2.9, 29.4 - h / 2, z))
        m.cube(head, 'tooth', (2, 4, 2), (s * 2.7, 27.9, -30.6))
        m.cube(head, 'tooth', (1, 2, 1), (s * 2.7, 25.1, -30.6))
        m.seg(head, 'fur', (s * 6.6, 36, -14), (s * 11, 33.4, -9), 4, 2)
        hp = [(s * 5, 38.5, -16), (s * 11, 42, -14.4), (s * 16.4, 42.4, -18), (s * 18.4, 40.4, -24.6), (s * 16.6, 40.6, -31), (s * 14, 43, -34.4)]
        ws = (6, 5, 4, 3, 2)
        for i in range(5 if s > 0 else 2):
            m.seg(head, 'skull', hp[i], hp[i + 1], ws[i])
        if s < 0:  # the broken horn regrew as crystal
            m.spike(head, 'shard', hp[2], (-.35, .5, -1), 11, 4)
            m.spike(head, 'shard', hp[2], (-1, .5, -.3), 7, 3)
            m.spike(head, 'shard', hp[2], (.2, 1, -.4), 6, 2)
    jaw = m.bone('jaw', (0, 28, -17), 'head')
    m.cube(jaw, 'fur_d', (9, 4, 12), (0, 23.6, -22.6))
    m.cube(jaw, 'skull', (8, 3, 4), (0, 23.2, -27.8))
    m.cube(jaw, 'skull', (10, 2, 7), (0, 23.8, -20.4))
    m.cube(jaw, 'flesh', (5, 1, 9), (0, 25.8, -23.4))
    m.cube(jaw, 'shard', (4, 1, 1), (0, 26.4, -18.6))
    for z, h in ((-25.4, 6), (-21.4, 5)):
        m.cube(jaw, 'mane', (7, h, 1), (0, 22.2 - h / 2, z), rot=(-26, 0, 0))
    for s in (-1, 1):
        m.seg(jaw, 'tooth', (s * 4.8, 23.8, -28), (s * 5.6, 28, -28.8), 2)
        m.seg(jaw, 'tooth', (s * 5.6, 28.4, -28.9), (s * 5.8, 30.6, -29), 1)
        for z in (-25.4, -23.4):
            m.cube(jaw, 'tooth', (1, 2, 1), (s * 3.9, 26.2, z))
    for s, n in ((1, 'l'), (-1, 'r')):
        x = s * 15
        arm = m.bone('arm_' + n, (s * 12, 33, -4), 'chest')
        m.cube(arm, 'fur', (10, 11, 12), (s * 14, 34.4, -4), rot=(0, 0, s * 10))
        m.cube(arm, 'fur', (8, 14, 9), (x, 24.6, -4), rot=(4, 0, 0))
        for i, (y, w) in enumerate(((36, 11), (32, 10), (28, 8))):
            m.cube(arm, 'mane' if i != 1 else 'fur', (1, 8, w), (s * (19.6 - i * .4), y, -4), rot=(0, 0, s * -14))
        m.spike(arm, 'shard', (s * 16, 39, -5), (s * .9, 1, .1), 10, 4)
        m.spike(arm, 'shard', (s * 15, 38.6, -.4), (s * .6, 1, .6), 8, 3)
        fore = m.bone('fore_' + n, (x, 18.4, -4), 'arm_' + n)
        m.cube(fore, 'fur_d', (8, 15, 8), (x, 11.4, -4.6), rot=(4, 0, 0))
        for y, w in ((15.4, 10), (11, 11), (6.6, 12)):
            m.cube(fore, 'stone_v', (w, 4, w), (x, y, -4.8), rot=(6, 0, s * -3))
        m.spike(fore, 'shard', (s * 19.6, 13, -3), (s, .9, .5), 8, 3)
        m.spike(fore, 'shard', (s * 20, 8.6, -4), (s, .7, .3), 6, 3)
        hand = m.bone('hand_' + n, (x, 4, -5), 'fore_' + n)
        m.cube(hand, 'fur_d', (11, 5, 10), (x, 2.6, -6.4))
        m.cube(hand, 'stone', (9, 2, 7), (x, 5.2, -7.4), rot=(10, 0, 0))
        for t in (-4, 0, 4):
            m.cube(hand, 'fur_d', (3, 4, 5), (x + t, 2.1, -12.4), rot=(10, 0, 0))
            m.seg(hand, 'tooth', (x + t, 2.6, -14.2), (x + t, 1.6, -18.4), 2)
            m.seg(hand, 'tooth', (x + t, 1.7, -18), (x + t, .5, -20.6), 1)
        m.seg(hand, 'tooth', (x - s * 5.4, 2.6, -8), (x - s * 7, 1, -12.6), 2)
        leg = m.bone('leg_' + n, (s * 7, 21, 11), 'hips')
        m.cube(leg, 'fur', (8, 13, 11), (s * 9, 16, 10), rot=(-16, 0, 0))
        m.cube(leg, 'mane', (1, 8, 8), (s * 13.2, 18, 10.6), rot=(-14, 0, s * -9))
        low = m.bone('shin_' + n, (s * 9, 10, 7), 'leg_' + n)
        m.cube(low, 'fur_d', (6, 10, 5), (s * 9, 7, 10.6), rot=(34, 0, 0))
        m.cube(low, 'fur_d', (5, 5, 4), (s * 9, 3.4, 13), rot=(-10, 0, 0))
        m.cube(low, 'fur', (8, 3, 10), (s * 9, 1.6, 9.4))
        for t in (-2.6, 0, 2.6):
            m.seg(low, 'tooth', (s * 9 + t, 1.6, 4.8), (s * 9 + t, .6, 1.4), 2)
    prev, z = 'hips', 16
    for i, (w, ln) in enumerate([(7, 9), (5, 9), (4, 9)]):
        t = m.bone(f'tail{i + 1}', (0, 23, z), prev)
        m.cube(t, 'fur', (w, w, ln + 1), (0, 23, z + ln / 2))
        m.cube(t, 'mane', (w + 2, 7 - i, 1), (0, 23 + w / 2 + .6, z + ln * .5), rot=(-60, 0, 0))
        m.spike(t, 'shard', (0, 23 + w / 2 - .5, z + ln * .5), (0, 1, .9), 8 - i, 3)
        if i == 2:
            for d, q in (((0, .3, 1), 13), ((.8, .3, 1), 9), ((-.8, .3, 1), 9), ((0, 1, .8), 8), ((0, -.6, 1), 7)):
                m.spike(t, 'shard', (0, 23, z + ln - 1), d, q, 4)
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
    walk(w, [('arm_l', 0), ('leg_l', 0.08), ('arm_r', 0.5), ('leg_r', 0.58)], 1.0, 22)
    walk(w, [('fore_l', 0.3), ('fore_r', 0.8), ('shin_l', 0.35), ('shin_r', 0.85)], 1.0, 12)
    m.anim('walk', 1.0, True, w)
    # claw: right swipe (contact 0.7) then left swipe (contact 1.3)
    m.anim('claw', 2.0, False, {
        'chest': {'r': {0: Z, 0.55: [-8, -20, 0], 0.7: [8, 20, 0], 1.15: [-6, 20, 0], 1.3: [8, -20, 0], 1.6: [6, -14, 0], 2.0: Z}},
        'arm_r': {'r': {0: Z, 0.55: [-88, YO, 34], 0.7: [-52, YI, 4], 1.0: [-20, 0, 4], 2.0: Z}},
        'fore_r': {'r': {0: Z, 0.55: [-30, 0, 0], 0.7: [-10, 0, 0], 2.0: Z}},
        'arm_l': {'r': {0: Z, 0.9: [-40, 0, -10], 1.15: [-88, -YO, -34], 1.3: [-52, -YI, -4], 1.6: [-20, 0, -4], 2.0: Z}},
        'fore_l': {'r': {0: Z, 1.15: [-30, 0, 0], 1.3: [-10, 0, 0], 2.0: Z}},
        'jaw': {'r': {0: Z, 0.55: [30, 0, 0], 0.8: [8, 0, 0], 1.15: [30, 0, 0], 2.0: Z}}})
    # charge: paw the ground 0.9s, then run head-down until 1.9
    ch = {'chest': {'r': {0: Z, 0.8: [6, 0, 0], 1.9: [24, 0, 0], 2.4: Z}},
          'head': {'r': {0: Z, 0.8: [10, 0, 0], 1.9: [-8, 0, 0], 2.4: Z}},
          'arm_r': {'r': {0: Z, 0.2: [-50, 0, 0], 0.4: [16, 0, 0], 0.55: [-50, 0, 0], 0.75: [16, 0, 0], 0.9: Z,
                          1.05: [-58, 0, 0], 1.2: [6, 0, 0], 1.35: [-58, 0, 0], 1.5: [6, 0, 0], 1.65: [-58, 0, 0], 1.8: [6, 0, 0], 2.4: Z}},
          'arm_l': {'r': {0: Z, 0.9: Z, 1.05: [6, 0, 0], 1.2: [-58, 0, 0], 1.35: [6, 0, 0], 1.5: [-58, 0, 0], 1.65: [6, 0, 0], 1.8: [-58, 0, 0], 2.4: Z}},
          'leg_r': {'r': {0: Z, 0.9: Z, 1.05: [16, 0, 0], 1.35: [-22, 0, 0], 1.65: [16, 0, 0], 2.4: Z}},
          'leg_l': {'r': {0: Z, 0.9: Z, 1.05: [-22, 0, 0], 1.35: [16, 0, 0], 1.65: [-22, 0, 0], 2.4: Z}},
          'jaw': {'r': {0: Z, 0.8: [26, 0, 0], 2.0: [34, 0, 0], 2.4: Z}}}
    m.anim('charge', 2.4, False, ch)
    m.anim('howl', 2.2, False, {
        'chest': {'r': {0: Z, 0.5: [18, 0, 0], 0.9: [-26, 0, 0], 1.7: [-24, 0, 0], 2.2: Z},
                  's': {0: [1, 1, 1], 0.9: [1.1, 1.08, 1.05], 1.7: [1.08, 1.06, 1.04], 2.2: [1, 1, 1]}},
        'head': {'r': {0: Z, 0.5: [20, 0, 0], 0.9: [-30, 0, 0], 1.7: [-27, 0, 0], 2.2: Z}},
        'jaw': {'r': {0: Z, 0.9: [58, 0, 0], 1.05: [46, 0, 0], 1.2: [58, 0, 0], 1.7: [50, 0, 0], 2.2: Z}},
        'arm_r': {'r': {0: Z, 0.9: [-6, 0, 24], 1.7: [-6, 0, 24], 2.2: Z}},
        'arm_l': {'r': {0: Z, 0.9: [-6, 0, -24], 1.7: [-6, 0, -24], 2.2: Z}}})
    # leap slam: crouch 0.8, airborne to 1.4 (impact)
    m.anim('leap', 2.3, False, {
        'root': {'p': {0: Z, 0.8: Z, 1.1: [0, 22, 0], 1.4: Z, 2.3: Z}},
        'hips': {'p': {0: Z, 0.8: [0, -5, 0], 1.1: [0, 0, 0], 1.4: [0, -6, 0], 1.9: [0, -4, 0], 2.3: Z}},
        'chest': {'r': {0: Z, 0.8: [20, 0, 0], 1.1: [-24, 0, 0], 1.4: [30, 0, 0], 1.9: [22, 0, 0], 2.3: Z}},
        'arm_r': {'r': {0: Z, 0.8: [0, 0, 6], 1.1: [-88, 46, 34], 1.4: [-40, 0, 0], 2.3: Z}},
        'arm_l': {'r': {0: Z, 0.8: [0, 0, -6], 1.1: [-88, -46, -34], 1.4: [-40, 0, 0], 2.3: Z}},
        'leg_r': {'r': {0: Z, 0.8: [-14, 0, 0], 1.1: [36, 0, 0], 1.4: [-14, 0, 0], 2.3: Z}},
        'leg_l': {'r': {0: Z, 0.8: [-14, 0, 0], 1.1: [36, 0, 0], 1.4: [-14, 0, 0], 2.3: Z}},
        'jaw': {'r': {0: Z, 1.1: [40, 0, 0], 1.4: [5, 0, 0], 2.3: Z}}})
    m.anim('death', 2.0, 'hold', {
        'hips': {'p': {0: Z, 0.7: [0, -5, 0], 1.5: [0, -11, 0], 2.0: [0, -11, 0]}},
        'chest': {'r': {0: Z, 0.6: [-22, 0, 0], 1.5: [34, 0, 0], 2.0: [34, 0, 0]}},
        'head': {'r': {0: Z, 0.6: [-36, 0, 0], 1.5: [20, 12, 0], 2.0: [20, 12, 0]}},
        'jaw': {'r': {0: Z, 0.6: [50, 0, 0], 2.0: [22, 0, 0]}},
        'arm_r': {'r': {0: Z, 1.5: [-62, 0, 16], 2.0: [-62, 0, 16]}},
        'arm_l': {'r': {0: Z, 1.5: [-62, 0, -16], 2.0: [-62, 0, -16]}},
        'leg_r': {'r': {0: Z, 1.5: [-55, 0, 0], 2.0: [-55, 0, 0]}},
        'leg_l': {'r': {0: Z, 1.5: [-55, 0, 0], 2.0: [-55, 0, 0]}}})
    return m


# ------------------------------------------------------------------ The Arbiter (shrine colossus, drawn at 2x scale)
def arbiter():
    """A buried god of black stone. Its face is a blank mask; behind the mask is one enormous eye."""
    m = Model('arbiter', tex=2)
    m.bone('root', (0, 0, 0))
    base = m.bone('base', (0, 0, 0), 'root')
    # robes pouring into the floor
    for y, w, d, h in ((4, 50, 36, 8), (11, 42, 30, 8), (18, 34, 25, 9)):
        m.cube(base, 'basalt', (w, h, d), (0, y, 0))
    for i in range(-5, 6):
        k = abs(i)
        m.seg(base, 'marble' if i % 2 else 'basalt', (i * 2.6, 25, -10 + k * .5), (i * 5.2, 0, -20 + k * 1.3), 5, 3)
    for s in (-1, 1):
        for i in range(4):
            m.seg(base, 'marble' if i % 2 else 'basalt', (s * 15, 24, -5 + i * 5), (s * 27, 0, -9 + i * 8), 3, 7)
    m.cube(base, 'gilt', (36, 2, 27), (0, 22.8, 0))
    m.seg(base, 'gilt', (0, 25, -13.4), (0, 2, -22.6), 7, 1)
    m.seg(base, 'basalt_v', (0, 24, -14.2), (0, 4, -22.6), 4, 1)
    torso = m.bone('torso', (0, 24, 0), 'root')
    m.cube(torso, 'basalt', (22, 14, 15), (0, 29, 0))
    m.cube(torso, 'basalt', (34, 18, 19), (0, 44, 0))
    m.cube(torso, 'basalt', (26, 6, 16), (0, 54, 0))
    m.cube(torso, 'gilt', (24, 2, 17), (0, 34.6, 0))
    for s in (-1, 1):
        m.cube(torso, 'marble', (15, 11, 3), (s * 8.4, 46, -9.6), rot=(-8, s * -10, s * 5))
        for i, y in enumerate((37.4, 40)):
            m.cube(torso, 'marble', (12 - i, 2, 2), (s * 6.4, y, -9.6), rot=(0, 0, s * 12))
        m.seg(torso, 'gilt', (s * 13, 55, -8.6), (s * 1.6, 38, -11.4), 3, 2)
        for i, (w, y) in enumerate(((17, 56), (14, 52.4), (11, 49))):  # stacked shoulder plates
            m.cube(torso, 'marble' if i != 1 else 'basalt', (w, 4, 22 - i * 2), (s * (23 + i * 1.6), y, 0), rot=(0, 0, s * (12 + i * 9)))
        m.cube(torso, 'gilt', (18, 1, 23), (s * 23.4, 54, 0), rot=(0, 0, s * 12))
        m.spike(torso, 'gilt', (s * 29, 57, -4), (s * 1, .9, -.1), 11, 4)
        m.spike(torso, 'gilt', (s * 27, 58, 5), (s * .8, 1, .2), 9, 3)
    for i in range(8):  # seal on the breast
        a = i * math.pi / 4
        m.cube(torso, 'gilt', (4, 2, 1), (math.sin(a) * 4.4, 46 + math.cos(a) * 4.4, -12.2), rot=(0, 0, math.degrees(a)))
    m.cube(torso, 'shard', (4, 4, 1), (0, 46, -12), rot=(0, 0, 45))

    head = m.bone('head', (0, 57, -1), 'torso')
    m.cube(head, 'basalt', (9, 6, 9), (0, 58, 0))
    m.cube(head, 'basalt', (16, 20, 11), (0, 69, 3))
    m.cube(head, 'basalt', (17, 5, 16), (0, 80, 0), rot=(-8, 0, 0))
    m.cube(head, 'basalt', (11, 5, 12), (0, 84, 1.4), rot=(-14, 0, 0))
    for s in (-1, 1):
        m.cube(head, 'basalt', (3, 22, 14), (s * 8.6, 69, -1), rot=(0, s * 6, s * 3))
        m.cube(head, 'gilt', (1, 21, 2), (s * 8, 69.4, -8.4), rot=(0, 0, s * 3))
        m.seg(head, 'marble', (s * 9.6, 60, -2), (s * 13, 48, -5), 5, 9)
    m.cube(head, 'gilt', (17, 2, 2), (0, 79.4, -8), rot=(-8, 0, 0))
    m.cube(head, 'dark', (13, 18, 1), (0, 69.4, -3))
    for i, h in ((-2, 9), (-1, 13), (0, 19), (1, 13), (2, 9)):
        m.spike(head, 'gilt', (i * 3.8, 80, -4 + abs(i) * 1.4), (i * .2, 1, .1), h, 4 if i == 0 else 3)
    m.spike(head, 'shard', (0, 81, -7), (0, 1, -.1), 8, 2)
    eye = m.bone('eye', (0, 69, -4.4), 'head')
    m.cube(eye, 'shard', (9, 9, 1), (0, 69, -4), rot=(0, 0, 45))
    m.cube(eye, 'glare', (6, 6, 1), (0, 69, -4.6), rot=(0, 0, 45))
    m.cube(eye, 'dark', (2, 9, 1), (0, 69, -5.2))
    for s, n in ((1, 'l'), (-1, 'r')):  # the two halves of the mask
        k = m.bone('mask_' + n, (s * 7, 69, -6), 'head')
        m.cube(k, 'porcelain', (6, 13, 2), (s * 3, 71.4, -8))
        m.cube(k, 'porcelain', (5, 4, 2), (s * 2.5, 63.4, -8.2))
        m.cube(k, 'porcelain', (3, 2, 2), (s * 1.5, 60.8, -8.4))
        m.cube(k, 'porcelain', (2, 11, 3), (s * 6.4, 71.2, -6.6), rot=(0, s * 24, 0))
        m.cube(k, 'porcelain', (4, 1, 1), (s * 3.4, 74.2, -9.2), rot=(0, 0, s * -12))
        m.cube(k, 'dark', (4, 1, 1), (s * 3.4, 71.2, -8.7), rot=(0, 0, s * 9))
        m.cube(k, 'gilt', (1, 8, 1), (s * 3.6, 66.6, -8.8))
        m.cube(k, 'gilt', (1, 12, 1), (s * .5, 71.4, -9))

    def ring(name, r, n, skip, cz, mat, w, d, blades):
        h = m.bone(name, (0, 70, cz), 'torso')
        ln = 2 * math.pi * r / n
        for i in range(n):
            if i in skip:
                continue
            a = 2 * math.pi * i / n
            c = (math.sin(a) * r, 70 + math.cos(a) * r, cz)
            m.cube(h, mat, (round(ln + 1), w, d), c, rot=(0, 0, math.degrees(a)))
            if blades and i % blades[0] == 0:
                m.spike(h, mat, (math.sin(a) * (r + 1), 70 + math.cos(a) * (r + 1), cz), (math.sin(a), math.cos(a), 0), blades[1] if i % (2 * blades[0]) == 0 else blades[1] * .6, 5)
        return h
    halo = ring('halo', 31, 24, (3, 4, 5, 15), 20, 'gilt', 4, 3, (2, 17))
    for i, (a, r, q) in enumerate(((44, 34, 22), (60, 39, -30), (75, 35, 50), (226, 36, 15))):  # the broken pieces still hang there
        t = math.radians(a)
        m.cube(halo, 'gilt', (6, 4, 3), (math.sin(t) * r, 70 + math.cos(t) * r, 20 + (i % 2) * 3), rot=(q, q * .5, a + q))
    ring('halo_in', 23, 20, (7, 8), 17, 'shard', 1, 1, (5, 7))

    def hand(b, c, out, fwd, w, curl):
        """Palm at c; fingers run along fwd, spread along out."""
        p = [c[i] + fwd[i] * w * .5 for i in range(3)]
        m.seg(b, 'marble', c, [c[i] + fwd[i] * w for i in range(3)], w, max(3, w // 2))
        for j in range(4):
            o = (j - 1.5) * w * .29
            a = [c[i] + fwd[i] * w * .95 + out[i] * o for i in range(3)]
            e = [a[i] + fwd[i] * w * .55 for i in range(3)]
            f = [e[i] + fwd[i] * w * .45 + curl[i] * w * .35 for i in range(3)]
            m.seg(b, 'marble', a, e, 2)
            m.seg(b, 'gilt', e, f, 2)
        m.seg(b, 'marble', [p[i] + out[i] * w * -.5 for i in range(3)], [p[i] + out[i] * w * -.85 + fwd[i] * w * .5 for i in range(3)], 2)

    def arm(tag, s, sh, el, wr, w, out, fwd, curl):
        n = tag + ('_l' if s > 0 else '_r')
        q = lambda v: (s * v[0], v[1], v[2])
        a = m.bone(n, q(sh), 'torso')
        m.seg(a, 'basalt', q(sh), q(el), w)
        mid = [sh[i] * .45 + el[i] * .55 for i in range(3)]
        m.seg(a, 'marble', q([mid[i] * .8 + sh[i] * .2 for i in range(3)]), q([mid[i] * .55 + el[i] * .45 for i in range(3)]), w + 2)
        f = m.bone(n + '_fore', q(el), n)
        m.seg(f, 'basalt_v', q(el), q(wr), w - 1)
        lerp = lambda t: q([el[i] + (wr[i] - el[i]) * t for i in range(3)])
        m.seg(f, 'marble', lerp(0), lerp(.3), w + 1)
        m.seg(f, 'gilt', lerp(.62), lerp(.7), w + 1)
        m.seg(f, 'gilt', lerp(.82), lerp(.9), w + 1)
        h = m.bone(n + '_hand', q(wr), n + '_fore')
        hand(h, q(wr), q(out), q(fwd), w + 1, q(curl))
    for s in (1, -1):
        arm('main', s, (23, 50, -2), (33, 33, -6), (29, 14, -23), 9, (-1, 0, 0), (-.1, -.35, -.93), (0, -1, 0))
        arm('pray', s, (15, 43, -8), (19, 31, -17), (3, 37, -23), 6, (0, 0, -1), (-.1, 1, 0), (0, 0, 0))
        arm('back', s, (18, 53, 7), (36, 58, 11), (42, 78, 6), 7, (1, 0, 0), (.15, .97, -.15), (0, 0, -1))

    still = {'torso': {'r': {0: Z, 3: [.8, 0, 0], 6: Z}}, 'head': {'r': {0: [16, 0, 0], 3: [17, 0, 0], 6: [16, 0, 0]}},
             'eye': {'s': {0: [.6, .05, 1], 6: [.6, .05, 1]}}, 'halo_in': {'s': {0: [.8, .8, 1], 6: [.8, .8, 1]}},
             'halo': {'r': {0: Z, 3: [0, 0, 2], 6: Z}}}
    m.anim('dormant', 6.0, True, still)
    MO = {'mask_l': ([5.5, 1, -1], [0, 38, -8]), 'mask_r': ([-5.5, 1, -1], [0, -38, 8])}
    wake = {'torso': {'r': {0: Z, .5: [4, 0, 0], 1.6: [-5, 0, 0], 2.5: [-4, 0, 0]}},
            'head': {'r': {0: [16, 0, 0], .5: [18, 0, 0], 1.3: [-4, 0, 0], 2.5: [6, 0, 0]}},
            'eye': {'s': {0: [.6, .05, 1], 1.25: [.6, .05, 1], 1.5: [1.25, 1.35, 1], 1.8: [1, 1, 1], 2.5: [1.05, 1.05, 1]}},
            'halo': {'r': {0: Z, .7: [0, 0, 4], 2.5: [0, 0, 90]}, 's': {0: [1, 1, 1], 1.5: [1.1, 1.1, 1], 2.5: [1.06, 1.06, 1]}},
            'halo_in': {'r': {0: Z, .7: Z, 2.5: [0, 0, -120]}, 's': {0: [.8, .8, 1], 1.4: [1.12, 1.12, 1], 2.5: [1.05, 1.05, 1]}}}
    for k, (p, r) in MO.items():
        wake[k] = {'p': {0: Z, 1.2: Z, 1.42: [p[0] * 1.2, p[1], p[2]], 2.5: p}, 'r': {0: Z, 1.2: Z, 1.42: [r[0], r[1] * 1.2, r[2]], 2.5: r}}
    for s, n in ((1, 'l'), (-1, 'r')):
        wake['back_' + n] = {'r': {0: Z, .6: Z, 1.8: [-6, 0, s * 14], 2.5: [-4, 0, s * 12]}}
        wake['pray_' + n] = {'r': {0: Z, .8: Z, 1.9: [0, s * -26, s * 8], 2.5: [0, s * -24, s * 8]}}
        wake['pray_' + n + '_hand'] = {'r': {0: Z, .8: Z, 2.5: [0, s * -20, 0]}}
        wake['main_' + n] = {'r': {0: Z, .5: [6, 0, 0], 2.5: [-8, 0, s * 4]}}
    m.anim('wake', 2.5, 'hold', wake)
    J = 3.2
    judge = {'torso': {'r': {0: [-4, 0, 0], .95: [-12, -16, 0], 1.15: [-13, -17, 0], 1.35: [20, 9, 0], 2.2: [18, 8, 0], J: [-4, 0, 0]}},
             'head': {'r': {0: [6, 0, 0], .95: [14, 10, 0], 1.35: [-12, -4, 0], 2.2: [-10, -4, 0], J: [6, 0, 0]}},
             'eye': {'s': {0: [1.05, 1.05, 1], 1.1: [.8, 1.3, 1], 1.35: [1.5, 1.5, 1], 1.8: [1.1, 1.1, 1], J: [1, 1, 1]}},
             'halo': {'r': {0: [0, 0, 90], 1.35: [0, 0, 210], J: [0, 0, 270]}, 's': {0: [1.06, 1.06, 1], 1.35: [1.18, 1.18, 1], J: [1.06, 1.06, 1]}},
             'halo_in': {'r': {0: [0, 0, -120], 1.35: [0, 0, -300], J: [0, 0, -360]}, 's': {0: [1.05, 1.05, 1], 1.35: [1.2, 1.2, 1], J: [1.05, 1.05, 1]}},
             'main_r': {'r': {0: [-8, 0, -4], .95: [-112, 0, -14], 1.15: [-116, 0, -14], 1.35: [-22, 6, 4], 2.2: [-22, 6, 4], J: [-8, 0, -4]}},
             'main_r_fore': {'r': {0: Z, .95: [-34, 0, 0], 1.35: [6, 0, 0], 2.2: [6, 0, 0], J: Z}},
             'main_r_hand': {'r': {0: Z, .95: [-30, 0, 0], 1.35: [10, 0, 0], 2.2: [10, 0, 0], J: Z}},
             'main_l': {'r': {0: [-8, 0, 4], 1.35: [-26, 0, 10], J: [-8, 0, 4]}}}
    for k, (p, r) in MO.items():
        judge[k] = {'p': {0: p, 1.35: [p[0] * 1.3, p[1], p[2]], J: p}, 'r': {0: r, J: r}}
    for s, n in ((1, 'l'), (-1, 'r')):
        judge['back_' + n] = {'r': {0: [-4, 0, s * 12], 1.35: [-10, 0, s * 24], J: [-4, 0, s * 12]}}
        judge['pray_' + n] = {'r': {0: [0, s * -24, s * 8], 1.35: [0, s * -34, s * 14], J: [0, s * -24, s * 8]}}
        judge['pray_' + n + '_hand'] = {'r': {0: [0, s * -20, 0], J: [0, s * -20, 0]}}
    m.anim('judge', J, 'hold', judge)
    return m


# ------------------------------------------------------------------ Gate
def gate():
    """A burning tear: seven drifting layers with real depth, held open by a crown of black shards."""
    m = Model('gate', tex=2)
    m.bone('root', (0, 0, 0))
    CY = 39
    oval = m.bone('oval', (0, CY, 0), 'root')
    P = (64, 64, 0)
    for name, art, zs in (('void', 'void', (0,)), ('inner', 'inner', (-2, 2)), ('outer', 'outer', (-3.6, 3.6)), ('rim', 'rim', (-5, 5))):
        b = m.bone(name, (0, CY, 0), 'oval')
        for z in zs:
            m.plane(b, art, P, (0, CY, z))
    rx, ry = 25, 35
    at = lambda a, k=1.0: (math.cos(a) * rx * k, CY + math.sin(a) * ry * k)
    # crown of shards, longest at the shoulders and the foot, leaning along the spin
    crown = m.bone('crown', (0, CY, 0), 'root')
    lens = [15, 9, 19, 10, 13, 22, 12, 9, 17, 10, 14, 24, 13, 20, 11, 20, 12, 24]
    for i, ln in enumerate(lens):
        a = 2 * math.pi * i / len(lens) + .12
        x, y = at(a, 1.0)
        lean = a + (.42 if i % 2 else .3)
        d = (math.cos(lean), math.sin(lean) * 1.1, 0)
        w = 7 if ln > 16 else 5
        zz = (1.6 if i % 3 == 0 else -1.4 if i % 3 == 1 else 0)
        m.seg(crown, 'obsid_v', (x - d[0] * 3, y - d[1] * 3, zz), (x + d[0] * ln * .42, y + d[1] * ln * .42, zz), w, w + 2)
        m.seg(crown, 'obsid', (x + d[0] * ln * .3, y + d[1] * ln * .3, zz), (x + d[0] * ln * .74, y + d[1] * ln * .74, zz), max(2, w - 2))
        m.seg(crown, 'obsid', (x + d[0] * ln * .66, y + d[1] * ln * .66, zz), (x + d[0] * ln, y + d[1] * ln, zz), max(1, w - 4))
    # shards punched up through the floor
    base = m.bone('base', (0, 0, 0), 'root')
    m.plane(base, 'ground', (96, 0, 48), (0, .4, 0))
    for x, z, d, ln, w in [(-20, -4, (-.5, 1, -.3), 24, 8), (21, 3, (.55, 1, .2), 27, 8), (-27, 5, (-.8, 1, .4), 16, 6), (28, -6, (.8, 1, -.4), 17, 6),
                           (-13, -9, (-.3, 1, -.8), 11, 5), (12, -10, (.3, 1, -.8), 10, 5), (-11, 9, (-.3, 1, .8), 11, 5), (14, 10, (.4, 1, .8), 12, 5),
                           (-34, -3, (-1, .9, -.2), 9, 4), (35, 2, (1, .9, .2), 9, 4)]:
        m.spike(base, 'obsid_v' if ln > 12 else 'obsid', (x, -1, z), d, ln, w)
    for x, z, ln in [(-23, -9, 9), (24, 8, 10), (17, -8, 6), (-16, 8, 6), (31, -1, 7), (-30, 1, 7)]:
        m.spike(base, 'shard', (x, -1, z), (x / 40, 1, z / 30), ln, 3)
    # debris hanging in the pull
    for g in range(3):
        b = m.bone(f'debris{g}', (0, CY, 0), 'root')
        for i in range(5):
            a = 2 * math.pi * (i + g / 3) / 5 + .5
            k = 1.62 + .16 * ((i * 7 + g * 3) % 4)
            x, y = at(a, k * .92)
            if y < 6:
                continue
            q = 2 + (i + g) % 3
            m.cube(b, 'shard' if (i + g) % 4 == 0 else 'obsid', (q, q + 1, q), (x, y, ((i * 5 + g) % 5 - 2) * 3), rot=(i * 40, g * 50, i * 25))
    for i, (a, art) in enumerate(((.5, 'bolt1'), (2.3, 'bolt2'), (3.75, 'bolt3'), (5.5, 'bolt4'))):
        x, y = at(a, .95)
        b = m.bone(f'bolt{i}', (x, y, 0), 'root')
        m.plane(b, art, (26, 14, 0), (x + 13, y, -1.5))
        b['cubes'][-1]['rot'], b['cubes'][-1]['pivot'] = [0, 0, -math.degrees(a)], [x, y, -1.5]

    L = 12.0
    shape = [.8, 1.1, 1]
    turn = lambda n: {'r': {0: Z, L: [0, 0, 360 * n]}, 'lin': True}
    idle = {'oval': {'s': {i * 1.5: [shape[0] * (1 + .025 * (i % 2)), shape[1] * (1 + .018 * ((i + 1) % 2)), 1] for i in range(9)}},
            'void': turn(1), 'inner': turn(2), 'outer': turn(1), 'rim': turn(-1),
            'crown': {'s': {0: [1, 1, 1], 3: [1.025, 1.025, 1], 6: [1, 1, 1], 9: [1.025, 1.025, 1], 12: [1, 1, 1]}}}
    for g in range(3):
        idle[f'debris{g}'] = {'p': {i * 2.0: [0, 1.8 * math.sin(i * math.pi / 3 * (1 + g % 2) + g), 1.2 * math.cos(i * math.pi / 3 + g)] for i in range(7)}}
    off, on = [0, 0, 0], [1, 1, 1]
    for i in range(4):
        k = {0: off}
        for t in ([.6, 4.1, 8.3], [2.0, 6.7, 10.2], [1.3, 5.2, 9.1], [3.0, 7.6, 11.1])[i]:
            k.update({t: off, t + .04: on, t + .12: [1.1, .8, 1], t + .16: [.3, 1, 1], t + .22: on, t + .34: off})
        k[L] = off
        idle[f'bolt{i}'] = {'s': k, 'lin': True}
    m.anim('idle', L, True, idle)
    zero = [.01, .01, 1]
    op = {'oval': {'s': {0: zero, .3: [.03, .9, 1], .55: [.06, 1.15, 1], .85: [.95, 1.2, 1], 1.2: shape}},
          'crown': {'s': {0: off, .55: off, .9: [1.12, 1.12, 1.1], 1.2: on}}, 'base': {'s': {0: [1, 0, 1], .5: [1, 0, 1], .8: [1.06, 1.1, 1.06], 1.2: on}},
          'inner': {'r': {0: Z, 1.2: [0, 0, 360]}}, 'rim': {'r': {0: Z, 1.2: [0, 0, -360]}}}
    for g in range(3):
        op[f'debris{g}'] = {'s': {0: off, .6: off, 1.2: on}}
    for i in range(4):
        op[f'bolt{i}'] = {'s': {0: off, .3 + i * .1: off, .35 + i * .1: on, .6 + i * .1: [1.2, .8, 1], .75 + i * .1: off, 1.2: off}}
    m.anim('open', 1.2, 'hold', op)
    return m


# ------------------------------------------------------------------ Association assessor (village NPC)
def assessor(name='assessor'):
    m = Model(name, tex=2)
    m.bone('root', (0, 0, 0))
    for s, n in ((1, 'l'), (-1, 'r')):
        leg = m.bone('leg_' + n, (s * 2, 12, 0), 'root')
        m.cube(leg, 'coat_d', (3, 10, 3), (s * 1.9, 7, 0))
        m.cube(leg, 'coat_d', (4, 2, 5), (s * 1.9, 1, -.5))
    body = m.bone('body', (0, 12, 0), 'root')
    m.cube(body, 'coat', (8, 12, 4), (0, 18, 0))
    m.cube(body, 'shirt', (3, 7, 1), (0, 20, -1.9))
    m.cube(body, 'gilt', (1, 6, 1), (0, 19.6, -2.2))
    for s in (-1, 1):
        m.cube(body, 'coat_d', (3, 10, 1), (s * 2.8, 18.6, -2.2), rot=(0, 0, s * 6))
        m.cube(body, 'gilt', (1, 1, 1), (s * 2.2, 14.6, -2.7))
        m.cube(body, 'coat_d', (4, 1, 5), (s * 4.4, 23.8, 0), rot=(0, 0, s * -10))
        m.cube(body, 'coat', (1, 3, 4), (s * 2.8, 24.8, .4), rot=(0, 0, s * -8))
    m.cube(body, 'coat', (6, 3, 1), (0, 24.8, 2.3))
    m.cube(body, 'coat_d', (9, 1, 5), (0, 12.6, 0))
    m.cube(body, 'gilt', (2, 2, 1), (0, 12.6, -2.5))
    tail = m.bone('tail', (0, 12, 1), 'body')
    m.cube(tail, 'coat', (8, 9, 1), (0, 7.8, 2.2), rot=(6, 0, 0))
    for s in (-1, 1):
        m.cube(tail, 'coat', (1, 8, 4), (s * 4.2, 8.2, .4), rot=(0, 0, s * 5))
    if name == 'smith':
        m.cube(body, 'wood', (7, 11, 1), (0, 16.4, -3.2)); m.cube(body, 'wood', (5, 7, 1), (0, 8, -3.2)); m.cube(body, 'gilt', (1, 1, 1), (2, 19, -3.9))
    if name == 'artificer':
        m.cube(body, 'shard', (2, 2, 1), (0, 21, -3)); m.cube(body, 'gilt', (3, 3, 1), (0, 21, -2.7), rot=(0, 0, 45))
        for q in (-1, 1):
            m.cube(body, 'cape', (3, 11, 6), (q * 5, 20.4, 0), rot=(0, 0, q * 16))
    head = m.bone('head', (0, 24, 0), 'body')
    m.cube(head, 'skin', (6, 7, 6), (0, 28, 0))
    m.cube(head, 'hair', (7, 3, 7), (0, 31.2, .3))
    m.cube(head, 'hair', (7, 6, 2), (0, 28.6, 2.8))
    m.cube(head, 'hair', (4, 2, 1), (-1.4, 30.6, -3.3), rot=(0, 0, 14))
    m.cube(head, 'hair', (2, 8, 2), (0, 24.6, 4), rot=(10, 0, 0))
    m.cube(head, 'gilt', (3, 1, 2), (0, 28.2, 4.2))
    for s in (-1, 1):
        m.cube(head, 'hair', (1, 5, 3), (s * 3.3, 28.8, .2))
        m.cube(head, 'onyx', (2, 2, 1), (s * 1.6, 28.4, -3))
        m.cube(head, 'glare', (1, 1, 1), (s * 1.6, 28.5, -3.3))
    m.cube(head, 'gilt', (1, 1, 1), (0, 28.8, -3.2))
    if name == 'smith':
        m.cube(head, 'beard', (6, 4, 2), (0, 25, -3)); m.cube(head, 'beard', (4, 3, 2), (0, 22.4, -3.2)); m.cube(head, 'wood', (8, 1, 8), (0, 30.4, 0)); m.cube(head, 'gilt', (5, 2, 1), (0, 31.6, -3.8))
    if name == 'artificer':
        m.cube(head, 'cape', (13, 1, 13), (0, 32.4, 0)); m.cube(head, 'cape', (8, 4, 8), (0, 34.6, 0)); m.cube(head, 'cape', (5, 5, 5), (0, 38, 1), rot=(-12, 0, 0)); m.cube(head, 'cape', (3, 4, 3), (0, 41.6, 3), rot=(-34, 0, 0)); m.cube(head, 'gilt', (9, 1, 9), (0, 33.4, 0))
    r = m.bone('arm_r', (-5, 23, 0), 'body')
    m.cube(r, 'coat', (3, 9, 4), (-5.6, 19, 0)); m.cube(r, 'gilt', (4, 1, 5), (-5.6, 14.6, 0)); m.cube(r, 'shirt', (3, 3, 3), (-5.6, 13, 0))
    l = m.bone('arm_l', (5, 23, 0), 'body')
    m.cube(l, 'coat', (3, 9, 4), (5.6, 19, 0)); m.cube(l, 'gilt', (4, 1, 5), (5.6, 14.6, 0)); m.cube(l, 'shirt', (3, 3, 3), (5.6, 13, 0))
    b = m.bone('ledger', (5.6, 12.6, -1), 'arm_l')
    m.cube(b, 'coat_d', (6, 1, 8), (4.6, 11.4, -2)); m.cube(b, 'paper', (5, 1, 7), (4.6, 12, -2)); m.cube(b, 'gilt', (1, 1, 1), (4.6, 12.6, -5))
    hold = {'arm_l': {'r': {0: [-62, 14, 0], 2: [-60, 14, 0], 4: [-62, 14, 0]}}, 'ledger': {'r': {0: [70, 0, 0], 4: [70, 0, 0]}}}
    m.anim('idle', 4.0, True, dict(hold, head={'r': {0: Z, 1: [10, 12, 0], 2.4: [2, -10, 0], 4: Z}}, body={'r': {0: Z, 2: [1, 0, 0], 4: Z}},
                                   tail={'r': {0: Z, 2: [3, 0, 0], 4: Z}}, arm_r={'r': {0: [0, 0, -3], 2: [2, 0, -5], 4: [0, 0, -3]}}))
    m.anim('present', 3.0, False, {'arm_r': {'r': {0: Z, .5: [-70, 24, 0], 2.5: [-70, 24, 0], 3: Z}}, 'arm_l': {'r': {0: [-62, 14, 0], 3: [-62, 14, 0]}},
                                   'ledger': {'r': {0: [70, 0, 0], 3: [70, 0, 0]}}, 'head': {'r': {0: Z, .5: [14, -10, 0], 2.5: [14, -10, 0], 3: Z}}})
    swap = {'smith': {'coat': 'linen', 'coat_d': 'wood', 'hair': 'beard'}, 'artificer': {'coat': 'cape', 'coat_d': 'coat_d', 'hair': 'coat_d'}}.get(name, {})
    for q in m.bones:
        for c in q['cubes']:
            c['mat'] = swap.get(c['mat'], c['mat'])
    return m


# ------------------------------------------------------------------ Evaluation stone
def eval_stone():
    m = Model('eval_stone', tex=2)
    m.bone('root', (0, 0, 0))
    b = m.bone('base', (0, 0, 0), 'root')
    m.cube(b, 'basalt', (14, 2, 14), (0, 1, 0)); m.cube(b, 'gilt', (12, 1, 12), (0, 2.5, 0)); m.cube(b, 'basalt', (8, 8, 8), (0, 7, 0))
    m.cube(b, 'gilt', (9, 1, 9), (0, 11.5, 0)); m.cube(b, 'basalt', (11, 2, 11), (0, 13, 0))
    for a in range(4):
        x, z = ((5, 5), (-5, 5), (5, -5), (-5, -5))[a]
        m.seg(b, 'gilt', (x, 13.6, z), (x * 1.15, 18.6, z * 1.15), 2)
        m.seg(b, 'gilt', (x * 1.15, 18.4, z * 1.15), (x * .8, 21, z * .8), 1)
    orb = m.bone('orb', (0, 20, 0), 'root')
    for w, h, r in ((8, 8, 0), (7, 9, 45)):
        m.cube(orb, 'onyx', (w, h, w), (0, 20, 0), rot=(0, r, 0))
    m.cube(orb, 'onyx', (6, 6, 9), (0, 20, 0), rot=(0, 22, 0))
    m.cube(orb, 'onyx', (9, 6, 6), (0, 20, 0), rot=(0, 22, 0))
    c = m.bone('core', (0, 20, 0), 'root')
    for i in range(8):
        a = i * math.pi / 4
        m.cube(c, 'white', (1, 5 - i % 2 * 2, 1), (math.sin(a) * 5.4, 20 + (i % 3 - 1), math.cos(a) * 5.4), rot=(i * 20, math.degrees(a), 18))
    off, on = [0, 0, 0], [1, 1, 1]
    m.anim('idle', 6.0, True, {'orb': {'r': {0: Z, 6: [0, 90, 0]}, 'lin': True}, 'core': {'s': {0: off, 6: off}}})
    m.anim('measure', 5.0, 'hold', {'orb': {'r': {0: Z, 2.5: [0, 300, 0], 5: [0, 540, 0]}, 'p': {0: Z, 1: [0, 3, 0], 4.4: [0, 3, 0], 5: [0, 2, 0]}},
                                    'core': {'s': {0: off, .4: off, 1.2: on, 2.6: [1.5, 1.5, 1.5], 3.2: [1.1, 1.1, 1.1], 5: [1.25, 1.25, 1.25]},
                                             'r': {0: Z, 5: [0, -900, 0]}, 'p': {0: Z, 1: [0, 3, 0], 5: [0, 3, 0]}}})
    return m


# ------------------------------------------------------------------ Temple statues
def statue(name, cantor):
    m = Model(name, tex=2)
    m.bone('root', (0, 0, 0))
    for s, n in ((1, 'l'), (-1, 'r')):
        leg = m.bone('leg_' + n, (s * 3, 15, 0), 'root')
        m.cube(leg, 'marble', (5, 8, 6), (s * 3, 11, 0)); m.cube(leg, 'basalt', (4, 7, 4), (s * 3, 4.4, .4))
        m.cube(leg, 'marble', (5, 2, 8), (s * 3, 1, -1)); m.cube(leg, 'gilt', (4, 2, 1), (s * 3, 8, -3.2))
    body = m.bone('body', (0, 15, 0), 'root')
    m.cube(body, 'basalt', (9, 4, 6), (0, 16, 0)); m.cube(body, 'gilt', (10, 1, 7), (0, 17.6, 0)); m.cube(body, 'basalt', (8, 5, 5), (0, 20, 0))
    m.cube(body, 'marble', (13, 9, 8), (0, 26, 0)); m.cube(body, 'gilt', (4, 4, 1), (0, 26.4, -4.3), rot=(0, 0, 45))
    m.cube(body, 'marble', (5, 9, 1), (0, 11.4, -3.3)); m.cube(body, 'marble', (8, 11, 1), (0, 11, 3.6), rot=(5, 0, 0))
    head = m.bone('head', (0, 30.5, 0), 'body')
    m.cube(head, 'basalt', (6, 7, 6), (0, 34, 0)); m.cube(head, 'porcelain', (5, 6, 1), (0, 33.6, -3.3))
    for s in (-1, 1):
        m.cube(head, 'dark', (2, 1, 1), (s * 1.3, 34.4, -3.6), rot=(0, 0, s * 10)); m.cube(head, 'glare', (1, 1, 1), (s * 1.3, 34.4, -3.8)); m.cube(head, 'marble', (1, 7, 7), (s * 3.5, 34, .2))
    m.cube(head, 'marble', (7, 2, 7), (0, 38, .2))
    for i in ((-1, 0, 1) if cantor else (0,)):
        m.spike(head, 'gilt', (i * 2.2, 38.4, 0), (i * .4, 1, .1 if cantor else .7), 5 if cantor else 9, 2)
    for s, n in ((1, 'l'), (-1, 'r')):
        a = m.bone('arm_' + n, (s * 8, 29, 0), 'body')
        m.cube(a, 'marble', (6, 5, 8), (s * 9, 29.6, 0), rot=(0, 0, s * -12)); m.cube(a, 'gilt', (6, 1, 9), (s * 9.4, 26.8, 0), rot=(0, 0, s * -12))
        m.cube(a, 'basalt', (4, 7, 5), (s * 9, 23, 0))
        f = m.bone('fore_' + n, (s * 9, 20, 0), 'arm_' + n)
        m.cube(f, 'marble', (5, 7, 5), (s * 9, 16.6, 0)); m.cube(f, 'basalt', (4, 3, 4), (s * 9, 12, 0))
    if cantor:
        h = m.bone('harp', (0, 20, -8), 'body')
        m.seg(h, 'gilt', (-5, 14, -8), (-6, 29, -8), 2); m.seg(h, 'gilt', (-6, 29, -8), (6, 25, -8), 2); m.seg(h, 'gilt', (-5, 14, -8), (6.4, 25, -8), 2)
        for i in range(5):
            x = -3.6 + i * 2
            m.cube(h, 'shard', (1, max(2, 11 - i * 2), 1), (x, 21.4 + i * .7, -8))
        pose = {'arm_l': {'r': {0: [-62, 28, 0], 2: [-66, 24, 0], 4: [-62, 28, 0]}}, 'arm_r': {'r': {0: [-62, -28, 0], 2: [-56, -24, 0], 4: [-62, -28, 0]}}}
        m.anim('idle', 4.0, True, {'arm_l': {'r': {0: [-62, 28, 0], 4: [-62, 28, 0]}}, 'arm_r': {'r': {0: [-62, -28, 0], 4: [-62, -28, 0]}}})
        m.anim('play', 4.0, True, dict(pose, head={'r': {0: [8, -8, 0], 2: [8, 8, 0], 4: [8, -8, 0]}}))
        return m
    w = m.bone('blade', (-9, 11, 0), 'fore_r')
    m.cube(w, 'basalt', (2, 2, 8), (-9, 11, 1)); m.cube(w, 'gilt', (3, 9, 2), (-9, 11, -4))
    m.cube(w, 'marble', (2, 6, 22), (-9, 11, -16)); m.cube(w, 'marble', (2, 4, 4), (-9, 11.4, -29)); m.cube(w, 'gilt', (3, 1, 16), (-9, 11, -14))
    hold = {'arm_r': [-8, 0, -4], 'fore_r': [-34, 0, 0], 'blade': [100, 0, 0], 'arm_l': [4, 0, 8]}
    c = lambda v: {'r': {0: v, 1: v}}
    m.anim('idle', 1.0, True, {k: c(v) for k, v in hold.items()})
    m.anim('stalk', .9, True, dict({k: {'r': {0: v, .9: v}} for k, v in hold.items() if k != 'arm_l'},
                                   leg_l={'r': {0: [26, 0, 0], .45: [-26, 0, 0], .9: [26, 0, 0]}}, leg_r={'r': {0: [-26, 0, 0], .45: [26, 0, 0], .9: [-26, 0, 0]}},
                                   arm_l={'r': {0: [-20, 0, 8], .45: [20, 0, 8], .9: [-20, 0, 8]}}, body={'r': {0: [10, 4, 0], .45: [10, -4, 0], .9: [10, 4, 0]}}))
    m.anim('strike', 1.2, False, {'arm_r': {'r': {0: hold['arm_r'], .4: [-165, 0, -14], .55: [-55, 10, 0], .8: [-50, 10, 0], 1.2: hold['arm_r']}},
                                  'fore_r': {'r': {0: hold['fore_r'], .4: [-30, 0, 0], .55: [-4, 0, 0], 1.2: hold['fore_r']}},
                                  'blade': {'r': {0: hold['blade'], .4: [60, 0, 0], .55: [54, 0, 0], .8: [54, 0, 0], 1.2: hold['blade']}},
                                  'body': {'r': {0: Z, .4: [-10, -16, 0], .55: [20, 14, 0], .8: [18, 12, 0], 1.2: Z}}})
    return m


# ------------------------------------------------------------------ Magic projectile (tinted in game)
def bolt():
    m = Model('bolt', tex=2)
    b = m.bone('root', (0, 0, 0))
    m.spike(b, 'white', (0, 0, 2), (0, 0, -1), 12, 4)
    m.spike(b, 'white', (0, 0, 1), (0, 0, 1), 9, 3)
    r = m.bone('ring', (0, 0, 0), 'root')
    for i in range(4):
        a = i * math.pi / 2
        m.spike(r, 'white', (math.sin(a) * 2.4, math.cos(a) * 2.4, 1), (math.sin(a) * .8, math.cos(a) * .8, 1), 6, 2)
    m.anim('idle', 1.0, True, {'ring': {'r': {0: Z, 1: [0, 0, 360]}, 'lin': True}})
    return m


ALL = [gloomfang(), hollowmaw(), arbiter(), statue('sentinel', False), statue('cantor', True), assessor(), assessor('smith'), assessor('artificer'), eval_stone(), bolt(), gate()]
