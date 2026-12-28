"""Copie des cafés envoyés par les téléphones. Le téléphone reste la référence."""
import json
import sqlite3
import threading
from pathlib import Path

KINDS = ("machine", "grinder", "bean", "brew")


class Store:
    def __init__(self, path: Path | str):
        self.lock = threading.Lock()
        self.db = sqlite3.connect(path, check_same_thread=False)
        self.db.execute("PRAGMA journal_mode=WAL")
        self.db.execute("PRAGMA secure_delete=ON")
        self.db.execute("CREATE TABLE IF NOT EXISTS item (kind TEXT, id TEXT, updated_at INTEGER NOT NULL, deleted INTEGER NOT NULL, json TEXT, PRIMARY KEY (kind, id)) WITHOUT ROWID")
        self.db.commit()

    def manifest(self) -> dict[str, int]:
        with self.lock:
            return {f"{k}/{i}": u for k, i, u in self.db.execute("SELECT kind, id, updated_at FROM item")}

    def push(self, items: list[dict]) -> int:
        """Garde la version la plus récente. Une suppression efface le contenu et ne laisse qu'une trace."""
        rows = [(i["kind"], i["id"], i["updatedAt"], int(i["deleted"]), None if i["deleted"] else json.dumps(i["data"], ensure_ascii=False)) for i in items]
        with self.lock, self.db:
            before = self.db.total_changes
            self.db.executemany(
                "INSERT INTO item VALUES (?,?,?,?,?) ON CONFLICT(kind, id) DO UPDATE SET updated_at=excluded.updated_at, deleted=excluded.deleted, json=excluded.json WHERE excluded.updated_at > item.updated_at",
                rows,
            )
            return self.db.total_changes - before

    def all(self, kind: str) -> dict[str, dict]:
        with self.lock:
            return {i: json.loads(j) for i, j in self.db.execute("SELECT id, json FROM item WHERE kind=? AND deleted=0", (kind,))}

    def count(self, kind: str) -> int:
        with self.lock:
            return self.db.execute("SELECT COUNT(*) FROM item WHERE kind=? AND deleted=0", (kind,)).fetchone()[0]
