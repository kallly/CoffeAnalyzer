"""Recherche du café parfait, et variations à plusieurs changements."""
from datetime import datetime, timezone
from itertools import combinations, product

import numpy as np

from .catalog import number, text
from .dataset import Dataset, Factor, day
from .models import Study

CANDIDATES = 4000
MAX_CHANGES = 3


def with_changes(brew: dict, changes: dict[str, str], bean: str | None) -> dict:
    values = {**brew.get("values", {}), **{k: {"value": v} for k, v in changes.items()}}
    return {**brew, "values": values, "beanId": bean or brew.get("beanId"), "startedAt": datetime.now(timezone.utc).timestamp() * 1000 if bean else brew["startedAt"]}


def _parents(data: Dataset) -> set[str]:
    """Cases qui en font apparaître d'autres : les changer seules laisserait une recette incomplète."""
    return {p for c in data.cat.criteria.values() for p in c.get("when", {})}


def _usable(data: Dataset, brew: dict) -> bool:
    return not data.grinder(brew).archived


def _tolerance(data: Dataset, cid: str, a: float, b: float, tol: dict[str, float]) -> float:
    c = data.cat.criteria[cid]
    if "tolPct" in c:
        return tol.get(cid, c["tolPct"]) / 100 * max(abs(a), abs(b))
    return tol.get(cid, c.get("tol", 0) or 0)


def same(data: Dataset, a: dict, b: dict, tol: dict[str, float]) -> bool:
    """Même recette que `Recipes.same` dans l'appli : réglages connus des deux côtés égaux aux tolérances près."""
    if a.get("beanId") != b.get("beanId"):
        return False
    for f in data.settings:
        x, y = data.raw(a, f.id), data.raw(b, f.id)
        if x is None or y is None or x == y:
            continue
        p, q = number(x), number(y)
        if f.kind in ("ordinal", "choice") or p is None or q is None:
            return False
        if f.kind == "grind" and (a.get("grinderId") != b.get("grinderId") or not data.grinder(a).numeric):
            return False
        if abs(p - q) > _tolerance(data, f.id, p, q, tol) + 1e-9:
            return False
    return True


# ---- Café parfait


def _steps(data: Dataset, f: Factor, brew: dict) -> list[str]:
    """Valeurs à essayer pour ce réglage, sans jamais sortir de ce qui a déjà été goûté."""
    now = data.raw(brew, f.id)
    if now is None:
        return []
    if f.kind == "choice":
        return [o for o in f.options if o != now]
    seen = [v for b in data.brews if (v := data.value(f, b)) is not None]
    lo, hi = min(seen), max(seen)
    if f.kind == "ordinal":
        ids = data.cat.options(data.cat.criteria[f.id])
        return [ids[i] for i in range(int(lo), int(hi) + 1) if ids[i] != now]
    if f.kind == "grind":
        g = data.grinder(brew)
        raws = {g.raw(p) for p in np.linspace(lo, hi, 15)}
        return [text(r) for r in sorted(raws) if lo - 1e-9 <= g.position(r) <= hi + 1e-9 and text(r) != now]
    step = max(float(data.cat.criteria[f.id].get("step", 1)), 1e-6)
    step *= max(1, round((hi - lo) / step / 14))
    n = number(now)
    grid = [n + k * step for k in range(-20, 21) if k]
    return [text(v) for v in grid if lo - 1e-9 <= v <= hi + 1e-9]


