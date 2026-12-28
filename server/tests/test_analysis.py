import copy

import numpy as np
import pytest
from conftest import BEANS, GRINDER, simulate, study_of

from coffee_server.catalog import Grinder, catalog
from coffee_server.insights import insights
from coffee_server.recipes import perfect, same, variations, with_changes

RADAR = catalog().radar


def test_vrais_effets_retrouves(study):
    r = insights(study)
    by = {t["taste"]: t for t in r["tastes"]}
    for taste, factor in {"bitterness": "grind", "acidity": "grind", "body": "dose", "sweetness": "grind"}.items():
        assert by[taste]["valid"], taste
        assert by[taste]["curves"][0]["factor"] == factor
        assert by[taste]["error"] < by[taste]["plainError"]
    bitter = [p["y"] for p in by["bitterness"]["curves"][0]["points"]]
    assert bitter[0] - bitter[-1] > 1.5
    # La douceur a un sommet : une simple corrélation ne le voit pas, la courbe si.
    sweet = [p["y"] for p in by["sweetness"]["curves"][0]["points"]]
    assert max(sweet[2:-2]) > max(sweet[0], sweet[-1]) + 0.7
    sure = {(x["factor"], x["taste"]) for x in r["links"] if x["sure"]}
    assert {("grind", "bitterness"), ("grind", "acidity"), ("dose", "body")} <= sure
    assert not by["aroma"]["valid"] and not by["finish"]["valid"]


def test_hasard_ne_donne_rien():
    models = links = total = 0
    for seed in range(12):
        r = insights(study_of(simulate(100 + seed, 40, effect=False)))
        # La note dépend de la douceur : seul le lien aux réglages compte ici.
        models += sum(t["valid"] for t in r["tastes"])
        links += sum(x["sure"] for x in r["links"])
        total += len(r["tastes"])
    assert models <= total * 0.05
    assert links <= 4


def test_peu_de_cafes():
    for n in (0, 1, 2, 5, 9):
        s = study_of(simulate(1, n))
        r = insights(s)
        assert r["count"] == n and not any(t["valid"] for t in r["tastes"])
        assert perfect(s, {"bitterness": 2}, [], None)["recipes"] == []


def test_cases_vides_restent_vides():
    brews = simulate(3, 40)
    for b in brews[::3]:
        del b["values"]["dose"], b["values"]["body"]
    s = study_of(brews)
    assert np.isnan(s.data.taste("body")[0])
    assert s.models["body"].count == 40 - len(brews[::3])
    for r in perfect(s, {"body": 4, "bitterness": 2}, [], None)["recipes"]:
        base = next(b for b in brews if b["id"] == r["base"])
        assert set(r["changes"]) <= set(base["values"])


def test_question_masquee_jamais_proposee():
    s = study_of(simulate(), hidden=["grind"])
    recipes = perfect(s, {"bitterness": 1, "acidity": 4, "body": 4}, [], None)["recipes"]
    assert recipes and all("grind" not in r["changes"] for r in recipes)


def test_cafe_parfait(study):
    r = perfect(study, {"bitterness": 1, "acidity": 4, "body": 4, "sweetness": 2, "aroma": 3, "finish": 3}, ["fruity"], "a")
    best = r["recipes"][0]
    assert set(r["missing"]) == {"aroma", "finish"}
    base = next(b for b in study.data.brews if b["id"] == best["base"])
    made = with_changes(base, best["changes"], "a")
    # Peu d'amertume : mouture grossière. Du corps : dose haute. Et rien hors de ce qui a été goûté.
    assert 16 <= float(made["values"]["grind"]["value"]) <= 19
    assert 18 <= float(made["values"]["dose"]["value"]) <= 19.5
    for x in r["recipes"]:
        assert 1 <= len(x["changes"]) <= 3
        for t in x["tastes"]:
            assert 0 <= t["low"] <= t["mean"] <= t["high"] <= 10
    assert best["gap"] < 1


