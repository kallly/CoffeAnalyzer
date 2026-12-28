"""Lecture du catalogue partagé avec l'appli (dossier `catalog/`)."""
import json
import os
from functools import lru_cache
from pathlib import Path

ZONES = 7
NUMERIC = {"number", "duration", "scale", "rating", "grind", "heat"}


class Catalog:
    def __init__(self, root: Path):
        read = lambda p: json.loads((root / p).read_text("utf-8"))
        self.criteria = {c["id"]: c for c in read("criteria.json")["criteria"]}
        self.types = {t["id"]: t for t in (read(p.relative_to(root)) for p in sorted((root / "machines").glob("*.json")))}
        self.taste = read("taste.json")
        self.bean = {f["id"]: f for f in read("bean.json")["fields"]}
        self.radar = self.taste["radar"]
        self.tastes = ["rating", *self.radar]

    def options(self, c: dict, field: dict | None = None) -> list[str]:
        """Options d'un choix, dans l'ordre du catalogue."""
        ids = ["yes", "no"] if c["type"] == "bool" else [o["id"] for o in c.get("options", [])]
        keep = (field or {}).get("options")
        return [i for i in ids if i in keep] if keep else ids


@lru_cache
def catalog() -> Catalog:
    default = Path(__file__).resolve().parents[2] / "catalog"
    return Catalog(Path(os.environ.get("CATALOG_DIR", default)))


class Grinder:
    """Même règle que `Grinder` dans l'appli : la position 0..1 passe par les termes."""

    def __init__(self, d: dict | None = None):
        d = d or {}
        self.id = d.get("id")
        self.numeric = bool(d.get("numeric", False))
        self.min, self.max = float(d.get("min", 0)), float(d.get("max", 40))
        self.step = float(d.get("step", 1)) or 1.0
        self.archived = bool(d.get("archived", False))
        low = bool(d.get("fineIsLow", True))
        self.sign = 1 if low else -1
        fine, coarse = (self.min, self.max) if low else (self.max, self.min)
        bounds = d.get("bounds") or []
        inner = bounds if len(bounds) == ZONES - 1 else [fine + (coarse - fine) * i / ZONES for i in range(1, ZONES)]
        self.edges = [fine, *inner, coarse]

    def position(self, raw: float) -> float:
        if not self.numeric:
            return min(1.0, max(0.0, (raw + 0.5) / ZONES))
        zone = sum(raw * self.sign >= e * self.sign for e in self.edges[1:-1])
        a, b = self.edges[zone], self.edges[zone + 1]
        inside = 0.5 if a == b else min(1.0, max(0.0, (raw - a) / (b - a)))
        return (zone + inside) / ZONES

    def raw(self, position: float) -> float:
        p = min(1.0, max(0.0, position)) * ZONES
        zone = min(int(p), ZONES - 1)
        if not self.numeric:
            return float(zone)
        a, b = self.edges[zone], self.edges[zone + 1]
        value = a + (b - a) * (p - zone)
        return min(self.max, max(self.min, self.min + round((value - self.min) / self.step) * self.step))


def number(text) -> float | None:
    try:
        x = float(text)
    except (TypeError, ValueError):
        return None
    return x if abs(x) < 1e9 else None


def text(x: float) -> str:
    """Nombre tel que l'appli l'écrit : point décimal, sans zéro inutile."""
    r = round(x, 3)
    return str(int(r)) if r == int(r) else repr(r)
