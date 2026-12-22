import json, os
from PIL import Image
A = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/gatebound')

def img(rows, pal, path):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c in pal: im.putpixel((x, y), pal[c])
    im.save(path)

# dagger texture: 16x16 palette sheet, one 4x4 swatch per material
sheet = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
for i, c in enumerate([(196, 210, 232), (70, 80, 104), (96, 232, 255), (182, 148, 82), (52, 34, 30), (30, 31, 44)]):
    for x in range(4):
        for y in range(4):
            f = 1.15 if x == 0 or y == 0 else 0.8 if x == 3 or y == 3 else 1.0
            sheet.putpixel(((i % 4) * 4 + x, (i // 4) * 4 + y), tuple(min(255, int(v * f)) for v in c) + (255,))
sheet.save(A + '/textures/item/gate_dagger.png')
UV = {'steel': (0, 0), 'spine': (4, 0), 'glow': (8, 0), 'gold': (12, 0), 'grip': (0, 4), 'dark': (4, 4)}

def el(mat, f, t):
    u, v = UV[mat]
    return {'from': f, 'to': t, 'faces': {d: {'uv': [u, v, u + 4, v + 4], 'texture': '#0'} for d in ('north', 'south', 'east', 'west', 'up', 'down')}}

# blade points up (+Y), edge toward north
parts = [el('dark', [7, -1, 7], [9, 0.5, 9]), el('grip', [7.25, 0.5, 7.25], [8.75, 5, 8.75]), el('gold', [7, 1.8, 7], [9, 2.3, 9]),
         el('gold', [7, 3.6, 7], [9, 4.1, 9]), el('gold', [6.6, 5, 5.6], [9.4, 6.2, 10.4]), el('glow', [6.5, 5.3, 7.3], [9.5, 5.9, 8.7]),
         el('steel', [7.5, 6.2, 6.4], [8.5, 14, 9.2]), el('spine', [7.3, 6.2, 9.2], [8.7, 13, 10]), el('glow', [7.45, 7, 8], [8.55, 13, 8.6]),
         el('steel', [7.5, 14, 6.9], [8.5, 15.5, 8.8]), el('steel', [7.5, 15.5, 7.4], [8.5, 17, 8.4])]
json.dump({'textures': {'0': 'gatebound:item/gate_dagger', 'particle': 'gatebound:item/gate_dagger'}, 'elements': parts, 'display': {
    'thirdperson_righthand': {'rotation': [75, 0, 0], 'translation': [0, 2.5, 3], 'scale': [0.85, 0.85, 0.85]},
    'thirdperson_lefthand': {'rotation': [75, 0, 0], 'translation': [0, 2.5, 3], 'scale': [0.85, 0.85, 0.85]},
    'firstperson_righthand': {'rotation': [10, 0, -10], 'translation': [1, 3, 0], 'scale': [0.7, 0.7, 0.7]},
    'firstperson_lefthand': {'rotation': [10, 0, 10], 'translation': [1, 3, 0], 'scale': [0.7, 0.7, 0.7]},
    'gui': {'rotation': [0, 90, 45], 'translation': [0, 0, 0], 'scale': [1.0, 1.0, 1.0]},
    'ground': {'translation': [0, 3, 0], 'scale': [0.6, 0.6, 0.6]}, 'fixed': {'rotation': [0, 90, 45]}}},
    open(A + '/models/item/gate_dagger.json', 'w'))

img(['................', '.......bb.......', '......bwwb......', '.....bwccwb.....', '....bwccccmb....', '...bwcccccmmb...',
     '..bwccwwcccmmb..', '..bwcwwccccmmb..', '..bmccccccmmdb..', '...bmccccmmdb...', '....bmccmmdb....', '.....bmmmdb.....',
     '......bmdb......', '.......bb.......', '................', '................'],
    {'b': (8, 30, 64, 255), 'w': (240, 255, 255, 255), 'c': (96, 224, 255, 255), 'm': (44, 140, 220, 255), 'd': (26, 80, 150, 255)},
    A + '/textures/item/gate_core.png')
json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'gatebound:item/gate_core'}}, open(A + '/models/item/gate_core.json', 'w'))
