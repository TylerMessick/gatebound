"""Render a contact sheet of the preview page: python3 shot.py sheet.png name:anim:time:yaw:pitch ..."""
import asyncio, os, sys
from PIL import Image, ImageDraw
from playwright.async_api import async_playwright

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))


async def main(out, specs):
    async with async_playwright() as p:
        b = await p.chromium.launch(args=['--use-gl=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'])
        pg = await b.new_page(viewport={'width': 520, 'height': 520})
        errs = []
        pg.on('pageerror', lambda e: errs.append(str(e)))
        await pg.add_init_script('window.STILL=true')
        await pg.goto('file://' + os.path.join(ROOT, 'preview/gatebound.html'))
        await pg.wait_for_timeout(800)
        await pg.add_style_tag(content='header,nav{display:none!important}')
        shots = []
        for s in specs:
            n, a, t, y, pt = s.split(':')
            await pg.evaluate(f"shot('{n}','{a}',{t},{y},{pt})")
            await pg.wait_for_timeout(250)
            await pg.evaluate(f"shot('{n}','{a}',{t},{y},{pt})")
            await pg.screenshot(path='/tmp/_s.png')
            im = Image.open('/tmp/_s.png').convert('RGB')
            ImageDraw.Draw(im).text((10, 495), f'{n} {a} {t}s', fill=(255, 255, 255))
            shots.append(im)
        cols = min(4, len(shots))
        sheet = Image.new('RGB', (520 * cols, 520 * ((len(shots) + cols - 1) // cols)))
        for i, im in enumerate(shots):
            sheet.paste(im, (520 * (i % cols), 520 * (i // cols)))
        sheet.save(out)
        print('errors', errs)
        await b.close()


asyncio.run(main(sys.argv[1], sys.argv[2:]))
