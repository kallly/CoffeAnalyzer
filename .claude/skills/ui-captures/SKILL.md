---
name: ui-captures
description: Produire des images des vrais écrans de l'appli sans téléphone ni émulateur. À utiliser après tout changement visuel, ou quand la personne veut voir un écran.
---
- `tools/captures.sh` (tout, ~20 s) ou `tools/captures.sh prepChemex` (un test de `CaptureTest.kt`). Sortie : `docs/captures/`.
- Planche : `tools/contact-sheet.py sortie.png home prep-chemex …` (demande Pillow).
- Nouvel écran : ajouter un test dans `CaptureTest.kt` avec les données de `Fixtures.kt`. Écran long : `@Config(qualifiers = "+h2000dp")`. Panneau glissant : tester son contenu avec `sheet(...)`.
- **Regarder l'image** avant de l'envoyer : texte coupé ou superposé, options disparues, alignements. Vérifier aussi `ThemeChoice.NUIT` et `fontScale = 1.5f`.
- Appareil photo, partage et clavier ne se vérifient pas ainsi : le dire.
