# CoffeeAnalyzer

Appli Android (Kotlin, Compose, Room) pour noter ses cafés, avec analyse locale et serveur optionnel (Python). Interface, docs et commits en français ; identifiants de code en anglais.

## Où est quoi
- `catalog/` : critères, machines, arômes, conseils. **Source unique** pour l'appli et le serveur.
- `android/core/` : Kotlin pur, sans Android (règles du formulaire, formats, calculs). Toute logique testable va ici.
- `android/app/` : `data/` (Room, réglages, photos), `ui/<fonction>/`, `ui/components/`, `ui/theme/`.
- `VERSION` : le changer dans `main` publie une version (skill `release-apk`, accord requis).
- `server/` : analyse poussée, optionnelle (Python).
- `docs/` : à lire seulement si le sujet s'y rapporte : `architecture.md`, `catalogue.md`, `design.md`, `serveur.md`.

## Commandes
- Installer le SDK : `tools/setup-android-sdk.sh`
- Catalogue : `tools/validate_catalog.py`
- Tests (depuis `android/`) : `./gradlew -q :core:test` · `./gradlew -q :app:testDebugUnitTest --tests '*FlowTest'`
- Serveur (depuis `server/`) : `uv venv .venv && uv pip install -r requirements.txt pytest httpx`, puis `.venv/bin/python -m pytest -q` (~1 min)
- Images des écrans : `tools/captures.sh [test]` → `docs/captures/` (non versionné)
- Visuels du README : `tools/readme-images.cjs` → `docs/images/` (après les captures)

## Règles
1. **Vide = inconnu.** Une case vide n'a pas d'entrée ; jamais de 0, de « non » ou de valeur par défaut à la place. « Aucun » est une réponse explicite.
2. Seuls les réglages (`role: setting`) sont repris du café précédent. Jamais une mesure ni un goût.
3. Pas de critère codé en dur dans un écran : il vient du catalogue. Un `id` publié ne change jamais.
4. Le matériel de l'auteur n'est pas un défaut : l'appli s'adresse à tout le monde.
5. Un texte modifié par la personne (conseils, termes, tolérances) n'est jamais écrasé par une mise à jour ; on stocke `null` tant qu'il est identique à l'original.
6. Les trois thèmes ne diffèrent que par `Palette`. Aucune couleur en dur dans un écran.
7. Changement visuel : régénérer la capture, la regarder, la montrer. Vérifier aussi Nuit et la grande police.
8. Dépôt public : aucune clé, donnée ou photo personnelle. Les données de test sont fictives.
9. Schéma Room modifié : incrémenter la version et écrire la migration (`android/app/schemas/`).
