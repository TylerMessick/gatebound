"""Item and block art: class weapons as cube models, stones and licence as pixel icons."""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image
import hd
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/gatebound')
for d in ('textures/item', 'textures/block', 'models/item', 'models/block', 'blockstates'): os.makedirs(f'{A}/{d}', exist_ok=True)

R = dict(hd.RAMPS, steel=hd.ramp('1e2430', '3a4456', '626f86', '94a2b8', 'c4d0df', 'ffffff'), wood=hd.ramp('1d120e', '35211a', '523528', '74503a', '946c4e', 'b48c68'),
         fire=hd.ramp('6e1408', 'b8300c', 'f06a14', 'ffa62e', 'ffdd70', 'fff8d0'), heal=hd.ramp('0f5a3a', '1f9560', '4ccf8a', '8cf0b6', 'c8ffdc', 'ffffff'),
         death=hd.ramp('20103c', '43217a', '7440c0', 'a472ee', 'd2b0ff', 'ffffff'), arcane=hd.ramp('14307a', '2458c8', '4c8cf6', '86b8ff', 'c0dcff', 'ffffff'),
         spirit=hd.ramp('0c5660', '16909a', '3cc8cc', '86eeea', 'c8fffa', 'ffffff'))
KEYS = ['steel', 'wood', 'gilt', 'basalt', 'skull', 'shard', 'fire', 'heal', 'death', 'arcane', 'spirit', 'marble', 'onyx', 'coat_d']
sheet = Image.new('RGBA', (64, 64))
for i, k in enumerate(KEYS):  # one 16x16 shaded swatch per material
    for y in range(16):
        for x in range(16):
            v = .62 - .3 * y / 15 + (.2 if x == 0 or y == 0 else -.2 if x == 15 or y == 15 else 0) + (((x * 7 + y * 13 + x * y) % 5) - 2) * .035
            c = R[k][max(0, min(5, int(v * 6)))]
            sheet.putpixel((i % 4 * 16 + x, i // 4 * 16 + y), c + (255,))
sheet.save(A + '/textures/item/weapons.png')


def el(mat, f, t, rot=None):
    i = KEYS.index(mat); u, v = i % 4 * 4, i // 4 * 4
    e = {'from': f, 'to': t, 'faces': {}}
    d = [abs(t[k] - f[k]) for k in range(3)]
    for n, (a, b) in {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}.items():
        e['faces'][n] = {'uv': [u, v, u + max(.5, min(4, d[a] / 2)), v + max(.5, min(4, d[b] / 2))], 'texture': '#0'}
    if rot: e['rotation'] = {'angle': rot[1], 'axis': rot[0], 'origin': rot[2]}
    return e


def box(mat, w, h, d, y, x=8, z=8, rot=None):
    c = [x - w / 2, y, z - d / 2]
    return el(mat, c, [x + w / 2, y + h, z + d / 2], (rot[0], rot[1], [x, y + h / 2, z]) if rot else None)


def item(name, parts, s=1.0, y=2.5, gui=.62, guiy=0):
    d = {'thirdperson_righthand': {'rotation': [75, 0, 0], 'translation': [0, y, 3], 'scale': [s] * 3},
         'firstperson_righthand': {'rotation': [10, 0, -10], 'translation': [1, 3, 0], 'scale': [.7 * s] * 3},
         'gui': {'rotation': [0, 90, 45], 'translation': [guiy, guiy, 0], 'scale': [gui] * 3}, 'ground': {'translation': [0, 3, 0], 'scale': [.5] * 3},
         'fixed': {'rotation': [0, 90, 45], 'translation': [guiy, guiy, 0], 'scale': [gui] * 3}}
    d['thirdperson_lefthand'], d['firstperson_lefthand'] = d['thirdperson_righthand'], d['firstperson_righthand']
    for p in parts:
        for k in ('from', 'to'):
            p[k] = [round(q, 3) for q in p[k]]
            assert all(-16 <= q <= 32 for q in p[k]), (name, p)
    json.dump({'textures': {'0': 'gatebound:item/weapons', 'particle': 'gatebound:item/weapons'}, 'elements': parts, 'display': d}, open(f'{A}/models/item/{name}.json', 'w'))


item('gate_dagger', [box('basalt', 2, 1.5, 2, -1), box('wood', 1.5, 4.5, 1.5, .5), box('gilt', 2, .5, 2, 1.8), box('gilt', 2, .5, 2, 3.6), box('gilt', 2.8, 1.2, 4.8, 5),
     box('shard', 3, .6, 1.4, 5.3), box('steel', 1, 7.8, 2.8, 6.2, z=7.8), box('basalt', 1.4, 6.8, .8, 6.2, z=9.6), box('shard', 1.1, 6, .6, 7, z=8.3),
     box('steel', 1, 1.5, 1.9, 14, z=7.8), box('steel', 1, 1.5, 1, 15.5, z=7.9)], .85, gui=1)
item('longsword', [box('gilt', 2, 2, 2, -4), box('wood', 1.4, 6, 1.4, -2), box('gilt', 1.8, .5, 1.8, 0), box('gilt', 2.4, 1.6, 9, 4), box('gilt', 2, 2.4, 1.6, 4.6, z=3.8), box('gilt', 2, 2.4, 1.6, 4.6, z=12.2),
     box('arcane', 2.6, 1.8, 1.8, 3.9, rot=('x', 45)), box('steel', 1, 18, 3.2, 5.6), box('basalt', 1.3, 15, .9, 5.6), box('steel', 1, 1.6, 2.2, 23.6), box('steel', 1, 1.4, 1.1, 25.2)], .9, gui=.62, guiy=-3)
item('warhammer', [box('gilt', 2, 1.6, 2, -8), box('wood', 1.6, 26, 1.6, -6.4), box('gilt', 2.1, .8, 2.1, 0), box('gilt', 2.1, .8, 2.1, 8), box('basalt', 6, 7, 6, 18), box('steel', 7, 8, 3, 17.5, z=3.4),
     box('steel', 7, 8, 3, 17.5, z=12.6), box('steel', 5.4, 6.4, 1.6, 18.3, z=1.4), box('steel', 5.4, 6.4, 1.6, 18.3, z=14.6), box('gilt', 6.6, 1, 6.6, 21), box('shard', 6.3, 2, 2, 20.5, rot=('x', 45)), box('gilt', 2, 3, 2, 25)], .9, gui=.5, guiy=-4)
item('hunter_bow', [box('wood', 1.8, 5, 2, 5.5), box('gilt', 2.1, .8, 2.3, 5), box('gilt', 2.1, .8, 2.3, 10.2), box('steel', 1.2, 6, 1.8, 10.6, z=7, rot=('x', 22.5)), box('steel', 1.2, 6, 1.8, -.6, z=7, rot=('x', -22.5)),
     box('steel', 1, 5, 1.4, 15.2, z=10.2, rot=('x', 45)), box('steel', 1, 5, 1.4, -4.2, z=10.2, rot=('x', -45)), box('shard', 1.3, 1.6, 1.6, 18, z=12), box('shard', 1.3, 1.6, 1.6, -3.6, z=12), box('shard', .3, 20, .3, -2, z=12.2)], 1, gui=.72, guiy=0)


def staff(name, core, head, metal='gilt'):
    item(name, [box(metal, 1.6, 2, 1.6, -12), box('wood', 1.3, 30, 1.3, -10), box(metal, 1.9, .8, 1.9, -1), box(metal, 1.9, .8, 1.9, 6), box(metal, 2.4, 1.6, 2.4, 19.4)] + head(core, metal), .9, y=1, gui=.46, guiy=-3)


staff('arcane_staff', 'arcane', lambda c, m: [box(m, 1, 6, 1.2, 20.6, z=4.6, rot=('x', -22.5)), box(m, 1, 6, 1.2, 20.6, z=11.4, rot=('x', 22.5)), box(m, 1, 3, 1, 26, z=4.4, rot=('x', 22.5)), box(m, 1, 3, 1, 26, z=11.6, rot=('x', -22.5)),
      box(c, 3, 3, 3, 22.6, rot=('x', 45)), box(c, 2, 4.6, 2, 21.8)])
staff('mending_staff', 'heal', lambda c, m: [box(m, 1.2, 1.2, 7, 21), box(m, 1.2, 1.2, 7, 28), box(m, 1.2, 7, 1.2, 21.4, z=4.6), box(m, 1.2, 7, 1.2, 21.4, z=11.4), box(c, 1.6, 5, 1.6, 22.6), box(c, 1.5, 1.6, 4.4, 24.4)])
staff('ember_staff', 'fire', lambda c, m: [box('basalt', 4, 2, 4, 20.6), box('basalt', 1, 5, 1, 22, x=6.4, z=6.4), box('basalt', 1, 5, 1, 22, x=9.6, z=9.6), box('basalt', 1, 5, 1, 22, x=6.4, z=9.6), box('basalt', 1, 5, 1, 22, x=9.6, z=6.4),
      box(c, 2.6, 4, 2.6, 22.6), box(c, 1.6, 3, 1.6, 26.2), box(c, .8, 2, .8, 29)])
staff('grave_staff', 'death', lambda c, m: [box('skull', 4, 4, 4.4, 22.4, z=7.6), box('skull', 3, 1.6, 2.6, 20.9, z=6.8), box(c, 1, 1, .4, 24, x=7, z=5.3), box(c, 1, 1, .4, 24, x=9, z=5.3), box('skull', 1, 6, 1, 25, x=5.4, z=9, rot=('z', 22.5)),
      box('skull', 1, 6, 1, 25, x=10.6, z=9, rot=('z', -22.5)), box(c, 1.4, 2, 1.4, 26.4)], 'basalt')
staff('beast_staff', 'spirit', lambda c, m: [box('skull', 1.2, 6, 1.2, 20.6, z=5, rot=('x', -22.5)), box('skull', 1.2, 6, 1.2, 20.6, z=11, rot=('x', 22.5)), box('skull', 1, 4, 1, 25.6, z=5.4, rot=('x', 45)), box('skull', 1, 4, 1, 25.6, z=10.6, rot=('x', -45)),
      box(c, 2.4, 2.4, 2.4, 22.4, rot=('x', 45)), box(c, .8, 1.6, .8, 19, z=4), box(c, .8, 1.6, .8, 18.4, z=12)])


def icon(rows, pal, path):
    im = Image.new('RGBA', (16, 16))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c in pal: im.putpixel((x, y), tuple(int(pal[c][i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    im.save(path)


def gen(name): json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'gatebound:item/{name}'}}, open(f'{A}/models/item/{name}.json', 'w'))


SMALL = ['................'] * 4 + ['......bb........', '.....bwcb.......', '....bwccmb.bb...', '....bccmmdbcmb..', '...bwccmmdbmdb..', '...bccmmmddbdb..', '...bcmmmddb.b...', '....bmmddb......', '.....bbbb.......'] + ['................'] * 3
BIG = ['................', '.......bb.......', '......bwwb..bb..', '..bb.bwccwbbwmb.', '.bwmbbwcccmbcmb.', '.bcmbwcccmmbmdb.', '.bmdbwccmmmdbdb.', '..bbwcccmmmdbb..', '..bwwccmmmddb...', '..bwcccmmmddb...', '..bcccmmmdddb...',
       '...bcmmmdddb....', '....bmmdddb.....', '.....bbbbb......', '................', '................']
CRY = ['................', '.........bb.....', '........bwcb....', '...bb...bwcb....', '..bwcb.bwcmb....', '..bwcb.bwcmb.bb.', '..bcmb.bccmbbwcb', '..bcmbbwccmbbcmb', '..bcmmbwcmmbbcmb', '...bmmbccmdbcmdb', '...bmdbcmmdbmdb.',
       '....bdbcmddbdb..', '.....bbmmddbb...', '......bbbbb.....', '................', '................']
icon(SMALL, dict(b='14202c', w='ffffff', c='c9dfe6', m='8fb0bd', d='587887'), A + '/textures/item/essence_stone.png'); gen('essence_stone')
icon(BIG, dict(b='101c30', w='ffffff', c='b4e6ff', m='5cb4ea', d='2a6aa8'), A + '/textures/item/essence_stone_boss.png'); gen('essence_stone_boss')
icon(CRY, dict(b='08204a', w='e4f8ff', c='74ccff', m='2f8ce4', d='1a56a8'), A + '/textures/item/mana_crystal.png'); gen('mana_crystal')
icon(['................', '................', '.bbbbbbbbbbbbbb.', '.bggggggggggggb.', '.bgddddddddddgb.', '.bgdpppdwwwwdgb.', '.bgdpkpddddddgb.', '.bgdpppdwwwddgb.', '.bgdkkkddddddgb.', '.bgdkkkdwwwwdgb.', '.bgddddddddddgb.', '.bggggggggggggb.', '.bbbbbbbbbbbbbb.'] + ['................'] * 3,
     dict(b='0c0f18', g='c8973c', d='1c2436', p='d5a384', k='4a4f5e', w='b4bac6'), A + '/textures/item/hunter_license.png'); gen('hunter_license')
TONIC = ['................', '......wwww......', '......bkkb......', '.......gg.......', '......bggb......', '.....bg..gb.....', '....bg....gb....', '...bgccccccgb...', '...bccwcccmcb...', '...bcwcccmmcb...', '...bccccmmmcb...', '....bccmmmcb....', '.....bbbbbb.....'] + ['................'] * 3
icon(TONIC, dict(b='0c1c38', w='c9a878', k='7a5636', g='a8c8dc', c='4ab4ff', m='1f6cf0'), A + '/textures/item/mana_tonic.png'); gen('mana_tonic')
icon(['................'] * 3 + ['.........bbb....', '.......bbccwb...', '.....bbccccmb...', '...bbccccmmdb...', '..bwccvcmmddb...', '..bccvvmmddb....', '..bcmmvmddb.....', '..bmmmmddb......', '...bdddbb.......', '....bbb.........'] + ['................'] * 3,
     dict(b='141824', w='c4d0df', c='8c97b0', m='616a85', d='434960', v='3cc2fb'), A + '/textures/item/mana_whetstone.png'); gen('mana_whetstone')
RINGI = ['................', '......bbbb......', '.....bjjwjb.....', '.....bjjjjb.....', '....bgbjjbgb....', '...bggbbbbggb...', '..bggb....bgdb..', '..bgb......bdb..', '..bgb......bdb..', '..bgb......bdb..', '..bggb....bddb..', '...bggbbbbddb...', '....bgggdddb....', '.....bbbbbb.....', '................', '................']
icon(RINGI, dict(b='2e1c10', g='ecc868', d='946527', j='5c9bff', w='ffffff'), A + '/textures/item/ring_of_focus.png'); gen('ring_of_focus')
icon(['................', '...b........b...', '..bgb......bgb..', '..bgb......bgb..', '...bgb....bgb...', '...bgb....bgb...', '....bgb..bgb....', '.....bgbbgb.....', '......bggb......', '.....bgjjgb.....', '....bgjwjjgb....', '....bgjjjjgb....', '....bgjjjjgb....', '.....bgjjgb.....', '......bggb......', '.......bb.......'],
     dict(b='1e2430', g='c4d0df', j='40dcdc', w='ffffff'), A + '/textures/item/mana_pendant.png'); gen('mana_pendant')
icon(['................', '................', '................', '...bbbbbbbbbb...', '..bgggggggggdb..', '.bgrrrrrrrrrrdb.', '.bgrrwrjjrrrrdb.', '.bgrrrjjjjrrrdb.', '.bgrrrjjjjrrrdb.', '.bgrrrrjjrrrrdb.', '.bgrrrrrrrrrrdb.', '..bdddddddddddb.', '...bbbbbbbbbbb..'] + ['................'] * 3,
     dict(b='1d120e', g='ecc868', d='946527', r='74503a', j='e0405a', w='b48c68'), A + '/textures/item/band_of_vigor.png'); gen('band_of_vigor')
icon(['................', '..........bbb...', '........bbwcb...', '......bbwccmb...', '.....bwcccmb....', '....bwccmmb.....', '....bccmmbb.....', '...bwcmbccmb....', '...bccmccmb.....', '...bcmbcmb......', '..bgcmmmb.......', '..bggmbb........', '..bgbb..........', '..bb............', '................', '................'],
     dict(b='143024', g='ecc868', w='f2ffff', c='9be6c8', m='4ccf8a'), A + '/textures/item/swift_charm.png'); gen('swift_charm')
# mana crystal cluster block
t = Image.new('RGBA', (16, 16)); g = hd.ramp('0b3f86', '0f64bd', '1690e2', '3dbdf8', '84e2ff', 'dcfaff')
for y in range(16):
    for x in range(16):
        v = .75 - .5 * y / 15 + (.2 if x % 4 == 0 else -.12 if x % 4 == 3 else 0); t.putpixel((x, y), g[max(0, min(5, int(v * 6)))] + (255,))
t.save(A + '/textures/block/mana_crystal.png')


def c(x, z, w, h, r=None):
    e = {'from': [x - w / 2, 0, z - w / 2], 'to': [x + w / 2, h, z + w / 2], 'shade': False, 'faces': {k: {'uv': [0, 16 - h, w * 2, 16] if k in ('north', 'south', 'east', 'west') else [0, 0, w, w], 'texture': '#0'} for k in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if r: e['rotation'] = {'angle': r[1], 'axis': r[0], 'origin': [x, 0, z]}
    return e


json.dump({'textures': {'0': 'gatebound:block/mana_crystal', 'particle': 'gatebound:block/mana_crystal'}, 'elements': [c(8, 8, 4, 13), c(8, 8, 2, 15), c(4.5, 6, 3, 8, ('z', 22.5)), c(11.5, 9, 3, 9, ('z', -22.5)), c(7, 11.5, 3, 7, ('x', 22.5)), c(9, 4.5, 2, 6, ('x', -22.5))]}, open(A + '/models/block/mana_crystal.json', 'w'))
json.dump({'variants': {'': [{'model': 'gatebound:block/mana_crystal', 'y': y} for y in (0, 90, 180, 270)]}}, open(A + '/blockstates/mana_crystal.json', 'w'))
