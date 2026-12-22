#!/usr/bin/env python3
"""Gatebound model generator: one source for the in-game GeckoLib files and the 3D preview.

Writes geo/, animations/, textures/entity/ (+ _glowmask) under assets/gatebound and preview/models.json.
Coordinates are Bedrock geo space: pixels, front = -Z, +rx bends a head/torso forward and swings a leg back.
"""
import base64, io, json, math, os, random
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
ASSETS = os.path.join(ROOT, 'src/main/resources/assets/gatebound')

# material: (base rgb, style, glows)
MAT = {
    'hide': ((52, 60, 88), 'skin', False), 'hide_d': ((30, 34, 54), 'skin', False),
    'belly': ((104, 108, 134), 'plate', False), 'claw': ((214, 208, 190), 'bone', False),
    'bone': ((196, 188, 166), 'bone', False), 'mouth': ((96, 24, 44), 'skin', False),
    'crystal': ((84, 214, 255), 'crystal', True), 'eye': ((170, 246, 255), 'flat', True),
    'iron': ((60, 64, 80), 'metal', False), 'iron_d': ((31, 32, 44), 'metal', False),
    'steel': ((108, 118, 140), 'metal', False), 'gold': ((182, 148, 82), 'metal', False),
    'cloth': ((48, 36, 98), 'cloth', False), 'leather': ((66, 46, 36), 'skin', False),
    'glow': ((110, 236, 255), 'flat', True), 'gate': ((60, 140, 255), 'swirl', True),
    'gate_c': ((150, 215, 255), 'swirl', True), 'rock': ((74, 76, 90), 'skin', False),
}


class Model:
    def __init__(self, name):
        self.name, self.bones, self.anims = name, [], {}

    def bone(self, name, pivot, parent=None):
        b = {'name': name, 'pivot': list(pivot), 'parent': parent, 'cubes': []}
        self.bones.append(b)
        return b

    def cube(self, b, mat, size, at, rot=None, pivot=None):
        """at = centre of the cube."""
        c = {'mat': mat, 'size': [int(v) for v in size], 'origin': [at[i] - size[i] / 2 for i in range(3)]}
        if rot:
            c['rot'], c['pivot'] = list(rot), list(pivot or at)
        b['cubes'].append(c)

    def anim(self, name, length, loop, tracks):
        """tracks: {bone: {'r': {t: [x,y,z]}, 'p': {t: [x,y,z]}, 's': {t: [x,y,z]}}}"""
        self.anims[name] = (length, loop, tracks)


