#!/usr/bin/env python3
"""Builds app/src/main/assets/art-index.tsv.gz: the name of every picture in the libretro thumbnail library for
the systems Lumen knows, so the app can match loosely named ROMs to art without going online to list them.

Reads only the file names from each libretro-thumbnails/<System> repository (git, trees only, no images).
Rows: system<TAB>picture name (without .png)<TAB>kinds (B = box art, S = screenshot).
Usage: python3 tools/build-art-index.py
"""
import collections, gzip, json, os, subprocess, sys, tempfile

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
platforms = json.load(open(os.path.join(ROOT, "app/src/main/assets/platforms.json")))["platforms"]
systems = sorted({p["libretro"] for p in platforms if p.get("libretro")})

rows = []
for system in systems:
    repo = system.replace(" ", "_")
    with tempfile.TemporaryDirectory() as d:
        def git(*a):
            return subprocess.run(["git", "-C", d, *a], capture_output=True, text=True, timeout=900)
        git("init", "-q")
        git("remote", "add", "origin", f"https://github.com/libretro-thumbnails/{repo}")
        r = git("fetch", "-q", "--depth", "1", "--filter=blob:none", "origin", "HEAD")
        if r.returncode != 0:
            print(f"{system}: not found", file=sys.stderr)
            continue
        kinds = collections.defaultdict(set)
        for folder, k in (("Named_Boxarts", "B"), ("Named_Snaps", "S")):
            out = git("ls-tree", "--name-only", "-z", "FETCH_HEAD", folder + "/").stdout
            for path in filter(None, out.split("\0")):
                name = path.split("/", 1)[1]
                if name.endswith(".png"):
                    kinds[name[:-4]].add(k)
        for name in sorted(kinds):
            rows.append(f"{system}\t{name}\t{''.join(sorted(kinds[name]))}")
        print(f"{system}: {len(kinds)}", file=sys.stderr)

data = ("# Picture names in the libretro thumbnail library (github.com/libretro-thumbnails), by system.\n"
        "# Built by tools/build-art-index.py. Columns: system, picture name, kinds (B box art, S screenshot).\n"
        + "\n".join(rows) + "\n").encode()
out = os.path.join(ROOT, "app/src/main/assets/art-index.tsv.gz")
with gzip.GzipFile(out, "wb", 9, mtime=0) as f:
    f.write(data)
print(len(rows), "pictures,", os.path.getsize(out) // 1024, "KB")
