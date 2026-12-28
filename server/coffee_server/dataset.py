"""Transforme les cafés en tableau de nombres, sans jamais inventer une valeur manquante."""
from dataclasses import dataclass
from datetime import date, datetime, timezone
from zoneinfo import ZoneInfo

import numpy as np

from .catalog import NUMERIC, Catalog, Grinder, number, text


@dataclass(frozen=True)
class Factor:
    """Une case qui peut expliquer un goût. `options` : colonnes d'un choix sans ordre."""
    id: str
    setting: bool
    kind: str  # number, grind, ordinal, choice
    options: tuple[str, ...] = ()
    field: dict | None = None

    def __hash__(self):
        return hash(self.id)


def day(brew: dict) -> date:
    try:
        zone = ZoneInfo(brew.get("zone") or "UTC")
    except Exception:
        zone = timezone.utc
    return datetime.fromtimestamp(brew["startedAt"] / 1000, zone).date()


def days_since(iso: str | None, at: date) -> float | None:
    try:
        n = (at - date.fromisoformat(iso)).days
    except (TypeError, ValueError):
        return None
    return float(n) if n >= 0 else None


def families(selection: str) -> set[str]:
    return {p.split(".")[0].split(":")[0] for p in selection.split(",") if p and p != "none"}


class Dataset:
    """Cafés terminés d'une cafetière. L'appli choisit lesquels (période, noir ou lait, torréfaction)."""

    def __init__(self, cat: Catalog, machine: dict, brews: list[dict], beans: dict[str, dict], grinders: dict[str, dict]):
        self.cat, self.machine, self.beans = cat, machine, beans
        self.type = cat.types[machine["typeId"]]
        self.grinders = {k: Grinder(v) for k, v in grinders.items()}
        self.heat_max = float(machine.get("heatMax", 9)) or 9.0
        self.brews = sorted((b for b in brews if b.get("finishedAt") and b.get("typeId") == machine["typeId"]), key=lambda b: (b["startedAt"], b["id"]))
        self.factors = self._factors("prep") + self._factors("during")
        self.settings = [f for f in self.factors if f.setting]

    # ---- Lecture

    @staticmethod
    def raw(brew: dict, cid: str) -> str | None:
        v = brew.get("values", {}).get(cid)
        return v.get("value") if isinstance(v, dict) else None

    def grinder(self, brew: dict) -> Grinder:
        return self.grinders.get(brew.get("grinderId")) or Grinder()

    def value(self, f: Factor, brew: dict) -> float | None:
        """Nombre comparable ; None si la case est vide."""
        v = self.raw(brew, f.id)
        if v is None:
            return None
        if f.kind == "ordinal":
            ids = self.cat.options(self.cat.criteria[f.id])
            return float(ids.index(v)) if v in ids else None
        n = number(v)
        return self.grinder(brew).position(n) if n is not None and f.kind == "grind" else n

    def to_raw(self, f: Factor, x: float, brew: dict) -> str:
        if f.kind == "ordinal":
            return self.cat.options(self.cat.criteria[f.id])[int(round(x))]
        return text(self.grinder(brew).raw(x) if f.kind == "grind" else x)

    def bean(self, brew: dict) -> dict:
        return self.beans.get(brew.get("beanId")) or {}

    def taste(self, tid: str) -> np.ndarray:
        """Goût noté, ou présence d'une famille d'arômes (`aroma:fruity`). NaN = non noté."""
        if tid.startswith("aroma:"):
            fam = tid[6:]
            got = [self.raw(b, "aromas") for b in self.brews]
            return np.array([np.nan if a is None else float(fam in families(a)) for a in got])
        return np.array([np.nan if (n := number(self.raw(b, tid))) is None else n for b in self.brews])

    # ---- Facteurs et matrices

    def _factors(self, stage: str) -> list[Factor]:
        out = []
        for field in self.type[stage]:
            c = self.cat.criteria[field["c"]]
            if c["id"] == "served_with":
                continue
            setting = c["role"] == "setting"
            if c["type"] in NUMERIC:
                out.append(Factor(c["id"], setting, "grind" if c["type"] == "grind" else "number", field=field))
            elif c.get("ordinal"):
                out.append(Factor(c["id"], setting, "ordinal", field=field))
            elif c["type"] in ("choice", "bool"):
                seen = {self.raw(b, c["id"]) for b in self.brews}
                out.append(Factor(c["id"], setting, "choice", tuple(o for o in self.cat.options(c) if o in seen), field))
        return out

    def columns(self, f: Factor, brews: list[dict]) -> np.ndarray:
        if f.kind != "choice":
            return np.array([[np.nan if (v := self.value(f, b)) is None else v] for b in brews], float).reshape(len(brews), 1)
        got = [self.raw(b, f.id) for b in brews]
        return np.array([[np.nan if g is None else float(g == o) for o in f.options] for g in got], float).reshape(len(brews), len(f.options))

    def context(self, brews: list[dict]) -> np.ndarray:
        """Ce que la recette ne règle pas mais qui compte : torréfaction et fraîcheur."""
        roasts = self.cat.options(self.cat.bean["roast"])
        rows = []
        for b in brews:
            v = self.bean(b).get("values", {})
            r, age = v.get("roast"), days_since(v.get("roast_date"), day(b))
            rows.append([float(roasts.index(r)) if r in roasts else np.nan, np.nan if age is None else np.log1p(age)])
        return np.array(rows, float).reshape(-1, 2)


class Encoder:
    """Réglages qui ont vraiment varié et sont assez souvent remplis, mis à la même échelle."""

    MIN_FILLED = 0.6

    def __init__(self, data: Dataset):
        self.data = data
        n = max(1, len(data.brews))
        self.used: list[tuple[Factor, slice]] = []
        parts, at = [], 0
        for f in data.settings:
            m = data.columns(f, data.brews)
            if m.shape[1] == 0 or np.isfinite(m[:, 0]).sum() < self.MIN_FILLED * n or np.nanmax(np.nanstd(m, axis=0)) < 1e-9:
                continue
            self.used.append((f, slice(at, at + m.shape[1])))
            parts.append(m)
            at += m.shape[1]
        self.recipe_width = at
        ctx = data.context(data.brews)
        self.keep_ctx = [j for j in range(2) if np.isfinite(ctx[:, j]).sum() >= self.MIN_FILLED * n and np.nanstd(ctx[:, j]) > 1e-9]
        parts.append(ctx[:, self.keep_ctx])
        x = np.hstack(parts) if parts else np.zeros((n, 0))
        # La médiane sert de valeur neutre au modèle ; elle n'est jamais montrée ni enregistrée.
        self.median = np.nanmedian(x, axis=0) if x.size else np.zeros(x.shape[1])
        self.scale = np.nanstd(x, axis=0) if x.size else np.ones(x.shape[1])
        self.scale[self.scale < 1e-9] = 1.0
        self.x = self._finish(x)

    def _finish(self, x: np.ndarray) -> np.ndarray:
        return (np.where(np.isfinite(x), x, self.median) - self.median) / self.scale

    def encode(self, brews: list[dict]) -> np.ndarray:
        parts = [self.data.columns(f, brews) for f, _ in self.used] + [self.data.context(brews)[:, self.keep_ctx]]
        return self._finish(np.hstack(parts))

    def groups(self) -> np.ndarray:
        """Même recette = même groupe : un café refait ne doit pas servir à se prédire lui-même."""
        _, g = np.unique(np.round(self.x[:, : self.recipe_width], 3), axis=0, return_inverse=True)
        return g.ravel()
