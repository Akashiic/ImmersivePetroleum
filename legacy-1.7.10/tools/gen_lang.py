#!/usr/bin/env python3
"""Fill the backport's lang/<locale>.lang files from upstream's lang/<locale>.json.

Usage: gen_lang.py <upstream checkout (branch 1.21.1)>

Our keys differ from upstream's, so they are matched through their English text: a key of
our en_US.lang (outside the generated manual block) maps to every upstream key whose en_us
value is the same (case and colour codes ignored). The translation of that upstream key is
written into a block between "# BEGIN generated lang" / "# END generated lang" in the
locale's .lang. pt_BR is left alone (it is maintained by hand). Hand-written lines in a
locale file win over the generated ones: keys already set outside the block are skipped.
"""
import json, os, re, sys

UP = sys.argv[1]
UPLANG = os.path.join(UP, 'src/main/resources/assets/immersivepetroleum/lang')
ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/immersivepetroleum')
LANG = os.path.join(ASSETS, 'lang')
BEGIN, END = '# BEGIN generated lang (tools/gen_lang.py)', '# END generated lang'
MBEGIN, MEND = '# BEGIN generated manual (tools/gen_manual.py)', '# END generated manual'
LOCALES = {'en_gb': 'en_GB', 'cs_cz': 'cs_CZ', 'de_de': 'de_DE', 'es_ar': 'es_AR', 'es_cl': 'es_CL', 'es_ec': 'es_EC',
           'es_es': 'es_ES', 'es_mx': 'es_MX', 'es_uy': 'es_UY', 'es_ve': 'es_VE', 'ja_jp': 'ja_JP', 'ko_kr': 'ko_KR',
           'ru_ru': 'ru_RU', 'zh_cn': 'zh_CN'}


def norm(v):
    return re.sub(r'\s+', ' ', re.sub(r'§.', '', v)).strip().lower()


def strip_block(text, begin, end):
    if begin in text:
        return text[:text.index(begin)] + text[text.index(end) + len(end):]
    return text


def entries(text):
    out = {}
    for line in text.splitlines():
        if '=' in line and not line.startswith('#'):
            k, v = line.split('=', 1)
            out[k.strip()] = v
    return out


ours = entries(strip_block(open(os.path.join(LANG, 'en_US.lang'), encoding='utf-8').read(), MBEGIN, MEND))
up_en = json.load(open(os.path.join(UPLANG, 'en_us.json'), encoding='utf-8'))
by_text = {}
for k, v in up_en.items():
    by_text.setdefault(norm(v), []).append(k)

mapping = {k: by_text[norm(v)] for k, v in ours.items() if norm(v) in by_text}
print('matched %d of %d keys' % (len(mapping), len(ours)))

for code, name in LOCALES.items():
    src = os.path.join(UPLANG, code + '.json')
    if not os.path.exists(src):
        continue
    data = json.load(open(src, encoding='utf-8'))
    path = os.path.join(LANG, name + '.lang')
    old = open(path, encoding='utf-8').read() if os.path.exists(path) else ''
    old = strip_block(old, BEGIN, END)
    handwritten = entries(strip_block(old, MBEGIN, MEND))
    lines = []
    for key, upkeys in sorted(mapping.items()):
        if key in handwritten:
            continue
        v = next((data[u] for u in upkeys if u in data and data[u] != up_en[u]), None)
        if v is None:
            continue
        # upstream uses %s/%1$s like we do; keep newlines as the lang format allows none
        lines.append('%s=%s' % (key, v.replace('\n', '\\n')))
    if not lines:
        continue
    block = '\n'.join([BEGIN] + lines + [END]) + '\n'
    body = old.rstrip('\n')
    with open(path, 'w', encoding='utf-8') as f:
        f.write(block + ('\n' + body + '\n' if body.strip() else ''))
    print('%s: %d lines' % (name, len(lines)))
