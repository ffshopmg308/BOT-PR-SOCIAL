# Plan de Tests — PR BOT

## 1. Tests unitaires et Robolectric (JVM / CI)
Exécutés via `./gradlew :app:testDebugUnitTest` :
- **Normalisation texte (`TextNormalizerTest`)** : accents, apostrophes droites/typographiques, majuscules/minuscules, espaces multiples, troncatures.
- **Variantes et confusion de boutons (`RecognitionEngineTest`)** :
  - `Suivre` / `Follow` / `S'abonner` / `Subscribe` ≠ `Suivi(e)` / `Following` / `Abonné(e)` / `Subscribed`.
  - Bouton désactivé (`Vérification...`, `Commencer` grisé) rejeté.
  - Boutons `S'abonner` dans `Comptes à découvrir` ignorés.
  - Détection indépendante de la taille et de la couleur (contraste + texte + contexte).
  - Repli OCR lorsque l'élément est absent de l'arbre d'accessibilité.
  - Gestion des erreurs OCR et seuils de confiance insuffisants.
- **Extraction & classification URL (`InstagramUrlAnalyzerTest`)** :
  - Reconnaissance `https://pr.social/tasks` et `https://www.instagram.com/...`.
  - Distinction `PROFILE`, `POST`, `REEL`, `OTHER`, association `taskId`, détection des doublons.
- **Machine à états (`TaskStateMachineTest`)** :
  - Transitions nominales `IDLE -> TASK_LIST -> TASK_AVAILABLE -> TASK_IN_PROGRESS -> ACTION_VERIFYING -> TASK_COMPLETED`.
  - Un clic envoyé (`ACTION_EXECUTED`) sans changement d'état n'incrémente jamais le compteur.
  - Gestion `Toutes les places sont prises`, `LOGIN_REQUIRED`, `CAPTCHA_OR_SECURITY_CHECK`, timeouts et retries limités.
- **Compteur et pauses (`QuotaPauseManagerTest`)** :
  - Plafond `0/50 -> 50/50`, déclenchement pause de 30 minutes, blocage reprise anticipée, reset en mode Session, persistance entre redémarrages en mode Persistant.
- **Panneau flottant (`FloatingPanelTest`)** :
  - Ouverture/réduction bulle, bornes horizontales/verticales, recalcul après rotation/changement de taille, gestion permission accordée/refusée, arrêt d'urgence et nettoyage service.

## 2. Validation en direct sur navigateur (Appareil physique)
Après activation du service d'accessibilité **PR BOT**, appuyer sur **DÉMARRER SUR NAVIGATEUR** ouvre directement `https://pr.social/tasks` dans le navigateur sélectionné et lance la détection Accessibilité + OCR en temps réel.
