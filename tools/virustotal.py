#!/usr/bin/env python3
"""Fait analyser un fichier déjà public par VirusTotal et écrit le badge (format « endpoint » de shields.io).
Usage : virustotal.py fichier.apk badge.json   (clé dans VT_API_KEY ; sans clé, le badge dit « pas encore analysé »)"""
import hashlib, json, os, pathlib, sys, time, urllib.error, urllib.request, uuid

API = os.environ.get("VT_API", "https://www.virustotal.com/api/v3")


def call(path, data=None, kind=None):
    head = {"x-apikey": os.environ["VT_API_KEY"], "accept": "application/json"} | ({"content-type": kind} if kind else {})
    with urllib.request.urlopen(urllib.request.Request(API + path, data=data, headers=head), timeout=120) as r:
        return json.load(r)["data"]


def scan(apk: pathlib.Path, pause=20, tries=60) -> dict:
    edge = uuid.uuid4().hex
    body = f'--{edge}\r\nContent-Disposition: form-data; name="file"; filename="{apk.name}"\r\nContent-Type: application/octet-stream\r\n\r\n'.encode() + apk.read_bytes() + f"\r\n--{edge}--\r\n".encode()
    job = call("/files", body, f"multipart/form-data; boundary={edge}")["id"]
    for _ in range(tries):  # clé gratuite : 4 demandes par minute
        time.sleep(pause)
        a = call(f"/analyses/{job}")["attributes"]
        if a["status"] == "completed":
            return a["stats"]
    raise TimeoutError("analyse VirusTotal trop longue")


def badge(stats: dict | None) -> dict:
    b = {"schemaVersion": 1, "label": "VirusTotal"}
    if stats is None:
        return b | {"message": "pas encore analysé", "color": "lightgrey"}
    bad = stats.get("malicious", 0) + stats.get("suspicious", 0)
    total = bad + stats.get("undetected", 0) + stats.get("harmless", 0)
    if not total:
        return b | {"message": "sans résultat", "color": "lightgrey"}
    return b | {"message": f"{bad}/{total} détection" + ("s" if bad > 1 else ""), "color": "brightgreen" if bad == 0 else "orange" if bad < 4 else "red"}


if __name__ == "__main__":
    apk, out = map(pathlib.Path, sys.argv[1:3])
    stats = scan(apk) if os.environ.get("VT_API_KEY") else None
    out.write_text(json.dumps(badge(stats), ensure_ascii=False))
    print(out.read_text())
    if stats is not None:
        print(f"https://www.virustotal.com/gui/file/{hashlib.sha256(apk.read_bytes()).hexdigest()}")
