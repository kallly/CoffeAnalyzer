import pytest
from conftest import BEANS, GRINDER, MACHINE, simulate
from fastapi.testclient import TestClient

from coffee_server.main import create_app

CODE = "code-de-test"
AUTH = {"Authorization": f"Bearer {CODE}"}


@pytest.fixture
def client(tmp_path, monkeypatch):
    monkeypatch.setenv("ACCESS_CODE", CODE)
    return TestClient(create_app(tmp_path))


def item(kind, d, at=1, deleted=False):
    return {"kind": kind, "id": d["id"], "updatedAt": at, "deleted": deleted, "data": None if deleted else d}


def fill(client, brews):
    items = [item("machine", MACHINE), item("grinder", GRINDER), *(item("bean", b) for b in BEANS.values()), *(item("brew", b) for b in brews)]
    return client.post("/api/push", json={"items": items}, headers=AUTH)


def test_code_exige(client):
    assert client.get("/api/health").json() == {"app": "coffeeanalyzer", "api": 1}
    for method, path in (("GET", "status"), ("GET", "manifest"), ("POST", "push"), ("POST", "insights"), ("POST", "perfect"), ("POST", "variations")):
        assert client.request(method, f"/api/{path}", json={}).status_code == 401
    assert client.get("/api/status", headers=AUTH).json()["brews"] == 0


def test_essais_limites(client):
    codes = [client.get("/api/status", headers={"Authorization": "Bearer faux"}).status_code for _ in range(12)]
    assert codes == [401] * 10 + [429] * 2


def test_envoi_garde_le_plus_recent_et_efface(client):
    b = simulate(0, 2)
    assert fill(client, b).json() == {"changed": 6}
    assert fill(client, b).json() == {"changed": 0}
    client.post("/api/push", json={"items": [item("brew", b[0], 5, True)]}, headers=AUTH)
    client.post("/api/push", json={"items": [item("brew", b[0], 3)]}, headers=AUTH)
    m = client.get("/api/manifest", headers=AUTH).json()["items"]
    assert m["brew/z0"] == 5 and client.get("/api/status", headers=AUTH).json()["brews"] == 1


def test_entrees_refusees(client):
    bad = [{"kind": "autre", "id": "x", "updatedAt": 1}, {"kind": "brew", "id": "../x", "updatedAt": 1, "data": {}}, {"kind": "brew", "id": "x", "updatedAt": 1}]
    for i in bad:
        assert client.post("/api/push", json={"items": [i]}, headers=AUTH).status_code == 422
    assert client.post("/api/push", content=b"x" * (9 * 1024 * 1024), headers=AUTH).status_code == 413
    assert client.post("/api/insights", json={"machine": "zz", "ids": []}, headers=AUTH).status_code == 404


def test_parcours_complet(client):
    b = simulate(0, 40)
    fill(client, b)
    ids = [x["id"] for x in b]
    scope = {"machine": "m", "ids": ids}
    assert client.post("/api/insights", json=scope, headers=AUTH).json()["count"] == 40
    # Les filtres de l'appli sont respectés.
    assert client.post("/api/insights", json={"machine": "m", "ids": ids[:20]}, headers=AUTH).json()["count"] == 20
    r = client.post("/api/perfect", json={**scope, "target": {"bitterness": 1, "body": 4}}, headers=AUTH).json()
    assert r["recipes"] and r["recipes"][0]["base"] in ids
    assert client.post("/api/perfect", json={**scope, "target": {"rating": 1}}, headers=AUTH).status_code == 422
    v = client.post("/api/variations", json={**scope, "changes": 2}, headers=AUTH).json()
    assert all(len(i["changes"]) == 2 for i in v["ideas"])


def test_cafe_incomplet_ne_bloque_pas(client):
    b = simulate(0, 20)
    b[3]["values"] = {}
    b[4]["values"]["grind"] = {"value": "n'importe quoi"}
    b[5]["beanId"] = None
    fill(client, b)
    assert client.post("/api/insights", json={"machine": "m", "ids": [x["id"] for x in b]}, headers=AUTH).status_code == 200


def test_code_cree_au_premier_demarrage(tmp_path, monkeypatch):
    monkeypatch.delenv("ACCESS_CODE", raising=False)
    create_app(tmp_path)
    code = (tmp_path / "access_code").read_text()
    assert len(code) == 16
    c = TestClient(create_app(tmp_path))
    assert c.get("/api/status", headers={"Authorization": f"Bearer {code}"}).status_code == 200
    monkeypatch.setenv("ACCESS_CODE", "court")
    with pytest.raises(SystemExit):
        create_app(tmp_path)
