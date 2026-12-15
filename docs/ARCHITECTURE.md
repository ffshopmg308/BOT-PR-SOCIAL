# Architecture Technique — PR BOT

## Vue d'ensemble modulaire
Le code Android (`app/src/main/java/com/example/`) est structuré par responsabilités claires (Clean / MVVM) :

1. **`domain/`** — Modèles immuables et logique pure (testable sur JVM sans émulateur) :
   * `BotState` (machine à 25 états), `BotCommand`, `TaskRecord`, `InstagramUrlInfo`.
   * `TextNormalizer` : normalisation Unicode (accents, apostrophes typographiques `’`, espaces, troncatures, multi-lignes).
   * `InstagramUrlAnalyzer` : détection de domaine `pr.social/tasks` et `instagram.com`, normalisation sans altération de destination, extraction `@username`, classification (`PROFILE`, `POST`, `REEL`, `STORY`, `OTHER`) associée à `taskId`.
   * `ProfileVerifier` : comparaison de handle, distinction `UNFOLLOWED` vs `ALREADY_FOLLOWED` vs `UNKNOWN` vs `UNAVAILABLE`, anti-doublon.
   * `RecognitionEngine` : fusion Accessibilité + OCR + analyse visuelle + domaine + état précédent, avec score de confiance et explication textuelle dans les logs.
   * `TaskStateMachine` : transitions explicites avec condition d'entrée, timeout, preuve de succès, stratégie de reprise et limite de tentatives.
   * `QuotaPauseManager` : compteur de tâches confirmées `0/50`, pause obligatoire de 30 minutes, modes `SESSION` et `PERSISTENT`.
   * `CommandEngine` : validation et journalisation des commandes internes (`START`, `PAUSE`, `RESUME`, `STOP`, `RESTART_SESSION`, `OPEN_SETTINGS`, `SELECT_BROWSER`, `CHECK_STATUS`, `EXPORT_LOGS`, `CLEAR_SESSION_DATA`).

2. **`data/`** — Persistance locale sécurisée et configuration :
   * `PrBotDatabase` (Room SQLite) : `TaskHistoryEntity`, `ProfileVerificationEntity`, `BotLogEntity`.
   * `PreferencesRepository` (DataStore Preferences) : compteur session/persistant, position du panneau flottant, navigateur choisi, mode de performance, seuils OCR, mode autorisé.
   * `RulesLoader` : chargement de `assets/recognition_rules.json`.

3. **`engine/` & `service/`** — Intégrations Android officielles :
   * `PrBotAccessibilityService` : lecture non-intrusive des nœuds accessibles (filtrés sans champs mot de passe), détection du retour navigateur, capture écran API 30+ sur demande contrôlée.
   * `OcrAnalyzer` : analyse ML Kit Text Recognition (`play-services-mlkit-text-recognition`) avec cache de hash d'image, limitation CPU et repli gracieux.
   * `PerformanceMonitor` : lecture réelle via `ActivityManager`, `BatteryManager`, `PowerManager.currentThermalStatus` (API 29+), `ConnectivityManager` et durée moyenne OCR.
   * `BrowserManager` : détection des navigateurs installés (`PackageManager.queryIntentActivities`), mémorisation du choix (Défaut, Chrome, Brave, Firefox, autre), protection anti-boucle d'ouverture.
   * `FloatingOverlayService` + `OverlayPositionCalculator` : service en premier plan (`specialUse` API 34+ / `dataSync`) gérant la bulle rétractable et le panneau déplaçable `TYPE_APPLICATION_OVERLAY` (API 26+) avec gestion des découpes écran (`WindowInsets`) et sauvegarde de position.

4. **`ui/`** — Application Jetpack Compose Material 3 (5 onglets orientés navigateur direct) :
   * `HomeScreen`, `ActivityScreen`, `HistoryScreen`, `SettingsScreen`, `DiagnosticsScreen`.
   * Aucun site de démonstration local : le bouton **DÉMARRER SUR NAVIGATEUR** ouvre directement `https://pr.social/tasks` et active immédiatement la détection en temps réel.
