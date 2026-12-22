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
    m.cube(head, 'skull', (6, 2, 7), (0, 19.2, -14), rot=(12, 0, 0))
    m.cube(head, 'skull', (4, 2, 8), (0, 17.2, -19.4), rot=(9, 0, 0))
    m.cube(head, 'skull', (5, 1, 3), (0, 18.5, -17), rot=(22, 0, 0))
    m.cube(head, 'fur_d', (4, 3, 7), (0, 15.2, -19))
    m.cube(head, 'dark', (2, 1, 1), (0, 16.9, -23.2))
    for s in (-1, 1):
        m.cube(head, 'skull', (1, 3, 5), (s * 3.6, 14.6, -14), rot=(0, s * 7, 0))
        m.cube(head, 'skull', (3, 1, 5), (s * 2.9, 19.3, -16.2), rot=(12, 0, s * -22))
        m.cube(head, 'dark', (3, 3, 2), (s * 2.6, 17.2, -15.9))
        m.cube(head, 'glare', (2, 1, 1), (s * 3.1, 17.3, -16.7), rot=(0, 0, s * -20))
        m.cube(head, 'glare', (1, 1, 2), (s * 3.8, 17.5, -15.6), rot=(12, 0, 0))
        m.seg(head, 'fur', (s * 2.8, 18.5, -11.4), (s * 4.4, 22.5, -8.6), 3, 2)
        m.seg(head, 'fur_d', (s * 4.2, 22, -9), (s * 4.9, 25, -5.8), 2, 1)
        for z, h in ((-22.2, 3), (-20.4, 2), (-18.8, 2), (-17.2, 1)):
            m.cube(head, 'tooth', (1, h, 1), (s * 1.6, 13.9 - h / 2, z))
    jaw = m.bone('jaw', (0, 14, -14), 'head')
    m.cube(jaw, 'fur_d', (4, 2, 9), (0, 11.9, -18))
    m.cube(jaw, 'flesh', (3, 1, 8), (0, 13.2, -17.8))
    m.cube(jaw, 'skull', (3, 1, 4), (0, 10.7, -20.6))
    m.cube(jaw, 'mane', (3, 3, 1), (0, 9.8, -16.6), rot=(-20, 0, 0))
    for s in (-1, 1):
        m.cube(jaw, 'tooth', (1, 3, 1), (s * 1.7, 14, -21.8), rot=(0, 0, s * 8))
        m.cube(jaw, 'tooth', (1, 1, 1), (s * 1.6, 13.4, -19.4))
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
    for rad, z, w, h, mat, lean in ((15, -8, 8, 12, 'fur', -34), (12.5, -12, 7, 11, 'mane', -24)):  # two-layer ruff
        for a in range(-132, 133, 24):
            q = math.radians(a)
            m.cube(chest, mat, (w, h, 1), (math.sin(q) * rad, 31 + math.cos(q) * rad, z + abs(a) * .012), rot=(lean, 0, a))
    for x, y, z, d, ln, w in [(0, 45, -1, (0, 1, .55), 19, 6), (-5, 44, -3, (-.5, 1, .4), 14, 5), (5, 44, -3, (.5, 1, .4), 15, 5),
                              (-3, 44, 4, (-.3, 1, 1), 13, 4), (4, 43, 5, (.4, 1, 1.1), 12, 4), (-9, 42, 0, (-1, .9, .4), 10, 4),
                              (9, 42, 0, (1, .9, .4), 9, 4), (0, 37, 7, (0, .8, 1), 9, 3)]:
        m.spike(chest, 'shard', (x, y, z), d, ln, w)
    head = m.bone('head', (0, 31, -12), 'chest')
    m.cube(head, 'fur', (13, 11, 10), (0, 31.4, -17))
    m.cube(head, 'skull', (12, 4, 10), (0, 37.4, -17.6), rot=(11, 0, 0))
    m.cube(head, 'skull', (8, 2, 8), (0, 40, -15.6), rot=(6, 0, 0))
    m.cube(head, 'skull', (8, 4, 12), (0, 33.4, -26.4), rot=(9, 0, 0))
    m.cube(head, 'skull', (4, 1, 11), (0, 35.6, -25.6), rot=(9, 0, 0))
    m.cube(head, 'fur_d', (8, 5, 10), (0, 30, -26))
    m.cube(head, 'flesh', (6, 1, 9), (0, 27.3, -25.8))
    m.cube(head, 'skull', (8, 3, 2), (0, 30, -31.6))
    for s in (-1, 1):
        m.cube(head, 'dark', (2, 2, 1), (s * 1.7, 32.7, -32.2), rot=(0, 0, s * 14))
        m.cube(head, 'skull', (2, 5, 8), (s * 6.4, 30, -18.2), rot=(0, s * 6, 0))
        m.cube(head, 'skull', (2, 3, 6), (s * 4.6, 29.8, -24.4), rot=(8, s * 8, 0))
        m.cube(head, 'dark', (5, 5, 2), (s * 4.6, 34.6, -21.9), rot=(0, 0, s * -12))
        m.cube(head, 'glare', (3, 2, 1), (s * 5, 34.5, -22.8), rot=(0, 0, s * -20))
        m.cube(head, 'glare', (1, 2, 2), (s * 6.9, 35.2, -21.6))
        m.cube(head, 'skull', (6, 2, 5), (s * 4.4, 38, -22), rot=(14, 0, s * -22))
        for i, z in enumerate((-29.4, -27.4, -25.4, -23.4, -21.6)):
            h = (3, 4, 2, 3, 2)[i]
            m.cube(head, 'tooth', (1, h, 1), (s * 3.6, 27.8 - h / 2, z))
        m.seg(head, 'tooth', (s * 3, 28.6, -31), (s * 3.3, 24, -31.8), 2)
        m.seg(head, 'tooth', (s * 3.3, 24.6, -31.7), (s * 3.2, 21.8, -31.2), 1)
        m.cube(head, 'tooth', (1, 2, 1), (s * 1, 27.8, -31.6))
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
    m.cube(jaw, 'fur_d', (9, 4, 14), (0, 23.9, -23.6))
    m.cube(jaw, 'skull', (8, 3, 5), (0, 22.9, -29))
    m.cube(jaw, 'skull', (10, 2, 8), (0, 24.9, -21.4))
    m.cube(jaw, 'flesh', (7, 1, 12), (0, 26.2, -23.8))
    m.cube(jaw, 'flesh', (3, 1, 9), (0, 26.9, -24.4), rot=(5, 0, 0))
    m.cube(jaw, 'shard', (5, 2, 1), (0, 27.2, -18.4))
    for z, h in ((-26, 7), (-22, 6)):
        m.cube(jaw, 'mane', (7, h, 1), (0, 21.8 - h / 2 + 1, z), rot=(-26, 0, 0))
    for s in (-1, 1):
        m.seg(jaw, 'tooth', (s * 4.2, 24.4, -29), (s * 5.4, 29.2, -30.6), 2)
        m.seg(jaw, 'tooth', (s * 5.3, 28.8, -30.5), (s * 5.2, 32, -30.4), 1)
        for z in (-26.6, -24.2, -21.8):
            m.cube(jaw, 'tooth', (1, 2, 1), (s * 3.9, 27, z))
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
          'head': {'r': {0: Z, 0.8: [10, 0, 0], 1.9: [-8, 0, 0], 2.4: Z}},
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


ALL = [gloomfang(), hollowmaw(), warden(), gate()]
