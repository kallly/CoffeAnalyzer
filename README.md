![CoffeeAnalyzer : note tes cafés, comprends ce qui les rend bons, refais le meilleur](docs/images/banniere.png)

<div align="center">

[![Version](https://img.shields.io/github/v/release/kallly/coffeanalyzer?label=version&color=A8442A)](https://github.com/kallly/coffeanalyzer/releases/latest)
[![Téléchargements](https://img.shields.io/github/downloads/kallly/coffeanalyzer/total?label=t%C3%A9l%C3%A9chargements&color=A8442A)](https://github.com/kallly/coffeanalyzer/releases)
[![Tests](https://github.com/kallly/coffeanalyzer/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/kallly/coffeanalyzer/actions/workflows/ci.yml)
[![Publication](https://github.com/kallly/coffeanalyzer/actions/workflows/release.yml/badge.svg)](https://github.com/kallly/coffeanalyzer/actions/workflows/release.yml)
[![VirusTotal](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fkallly%2Fcoffeanalyzer%2Fbadges%2Fvirustotal.json)](https://github.com/kallly/coffeanalyzer/releases/latest)
[![Licence](https://img.shields.io/badge/licence-PolyForm%20Noncommercial-blue)](LICENSE.md)

[![Télécharger pour Android](https://img.shields.io/badge/T%C3%A9l%C3%A9charger%20pour%20Android-A8442A?style=for-the-badge&logo=android&logoColor=white)](https://github.com/kallly/coffeanalyzer/releases/latest)

</div>

Hier, ton café était parfait. Ce matin, il est amer. **Qu'est-ce qui a changé ?**

CoffeeAnalyzer garde la trace de chaque café, puis te dit ce qui compte vraiment : la mouture, la dose, la température… Expresso, italienne, française ou Chemex, avec le matériel que tu as déjà.

## ☕ Noter un café, sans corvée

![Trois écrans : préparation, mesures, goût](docs/images/noter.png)

- **Des cases, pas des phrases.** De gros boutons et des choix tout prêts. Le clavier ne sert presque jamais.
- **Tes réglages sont déjà là.** Ceux du café précédent sont repris, dans une couleur à part. Tu ne changes que ce qui change.
- **Rien n'est obligatoire.** Une case vide veut dire « je ne sais pas », et l'analyse l'ignore. Une question ne t'intéresse pas ? Masque-la.
- **Rien ne se perd.** Ferme l'appli en plein milieu, ton café t'attend.
- **Tout sous la main.** Chronomètre, photos, et conseils de préparation que tu peux réécrire.

## 🎯 Comprendre ce qui marche

![Trois écrans d'analyse : viser un goût, trouver les leviers, essayer autre chose](docs/images/comprendre.png)

- **Vise un goût.** Tire les pointes du radar : l'appli retrouve ton café le plus proche et la recette pour le refaire.
- **Trouve les vrais leviers.** « Mouture plus grossière : amertume en baisse », avec le nombre de cafés qui le montrent.
- **Teste ta régularité.** Compare tes recettes identiques et vois ce qui a bougé quand même.
- **Essaie autre chose.** L'appli propose un seul changement à la fois, jamais testé, et te dit à quoi t'attendre.

Elle affiche toujours son niveau de confiance. Quand il n'y a pas assez de cafés pour conclure, elle le dit.

## 🎨 À ton goût

![Le même écran dans les trois thèmes : Carnet, Labo et Nuit](docs/images/themes.png)

Trois thèmes, ou le passage automatique au mode sombre. L'appli suit aussi la taille de texte de ton téléphone.

## 🔒 Tes cafés restent à toi

- **Hors ligne.** Pas de compte, pas de pub, pas de pistage. Tout est sur ton téléphone.
- **Rien n'est enfermé.** Export en CSV pour un tableur, en texte à partager, et sauvegarde complète avec les photos.

## 🧪 Pour aller plus loin : ton serveur

![Deux écrans : une recette calculée et des courbes par réglage](docs/images/serveur.png)

Facultatif, à installer chez toi avec Docker, sur un PC, un NAS ou un Raspberry Pi. Il apprend de tes cafés, dès 15 notés, pour calculer une recette selon le goût voulu, tracer l'effet de chaque réglage et proposer des essais à deux ou trois changements. Une prévision n'est affichée que si elle fait nettement mieux qu'une simple moyenne.

➡️ [Installer le serveur](docs/serveur.md)

## 📲 Installer

1. Télécharge le fichier `.apk` de la [dernière version](https://github.com/kallly/coffeanalyzer/releases/latest) sur ton téléphone (Android 8 ou plus récent).
2. Ouvre-le, et autorise l'installation si Android le demande.

Les mises à jour s'installent par-dessus, sans perdre tes cafés. Un souci ou une idée ? [Dis-le ici](https://github.com/kallly/coffeanalyzer/issues).

## 🛠️ Sous le capot

<div align="center">

[![Android 8 ou plus](https://img.shields.io/badge/Android-8%2B-3DDC84?logo=android&logoColor=white)](https://github.com/kallly/coffeanalyzer/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](android/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](android/app/)
[![Python](https://img.shields.io/badge/Python-3.13-3776AB?logo=python&logoColor=white)](server/)
[![Docker](https://img.shields.io/badge/Docker-x86%20%7C%20ARM-2496ED?logo=docker&logoColor=white)](docs/serveur.md)

[![Sans pub ni pistage](https://img.shields.io/badge/pub%20et%20pistage-aucun-brightgreen)](docs/architecture.md)
[![Hors ligne](https://img.shields.io/badge/hors%20ligne-oui-brightgreen)](docs/architecture.md)
[![Dernier commit](https://img.shields.io/github/last-commit/kallly/coffeanalyzer?label=dernier%20commit)](https://github.com/kallly/coffeanalyzer/commits/main)
[![Problèmes ouverts](https://img.shields.io/github/issues/kallly/coffeanalyzer?label=probl%C3%A8mes)](https://github.com/kallly/coffeanalyzer/issues)
[![Étoiles](https://img.shields.io/github/stars/kallly/coffeanalyzer?label=%C3%A9toiles&style=flat)](https://github.com/kallly/coffeanalyzer/stargazers)

</div>

Appli en Kotlin et Jetpack Compose, serveur en Python. Cafetières, critères et arômes sont décrits dans un [catalogue](docs/catalogue.md) commun aux deux. Pour contribuer : [CLAUDE.md](CLAUDE.md) et [architecture](docs/architecture.md).

Les écrans ci-dessus sont de vraies captures, avec des cafés fictifs.

## Licence

Code ouvert, **usage commercial interdit** : [PolyForm Noncommercial 1.0.0](LICENSE.md). Tu peux utiliser, modifier et partager le projet gratuitement, en gardant la licence et la mention de l'auteur. Elle couvre aussi toutes les versions passées ([détails](NOTICE.md)).

Polices [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) et [Figtree](https://github.com/erikdkennedy/figtree), sous licence SIL OFL 1.1.