def perfect(study: Study, target: dict[str, float], aromas: list[str], bean: str | None, count: int = 3) -> dict:
    data, enc = study.data, study.enc
    axes = [t for t in target if t in study.models]
    solid = [t for t in axes if study.models[t].valid]
    smell = [(a, m) for a in aromas if (m := study.aroma(a)) and m.valid]
    bases = [i for i, b in enumerate(data.brews) if i not in study.odd and _usable(data, b)]
    if not solid or not bases:
        return {"recipes": [], "missing": [t for t in target if t not in solid], "count": len(data.brews)}

    rng = np.random.default_rng(1)
    parents = _parents(data)
    hidden = set(data.machine.get("hidden", []))
    free = [f for f, _ in enc.used if f.id not in parents and f.id not in hidden and f.id not in ("cups", "water_type")]
    steps: dict[tuple[int, str], list[str]] = {}
    # Toujours au moins un changement : le meilleur café déjà fait est montré par l'appli elle-même.
    plans: list[tuple[int, dict[str, str]]] = []
    for _ in range(CANDIDATES if free else 0):
        i = int(rng.choice(bases))
        changes = {}
        for j in rng.choice(len(free), size=min(len(free), int(rng.integers(1, MAX_CHANGES + 1))), replace=False):
            f = free[j]
            opts = steps.setdefault((i, f.id), _steps(data, f, data.brews[i]))
            if opts:
                changes[f.id] = str(rng.choice(opts))
        if changes:
            plans.append((i, changes))
    if not plans:
        return {"recipes": [], "missing": [t for t in target if t not in solid], "count": len(data.brews)}
    made = [with_changes(data.brews[i], c, bean) for i, c in plans]
    x = enc.encode(made)
    beans = np.array([b.get("beanId") or "?" for b in made], dtype=object)

    w = enc.recipe_width
    known = enc.x[bases][:, :w]
    dist = np.sqrt(((x[:, None, :w] - known[None]) ** 2).sum(-1))
    # Loin de tout café goûté, la prédiction vaut moins.
    far = 0.35 * np.maximum(0, dist.min(1) - 1.0)
    mean, spread = {}, {}
    for t in {*axes, "rating"} & study.models.keys():
        m = study.models[t]
        mean[t] = np.clip(m.final.predict(x, beans), 0, study.top(t))
        spread[t] = np.sqrt(m.error**2 + (far * study.top(t) / 5) ** 2)
    miss = np.sqrt(np.mean([(mean[t] - target[t]) ** 2 + spread[t] ** 2 for t in axes], axis=0))
    score = miss + 0.04 * np.array([len(c) for _, c in plans])
    chance = {a: np.clip(m.final.predict(x, beans), 0, 1) for a, m in smell}
    for a in chance:
        score += 0.8 * (1 - chance[a]) / len(aromas)
    if "rating" in mean and study.models["rating"].valid:
        score += 0.5 * (10 - mean["rating"]) / 10

    picked: list[int] = []
    for k in np.argsort(score, kind="stable"):
        if all(np.sqrt(((x[k, :w] - x[p, :w]) ** 2).sum()) > 1.0 for p in picked):
            picked.append(int(k))
        if len(picked) == count:
            break
    out = []
    for k in picked:
        i, changes = plans[k]
        gap = float(np.sqrt(np.mean([(mean[t][k] - target[t]) ** 2 for t in axes])))
        near = int((dist[k] <= 1.5).sum())
        out.append({
            "base": data.brews[i]["id"], "beanId": bean or data.brews[i].get("beanId"), "changes": {c: v for c, v in changes.items()},
            "tastes": [
                {"taste": t, "mean": round(float(mean[t][k]), 2), "low": round(float(max(0, mean[t][k] - 1.28 * spread[t][k])), 2),
                 "high": round(float(min(study.top(t), mean[t][k] + 1.28 * spread[t][k])), 2), "solid": study.models[t].valid}
                for t in mean
            ],
            "aromas": {a: round(float(c[k]), 2) for a, c in chance.items()},
            "gap": round(gap, 2), "near": near,
            "confidence": 2 if near >= 5 and len(solid) >= len(axes) / 2 else 1 if near >= 2 else 0,
        })
    return {"recipes": out, "missing": [t for t in target if t not in solid], "count": len(data.brews)}


# ---- Variations


def _moves(data: Dataset, f: Factor, brew: dict) -> list[str]:
    """Un pas dans chaque sens, dans les limites du catalogue. Même règle que `Variations.options` dans l'appli."""
    field, c = f.field or {}, data.cat.criteria[f.id]
    delta, now = field.get("delta"), data.raw(brew, f.id)
    if delta is None or now is None:
        return []
    if f.kind in ("choice", "ordinal"):
        ids = data.cat.options(c, field)
        if c.get("ordinal"):
            i = ids.index(now) if now in ids else None
            near = [] if i is None else [ids[j] for j in (i + 1, i - 1) if 0 <= j < len(ids)]
        else:
            near = [o for o in ids if o != now]
        return [o for o in near if o not in field.get("avoid", [])]
    n = number(now)
    if n is None:
        return []
    safe = field.get("safe") or [-np.inf, np.inf]
    for parent, by in field.get("safeBy", {}).items():
        safe = by.get(data.raw(brew, parent), safe)
    lo, hi = float(c.get("min", 0)), float(c.get("max", 0)) or np.inf
    at = lambda v: v
    if f.kind == "grind":
        g = data.grinder(brew)
        if g.numeric:
            delta = max(g.step, round(abs(g.max - g.min) / 7 * 0.35 / g.step) * g.step)
        lo, hi, at = (g.min, g.max, g.position) if g.numeric else (0, 6, g.position)
    elif c["type"] == "heat":
        lo, hi, at = 1, data.heat_max, lambda v: v / data.heat_max
    return [text(v) for v in (n + delta, n - delta) if lo <= v <= hi and safe[0] - 1e-9 <= at(v) <= safe[1] + 1e-9]


