"""API du serveur. Tout demande le code d'accès, sauf `/api/health`."""
import hmac
import logging
import os
import secrets
import threading
import time
from collections import OrderedDict, defaultdict, deque
from pathlib import Path
from typing import Annotated, Any, Literal

from fastapi import Depends, FastAPI, HTTPException, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field

from .catalog import catalog
from .dataset import Dataset
from .insights import insights
from .models import Study
from .recipes import perfect, variations
from .store import Store

log = logging.getLogger("uvicorn.error")
API = 1
MAX_BODY = 8 * 1024 * 1024
MAX_FAILURES, WINDOW = 10, 60.0

Id = Annotated[str, Field(min_length=1, max_length=64, pattern=r"^[A-Za-z0-9_-]+$")]
Score = Annotated[float, Field(ge=0, le=10)]


class Item(BaseModel):
    kind: Literal["machine", "grinder", "bean", "brew"]
    id: Id
    updatedAt: int = Field(ge=0, le=2**62)
    deleted: bool = False
    data: dict[str, Any] | None = None


class Push(BaseModel):
    items: list[Item] = Field(max_length=500)


class Scope(BaseModel):
    """L'appli envoie les cafés retenus par ses filtres : les deux analyses portent sur les mêmes."""
    machine: Id
    ids: list[Id] = Field(max_length=20000)


class PerfectAsk(Scope):
    target: dict[Id, Score] = Field(min_length=1, max_length=12)
    aromas: list[Id] = Field(default=[], max_length=12)
    bean: Id | None = None


class VariationAsk(Scope):
    changes: int = Field(ge=2, le=3)
    bean: Id | None = None
    cups: float | None = None
    tolerances: dict[str, float] = {}


def access_code(data: Path) -> str:
    """Code choisi dans l'environnement, sinon créé au premier démarrage et gardé dans le dossier de données."""
    code = os.environ.get("ACCESS_CODE", "").strip()
    if code:
        if len(code) < 8:
            raise SystemExit("ACCESS_CODE est trop court : 8 caractères au minimum.")
        return code
    file = data / "access_code"
    if not file.exists():
        file.touch(mode=0o600)
        file.write_text(secrets.token_hex(8))
        log.warning("Code d'accès créé : %s (à entrer dans l'appli)", file.read_text())
    return file.read_text().strip()


def create_app(data_dir: str | Path | None = None) -> FastAPI:
    data = Path(data_dir or os.environ.get("DATA_DIR", "data"))
    data.mkdir(parents=True, exist_ok=True)
    code = access_code(data).encode()
    store = Store(data / "coffee.sqlite")
    cat = catalog()
    app = FastAPI(title="CoffeeAnalyzer", docs_url=None, redoc_url=None, openapi_url=None)
    failures: dict[str, deque] = defaultdict(deque)
    studies: OrderedDict[tuple, Study] = OrderedDict()
    computing = threading.Lock()

    @app.middleware("http")
    async def limit(request: Request, call_next):
        size = request.headers.get("content-length")
        if request.method == "POST" and (size is None or not size.isdigit()):
            return JSONResponse({"detail": "Taille inconnue"}, 411)
        if size and int(size) > MAX_BODY:
            return JSONResponse({"detail": "Envoi trop gros"}, 413)
        return await call_next(request)

    def auth(request: Request):
        who = request.client.host if request.client else "?"
        now, tries = time.monotonic(), failures[who]
        while tries and now - tries[0] > WINDOW:
            tries.popleft()
        if len(tries) >= MAX_FAILURES:
            raise HTTPException(429, "Trop d'essais")
        given = request.headers.get("authorization", "").removeprefix("Bearer ").strip().encode("utf-8", "replace")
        if not hmac.compare_digest(given, code):
            tries.append(now)
            raise HTTPException(401, "Code refusé")

    def study(ask: Scope) -> Study:
        machine = store.all("machine").get(ask.machine)
        if not machine or machine.get("typeId") not in cat.types:
            raise HTTPException(404, "Cafetière inconnue du serveur")
        everything, wanted = store.all("brew"), set(ask.ids)
        brews = [b for i, b in everything.items() if i in wanted and b.get("machineId") == ask.machine]
        beans, grinders = store.all("bean"), store.all("grinder")
        manifest = store.manifest()
        key = (ask.machine, hash(frozenset((k, v) for k, v in manifest.items() if not k.startswith("brew/") or k[5:] in wanted)))
        # Un calcul à la fois : un petit serveur reste disponible.
        with computing:
            if key not in studies:
                studies[key] = Study(Dataset(cat, machine, brews, beans, grinders))
                while len(studies) > 8:
                    studies.popitem(last=False)
            studies.move_to_end(key)
            return studies[key]

    @app.get("/api/health")
    def health():
        return {"app": "coffeeanalyzer", "api": API}

    @app.get("/api/status", dependencies=[Depends(auth)])
    def status():
        return {"app": "coffeeanalyzer", "api": API, "brews": store.count("brew")}

    @app.get("/api/manifest", dependencies=[Depends(auth)])
    def manifest():
        return {"items": store.manifest()}

    @app.post("/api/push", dependencies=[Depends(auth)])
    def push(body: Push):
        if any(not i.deleted and i.data is None for i in body.items):
            raise HTTPException(422, "Contenu manquant")
        return {"changed": store.push([i.model_dump() for i in body.items])}

    @app.post("/api/insights", dependencies=[Depends(auth)])
    def ask_insights(body: Scope):
        s = study(body)
        with computing:
            if not hasattr(s, "report"):
                s.report = insights(s)
            return s.report

    @app.post("/api/perfect", dependencies=[Depends(auth)])
    def ask_perfect(body: PerfectAsk):
        if set(body.target) - set(cat.radar):
            raise HTTPException(422, "Goût inconnu")
        s = study(body)
        with computing:
            return perfect(s, body.target, body.aromas, body.bean)

    @app.post("/api/variations", dependencies=[Depends(auth)])
    def ask_variations(body: VariationAsk):
        s = study(body)
        with computing:
            return variations(s, body.changes, body.bean, body.cups, body.tolerances, set(s.data.machine.get("hidden", [])))

    return app
