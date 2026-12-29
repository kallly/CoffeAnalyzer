# Catalogue

`index.json` liste les machines ; chacune a `machines/<id>.json` et `tips/<id>.md`. `criteria.json` : tous les critères. `taste.json` : radar, arômes, défauts, profils. `bean.json` : fiche paquet.

## Critère
| Clé | Sens |
|---|---|
| `role` | `setting` (repris), `observation`, `taste` (jamais repris) |
| `type` | `number`, `duration` (s), `choice`, `bool`, `scale`, `rating`, `grind`, `heat`, `aromas`, `defects`, `text`, `date` |
| `tol` / `tolPct` | écart sous lequel deux valeurs sont « identiques » |
| `group` | cases masquées ensemble dans « Questions affichées » ; deux cases de même `label` à la même étape le sont aussi |
| `ordinal` | options ordonnées, exploitables comme un nombre |
| `when` | affiché seulement si un autre critère a une de ces valeurs |
| `learn` | à quoi s'attendre si on le change, au conditionnel ; obligatoire si une machine lui donne un `delta` |
| `timer` | le chronomètre peut y écrire |

## Machine
- `capabilities` : questions sur le matériel ; `enables` active des critères marqués `cap: true`. La **première option est le défaut** : choisir la plus répandue.
- `prep` (réglages), `during` et `cup` (mesures et observations), dans l'ordre d'affichage. Les plus variés en premier ; `more: true` range la case dans « Détails ».
- `ratios` : repères de ratio (ristretto, expresso…), du plus concentré au plus dilué, bornes contiguës. Indicatifs, jamais utilisés par l'analyse.
- `effects` (critère) : effet général d'une hausse sur chaque goût du radar, de -2 à 2 (mouture : vers le plus grossier ; oui/non : passer à oui). Sert à approcher un goût cherché ; un levier observé chez la personne passe avant.
- `fix` (case de l'étape Pendant) : réglage à corriger selon ce qui a été observé, ex. écoulement trop rapide → mouture plus fine (`-1`).
- `safe` + `delta` : bornes prudentes et taille d'une variation proposée. Sans `delta`, jamais proposé. `avoid` : options à ne jamais proposer. Pour `grind` et `heat`, `safe` va de 0 à 1.

## Conseils
Markdown réduit : `## titre`, `- point`, `> encadré`, `**gras**`.
