"""Modèles de goût. Aucun n'est utilisé s'il ne fait pas nettement mieux que la moyenne du paquet."""
import warnings
from dataclasses import dataclass, field

import numpy as np
from sklearn.exceptions import ConvergenceWarning
from sklearn.ensemble import RandomForestRegressor
from sklearn.gaussian_process import GaussianProcessRegressor
from sklearn.gaussian_process.kernels import RBF, ConstantKernel, WhiteKernel
from sklearn.linear_model import RidgeCV
from sklearn.model_selection import GroupKFold
from threadpoolctl import threadpool_limits

from .dataset import Dataset, Encoder

# Bornes atteintes par le noyau : sans conséquence, la validation croisée juge le résultat.
warnings.filterwarnings("ignore", category=ConvergenceWarning)

MIN_ROWS = 15
FOLDS, REPEATS = 5, 2
#: Gain minimal sur la moyenne, et solidité de ce gain (réglé pour ne rien trouver dans du hasard, voir tests).
MIN_SKILL, MIN_T = 0.12, 2.6
SHRINK = 3.0


def forest():
    return RandomForestRegressor(60, min_samples_leaf=2, max_features=0.7, random_state=0)


def gaussian():
    kernel = ConstantKernel(1.0, (0.05, 20)) * RBF(3.0, (0.7, 30)) + WhiteKernel(0.5, (0.05, 5))
    return GaussianProcessRegressor(kernel, normalize_y=True, random_state=0)


def linear():
    return RidgeCV(np.logspace(-1, 3, 9))


KINDS = {"forest": forest, "gaussian": gaussian, "linear": linear}


class BeanModel:
    """Goût = moyenne du paquet, ramenée vers la moyenne générale s'il a peu de cafés, + effet des réglages."""

    def __init__(self, kind: str | None):
        self.kind = kind

    def fit(self, x, y, beans):
        self.mean = float(y.mean())
        self.offset = {}
        for b in set(beans):
            r = y[beans == b] - self.mean
            self.offset[b] = float(r.sum() / (len(r) + SHRINK))
        self.model = None
        if self.kind:
            self.model = KINDS[self.kind]().fit(x, y - self.base(beans))
        return self

    def base(self, beans):
        return self.mean + np.array([self.offset.get(b, 0.0) for b in beans])

    def predict(self, x, beans):
        return self.base(beans) + (self.model.predict(x) if self.model is not None else 0.0)


@dataclass
class TasteModel:
    taste: str
    kind: str | None  # None : la moyenne du paquet reste la meilleure réponse
    skill: float
    error: float  # erreur typique, en points
    plain_error: float  # même chose en prenant la moyenne du paquet
    count: int
    final: BeanModel
    folds: list = field(default_factory=list)  # (modèle, lignes de test) de la validation croisée
    residual: np.ndarray | None = None  # par café, NaN si non noté
    rows: np.ndarray | None = None
    y: np.ndarray | None = None

    @property
    def valid(self) -> bool:
        return self.kind is not None


def _splits(groups, repeat):
    n = min(FOLDS, len(np.unique(groups)))
    return list(GroupKFold(n, shuffle=True, random_state=repeat).split(groups, groups=groups))


