# Guide d'Installation et de Mise à Jour — PR BOT

## 1. Prérequis
- Android **8.0 (API 26)** minimum recommandé (compatibilité compilation `minSdk 24`).
- Test prioritaire ciblé : **Android 13** (ex. Google Pixel 4a 4G).
- Environ 15–25 Mo d'espace libre (APK optimisé avec client ML Kit Play Services léger).

## 2. Installation de l'APK (Préversions `b1`, `b2`, ...)
1. Téléchargez l'APK depuis la page **GitHub Releases** (ex. `PRBot-b1-debug-test.apk` ou `PRBot-b1-release.apk`).
2. Autorisez l'installation depuis la source choisie sur Android.
3. Ouvrez **PR BOT**.

### Note importante sur Android 13+ et l'Accessibilité
Sur Android 13+, pour une application installée hors Google Play (sideload APK), Android bloque parfois l'activation du service d'accessibilité avec la mention *« Paramètre restreint »*.
Pour l'activer légitimement :
1. Ouvrez **Paramètres Android > Applications > PR BOT**.
2. Touchez le menu `⋮` en haut à droite > **Autoriser les paramètres restreints**.
3. Revenez dans **PR BOT > Diagnostic > Activer l'accessibilité**.

## 3. Autorisation du panneau flottant (optionnelle)
1. Touchez **Activer le panneau flottant** dans PR BOT.
2. Lisez l'explication affichée puis autorisez **Afficher par-dessus les autres applications** dans les paramètres Android.
3. Si vous refusez, l'application continue de fonctionner intégralement sans superposition externe.

## 4. Signature APK et mises à jour sans désinstallation
- **Build de test (`debug` / non signé avec clé release)** : si aucune clé persistante n'est configurée dans les GitHub Secrets, l'APK générée est une APK de test. Une mise à jour par-dessus une installation signée différemment exigera une désinstallation préalable.
- **Build Release signé persistant** : configurez ces 4 secrets GitHub Actions :
  - `ANDROID_KEYSTORE_BASE64` (keystore `.jks` encodé en base64)
  - `ANDROID_KEYSTORE_PASSWORD`
  - `ANDROID_KEY_ALIAS`
  - `ANDROID_KEY_PASSWORD`
  Avec ces secrets, toutes les releases (`b1`, `b2`, ..., `v1.0.0`) conservent la même signature et permettent la mise à jour directe sans perte des données locales.