def test_cafe_non_representatif_ecarte():
    brews = simulate(5, 50)
    bad = brews[20]["values"]
    for k in ("bitterness", "acidity", "body"):
        bad[k] = {"value": "0" if float(bad[k]["value"]) >= 2.5 else "5"}
    s = study_of(brews)
    assert [s.data.brews[i]["id"] for i in s.odd] == ["z20"]
    # Des cafés toujours mauvais ne sont pas des exceptions.
    low = copy.deepcopy(simulate(5, 50))
    for b in low:
        b["values"]["rating"] = {"value": "2"}
    assert study_of(low).odd == []


@pytest.mark.parametrize("n", [2, 3])
def test_variations_multiples(study, n):
    r = variations(study, n, "a", None, {}, {"flush"})
    base = next(b for b in study.data.brews if b["id"] == r["base"])
    assert base["beanId"] == "a" and len(r["ideas"]) == 3 if n == 2 else r["ideas"]
    if n == 2:
        # Trois réglages bougent ici, et mouture + dose est déjà testé partout : deux paires restent possibles.
        assert len({frozenset(i["changes"]) for i in r["ideas"][:2]}) == 2
    g = Grinder(GRINDER)
    for idea in r["ideas"]:
        assert len(idea["changes"]) == n
        assert "flush" not in idea["changes"]
        assert all(base["values"][c]["value"] != v for c, v in idea["changes"].items())
        trial = with_changes(base, idea["changes"], None)
        assert not any(same(study.data, trial, b, {}) for b in study.data.brews)
        if "grind" in idea["changes"]:
            assert 0 <= g.position(float(idea["changes"]["grind"])) <= 0.35
        if "dose" in idea["changes"]:
            assert 14 <= float(idea["changes"]["dose"]) <= 20
        assert idea["changes"].get("tamp") != "none"


def test_variation_separe_deux_reglages_lies():
    brews = simulate(2, 30)
    for b in brews:
        b["values"]["dose"] = {"value": str(14 + (int(b["values"]["grind"]["value"]) - 8) * 0.5)}
    r = variations(study_of(brews), 2, None, None, {}, set())
    idea = next(i for i in r["ideas"] if i["apart"])
    assert set(idea["apart"]) == {"grind", "dose"}


def test_mouture_comme_dans_l_appli():
    g = Grinder(GRINDER)
    assert g.position(0) == 0 and g.position(70) == 1 and g.position(35) == pytest.approx(0.5)
    assert all(g.raw(g.position(v)) == v for v in range(71))
    rev = Grinder({**GRINDER, "fineIsLow": False})
    assert rev.position(70) == 0 and rev.raw(rev.position(12)) == 12
    assert Grinder().position(3) == pytest.approx(0.5) and Grinder().raw(0.5) == 3


def test_toutes_les_cafetieres():
    """Aucune cafetière du catalogue ne fait échouer l'analyse, même au hasard et avec des trous."""
    cat, r = catalog(), np.random.default_rng(0)
    for tid, t in cat.types.items():
        brews = []
        for i in range(24):
            v = {}
            for f in t["prep"] + t["during"] + t["cup"]:
                c = cat.criteria[f["c"]]
                if r.random() < 0.15:
                    continue
                if c["type"] in ("choice", "bool"):
                    v[c["id"]] = str(r.choice(cat.options(c, f)))
                elif c["type"] == "grind":
                    v[c["id"]] = str(int(r.integers(10, 60)))
                elif c["type"] == "heat":
                    v[c["id"]] = str(int(r.integers(3, 7)))
                else:
                    lo, hi = f.get("safe") or [c.get("min", 0), c.get("max", 5)]
                    v[c["id"]] = str(int(r.integers(int(lo), int(hi) + 1)))
            v |= {k: str(int(r.integers(0, 6))) for k in cat.tastes}
            brews.append({"id": f"{tid}{i}", "machineId": "m", "typeId": tid, "beanId": "ab"[i % 2], "grinderId": "g", "startedAt": 1_760_000_000_000 + i * 86_400_000, "finishedAt": 1, "values": {k: {"value": x} for k, x in v.items()}})
        s = study_of(brews, typeId=tid)
        assert insights(s)["count"] == 24
        perfect(s, {k: 3 for k in RADAR}, ["fruity"], None)
        assert variations(s, 2, None, None, {}, set())["ideas"]
