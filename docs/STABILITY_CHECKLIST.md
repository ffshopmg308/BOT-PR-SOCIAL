# Checklist de Stabilité — PR BOT

**Version courante :** `b1` (préversion initiale)  
**Statut global :** Préversion de développement (`PRERELEASE` — ne pas déclarer Stable avant tests sur appareil réel Android 13 / Pixel 4a 4G).

| Critère | État | Environnement vérifié | Notes |
| :--- | :---: | :--- | :--- |
| Repository complet (Android + Docs + CI) | [x] | Workspace local | Sans site local ; mode direct navigateur |
| README FR et documentation complète | [x] | Workspace local | Documentation à jour sous `docs/` |
| Logo PNG / SVG et icônes adaptatives Android | [x] | Workspace local | Exportés dans `assets/logo/` et `res/mipmap-*` |
| Compilation APK Android (`assembleDebug` / `assembleRelease`) | [x] | Gradle JVM | Vérifié localement avec minification & shrinkResources |
| Tests unitaires & Robolectric JVM passent | [x] | `./gradlew :app:testDebugUnitTest` | `PrBotDomainTest`, `ExampleRobolectricTest`, `ExampleUnitTest` |
| Règles OCR documentées et configurables | [x] | `assets/recognition_rules.json` | Chargé par `RulesLoader` |
| Variantes de boutons & anti-confusion testées | [x] | JVM | Couvert par `PrBotDomainTest` (`Comptes à découvrir` exclu) |
| Transitions machine à états & clics non confirmés testés | [x] | JVM | Couvert par `PrBotDomainTest` |
| Compteur `0/50` et pause 30 min testés | [x] | JVM | Couvert par `PrBotDomainTest` |
| Erreurs & états inconnus provoquent un arrêt sûr | [x] | Conception + tests | `CAPTCHA`, `LOGIN_REQUIRED`, domaine inconnu |
| Releases GitHub uniques (`b1`, `b2`, `b3`, `b4`, `b++`) configurées | [x] | `.github/workflows/release.yml` | Préversions uniques avec notes d'amélioration |
| Signature APK persistante documentée | [x] | `docs/INSTALLATION.md` | Secrets GitHub documentés |
| **Tests sur appareil réel (Android 13 / Pixel 4a 4G)** | [ ] | **Appareil physique requis** | Non exécutable dans le conteneur cloud |
| **Accessibilité + Overlay réel inter-apps** | [ ] | **Appareil physique requis** | À valider sur Brave/Chrome + Instagram réels |
