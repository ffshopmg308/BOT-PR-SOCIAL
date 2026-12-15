# Compatibilité Android & Limites par Version — PR BOT

## 1. Configuration SDK retenue
* **`minSdk` : 24 (Android 7.0)** — couvre intégralement la cible Android 8.0 (API 26) à Android 15 (API 35) et Android 16 (API 36).
* **`compileSdk` / `targetSdk` : 36**
* **Kotlin : 2.4.21** | **AGP : 9.1.1**
* **Priorité cible matérielle** : Android 13 (API 33), Google Pixel 4a 4G et appareils à mémoire/CPU modestes (utilisation de `play-services-mlkit-text-recognition` pour réduire l'empreinte APK).

## 2. Tableau de compatibilité et fallbacks par API

| Fonctionnalité | API requise | Comportement Android 8.0–12 (API 26–32) | Comportement Android 13 (API 33) | Comportement Android 14–15+ (API 34+) |
| :--- | :--- | :--- | :--- | :--- |
| **Panneau flottant (`SYSTEM_ALERT_WINDOW`)** | API 26+ (`TYPE_APPLICATION_OVERLAY`) | Supporté via `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`. | Supporté. Notification persistante nécessite `POST_NOTIFICATIONS` à l'exécution. | Supporté avec `foregroundServiceType="specialUse"` déclaré. Si refusé, toutes les commandes restent utilisables dans l'app. |
| **Capture d'écran Accessibilité** | API 30+ (`takeScreenshot`) | Fallback : analyse via l'arbre d'accessibilité + site de test local sans capture directe. | Supporté nativement dans `AccessibilityService` avec limitation de fréquence. | Supporté nativement avec limitation de fréquence. |
| **Capteur thermique (`ThermalStatus`)** | API 29+ (`PowerManager`) | Fallback : affiche « Non disponible (< Android 10) » et adapte selon batterie + RAM. | Lecture réelle (`NONE`, `LIGHT`, `MODERATE`, `SEVERE`, `CRITICAL`). | Lecture réelle complète. |
| **Accessibilité Android** | API 24+ | Activation manuelle explicite dans Paramètres > Accessibilité. | Activation manuelle requise. Respect des restrictions Google Play. | Activation manuelle requise (paramètres restreints Android 13+ pour APK hors Play Store documentés dans `INSTALLATION.md`). |
| **Découpes écran & barres système** | API 28+ (`DisplayCutout`) / API 30+ (`WindowMetrics`) | Calcul via `DisplayMetrics` + marges de sécurité par défaut. | Calcul exact via `WindowMetrics` + `WindowInsets.Type.systemBars() | displayCutout()`. | Calcul exact avec gestion dynamique rotation/pliable. |

## 3. État honnête des tests
- **Tests exécutés en CI / JVM** : Tests unitaires + Robolectric (`@Config(sdk = [36])`).
- **Tests sur appareil réel (Android 13 / Pixel 4a 4G)** : À exécuter par l'utilisateur après installation de l'APK de préversion (`b1`). Aucune compatibilité matérielle réelle n'est déclarée « vérifiée » sans exécution sur appareil physique.
