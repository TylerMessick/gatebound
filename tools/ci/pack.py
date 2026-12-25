"""Downloads the mods of the SLR pack, in the versions he plays with, into run-film/mods, and notes what matters about them."""
import json, os, sys, urllib.request, urllib.parse, zipfile
WANT = {'sodium': 'sodium-neoforge-0.8.15-mc1.21.1.jar', 'epic-fight': 'epic-fight-21.17.3.1-mc1.21.1-neoforge.jar', 'shoulder-surfing-reloaded': 'ShoulderSurfing-NeoForge-1.21.1-5.4.0.jar', 'geckolib': 'geckolib-neoforge-1.21.1-4.9.6.jar', 'jei': 'jei-1.21.1-neoforge-19.76.1.484.jar',
 'jade': 'Jade-1.21.1-NeoForge-15.10.6.jar', 'curios': 'curios-neoforge-9.6.1-1.21.1.jar', 'balm': 'balm-neoforge-1.21.1-21.0.68.jar', 'waystones': 'waystones-neoforge-1.21.1-21.1.48.jar', 'xaeros-minimap': 'xaerominimap-neoforge-1.21.1-26.6.0.jar', 'xaeros-world-map': 'xaeroworldmap-neoforge-1.21.1-1.47.0.jar', 'mouse-tweaks': 'MouseTweaks-neoforge-mc1.21-2.26.1.jar',
 'essential': 'Essential_1-5-3_neoforge_1-21-1.jar'}
SKIP = {'essential'}                                   # needs an account; does not touch the picture
out = sys.argv[1]; os.makedirs(out, exist_ok=True); note = open('pack.txt', 'w')
def get(u): return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'TylerMessick/cursedflow-ci'}), timeout=60).read()
for slug, name in WANT.items():
    if slug in SKIP: continue
    try:
        vs = json.loads(get(f'https://api.modrinth.com/v2/project/{slug}/version?' + urllib.parse.urlencode(dict(loaders='["neoforge"]', game_versions='["1.21.1"]'))))
        files = [(f, v) for v in vs for f in v['files']]
        best = next((q for q in files if q[0]['filename'].lower() == name.lower()), None)
        same = best is not None
        if not best: best = next((q for q in files if q[0].get('primary')), files[0] if files else None)
        if not best: print('PACK none', slug, file=note); continue
        open(os.path.join(out, best[0]['filename']), 'wb').write(get(best[0]['url'])); print('PACK', 'exact' if same else 'NEAREST', slug, best[0]['filename'], file=note)
    except Exception as e: print('PACK failed', slug, e, file=note)
for slug in ('mezz-config', 'mezz_config', 'mezzconfig', 'mezz-config-library'):             # jei will not start without it
    try:
        vs = json.loads(get(f'https://api.modrinth.com/v2/project/{slug}/version?' + urllib.parse.urlencode(dict(loaders='["neoforge"]', game_versions='["1.21.1"]')))); f = vs[0]['files'][0]
        open(os.path.join(out, f['filename']), 'wb').write(get(f['url'])); print('PACK extra', slug, f['filename'], file=note); break
    except Exception as e: print('PACK extra failed', slug, e, file=note)
else:
    for f in os.listdir(out):
        if f.startswith('jei'): os.remove(os.path.join(out, f)); print('PACK without jei', file=note)
try:
    for f in os.listdir(out):
        if 'epic' in f.lower() or 'shoulder' in f.lower():
            z = zipfile.ZipFile(os.path.join(out, f)); lang = [n for n in z.namelist() if n.endswith('lang/en_us.json')]
            for n in lang:
                for k, v in json.loads(z.read(n).decode('utf8', 'replace'), strict=False).items():
                    if k.startswith('key.'): print('KEY', f[:12], k, '=', v, file=note)
            print('\n'.join('CLASS ' + n for n in z.namelist() if any(w in n for w in ('KeyMappings', 'PlayerPatch.class', 'RenderEngine.class', 'ShoulderSurfingImpl', 'ShoulderSurfingCamera', 'IShoulderSurfing', 'ClientConfig', 'mixins.json'))), file=note)
except Exception as e: print('PACK notes failed', e, file=note)
import subprocess
for f in os.listdir(out):
    if 'epic' in f.lower():
        for c in ('yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch', 'yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch', 'yesman.epicfight.world.capabilities.EpicFightCapabilities', 'yesman.epicfight.client.ClientEngine'):
            r = subprocess.run(['javap', '-public', '-cp', os.path.join(out, f), c], capture_output=True, text=True); print('\n'.join('API ' + l for l in (r.stdout + r.stderr).split('\n') if any(w in l for w in ('Mode', 'mode', 'class ', 'static'))), file=note)
        r = subprocess.run(['javap', '-c', '-p', '-cp', os.path.join(out, f), 'yesman.epicfight.client.input.EpicFightKeyMappings'], capture_output=True, text=True); print('\n'.join('BIND ' + l.strip() for l in r.stdout.split('\n') if 'String key.' in l or 'ipush' in l or 'Field' in l and 'GLFW' in l), file=note)
