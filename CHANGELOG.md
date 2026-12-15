# Changelog — PR BOT

Toutes les modifications notables de **PR BOT** sont documentées ici.  
Séquence de publication : `b1` → `b2` → `b3` → `b4` → `b++` → `Stable` (uniquement après validation complète sur appareil réel).

## [b1] — Préversion initiale (Navigation directe)
### Ajouté
- Analyse complète des 14 captures d'écran `pr.social/tasks` et Instagram (`docs/SCREENSHOT_ANALYSIS.md`, `docs/UI_STATES.md`).
- Moteur de reconnaissance hybride (`RecognitionEngine`) fusionnant Accessibilité, OCR ML Kit FR/EN, analyse visuelle et domaine.
- Normalisation Unicode avancée (`TextNormalizer`) et règles configurables (`config/recognition_rules.json` / `assets/recognition_rules.json`).
- Extracteur et classificateur d'URL `pr.social/tasks` et `instagram.com` (`InstagramUrlAnalyzer`) + détecteur de doublons (`ProfileVerifier`), sans site de démonstration local.
- Ouverture directe du navigateur sélectionné vers `https://pr.social/tasks` dès `DÉMARRER SUR NAVIGATEUR`, avec activation immédiate des détections (`BotCoordinator`, `BrowserManager`, `PrBotAccessibilityService`).
- Machine à 25 états (`TaskStateMachine`) avec timeouts, retries limités, arrêt d'urgence et preuve de confirmation obligatoire.
- Panneau flottant Android déplaçable (`FloatingOverlayService`) avec bulle rétractable, indicateur d'accessibilité/reconnaissance, dernière action confirmée, sauvegarde de position, gestion rotation/découpes et fallback non bloquant.
- Gestionnaire de compteur `0/50` et pause de 30 minutes (`QuotaPauseManager`) en modes Session et Persistant.
- Gestionnaire de performance réel (`PerformanceMonitor`) : Économie / Équilibré / Performance.
- Application Jetpack Compose Material 3 à 5 onglets (Accueil, Activité, Historique, Paramètres, Diagnostic) avec optimisation de taille APK (`minifyEnabled`, `shrinkResources`, `localeFilters` FR/EN).
- Workflows GitHub Actions (`android-build.yml`, `release.yml`) générant automatiquement les préversions uniques (`b1`, `b2`, `b3`, `b4`, `b++`) avec APK nommée de façon unique et notes détaillées.

### Limites connues (`b1`)
- Non encore validé sur appareil physique Android 13 (Pixel 4a 4G) dans le conteneur cloud (tests exécutés sous JVM & Robolectric).
