# Analyse des captures d'écran — PR BOT

Ce document recense l'analyse factuelle des **14 captures d'écran** fournies avant le développement de **PR BOT**. Chaque écran observé a été regroupé par domaine (`pr.social/tasks`, `instagram.com` / application Instagram, panneau flottant PR BOT) et par état fonctionnel.

> **Note sur les hypothèses** : Les captures montrent le rendu visuel dans le navigateur Brave (Android) et l'application native Instagram. Les sélecteurs DOM internes et identifiants `viewIdResourceName` exacts qui ne sont pas visibles à l'écran sont documentés comme hypothèses configurables dans `config/recognition_rules.json`.

---

## 1. Domaine `pr.social/tasks` — Vue liste principale

### 1.1 Liste des tâches disponibles (`TASK_LIST`)
* **Captures de référence** : `Screenshot_20261215-013227_bc0e3d79.png`
* **Objectif** : Afficher le solde courant, le filtre réseau (Instagram), les options de tri/type et les tâches disponibles.
* **Éléments visibles** :
  * Barre d'adresse navigateur : `pr.social/tasks` (avec icône Brave Shields et icône navigateur).
  * En-tête `pr.social` : badge `PR`, titre `Tâches`, pastille solde (`$0.31`), bouton graphique orange, bouton aide `?`, bouton messagerie.
  * Carte filtre Instagram : icône Instagram, libellé `Instagram`, sous-titre `56 tâches · @joh_nah_308`.
  * Sélecteurs : `Type` (`Abonnements` / `Tous`), `Tri` (`Les mieux payées`).
  * Bannière réseaux verrouillés : cadenas, `19 autres réseaux · 302 tâches`, lien orange `Associer un compte >`.
  * Liste des cartes de tâches : icône Instagram + badge `person_add` (ou icône bulle commentaire sur capture `1797284043727_2ea9d4f6.jpg`), titre (`Abonnement sur Instagram` / `Commentaire sur Instagram` / `Commenter sur Instagram`), handle cible et places (`@sieanaaa.johnss · places : 300`, `@camerndlaz · places : 1,968`, `@ciwas19 · places : 2,389`), récompense à droite (`$0.002` à `$0.0057`).
  * Barre de navigation inférieure : `Accueil`, `Tâches` (actif, pilule orange `#EA580C`), `Mes tâches`, `Portefeuille`, `Plus`.
* **Transitions possibles** :
  * État précédent : `PAGE_LOADING`, `TASK_COMPLETED`, `TASK_UNAVAILABLE`, `IDLE`.
  * État suivant attendu : `TASK_DETAILS` (après toucher sur une ligne de tâche) ou `TASK_IN_PROGRESS` (via bannière `Continuer`).

### 1.2 Liste avec bannière « Tâche en cours » (`TASK_LIST` + reprise)
* **Captures de référence** : `Screenshot_20261215-013419_208e0ea3.png`
* **Différence clé** : Un bandeau ambré apparaît en haut sous l'en-tête : icône horloge, titre `Tâche en cours`, sous-titre `Abonnement sur Instagram · @a...`, et bouton blanc contrasté `Continuer`.
* **Critère de reconnaissance** : Présence simultanée de `Tâche en cours` + bouton `Continuer` + liste `Instagram` en dessous. Permet de reprendre directement une tâche déjà réservée sans en ouvrir une seconde.

---

## 2. Domaine `pr.social/tasks` — Feuille modale de détail d'une tâche

### 2.1 Tâche disponible prête à démarrer (`TASK_AVAILABLE`)
* **Captures de référence** : `Screenshot_20261215-013231_4a78b29f.png`
* **Éléments visibles** :
  * Feuille modale sombre (`#18181B` / `#1C1C1E` approx.) avec poignée de glissement supérieure et bouton fermer `X`.
  * En-tête : icône Instagram, titre `Abonnement sur Instagram`, handle cible (`@sieanaaa.johnss`).
  * Grille 3 colonnes : `RÉCOMPENSE` (`$0.002`), `COMPTE` (`@joh_nah_308`), `PLACES RESTANTES` (`300`).
  * Étape 1 (grise) : icône flèche diagonale, `Ouvrez le profil et suivez-le`, `Le lien apparaît une fois la tâche commencée.`
  * Étape 2 (grise) : icône loupe, `Confirmez votre abonnement`, `Nous vérifions nous-mêmes. Aucune capture d'écran n'est nécessaire.`
  * Bouton principal orange vif (`#EA580C`) pleine largeur : `Commencer · $0.002`.

### 2.2 Tâche en cours de démarrage (`TASK_AVAILABLE` -> chargement)
* **Captures de référence** : `Screenshot_20261215-013317_bdb4517e.png`
* **Différence clé** : Le bouton `Commencer · $0.002` passe d'orange vif à gris foncé désactivé pendant l'appel réseau de réservation.
* **Règle moteur** : Ne pas confondre ce bouton gris désactivé avec un bouton cliquable ; attendre la transition vers `En cours` ou `Toutes les places sont prises`.

