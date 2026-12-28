"""Ce qui agit sur le goût : liens vérifiés un par un, et courbes tirées des modèles validés."""
import numpy as np

from .models import Study

ROUNDS = 4000
MIN_LINK = 8
GRID = 9


def _benjamini(p: np.ndarray) -> np.ndarray:
    order = np.argsort(p)
    q = p[order] * len(p) / np.arange(1, len(p) + 1)
    out = np.empty_like(p)
    out[order] = np.minimum(1, np.minimum.accumulate(q[::-1])[::-1])
    return out


def _center(v: np.ndarray, beans: np.ndarray) -> np.ndarray:
    v = v.astype(float).copy()
    for b in np.unique(beans):
        v[beans == b] -= v[beans == b].mean()
    return v


def links(study: Study) -> list[dict]:
    """Corrélation à paquet égal, test par permutation, puis correction pour toutes les comparaisons faites."""
    data, rng, out, ps = study.data, np.random.default_rng(0), [], []
    for f in data.factors:
        cols = data.columns(f, data.brews)
        names = f.options if f.kind == "choice" else (None,)
        if len(names) == 2:
            names, cols = names[:1], cols[:, :1]
        for j, option in enumerate(names):
            for t in data.cat.tastes:
                y = data.taste(t)
                ok = np.isfinite(cols[:, j]) & np.isfinite(y)
                ok[study.odd] = False
                beans = study.beans[ok]
                x, v = cols[ok, j], y[ok]
                keep = np.array([(beans == b).sum() >= 2 for b in beans], bool)
                x, v, beans = x[keep], v[keep], beans[keep]
                if len(x) < MIN_LINK or (option and not 4 <= x.sum() <= len(x) - 4):
                    continue
                # Rangs : une valeur extrême ne fait pas la corrélation à elle seule.
                a, b = _center(_rank(x), beans), _center(_rank(v), beans)
                norm = np.sqrt((a @ a) * (b @ b))
                if norm < 1e-9:
                    continue
                r = float(a @ b / norm)
                shuffled = np.tile(b, (ROUNDS, 1))
                for bean in np.unique(beans):
                    at = np.flatnonzero(beans == bean)
                    shuffled[:, at] = rng.permuted(shuffled[:, at], axis=1)
                p = (1 + np.sum(np.abs(shuffled @ a) >= abs(a @ b) - 1e-9)) / (ROUNDS + 1)
                out.append({"factor": f.id, "option": option, "taste": t, "r": round(r, 3), "count": int(len(x))})
                ps.append(p)
    if out:
        for row, q in zip(out, _benjamini(np.array(ps))):
            row["sure"] = bool(q <= 0.05)
            row["q"] = round(float(q), 4)
    return out


def _rank(v: np.ndarray) -> np.ndarray:
    _, inv, count = np.unique(v, return_inverse=True, return_counts=True)
    ends = np.cumsum(count)
    return (ends - (count - 1) / 2)[inv]


def curves(study: Study, taste: str, limit: int = 3) -> list[dict]:
    """Réglages qui comptent pour ce goût, du plus fort au plus faible, avec leur courbe moyenne."""
    m = study.models[taste]
    if not m.valid:
        return []
    enc, data, rng = study.enc, study.data, np.random.default_rng(0)
    x, beans = enc.x[m.rows], study.beans[m.rows]
    ranked = []
    for f, cols in enc.used:
        loss = []
        for model, test in m.folds:
            base = ((model.predict(x[test], beans[test]) - m.y[test]) ** 2).mean()
            for _ in range(5):
                z = x[test].copy()
                z[:, cols] = z[rng.permutation(len(test))][:, cols]
                loss.append(((model.predict(z, beans[test]) - m.y[test]) ** 2).mean() - base)
        # Part de l'erreur qui revient si on brouille ce réglage.
        ranked.append((float(np.mean(loss)) / (m.plain_error**2), f, cols))
    ranked.sort(key=lambda r: -r[0])
    last = data.brews[-1]
    out = []
    for weight, f, cols in ranked[:limit]:
        if weight < 0.05:
            break
        if f.kind == "choice":
            grid = [np.array([float(o == p) for p in f.options]) for o in f.options]
            raw = list(f.options)
        else:
            seen = np.array([v for b in data.brews if (v := data.value(f, b)) is not None])
            lo, hi = np.quantile(seen, [0.05, 0.95])
            values = np.arange(np.ceil(lo), hi + 0.5) if f.kind == "ordinal" else np.linspace(lo, hi, GRID)
            grid = [np.array([v]) for v in values]
            raw = [data.to_raw(f, float(v), last) for v in values]
        if len(grid) < 2:
            continue
        points = []
        for g, r in zip(grid, raw):
            z = x.copy()
            z[:, cols] = (g - enc.median[cols]) / enc.scale[cols]
            # L'écart entre les modèles de la validation croisée dit si la courbe est stable.
            each = [float(np.mean(model.predict(z, beans))) for model, _ in m.folds]
            top = study.top(taste)
            points.append({"raw": r, "y": _clip(np.mean(m.final.predict(z, beans)), top), "low": _clip(min(each), top), "high": _clip(max(each), top)})
        out.append({"factor": f.id, "choice": f.kind == "choice", "grinderId": last.get("grinderId"), "weight": round(weight, 3), "points": points})
    return out


def _clip(v, top) -> float:
    return round(float(min(top, max(0.0, v))), 2)


def insights(study: Study) -> dict:
    return {
        "count": len(study.data.brews),
        "tastes": [
            {"taste": t, "valid": m.valid, "kind": m.kind, "error": round(m.error, 2), "plainError": round(m.plain_error, 2), "count": m.count, "curves": curves(study, t)}
            for t, m in study.models.items()
        ],
        "links": links(study),
        "odd": [study.data.brews[i]["id"] for i in study.odd],
    }
