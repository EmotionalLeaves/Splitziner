#!/usr/bin/env python3
"""Builds app/src/main/assets/popularity.tsv.gz: how well known each game is, for Lumen's "Most popular" sort.

Score = the number of Wikipedia language editions with an article about the game (Wikidata sitelinks), a common
popularity measure. Data from Wikidata (CC0). Usage: python3 tools/build-popularity.py [raw.json] [steam.json]
With no arguments it queries the Wikidata Query Service (slowly, to respect its rate limits).

key() must stay identical to Popularity.key() in the app.
"""
import collections, gzip, json, os, re, sys, time, unicodedata, urllib.error, urllib.parse, urllib.request

UA = {"User-Agent": "LumenLauncher (https://github.com/EmotionalLeaves/Splitziner; popularity table build)"}

# Lumen system id -> Wikidata items for the console(s). Checked against games' own platform statements.
PLATFORMS = {
    "nes": ["Q172742"], "fds": ["Q135321"], "snes": ["Q183259"], "n64": ["Q184839"], "gc": ["Q182172"], "wii": ["Q8079"],
    "wiiu": ["Q56942"], "switch": ["Q19610114"], "gb": ["Q186437"], "gbc": ["Q203992"], "gba": ["Q188642"],
    "nds": ["Q170323"], "3ds": ["Q203597"], "virtualboy": ["Q164651"], "psx": ["Q10677"], "ps2": ["Q10680"],
    "ps3": ["Q10683"], "psp": ["Q170325"], "genesis": ["Q10676"], "master": ["Q209868"], "gamegear": ["Q751719"],
    "segacd": ["Q1047516"], "sega32x": ["Q1063978"], "saturn": ["Q200912"], "dreamcast": ["Q184198"],
    "sg1000": ["Q1136956"], "tg16": ["Q1057377"], "pcfx": ["Q1136902"], "neogeo": ["Q1054350", "Q64428080", "Q3338058"],
    "neogeocd": ["Q2703883"], "ngp": ["Q939881"], "atari2600": ["Q206261"], "atari5200": ["Q743222"],
    "atari7800": ["Q753600"], "jaguar": ["Q650601"], "lynx": ["Q753657"], "atarist": ["Q627302"],
    "coleco": ["Q1046862"], "intellivision": ["Q1061441"], "vectrex": ["Q767631"], "ws": ["Q1065792"],
    "c64": ["Q99775"], "amiga": ["Q100047"], "msx": ["Q853547"], "zxspectrum": ["Q23882"], "cpc": ["Q478829"],
    "dos": ["Q170434"], "xbox": ["Q132020"], "xbox360": ["Q48263"], "ngage": ["Q336434"], "pokemini": ["Q1759168"],
    "arcade": ["Q192851"],
}

ROMAN = {"ii": "2", "iii": "3", "iv": "4", "v": "5", "vi": "6", "vii": "7", "viii": "8", "ix": "9"}
DROP = {"the", "version", "edition"}


def key(s):
    s = unicodedata.normalize("NFKD", s)
    s = "".join(c for c in s if not unicodedata.combining(c)).lower().replace("&", " and ")
    s = re.sub(r"\([^)]*\)|\[[^\]]*\]", " ", s)
    return "".join(ROMAN.get(w, w) for w in re.split(r"[^a-z0-9]+", s) if w and w not in DROP)


def pair_names(name):
    """"Pokémon FireRed and LeafGreen" -> ["Pokémon FireRed", "Pokémon LeafGreen"]: paired releases that
    Wikipedia covers in one article, while each ROM is one of them."""
    m = re.fullmatch(r"(.+?)\s+(?:and|&|/)\s+([^:]+?)(:.*)?", name)
    if not m:
        return []
    left, right, rest = m.group(1).split(), m.group(2).split(), m.group(3) or ""
    if len(left) < 2 or not 1 <= len(right) <= 2:
        return []
    return [" ".join(left) + rest, " ".join(left[:-1] + right) + rest]


def sparql(q, tries=10):
    url = "https://query.wikidata.org/sparql?" + urllib.parse.urlencode({"query": q, "format": "json"})
    for _ in range(tries):
        try:
            return json.load(urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120))["results"]["bindings"]
        except urllib.error.HTTPError as e:
            time.sleep(int(e.headers.get("retry-after") or 10) + 2)
        except Exception:
            time.sleep(15)
    raise SystemExit("Wikidata didn't answer")


def pull():
    out = {}
    for pid, qs in PLATFORMS.items():
        # Many items carry their name only as a "mul" (all-languages) label, not "en".
        q = """SELECT ?g ?links (SAMPLE(?l) AS ?label) (GROUP_CONCAT(DISTINCT ?a; separator="|") AS ?aliases) WHERE {
          VALUES ?p { %s } ?g wdt:P400 ?p; wikibase:sitelinks ?links; rdfs:label ?l. FILTER(LANG(?l) IN ("en", "mul"))
          OPTIONAL { ?g skos:altLabel ?a. FILTER(LANG(?a) IN ("en", "mul")) } } GROUP BY ?g ?links""" % " ".join("wd:" + x for x in qs)
        out[pid] = [[r["g"]["value"].rsplit("/", 1)[1], int(r["links"]["value"]), r["label"]["value"], r.get("aliases", {}).get("value", "")]
                    for r in sparql(q)]
        print(pid, len(out[pid]), file=sys.stderr)
        time.sleep(3)
    steam = {}
    for r in sparql("SELECT ?id ?links WHERE { ?g wdt:P1733 ?id; wikibase:sitelinks ?links. FILTER(?links >= 2) }"):
        if r["id"]["value"].isdigit():
            steam[r["id"]["value"]] = max(steam.get(r["id"]["value"], 0), int(r["links"]["value"]))
    return out, steam


def build(raw, steam, path):
    table = collections.defaultdict(dict)
    for pid, rows in raw.items():
        for _qid, links, label, aliases in rows:
            names = [label] + [a for a in aliases.split("|") if a]
            for name in names:
                k = key(name)
                if len(k) >= 2 and not re.fullmatch(r"q\d+", k):
                    table[pid][k] = max(table[pid].get(k, 0), links)
            for name in names:  # paired releases: a lower priority than real names
                for part in pair_names(name):
                    k = key(part)
                    if len(k) >= 2 and k not in table[pid]:
                        table[pid][k] = links
    lines = [f"{p}\t{k}\t{v}" for p in sorted(table) for k, v in sorted(table[p].items())]
    lines += [f"steam\t{i}\t{v}" for i, v in sorted(steam.items(), key=lambda x: int(x[0]))]
    data = ("# Game popularity: number of Wikipedia language editions with an article about the game.\n"
            "# Built from Wikidata (CC0) by tools/build-popularity.py. Columns: platform, name key, score.\n"
            + "\n".join(lines) + "\n").encode()
    with gzip.GzipFile(path, "wb", 9, mtime=0) as f:
        f.write(data)
    return table, len(lines)


if __name__ == "__main__":
    if len(sys.argv) >= 3:
        raw, steam = json.load(open(sys.argv[1])), json.load(open(sys.argv[2]))
    else:
        raw, steam = pull()
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "popularity.tsv.gz")
    table, n = build(raw, steam, out)
    print(n, "rows,", os.path.getsize(out) // 1024, "KB")
    for title, pid in [("Super Mario World (USA)", "snes"), ("Pokemon - Fire Red Version (USA, Europe)", "gba"),
                       ("Legend of Zelda, The - A Link to the Past (USA)", "snes"), ("Final Fantasy III (USA)", "snes")]:
        print(f"  {title} -> {table[pid].get(key(title))}")
