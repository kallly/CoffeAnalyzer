# Architecture

```
catalog/*.json,*.md ──► android/core (Catalog, BrewForm, Format, Derived, Recipes, Export) ──► android/app (Room, Compose)
                   └──► server/ (optionnel, voir serveur.md)
```

## Données
- `doc(kind, id, json)` : cafetières, moulins, paquets. JSON, donc un nouveau champ avec valeur par défaut ne demande pas de migration.
- `brew` : un café. `finished_at` nul = brouillon.
- `brew_value(brew_id, criterion, value, origin)` : une ligne par case **remplie**.
  - `origin` : `ENTERED` (saisi), `CARRIED` (repris sans modification), `EXPERIMENT` (variation proposée).
- Suppression = `deleted = 1`, gardé pour la synchronisation (`ServerLink`).
- Valeurs stockées en texte : nombre avec point décimal, durée en secondes, date ISO, identifiants d'options, arômes `fruity,fruity.citrus`, défauts `burnt:1,sour:2`.

## Mouture
`grind` contient la valeur brute du moulin (ou l'indice du terme, 0 à 6). `Grinder.position()` la ramène à 0..1 (fin → grossier) en passant par les termes : c'est la seule valeur comparable entre moulins. Le café garde `grinder_id`.

## Saisie
`BrewViewModel` écrit à chaque changement, dans `AppContainer.scope` pour survivre à la fermeture de l'écran. Les écrans reçoivent un état et un objet d'actions : ils s'affichent donc en test sans base ni ViewModel.

## Cafés identiques et exports
- `Recipes` : même cafetière, même paquet, réglages égaux aux tolérances près (celles de la personne d'abord). Comparés au plus ancien du groupe. Une case principale vide d'un seul côté empêche de conclure.
- `Export` : texte rédigé et CSV, en Kotlin pur. `data/Exporter.kt` : partage, ZIP, sauvegarde et restauration.
- Restauration = fusion : ajoute ce qui manque, garde le plus récent, n'efface rien. Le fichier est vérifié avant toute écriture (types connus, noms de photos stricts).
- Les réglages (DataStore) sont partagés par tous les tests d'un même processus : les réinitialiser si le test en dépend.

## Goût habituel
`Profile` : zone du 10e au 90e centile par goût, dès 3 cafés. Dès 5 cafés, un goût trop loin de la médiane (3,5 écarts médians, plancher à 2 points) est ignoré ; deux goûts anormaux écartent le café, sauf si plus d'un quart est concerné. **La note ne compte jamais** : un café toujours mauvais reste la norme. Lait et sucre à part, une cafetière à la fois. Le trait est le café représentatif le mieux noté.

## Analyse locale (`Analysis`)
Une cafetière à la fois, noir et lait séparés. Hors du fil principal pour les leviers.
- **Goût cherché** : écart moyen au radar, plus arômes manquants, défauts et note. La recette est celle d'un vrai café, jamais une moyenne de réglages. Zone = cafés presque aussi proches.
- **Leviers** : régression à paquet égal, test par permutation dans chaque paquet, correction Benjamini-Hochberg à 5 %. Il faut 8 cafés, et un effet supérieur à l'écart entre cafés identiques. Une mesure qui suit un réglage retenu est écartée.
- **Régularité** : écart moyen entre cafés identiques (`Recipes`).
Toute conclusion affiche sa confiance et le nombre de cafés. `AnalysisTest` vérifie sur données simulées que les vrais effets ressortent et que le hasard ne donne rien : à garder vert.

## Variations (`Variations`, `Trial`)
Départ : le café le mieux noté du paquet demandé, sinon d'une torréfaction semblable. Un seul réglage change d'un `delta`, dans `safe`, jamais vers une recette déjà faite (`Recipes.same`). Les réglages les moins explorés d'abord. Le café garde `base_brew_id` et `varied_criteria` ; `Trial` en fait le bilan, sans les écarts plus petits que d'habitude.

## Chronomètre
Stocke l'heure de départ, pas un compteur : il reste juste si l'appli est tuée.
