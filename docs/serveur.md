# Serveur d'analyse (optionnel)

L'appli marche entièrement sans lui. Il ajoute : une recette calculée pour un goût, des courbes par réglage, et des essais à 2 ou 3 changements.

## Installer
Sur une machine avec Docker (PC, NAS, Raspberry Pi 64 bits), copier `server/compose.yaml` puis :
```
docker compose up -d
docker compose logs coffee     # affiche le code d'accès créé au premier démarrage
```
Dans l'appli : Réglages > Serveur d'analyse, entrer l'IP de la machine, le port 8420 et le code.
Pour choisir le code ou le port, copier `.env.example` en `.env`. Mettre à jour : `docker compose pull && docker compose up -d`.

**Hors de la maison** : un réseau privé (WireGuard, Tailscale) est le plus simple et le plus sûr. Sinon, avec un nom de domaine et les ports 80 et 443 ouverts : mettre `DOMAIN=` dans `.env`, lancer `docker compose --profile https up -d`, et dans l'appli choisir HTTPS et le port 443. Ne pas ouvrir 8420 sur Internet : il n'est pas chiffré.

**Tout effacer** : `docker compose down -v`. Le téléphone garde tout et renverra tout si on le reconnecte.

## Synchronisation
Le téléphone est la référence, l'envoi ne va que dans un sens. `GET /api/manifest` donne ce que le serveur a ; `ServerLink` envoie la différence par lots, à l'ouverture, après chaque changement et avant chaque question. Pas de file à maintenir : une coupure ou un serveur vidé se rattrapent seuls. Jamais envoyés : brouillons, notes, photos, conseils. Une suppression efface le contenu et laisse une trace.

## Calculs
L'appli envoie les identifiants des cafés retenus par ses filtres : téléphone et serveur parlent des mêmes.
- **Données** : réglages variés et remplis à 60 % au moins, torréfaction, fraîcheur. Une case vide reçoit la médiane dans le modèle seulement, jamais dans une réponse.
- **Modèles** (`models.py`) : moyenne du paquet + forêt aléatoire, processus gaussien ou régression. Validation croisée 2 x 5, recettes identiques gardées ensemble. Dès 15 cafés, et seulement si le gain sur la moyenne du paquet est net ; sinon « pas prévisible ».
- **Cafés écartés** : au moins deux goûts très loin de la prévision. La note ne compte pas.
- **Courbes** : effet moyen d'un réglage ; la bande est l'écart entre modèles de la validation croisée.
- **Liens** : corrélation de rangs à paquet égal, permutation, Benjamini-Hochberg 5 %.
- **Café parfait** : 4000 recettes à 1 à 3 changements d'un vrai café, dans la zone déjà goûtée. S'éloigner des cafés connus coûte.
- **Variations** : départ comme dans l'appli, chaque pas dans `safe`, recette jamais faite. Priorité aux réglages peu explorés et à ceux qui bougent toujours ensemble.

## Sécurité
Code obligatoire (comparaison à temps constant, 10 essais par minute), taille des envois limitée, conteneur sans privilège et en lecture seule. Dans l'appli, le code est chiffré par le téléphone et absent des sauvegardes.
