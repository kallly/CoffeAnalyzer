#!/usr/bin/env python3
"""Vérifie la cohérence du catalogue. Sortie muette sauf erreur. Usage : tools/validate_catalog.py"""
import json, pathlib, sys

R = pathlib.Path(__file__).resolve().parent.parent / "catalog"
load = lambda p: json.loads((R / p).read_text(encoding="utf-8"))
errs = []
def check(ok, msg):
    if not ok: errs.append(msg)

TYPES = {"number", "duration", "choice", "bool", "scale", "rating", "grind", "heat", "aromas", "defects", "text", "date"}
crit = load("criteria.json")["criteria"]
ids = {c["id"]: c for c in crit}
check(len(ids) == len(crit), "identifiants de critères en double")
for c in crit + load("bean.json")["fields"]:
    i = c["id"]
    check(c["type"] in TYPES, f"{i}: type inconnu {c['type']}")
    check(c["role"] in {"setting", "observation", "taste"}, f"{i}: rôle inconnu")
    if c["type"] in {"number", "duration"}:
        check(all(k in c for k in ("min", "max", "step", "start")), f"{i}: min/max/step/start requis")
        check(c.get("min", 0) <= c.get("start", 0) <= c.get("max", 0), f"{i}: start hors bornes")
    if c["type"] == "choice":
        o = [x["id"] for x in c.get("options", [])]
        check(len(o) >= 2 and len(set(o)) == len(o), f"{i}: options invalides")
    for k, vals in c.get("when", {}).items():
        check(k in ids, f"{i}: when -> {k} inconnu")
idx = load("index.json")
check(sorted(idx["machines"]) == sorted(p.stem for p in (R / "machines").glob("*.json")), "index.json et machines/ diffèrent")
used = set()
check(sorted(p.stem for p in (R / "tips").glob("*.md")) == sorted(idx["machines"]), "tips/ : un fichier .md par machine")
for m in idx["machines"]:
    d = load(f"machines/{m}.json")
    check(d["id"] == m, f"{m}: id différent du nom de fichier")
    enabled = {e for c in d["capabilities"] for o in c["options"] for e in o["enables"]}
    seen = [f["c"] for s in ("prep", "during", "cup") for f in d[s]]
    check(len(seen) == len(set(seen)), f"{m}: critère présent deux fois")
    check(enabled <= set(seen), f"{m}: enables absents des étapes {enabled - set(seen)}")
    zones = d.get("ratios", [])
    check(len(zones) >= 2 and all(z["label"] and z["help"] and 0 < z["min"] < z["max"] for z in zones), f"{m}: ratios invalides")
    check(all(a["max"] == b["min"] for a, b in zip(zones, zones[1:])), f"{m}: ratios non contigus")
    check(d["ratioWater"] in seen, f"{m}: ratioWater absent")
    for s in ("prep", "during", "cup"):
        for f in d[s]:
            c = ids.get(f["c"])
            if not c:
                errs.append(f"{m}: critère inconnu {f['c']}"); continue
            used.add(f["c"])
            check((c["role"] == "setting") == (s == "prep"), f"{m}/{f['c']}: rôle {c['role']} dans l'étape {s}")
            check(bool(f.get("cap")) == (f["c"] in enabled), f"{m}/{f['c']}: cap et enables incohérents")
            if "delta" in f and c["type"] in {"number", "duration", "grind", "heat"}:
                check("safe" in f, f"{m}/{f['c']}: delta sans bornes safe")
            check("delta" not in f or c.get("learn"), f"{f['c']}: delta sans phrase learn")
            opts = {o["id"] for o in c.get("options", [])}
            check(set(f.get("avoid", []) + f.get("options", [])) <= opts, f"{m}/{f['c']}: option inconnue")
t = load("taste.json")
for i, c in ids.items():
    check(set(c.get("effects", {})) <= set(t["radar"]) and all(c["effects"].values() if "effects" in c else []), f"{i}: effects invalide")
for m in idx["machines"]:
    d = load(f"machines/{m}.json")
    for f in d["during"]:
        for o, fix in f.get("fix", {}).items():
            check(o in {x["id"] for x in ids[f["c"]].get("options", [])} and set(fix) <= {x["c"] for x in d["prep"]} and set(fix.values()) <= {-1, 1}, f"{m}/{f['c']}: fix invalide")
check(set(t["radar"]) <= set(ids), "radar: critère inconnu")
fam = {a["id"] for a in t["aromas"]}
for p in t["profiles"]:
    check(set(p["target"]) == set(t["radar"]), f"profil {p['id']}: cible incomplète")
    check(set(p.get("aromas", [])) <= fam, f"profil {p['id']}: arôme inconnu")
unused = {i for i, c in ids.items() if c["role"] != "taste"} - used
check(not unused, f"critères jamais utilisés: {unused}")
if errs:
    print("\n".join(errs)); sys.exit(1)