def fit_taste(enc: Encoder, beans: np.ndarray, groups: np.ndarray, taste: str, y_all: np.ndarray, top: float) -> TasteModel | None:
    """Choisit le meilleur modèle par validation croisée, recettes identiques gardées ensemble."""
    rows = np.flatnonzero(np.isfinite(y_all))
    if len(rows) < 3:
        return None
    x, y, b, g = enc.x[rows], y_all[rows], beans[rows], groups[rows]
    plain_fit = BeanModel(None).fit(x, y, b)
    enough = len(rows) >= MIN_ROWS and len(np.unique(g)) >= FOLDS and enc.x.shape[1] > 0 and y.std() > 1e-9
    if not enough:
        return TasteModel(taste, None, 0.0, float(y.std()), float(y.std()), len(rows), plain_fit)

    splits = [s for r in range(REPEATS) for s in _splits(g, r)]
    pred = {k: np.zeros((REPEATS, len(rows))) for k in (None, *KINDS)}
    fitted = {k: [] for k in KINDS}
    for i, (train, test) in enumerate(splits):
        r = i // (len(splits) // REPEATS)
        for k in pred:
            m = BeanModel(k).fit(x[train], y[train], b[train])
            pred[k][r, test] = np.clip(m.predict(x[test], b[test]), 0, top)
            if k:
                fitted[k].append((m, test))
    sq = {k: ((p - y) ** 2).mean(axis=0) for k, p in pred.items()}
    best = min(KINDS, key=lambda k: sq[k].mean())
    plain = sq[None].mean()
    gain = sq[None] - sq[best]
    skill = float(gain.mean() / plain) if plain > 0 else 0.0
    t = gain.mean() / (gain.std(ddof=1) / np.sqrt(len(gain)) + 1e-12)
    ok = skill >= MIN_SKILL and t >= MIN_T
    residual = np.full(len(y_all), np.nan)
    # Le meilleur candidat, même non validé : un seul café aberrant peut suffire à faire échouer la validation.
    residual[rows] = y - pred[best if skill > 0 else None].mean(axis=0)
    return TasteModel(
        taste, best if ok else None, skill, float(np.sqrt(sq[best if ok else None].mean())), float(np.sqrt(plain)), len(rows),
        BeanModel(best).fit(x, y, b) if ok else plain_fit, fitted[best] if ok else [], residual, rows, y,
    )


class Study:
    """Tout ce que le serveur a appris d'un ensemble de cafés."""

    def __init__(self, data: Dataset):
        self.data = data
        self.enc = Encoder(data)
        self.beans = np.array([b.get("beanId") or "?" for b in data.brews], dtype=object)
        self.groups = self.enc.groups() if data.brews else np.zeros(0, int)
        self.models: dict[str, TasteModel] = {}
        self._aromas: dict[str, TasteModel | None] = {}
        self.odd: list[int] = []
        self._fit()
        self.odd = self._odd()
        if self.odd:
            # Tout est réappris et revalidé sans les cafés non représentatifs.
            self._fit()

    def _fit(self):
        # Petites matrices : un seul fil va plus vite que plusieurs.
        with threadpool_limits(1):
            for t in self.data.cat.tastes:
                if m := self._one(t):
                    self.models[t] = m

    def _one(self, taste: str) -> TasteModel | None:
        y = self.data.taste(taste)
        y[self.odd] = np.nan
        return fit_taste(self.enc, self.beans, self.groups, taste, y, self.top(taste))

    def top(self, taste: str) -> float:
        return 1.0 if taste.startswith("aroma:") else float(self.data.cat.criteria[taste].get("max", 5))

    def aroma(self, family: str) -> TasteModel | None:
        """Chance de trouver une famille d'arômes, seulement si elle a été notée présente et absente."""
        key = f"aroma:{family}"
        if family not in self._aromas:
            y = self.data.taste(key)
            y[self.odd] = np.nan
            seen = np.nansum(y)
            both = seen >= 5 and np.isfinite(y).sum() - seen >= 5
            self._aromas[family] = self._one(key) if both else None
        return self._aromas[family]

    def _odd(self) -> list[int]:
        """Cafés non représentatifs : au moins deux goûts très loin de ce que la recette annonce. La note ne compte pas."""
        strikes = np.zeros(len(self.data.brews), int)
        for t in self.data.cat.radar:
            m = self.models.get(t)
            if m is None or m.residual is None:
                continue
            r = m.residual - np.nanmedian(m.residual)
            spread = 1.4826 * np.nanmedian(np.abs(r))
            strikes += np.nan_to_num(np.abs(r)) > max(2.0, 3.5 * spread)
        odd = np.flatnonzero(strikes >= 2)
        # Trop nombreux, ce ne sont plus des exceptions.
        return odd.tolist() if len(odd) <= len(strikes) / 8 else []
