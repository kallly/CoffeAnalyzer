---
name: add-machine
description: Ajouter un type de cafetière (V60, AeroPress, cold brew…) à l'appli. À utiliser dès qu'on demande une nouvelle machine ou méthode de préparation.
---
Lire `docs/catalogue.md`, puis partir du fichier `catalog/machines/` le plus proche.

1. Réutiliser les critères de `criteria.json` avant d'en créer (sinon les analyses entre machines sont impossibles). Nouveau critère : skill `add-criterion`.
2. Créer `catalog/machines/<id>.json`. Mettre en `cap` ce que toutes les machines de ce type n'ont pas ; option la plus répandue en premier. Remplir `ratios` (repères courants, bornes contiguës).
3. Renseigner `safe` et `delta` avec des valeurs prudentes, jamais extrêmes ni dangereuses (pression, vapeur).
4. Créer `catalog/tips/<id>.md` : Avant, Pendant, Corriger, en moins de 20 lignes.
5. Ajouter l'id à `catalog/index.json`.
6. Dessiner l'illustration dans `MachineArt.kt` : grille 100 × 110, trait seul + une zone `fill`.
7. `tools/validate_catalog.py`, `:core:test`, puis une capture de la préparation à montrer.
