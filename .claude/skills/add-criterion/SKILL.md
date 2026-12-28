---
name: add-criterion
description: Ajouter ou modifier une case à remplir (réglage, mesure, goût, arôme, défaut, champ de la fiche paquet). À utiliser pour toute nouvelle information à noter sur un café.
---
1. Vérifier dans `catalog/criteria.json` qu'aucun critère existant ne convient.
2. Choisir le rôle : décidé par la personne = `setting` (repris d'un café à l'autre) ; constaté = `observation` ; ressenti = `taste`.
3. Préférer `choice` à un texte ; prévoir l'option « Aucun » quand l'absence est une vraie réponse. `ordinal: true` si les options ont un ordre.
4. Mettre `tol` ou `tolPct` sur un nombre, `help` si le terme est technique.
5. L'ajouter aux machines concernées (`prep` pour un réglage, `during` ou `cup` sinon). Rare ou secondaire : `more: true`.
6. Ne jamais renommer un `id` ni changer le sens d'une option existante : créer un nouvel identifiant.
7. `tools/validate_catalog.py`, puis `./gradlew -q :core:test`.

Un arôme, un défaut ou un champ de paquet s'ajoute dans `taste.json` ou `bean.json`, sans code.