def paint(img, x0, y0, w, h, mat, face, rnd):
    base, style, _ = MAT[mat]
    for y in range(h):
        for x in range(w):
            m = 0.92 + rnd.random() * 0.16
            side = face not in ('up', 'down')
            if side:
                m *= 1.12 - 0.26 * (y / max(1, h - 1))
            elif face == 'down':
                m *= 0.7
            else:
                m *= 1.12
            edge_hi = (x == 0 or y == 0) and w > 2 and h > 2
            edge_lo = (x == w - 1 or y == h - 1) and w > 2 and h > 2
            if style == 'metal':
                m *= 1.34 if edge_hi else 0.62 if edge_lo else 1.0
                if w > 8 and h > 8 and x in (2, w - 3) and y in (2, h - 3):
                    m *= 1.7
                if rnd.random() < 0.025:
                    m *= 0.65
            elif style == 'skin':
                if (x // 2 + (y // 2) * 3) % 5 == 0:
                    m *= 0.84
                m *= 1.12 if edge_hi else 0.82 if edge_lo else 1.0
            elif style == 'plate':
                m *= 0.72 if y % 4 == 3 else 1.14 if y % 4 == 0 else 1.0
            elif style == 'bone':
                m *= 1.15 if edge_hi else 0.75 if edge_lo else 1.0
                if y % 3 == 2 and rnd.random() < 0.5:
                    m *= 0.86
            elif style == 'cloth':
                m *= (0.8 if x % 3 == 0 else 1.0)
            elif style == 'crystal':
                m *= 1.45 if (x + y) % 5 == 0 or edge_hi else 0.8 if edge_lo else 1.0
            elif style == 'swirl':
                cx, cy = x - w / 2, y - h / 2
                a = math.atan2(cy, cx) * 3 + math.hypot(cx, cy) * 0.55
                m *= 1.0 + 0.55 * math.sin(a)
            col = tuple(max(0, min(255, int(v * m))) for v in base)
            img.putpixel((x0 + x, y0 + y), col + (255,))


def faces(u, v, w, h, d):
    return [('up', u + d, v, w, d), ('down', u + d + w, v, w, d), ('east', u, v + d, d, h),
            ('north', u + d, v + d, w, h), ('west', u + d + w, v + d, d, h), ('south', u + 2 * d + w, v + d, w, h)]


def pack(model):
    cubes = [c for b in model.bones for c in b['cubes']]
    order = sorted(cubes, key=lambda c: -(c['size'][1] + c['size'][2]))
    for W in (64, 128, 256, 512, 1024):
        x = y = row = 0
        ok = True
        for c in order:
            w, h, d = c['size']
            fw, fh = 2 * (w + d), d + h
            if fw > W:
                ok = False
                break
            if x + fw > W:
                x, y, row = 0, y + row, 0
            c['uv'] = [x, y]
            x += fw
            row = max(row, fh)
        if ok and y + row <= W:
            return W
    raise SystemExit('atlas overflow ' + model.name)


def textures(model, size):
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    glow = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    rnd = random.Random(model.name)
    for b in model.bones:
        for c in b['cubes']:
            w, h, d = c['size']
            for face, x, y, fw, fh in faces(c['uv'][0], c['uv'][1], w, h, d):
                if fw <= 0 or fh <= 0:
                    continue
                paint(img, x, y, fw, fh, c['mat'], face, rnd)
                if MAT[c['mat']][2]:
                    glow.paste(img.crop((x, y, x + fw, y + fh)), (x, y))
    return img, glow


def r3(v):
    return [round(float(x), 3) for x in v]


def geo_json(model, size):
    bones = []
    for b in model.bones:
        out = {'name': b['name'], 'pivot': r3(b['pivot'])}
        if b['parent']:
            out['parent'] = b['parent']
        cubes = []
        for c in b['cubes']:
            q = {'origin': r3(c['origin']), 'size': c['size'], 'uv': c['uv']}
            if 'rot' in c:
                q['rotation'], q['pivot'] = r3(c['rot']), r3(c['pivot'])
            cubes.append(q)
        if cubes:
            out['cubes'] = cubes
        bones.append(out)
    return {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {
        'identifier': 'geometry.' + model.name, 'texture_width': size, 'texture_height': size,
        'visible_bounds_width': 8, 'visible_bounds_height': 8, 'visible_bounds_offset': [0, 2, 0]}, 'bones': bones}]}


def anim_json(model):
    names = {'r': 'rotation', 'p': 'position', 's': 'scale'}
    out = {}
    known = {b['name'] for b in model.bones}
    for name, (length, loop, tracks) in model.anims.items():
        bones = {}
        for bone, chans in tracks.items():
            assert bone in known, (model.name, name, bone)
            bones[bone] = {}
            for ch, keys in chans.items():
                assert max(keys) <= length + 1e-6, (model.name, name, bone, 'key past end')
                bones[bone][names[ch]] = {('%.3f' % t).rstrip('0').rstrip('.') or '0': {'vector': r3(v), 'easing': 'easeInOutSine'}
                                          for t, v in sorted(keys.items())}
        a = {'animation_length': length, 'bones': bones}
        if loop is True:
            a['loop'] = True
        elif loop == 'hold':
            a['loop'] = 'hold_on_last_frame'
        out[name] = a
    return {'format_version': '1.8.0', 'animations': out}


def b64(img):
    buf = io.BytesIO()
    img.save(buf, 'PNG')
    return 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()


def write(models):
    preview = {}
    for sub in ('geo', 'animations', 'textures/entity'):
        os.makedirs(os.path.join(ASSETS, sub), exist_ok=True)
    for m in models:
        size = pack(m)
        img, glow = textures(m, size)
        geo, anim = geo_json(m, size), anim_json(m)
        json.dump(geo, open(f'{ASSETS}/geo/{m.name}.geo.json', 'w'))
        json.dump(anim, open(f'{ASSETS}/animations/{m.name}.animation.json', 'w'))
        img.save(f'{ASSETS}/textures/entity/{m.name}.png')
        glow.save(f'{ASSETS}/textures/entity/{m.name}_glowmask.png')
        preview[m.name] = {'geo': geo, 'anim': anim, 'tex': b64(img), 'glow': b64(glow)}
        print(f'{m.name}: {sum(len(b["cubes"]) for b in m.bones)} cubes, atlas {size}, anims {list(m.anims)}')
    os.makedirs(os.path.join(ROOT, 'preview'), exist_ok=True)
    json.dump(preview, open(os.path.join(ROOT, 'preview/models.json'), 'w'))


if __name__ == '__main__':
    import sys
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    from models import ALL
    write(ALL)
