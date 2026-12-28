import numpy as np
import pytest

from coffee_server.catalog import catalog
from coffee_server.dataset import Dataset
from coffee_server.models import Study

DAY = 86_400_000
T0 = 1_760_000_000_000
MACHINE = {"id": "m", "typeId": "espresso", "name": "Expresso"}
GRINDER = {"id": "g", "name": "Moulin", "numeric": True, "min": 0, "max": 70}
BEANS = {"a": {"id": "a", "name": "A", "values": {"roast": "light", "roast_date": "2025-10-01"}}, "b": {"id": "b", "name": "B", "values": {"roast": "dark", "roast_date": "2025-10-01"}}}


def simulate(seed=0, n=60, effect=True):
    """Expressos fictifs. Vrais effets : mouture sur amertume et acidité, dose sur le corps, optimum de mouture pour la douceur."""
    r = np.random.default_rng(seed)
    out = []
    for i in range(n):
        grind, dose, bean = int(r.integers(8, 20)), 15 + 0.5 * int(r.integers(0, 10)), "ab"[int(r.integers(0, 2))]
        g, d = (grind, dose) if effect else (int(r.integers(8, 20)), 15 + 0.5 * int(r.integers(0, 10)))
        t = lambda v: str(int(np.clip(round(v + r.normal(0, 0.5)), 0, 5)))
        light = bean == "a"
        tastes = {"bitterness": t(5 - 0.35 * (g - 8)), "acidity": t(0.5 + 0.28 * (g - 8) + light), "body": t(1 + 0.75 * (d - 15)), "sweetness": t(4.6 - 0.55 * abs(g - 13)), "aroma": t(3), "finish": t(3)}
        rating = str(float(np.clip(round(4 + int(tastes["sweetness"]) * 0.9 + r.normal(0, 0.6)), 0, 10)))
        v = {"grind": grind, "dose": dose, "basket": "double", "tamp": "normal", "time_total": 36 - grind + int(r.integers(0, 5)), "rating": rating, "aromas": "fruity,fruity.citrus" if light else "chocolate", **tastes}
        out.append({"id": f"z{i}", "machineId": "m", "typeId": "espresso", "beanId": bean, "grinderId": "g", "startedAt": T0 + i * DAY, "finishedAt": T0 + i * DAY, "zone": "Europe/Paris", "values": {k: {"value": str(x)} for k, x in v.items()}})
    return out


def study_of(brews, **machine):
    return Study(Dataset(catalog(), {**MACHINE, **machine}, brews, BEANS, {"g": GRINDER}))


@pytest.fixture(scope="session")
def study():
    return study_of(simulate())
