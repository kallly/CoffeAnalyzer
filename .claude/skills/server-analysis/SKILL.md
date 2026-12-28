---
name: server-analysis
description: Modifier le serveur d'analyse (modèles, café parfait, variations multiples, API, Docker) ou son affichage dans l'appli.
---
Lire `docs/serveur.md` d'abord.

1. Calcul : `server/coffee_server/` (`dataset` lit les cafés, `models` apprend, `insights` et `recipes` répondent, `main` = API).
2. Un champ ajouté à une réponse va aussi dans `android/core/.../Remote.kt`, avec une valeur par défaut. Champ retiré ou renommé : augmenter `API`.
3. Règles : un modèle ne sert que s'il bat la moyenne du paquet en validation croisée ; aucune recette hors de ce qui a été goûté ; variations dans `safe`.
4. `test_hasard_ne_donne_rien` et `test_vrais_effets_retrouves` doivent rester verts. Ne pas les assouplir pour passer.
5. Bout en bout : lancer le serveur avec `ACCESS_CODE=code-de-test`, puis `COFFEE_SERVER=http://127.0.0.1:8420 COFFEE_CODE=code-de-test ./gradlew :app:testDebugUnitTest --tests '*ServerFlowTest'`. Ajouter `COFFEE_RECORD=1` pour refaire les réponses affichées dans les images.
6. Dépendances : `uv pip compile pyproject.toml --universal --generate-hashes --no-header -o requirements.txt`.