### 2.3 Tâche indisponible / toutes les places prises (`TASK_UNAVAILABLE`)
* **Captures de référence** : `Screenshot_20261215-013235_58d00756.png`, `Screenshot_20261215-013401_dfa7b5c6.png`
* **Éléments visibles** :
  * Bannière d'avertissement ambre/marron : icône triangle `!`, titre `Toutes les places sont prises`, sous-titre `Quelqu'un vient de prendre la dernière place.`
  * Bouton principal orange : `Tâche suivante →`.
* **Critère de confirmation** : Présence du texte `Toutes les places sont prises` + bouton `Tâche suivante`. Le moteur marque la tâche indisponible sans incrémenter le compteur `0/50`.

### 2.4 Tâche commencée / en cours avec lien Instagram (`TASK_IN_PROGRESS`)
* **Captures de référence** : `Screenshot_20261215-013240_c500377b.png`, `Screenshot_20261215-013307_ab50ec7d.png`
* **Éléments visibles** :
  * Badge ambré `En cours` à côté du handle cible (`@camerndlaz`).
  * Troisième colonne métrique modifiée en `DÉBUT` (`Aujourd'hui 01:32`).
  * Étape 1 validée (coche verte `#22C55E`) : `Ouvrez le profil et suivez-le` avec bloc URL tronquée `www.instagram.com...`, icône lien externe `↗` et icône copier.
  * Étape 2 encadrée en orange : loupe orange, `Confirmez votre abonnement`.
  * Toast transitoire possible : `Tâche commencée`.
  * Bouton principal orange : `Vérifier mon abonnement`.
  * Liens secondaires sous le bouton : `Annuler la tâche` | `Le lien ne fonctionne pas`.

### 2.5 Vérification en cours (`ACTION_VERIFYING`)
* **Captures de référence** : `Screenshot_20261215-013309_3d6d0fe9.png`
* **Différence clé** : Le bouton principal devient gris désactivé avec le libellé `Vérification...`.
* **Règle moteur** : Attendre la réponse réelle (disparition de la modale, mise à jour du solde `$0.31` ou passage à la tâche suivante) avant de confirmer la tâche.

### 2.6 Confirmation d'annulation (`TASK_IN_PROGRESS` -> annulation)
* **Captures de référence** : `Screenshot_20261215-013337_aa9a733d.png`
* **Différence clé** : Sous `Vérifier mon abonnement`, les liens secondaires deviennent : `Annuler cette tâche ?` `Oui, annuler` et `Garder la tâche`.
* **Règle moteur** : Distinguer le bouton secondaire `Oui, annuler` du bouton principal `Vérifier mon abonnement`.

---

## 3. Domaine `instagram.com` / Application native Instagram

### 3.1 Profil Instagram non abonné (`ACTION_REQUIRES_CONFIRMATION`)
* **Captures de référence** : `Screenshot_20261215-013251_922f48f8.png`
* **Éléments visibles** :
  * En-tête : flèche retour, nom d'utilisateur exact (`camerndlaz`), menu 3 points.
  * Statistiques : `8 publications`, `2 k abonnés`, `10 abonnements`.
  * Bouton d'action principal pleine demi-largeur à gauche, bleu vif (`#4F46E5` / `#3B82F6`) : `S'abonner`.
  * Bouton secondaire gris à droite : `Envoyer un message` + icône suggestion personne.

### 3.2 Profil Instagram déjà abonné (`ACTION_CONFIRMED` / `TASK_ALREADY_DONE`)
* **Captures de référence** : `Screenshot_20261215-013255_1a632532.png`, `Screenshot_20261215-013305_bf998e33.png`
* **Éléments visibles** :
  * Bouton principal gris foncé : `Abonné` avec chevron `v` (à côté de `Envoyer un message`).
  * **Point critique observé** : Sous le profil, le carrousel `Comptes à découvrir` (`nikingu_`, `lawjeffory`) contient des boutons bleus `S'abonner` !
  * **Règle anti-faux-positif** : Le moteur doit ancrer l'analyse sur le bouton situé au-dessus de la grille de publications / au niveau de `Envoyer un message` (et jamais dans la section `Comptes à découvrir` / `Suggested for you`), et comparer le nom d'utilisateur en en-tête (`camerndlaz`) avec le handle de la tâche (`@camerndlaz`).

---

## 4. Panneau flottant PR BOT (`1797284043727_2ea9d4f6.jpg`)

* **Capture de référence** : `1797284043727_2ea9d4f6.jpg`
* **Aspect visuel** : Carte flottante sombre translucide bordée d'un liseré bleu électrique, superposée en haut de `pr.social/tasks` sans masquer les tâches centrales.
* **Éléments observés** :
  * Barre d'en-tête déplaçable : poignée `⋮`, titre `PR SOCIAL` (ou `PR BOT`), pastille verte `ACTIF`, icône réduction `⊡`.
  * Tuiles métriques : `TÂCHES FAITES` (`0` / `0/50`), `SOLDE` (`$0.19`).
  * Barre d'état en direct : `Recherche tâches IG dans : 3s`.
  * Rangée de commandes tactiles larges : `■ STOP` (rouge), `PAUSE` (orange), `RESET` (ambre) — étendue dans PR BOT avec `DÉMARRER`, `PAUSE / REPRENDRE`, `ARRÊT D'URGENCE`, étape courante, dernière action confirmée, indicateur connexion/reconnaissance et bouton retour app.

---

## 5. Hypothèses explicitement configurables

Les éléments suivants n'apparaissent pas dans les captures et sont paramétrables dans `config/recognition_rules.json` et l'écran Paramètres :
1. Écrans de connexion `pr.social` (`LOGIN_REQUIRED`) et pages CAPTCHA / contrôle de sécurité (`CAPTCHA_OR_SECURITY_CHECK`).
2. Écran d'expiration de tâche ou de session expirée (`TASK_EXPIRED`, `SESSION_EXPIRED`).
3. Page d'erreur Instagram (« Utilisateur introuvable » / « Page isn't available »).
4. Variantes anglaises (`Follow`, `Following`, `Start`, `Verify my follow`, `All spots taken`, `Next task`).
