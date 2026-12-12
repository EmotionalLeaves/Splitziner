#!/usr/bin/env python3
"""Builds app/src/main/assets/platforms.json from Daijishou's MIT-licensed platform files.

Usage: tools/build_platforms.py <path to daijishou/platforms>
Keeps only launchers that need nothing but the game file ({file.path} or {file.uri}).
"""
import json, glob, os, re, sys

src = sys.argv[1]
out = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'assets', 'platforms.json')
platforms = []
for f in sorted(glob.glob(os.path.join(src, '*.json'))):
    try:
        d = json.load(open(f, encoding='utf-8'))
    except Exception:
        continue
    if 'platform' not in d:
        continue
    p = d['platform']
    lib = next((s.split(':', 1)[1] for s in p.get('scraperSourceList') or [] if s.startswith('LIBRETRO:')), None)
    players = []
    for pl in d.get('playerList', []):
        args = pl['amStartArguments']
        if re.search(r'\{tags\.', args) or '{file.' not in args:
            continue
        m = re.search(r'-n\s+([A-Za-z0-9_.]+)/', args)
        if not m:
            continue
        players.append({
            'id': pl['uniqueId'], 'name': pl['name'].split(' - ', 1)[-1].strip(),
            'pkg': m.group(1), 'args': ' '.join(args.split()), 'kill': bool(pl.get('killPackageProcesses')),
            'files': pl.get('acceptedFilenameRegex') or '',
        })
    if players:
        platforms.append({'id': p['uniqueId'], 'name': p['name'], 'libretro': lib, 'players': players})

json.dump({'source': 'Daijishou platforms (MIT, TapiocaFox)', 'platforms': platforms}, open(out, 'w', encoding='utf-8'), separators=(',', ':'))
print(len(platforms), 'platforms,', sum(len(p['players']) for p in platforms), 'players,', os.path.getsize(out), 'bytes')