def start(data: Dataset, study: Study, bean: str | None, cups: float | None) -> dict | None:
    """Recette de départ : même ordre de préférence que l'appli."""
    roast = data.beans.get(bean, {}).get("values", {}).get("roast")
    pool = [b for i, b in enumerate(data.brews) if _usable(data, b) and i not in study.odd]
    key = lambda b: (
        bean is None or b.get("beanId") == bean, cups is None or number(data.raw(b, "cups")) == cups,
        roast is None or data.bean(b).get("values", {}).get("roast") == roast, number(data.raw(b, "rating")) or 5.0, b["startedAt"],
    )
    return max(pool, key=key) if pool else None


def variations(study: Study, changes: int, bean: str | None, cups: float | None, tol: dict[str, float], hidden: set[str], count: int = 3) -> dict:
    data, enc = study.data, study.enc
    base = start(data, study, bean, cups)
    if base is None:
        return {"base": None, "ideas": []}
    origin = {**base, "beanId": bean or base.get("beanId")}
    parents = _parents(data)
    moves = {f: m for f in data.settings if f.id not in parents and f.id not in hidden and (m := _moves(data, f, base))}
    tries = {f.id: sum(1 for b in data.brews if data.raw(b, f.id) not in (None, data.raw(base, f.id))) for f in moves}
    # Sur beaucoup de réglages, les moins explorés suffisent.
    order = sorted(moves, key=lambda f: (tries[f.id] + (4 if (f.field or {}).get("more") else 0)))[:9]

    used = {f: s for f, s in enc.used}
    def link(f, g) -> float:
        """Deux réglages qui bougent toujours ensemble : on ne peut pas savoir lequel compte."""
        if f not in used or g not in used or "choice" in (f.kind, g.kind) or len(data.brews) < 6:
            return 0.0
        a, b = enc.x[:, used[f].start], enc.x[:, used[g].start]
        return float(np.corrcoef(a, b)[0, 1]) if a.std() > 1e-9 and b.std() > 1e-9 else 0.0

    plans = []
    for combo in combinations(order, changes):
        for values in product(*(moves[f] for f in combo)):
            new = {f.id: v for f, v in zip(combo, values)}
            trial = with_changes(origin, new, None)
            if any(same(data, trial, b, tol) for b in data.brews):
                continue
            apart = None
            for (f, v), (g, w) in combinations(zip(combo, values), 2):
                r = link(f, g)
                if abs(r) > 0.6:
                    move = [data.value(h, {**base, "values": {h.id: {"value": z}}}) - data.value(h, base) for h, z in ((f, v), (g, w))]
                    if np.sign(move[0] * move[1]) != np.sign(r):
                        apart = [f.id, g.id]
            plans.append((new, trial, apart))
    if not plans:
        return {"base": base["id"], "ideas": []}
    x = enc.encode([t for _, t, _ in plans])
    here = enc.encode([origin])
    w = enc.recipe_width
    novelty = np.sqrt(((x[:, None, :w] - enc.x[None, :, :w]) ** 2).sum(-1)).min(1) if w else np.zeros(len(plans))
    fresh = np.array([sum(1.0 / (1 + tries[c]) for c in new) for new, _, _ in plans])
    score = fresh + 0.3 * np.minimum(novelty, 3) + np.array([0.8 if a else 0.0 for _, _, a in plans])
    beans = np.array([origin.get("beanId") or "?"] * len(plans), dtype=object)
    effects = {t: (m.final.predict(x, beans) - m.final.predict(here, beans[:1])) for t, m in study.models.items() if m.valid}
    if "rating" in effects:
        # Varier, pas gâcher : un essai promis à une note bien plus basse est écarté.
        score = np.where(effects["rating"] < -2, -np.inf, score)

    chosen: list[int] = []
    use: dict[str, int] = {}
    for _ in range(count):
        # Chaque idée doit apprendre autre chose que la précédente.
        s = [score[k] - 1.3 * sum(use.get(c, 0) for c in plans[k][0]) - (2 if any(plans[k][0].keys() == plans[j][0].keys() for j in chosen) else 0) if k not in chosen else -np.inf for k in range(len(plans))]
        k = int(np.argmax(s))
        if not np.isfinite(s[k]):
            break
        chosen.append(k)
        for c in plans[k][0]:
            use[c] = use.get(c, 0) + 1
    return {"base": base["id"], "ideas": [
        {"changes": plans[k][0], "tries": {c: tries[c] for c in plans[k][0]}, "apart": plans[k][2],
         "expect": {t: round(float(e[k]), 1) for t, e in effects.items() if abs(e[k]) >= 0.5}}
        for k in chosen
    ]}
