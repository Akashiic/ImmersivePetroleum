#!/usr/bin/env python3
"""Generates the 1.7.10 manual from upstream Immersive Petroleum's manual files.

Usage: gen_manual.py <upstream checkout (branch 1.21.1)> [extra locale dir ...]

Writes assets/immersivepetroleum/manual/structure.json (page layout, language independent)
and a generated block in each lang/<locale>.lang with the entry names, subtexts and text
segments (ie.manual.entry.immersivepetroleum.<entry>.s<n>). An extra locale dir holds
<locale>/<upstream entry>.txt files in upstream's format (used for pt_br, which upstream lacks).
"""
import json, os, re, sys

UP = sys.argv[1]
EXTRA = sys.argv[2:]
HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'immersivepetroleum')
MANUAL = os.path.join(UP, 'src', 'main', 'resources', 'assets', 'immersivepetroleum', 'manual')
UPLANG = os.path.join(UP, 'src', 'main', 'resources', 'assets', 'immersivepetroleum', 'lang')

# upstream entry -> backport entry key, in manual order
ENTRIES = [
    ('derrick', 'derrick'), ('pumpjack', 'pumpjack'), ('oiltank', 'oiltank'),
    ('distillationtower', 'distillation'), ('hydrotreater', 'hydrotreater'), ('cokerunit', 'coker'),
    ('plastics', 'plastics'), ('portable_generator', 'generator'), ('lubricant', 'lubrication'),
    ('flarestack', 'flarestack'), ('projector', 'projector'), ('speedboat', 'motorboat'),
    ('asphalt', 'materials'), ('fluids', 'fluids'), ('molotov', 'molotov'),
]
OURS = dict(ENTRIES)
OURS['reservoir'] = 'reservoir'
# upstream IE manual entries -> IE 1.7.10 entries (None: plain text)
IE_LINKS = {
    'bottling_machine': 'bottlingMachine', 'chemical_thrower': 'chemthrower', 'coke_and_graphite': 'cokeoven',
    'concrete': 'concrete', 'crusher': 'crusher', 'diesel_generator': 'dieselgen', 'engineers_workbench': 'workbench',
    'excavator': 'excavator', 'industrial_fluids': 'biodiesel', 'refinery': 'biodiesel', 'industrial_hemp': 'hemp',
    'jerrycan': 'jerrycan', 'tank': 'tanksilo', 'revolver_cartridges': 'bullets',
}
ITEMS = {'immersivepetroleum:speedboat': 'immersivepetroleum:motorboat'}
MULTIBLOCKS = {'derrick', 'pumpjack', 'oiltank', 'distillationtower', 'hydrotreater', 'cokerunit'}
LOCALES = {'en_us': 'en_US', 'en_gb': 'en_GB', 'cs_cz': 'cs_CZ', 'de_de': 'de_DE', 'es_ar': 'es_AR', 'es_cl': 'es_CL',
           'es_ec': 'es_EC', 'es_es': 'es_ES', 'es_mx': 'es_MX', 'es_uy': 'es_UY', 'es_ve': 'es_VE', 'ja_jp': 'ja_JP',
           'ko_kr': 'ko_KR', 'ru_ru': 'ru_RU', 'zh_cn': 'zh_CN', 'pt_br': 'pt_BR'}
TOKEN = re.compile(r'(<&[A-Za-z0-9_]+>)')
LINK = re.compile(r'<link;([^;>]*);([^;>]*)(?:;([^;>]*))?>')


def link(m):
    target, text, anchor = m.group(1), m.group(2), m.group(3)
    if target.startswith('immersivepetroleum:'):
        key = OURS.get(target.split(':', 1)[1])
        if key is None:
            return text
        return '<link;immersivepetroleum.%s;%s%s>' % (key, text, (';@' + anchor) if anchor else '')
    ie = IE_LINKS.get(target)
    return '<link;%s;%s>' % (ie, text) if ie else text


def clean(text):
    text = re.sub(r'\s*<np>\s*', '<np>', text.replace('\r\n', '\n')).strip('\n')
    text = re.sub(r'^(<np>)+|(<np>)+$', '', text)
    text = LINK.sub(link, text)
    text = re.sub(r'<config;i;([a-z_]+)>', r'<ipconfig;\1>', text)
    text = re.sub(r'<keybind;([^>]+)>', r'<ipkey;\1>', text)
    return text.replace('\n', '<br>')


