---
name: release-apk
description: Publier une version (APK signé dans Releases et image Docker du serveur). À utiliser quand la personne demande de sortir, publier ou mettre à jour une version.
---
1. **Accord explicite de la personne à chaque version** : changer `VERSION` dans `main` publie pour tout le monde.
2. Écrire `docs/notes-version.md` (ce qui change, en français simple) et mettre le nouveau numéro X.Y.Z dans `VERSION`. CI verte sur la branche.
3. Fusionner dans `main`. `release.yml` relance les tests, crée le tag et publie ; `versionCode` = X*10000 + Y*100 + Z. Sans changement de `VERSION`, rien n'est publié ; une version déjà sortie n'est jamais refaite.
4. Vérifier la page Releases, et que l'image se télécharge sans connexion.

`virustotal.yml` analyse ensuite l'APK (secret facultatif `VT_API_KEY`) : lire le résultat, ne jamais écrire un score à la main.

Secrets GitHub (Settings > Secrets and variables > Actions) : `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`. La clé d'origine est chez l'auteur, jamais dans le dépôt. **Ne jamais en créer une nouvelle** : les téléphones refuseraient la mise à jour.
Une base Room modifiée sans migration efface ou bloque les données des utilisateurs : vérifier `android/app/schemas/`.
