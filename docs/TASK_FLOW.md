# Machine à États et Parcours des Tâches — PR BOT

## 1. États supportés (`BotState`)
`IDLE`, `APP_OPENING`, `BROWSER_OPENING`, `PAGE_LOADING`, `LOGIN_REQUIRED`, `TASK_LIST`, `TASK_DETAILS`, `TASK_AVAILABLE`, `TASK_RESERVED`, `TASK_IN_PROGRESS`, `ACTION_REQUIRES_CONFIRMATION`, `ACTION_EXECUTED`, `ACTION_VERIFYING`, `ACTION_CONFIRMED`, `TASK_COMPLETED`, `TASK_ALREADY_DONE`, `TASK_EXPIRED`, `TASK_UNAVAILABLE`, `NAVIGATION_ERROR`, `NETWORK_ERROR`, `CAPTCHA_OR_SECURITY_CHECK`, `SESSION_EXPIRED`, `PAUSED`, `STOPPED`, `RECOVERY`.

## 2. Parcours nominal (`pr.social/tasks` -> `instagram.com`)
```
[IDLE] --(START)--> [BROWSER_OPENING] --> [PAGE_LOADING] --> [TASK_LIST]
   --> [TASK_DETAILS] --> [TASK_AVAILABLE] ("Commencer · $...")
   --> [TASK_IN_PROGRESS] ("En cours" + extraction URL instagram.com)
   --> [ACTION_REQUIRES_CONFIRMATION] (si profil non suivi : validation humaine ou API autorisée)
   --> [ACTION_VERIFYING] ("Vérification...")
   --> [TASK_COMPLETED] (changement d'état visible confirmé => compteur +1)
   --> [TASK_LIST] ou [PAUSED] (si 50/50 atteint : pause 30 min)
```

## 3. Règles strictes de transition
- **Preuve de réussite obligatoire** : un événement de clic (`ACTION_EXECUTED`) ne mène jamais directement à `TASK_COMPLETED`. Il passe obligatoirement par `ACTION_VERIFYING` et exige un changement d'état visible (ex. bouton `S'abonner` -> `Abonné`, ou disparition de la modale `En cours` + incrément de solde/tâche suivante).
- **Doublons et places prises** :
  - Si `Toutes les places sont prises` -> `TASK_UNAVAILABLE` -> `Tâche suivante` (compteur inchangé).
  - Si profil déjà suivi (`Abonné` / `Following`) -> `TASK_ALREADY_DONE` -> retour `pr.social/tasks` pour vérification, sans doublon.
- **Sécurité et arrêt sûr** :
  - `LOGIN_REQUIRED`, `CAPTCHA_OR_SECURITY_CHECK`, `SESSION_EXPIRED`, ou domaine non autorisé déclenchent immédiatement `STOPPED` et requièrent une intervention humaine.
- **Limitation des tentatives** : chaque transition réseau/OCR possède un `maxRetries` (par défaut 2) et un `timeoutMs` (par défaut 12 000 ms). En cas de dépassement : bascule vers `RECOVERY` ou `PAUSED`/`STOPPED`.
