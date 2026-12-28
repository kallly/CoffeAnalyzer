# Design

- Thèmes : Carnet (crème, terracotta), Labo (gris clair, bleu), Nuit (brun sombre, cuivre). Auto = Carnet le jour, Nuit en mode sombre. Mêmes formes, polices et disposition.
- Bricolage Grotesque pour les titres et grands chiffres, Figtree pour le reste (licences OFL).
- Cases en tuiles sur deux colonnes, larges si les choix ne tiennent pas (`isWide`).
- États d'une case : **vide** (contour pointillé), **reprise** (fond et texte `carried` + icône), **renseignée** (fond `card`), **variation** (étiquette). Jamais la couleur seule.
- Zones tactiles d'au moins 44 dp. Contraste d'au moins 4,5:1 pour les textes.
- Graphiques : cible en `target` pointillé, cafés réels en `actual` plein. Jusqu'à 3 cafés comparés : `actual` plein, `target` tirets, `third` pointillé ; au-delà, zone du goût habituel et trait du mieux noté. Goût non noté = ligne interrompue, jamais 0. Le texte garde les couleurs d'encre.
- Textes : tutoiement, phrases courtes, casse normale. Une phrase dit la conclusion, le graphique la montre.
