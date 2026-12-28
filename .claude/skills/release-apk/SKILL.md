---
name: release-apk
description: Publier une version (APK signé dans Releases et image Docker du serveur). À utiliser quand la personne demande de sortir, publier ou mettre à jour une version.
---
1. Accord explicite de la personne avant de fusionner dans `main` et de poser un tag.
2. CI verte sur le commit à publier. Écrire `docs/notes-version.md` (ce qui change, en français simple).
3. `git tag vX.Y.Z && git push origin vX.Y.Z` sur `main`. Si l'environnement refuse les tags (403), donner à la personne le lien `https://github.com/kallly/coffeanalyzer/releases/new?tag=vX.Y.Z&target=main` et lui demander de publier. `release.yml` fait le reste ; `versionCode` = X*10000 + Y*100 + Z.
4. Vérifier la page Releases, et que l'image se télécharge sans connexion.

Secrets GitHub (Settings > Secrets and variables > Actions) : `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`. La clé d'origine est chez l'auteur, jamais dans le dépôt. **Ne jamais en créer une nouvelle** : les téléphones refuseraient la mise à jour.
Une base Room modifiée sans migration efface ou bloque les données des utilisateurs : vérifier `android/app/schemas/`.
