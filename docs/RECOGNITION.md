# Moteur de Reconnaissance Hybride & OCR — PR BOT

## 1. Pipeline de fusion à 4 signaux
Pour éviter toute fragilité liée à une position fixe ou un libellé rigide, `RecognitionEngine` fusionne :
1. **Arbre d'accessibilité Android** (`AccessibilityNodeInfo`) : texte, `contentDescription`, `isEnabled`, `isClickable`, bornes, nom de classe et zone parentale.
2. **OCR On-Device (ML Kit Text Recognition)** : extraction de blocs/lignes et boîtes englobantes, cache par empreinte de capture pour limiter la charge CPU, support français & anglais.
3. **Analyse visuelle** : détection de forme (`ROUNDED_RECT`, `PILL`, `BANNER`), contraste, couleur dominante indicative (`#EA580C` orange `pr.social`, `#3B82F6` bleu `S'abonner`, `#262626` gris `Abonné`, `#27272A` désactivé) et position relative.
4. **Domaine et état précédent** : URL active (`pr.social/tasks`, `instagram.com`) et état courant de `TaskStateMachine`.

## 2. Normalisation des textes (`TextNormalizer`)
- Suppression des diacritiques (`Abonné` -> `abonne`, `Tâche` -> `tache`).
- Uniformisation des apostrophes typographiques (`’`, `‘`, `` ` `` -> `'`).
- Collapse des sauts de ligne et espaces multiples.
- Tolérance sur libellés tronqués (`vérifier mon ab...`) et variantes FR/EN.

## 3. Distinction critique des états
- **Non abonné (`UNFOLLOWED_ACTION`)** : `suivre`, `follow`, `s'abonner`, `subscribe`.
- **Déjà abonné (`ALREADY_FOLLOWED`)** : `suivi`, `suivi(e)`, `abonné`, `abonnée`, `abonné(e)`, `following`, `followed`, `subscribed`.
- **Anti-confusion** :
  - `suivre` ≠ `suivi(e)` ; `follow` ≠ `following` ; `s'abonner` ≠ `abonné(e)`.
  - Bouton désactivé (`isEnabled == false` ou couleur grisée `Vérification...`) jamais classé comme actionnable.
  - Exclusion stricte de la section `Comptes à découvrir` / `Suggested for you` sur Instagram.

## 4. Règles configurables
Les règles sont stockées dans `config/recognition_rules.json` (et embarquées dans `app/src/main/assets/recognition_rules.json`). Chaque décision génère une justification lisible dans le journal d'activité.