def parse(path):
    with open(path, encoding='utf-8') as f:
        lines = f.read().split('\n')
    title, sub, body = lines[0].strip(), lines[1].strip(), '\n'.join(lines[2:])
    layout, texts = [], []
    # Only anchors shape the layout; <np> stays in the text as a forced page break, so locales
    # that break pages elsewhere still share one layout.
    for part in TOKEN.split(body):
        if part.startswith('<&'):
            layout.append({'anchor': part[2:-1]})
        elif part.strip() and part.strip() != '<np>':
            layout.append({'text': 's%d' % len(texts)})
            texts.append(clean(part))
    return title, sub, layout, texts


def special(name, spec):
    t = spec['type']
    if t == 'multiblock':
        return {'multiblock': spec['name'].rsplit('/', 1)[1]}
    if t == 'crafting':
        ids = spec.get('recipes') or [spec['recipe']]
        return {'crafting': [ITEMS.get(i, i) for i in ids]}
    ids = spec.get('items') or [spec['id']]
    return {'items': [ITEMS.get(i, i) for i in ids]}


def shape(layout):
    return [('t' if 'text' in e else e['anchor']) for e in layout]


structure = []
lang = {code: [] for code in LOCALES}
for up, ours in ENTRIES:
    title, sub, layout, texts = parse(os.path.join(MANUAL, 'en_us', up + '.txt'))
    specials_path = os.path.join(MANUAL, up + '.json')
    specials = json.load(open(specials_path, encoding='utf-8')) if os.path.exists(specials_path) else {}
    for e in layout:
        if 'anchor' in e and e['anchor'] in specials:
            e.update(special(e['anchor'], specials[e['anchor']]))
    structure.append({'key': ours, 'pages': layout})
    for code in LOCALES:
        dirs = [os.path.join(d, code) for d in EXTRA] + [os.path.join(MANUAL, code)]
        src = next((os.path.join(d, up + '.txt') for d in dirs if os.path.exists(os.path.join(d, up + '.txt'))), None)
        if src is None:
            continue
        t, s, lay, tx = parse(src)
        if shape(lay) != shape(layout):
            print('skip %s/%s: page layout differs from en_us' % (code, up), file=sys.stderr)
            continue
        base = 'ie.manual.entry.immersivepetroleum.' + ours
        lang[code] += ['%s.name=%s' % (base, t), '%s.subtext=%s' % (base, s)]
        lang[code] += ['%s.%s=%s' % (base, 's%d' % i, v) for i, v in enumerate(tx)]

# Reservoir entry strings (upstream builds that entry in code; so does the backport).
for code in LOCALES:
    cands = [os.path.join(d, code, 'lang.json') for d in EXTRA] + [os.path.join(UPLANG, code + '.json')]
    p = next((c for c in cands if os.path.exists(c)), None)
    if p is None:
        continue
    data = json.load(open(p, encoding='utf-8'))
    for k, v in data.items():
        if k == 'ie.manual.entry.reservoirs.title':
            lang[code].append('ie.manual.entry.immersivepetroleum.reservoir.name=' + v)
        elif k == 'ie.manual.entry.reservoirs.subtitle':
            lang[code].append('ie.manual.entry.immersivepetroleum.reservoir.subtext=' + v)
        if k.startswith('desc.immersivepetroleum.info.reservoir.'):
            lang[code].append('%s=%s' % (k, v))
        if k.startswith('ie.manual.entry.reservoirs.'):
            v = clean(v.replace('<np>', '')) if '.oil' in k else v.replace('\n', '<br>')
            lang[code].append('%s=%s' % (k, v))

out = os.path.join(ASSETS, 'manual')
os.makedirs(out, exist_ok=True)
with open(os.path.join(out, 'structure.json'), 'w', encoding='utf-8') as f:
    json.dump(structure, f, indent=1, ensure_ascii=False)
    f.write('\n')

BEGIN, END = '# BEGIN generated manual (tools/gen_manual.py)', '# END generated manual'
for code, lines in lang.items():
    if not lines:
        continue
    path = os.path.join(ASSETS, 'lang', LOCALES[code] + '.lang')
    old = open(path, encoding='utf-8').read() if os.path.exists(path) else ''
    if BEGIN in old:
        old = old[:old.index(BEGIN)] + old[old.index(END) + len(END):].lstrip('\n')
    block = '\n'.join([BEGIN] + lines + [END]) + '\n'
    with open(path, 'w', encoding='utf-8') as f:
        f.write(old.rstrip('\n') + ('\n\n' if old.strip() else '') + block)
    print('%s: %d lines' % (LOCALES[code], len(lines)))
