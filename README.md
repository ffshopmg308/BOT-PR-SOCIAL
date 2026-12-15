# PR BOT — Assistant Automatisé de Tâches Android

**PR BOT** est une application Android native (Kotlin + Jetpack Compose) qui fonctionne directement sur le navigateur Android de l'utilisateur (`https://pr.social/tasks` et liens `https://www.instagram.com/` associés), en combinant l'arbre d'accessibilité Android, l'OCR ML Kit (FR/EN) et l'analyse visuelle multi-indices pilotés par une machine à états robuste.

## Fonctionnalités clés
- **Navigation directe sans site local** : un clic sur **DÉMARRER SUR NAVIGATEUR** ouvre immédiatement `https://pr.social/tasks` dans le navigateur choisi (Brave, Chrome, Firefox, Edge ou défaut) et démarre les détections en temps réel.
- **Analyse hybride multi-indices** : Accessibilité Android + OCR ML Kit (`play-services-mlkit-text-recognition`) + forme/couleur/contexte + vérification du domaine, sans dépendance à une position fixe.
- **Machine à 25 états** : aucune séquence fragile de clics ; chaque transition vérifie une preuve visuelle/logique avant de comptabiliser une tâche.
- **Panneau flottant déplaçable** : bulle rétractable, en-tête glissable sans déclenchement accidentel des boutons, mémorisation de position avec gestion des rotations/découpes, indicateur Accessibilité/Reco, boutons réels (`DÉMARRER/PAUSE/REPRENDRE`, `STOP`, `pr.social`, `↗ IG`, `Ouvrir PR BOT`), compteur `0/50` et dernière action confirmée.
- **Cadence et pauses** : plafond configurable (50 tâches par défaut), pause obligatoire de 30 minutes, modes Session et Persistant.
- **Sécurité & conformité** : zéro collecte de mot de passe, journaux assainis, arrêt automatique sur CAPTCHA/connexion/domaine inconnu, pas de contournement des API officielles Meta.
- **Préversions GitHub (`b1`, `b2`, `b3`, `b4`, `b++`)** : workflows GitHub Actions optimisant la taille d'APK et publiant des préversions uniques sans jamais écraser les anciennes releases.

## Structure du projet
- `app/` : Application Android native Kotlin / Jetpack Compose / Room / DataStore / ML Kit
- `config/recognition_rules.json` et `app/src/main/assets/recognition_rules.json` : Règles OCR et reconnaissance modifiables
- `assets/logo/` : Logo PR BOT (`prbot-logo.png`, `prbot-logo.svg`, `prbot-icon-512.png`, `preview.png`)
- `docs/` : Analyse des captures, états UI, architecture, compatibilité, sécurité, tests et checklist de stabilité
- `.github/workflows/` : Pipelines CI Android (`android-build.yml`) et Préversions uniques (`release.yml`)

## Démarrage rapide
Consultez [docs/INSTALLATION.md](docs/INSTALLATION.md) pour installer l'APK et [docs/TEST_PLAN.md](docs/TEST_PLAN.md) pour exécuter les tests locaux.
