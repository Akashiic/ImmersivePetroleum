#!/usr/bin/env python3
"""Copies upstream Immersive Petroleum's manual entries into the mod, where the manual of Immersive Engineering loads them.

Usage: gen_manual.py <upstream checkout (branch 1.21.1)>

Also writes a generated block with the texts of the reservoir entry, which is built in code, into each lang file.
tools/manual-locales/<locale> holds what upstream lacks: whole entries, strings (lang.json), and what to connect
where on each machine (connections.json), which is put at the end of its entry.
"""
import json
import os
import re
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
EXTRA = os.path.join(HERE, 'manual-locales')
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets')
OURS = os.path.join(OUT, 'immersivepetroleum')
# upstream name -> name in this version
ITEMS = {'immersivepetroleum:speedboat': 'immersivepetroleum:motorboat'}
BEGIN, END = '# BEGIN generated manual (tools/gen_manual.py)', '# END generated manual'


def rename(value):
    if isinstance(value, dict):
        return {key: rename(entry) for key, entry in value.items()}
    if isinstance(value, list):
        return [rename(entry) for entry in value]
    return ITEMS.get(value, value)


def read_json(path):
    if not os.path.exists(path):
        return {}
    with open(path, encoding='utf-8') as file:
        return json.load(file)


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as file:
        file.write(text)


def copy_entries(source, target):
    shutil.rmtree(target, ignore_errors=True)
    for name in sorted(os.listdir(source)):
        if name.endswith('.json'):
            write(os.path.join(target, name), json.dumps(rename(read_json(os.path.join(source, name))), indent='\t') + '\n')
    for locale in sorted(set(filter(lambda name: '.' not in name, os.listdir(source))) | set(os.listdir(EXTRA))):
        connections = read_json(os.path.join(EXTRA, locale, 'connections.json'))
        for folder in (os.path.join(source, locale), os.path.join(EXTRA, locale)):
            for name in sorted(os.listdir(folder)) if os.path.isdir(folder) else ():
                if not name.endswith('.txt'):
                    continue
                with open(os.path.join(folder, name), encoding='utf-8') as file:
                    text = file.read().strip('\n')
                if not text:
                    continue
                if name[:-4] in connections:
                    text += '<np>' + connections[name[:-4]]
                write(os.path.join(target, locale, name), text + '\n')


def copy_strings(source):
    for file_name in sorted(os.listdir(os.path.join(OURS, 'lang'))):
        locale = file_name[:-5].lower()
        strings = read_json(os.path.join(source, locale + '.json'))
        strings.update(read_json(os.path.join(EXTRA, locale, 'lang.json')))
        lines = []
        for key, value in strings.items():
            if key.startswith(('ie.manual.entry.reservoirs.', 'manual.immersivepetroleum.', 'desc.immersivepetroleum.info.reservoir.')):
                lines.append(key + '=' + value.replace('\r', '').replace('\n', '<br>'))
        path = os.path.join(OURS, 'lang', file_name)
        with open(path, encoding='utf-8', newline='') as file:
            old = file.read()
        old = re.sub(re.escape(BEGIN) + '.*' + re.escape(END) + r'\r?\n?', '', old, flags=re.S).rstrip('\n')
        write(path, old + '\n' + ('\n'.join([BEGIN] + lines + [END]) + '\n' if lines else ''))


def main(upstream):
    assets = os.path.join(upstream, 'src', 'main', 'resources', 'assets')
    copy_entries(os.path.join(assets, 'immersivepetroleum', 'manual'), os.path.join(OURS, 'manual'))
    autoload = read_json(os.path.join(assets, 'immersiveengineering', 'manual', 'autoload.json'))
    write(os.path.join(OUT, 'immersiveengineering', 'manual', 'autoload.json'), json.dumps(autoload, indent='\t') + '\n')
    copy_strings(os.path.join(assets, 'immersivepetroleum', 'lang'))


if __name__ == '__main__':
    main(sys.argv[1])
