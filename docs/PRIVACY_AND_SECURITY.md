# Confidentialité, Sécurité et Conformité — PR BOT

## 1. Principes stricts
- **Zéro collecte de mots de passe** : `PrBotAccessibilityService` ignore explicitement tout nœud `isPassword == true` et masque toute chaîne ressemblant à un jeton/secret dans les journaux (`LogSanitizer`).
- **Aucune transmission secrète** : toutes les données (historique Room, préférences DataStore, journaux) restent **strictement locales** sur l'appareil.
- **Aucun contournement** : pas d'ADB, pas de root, pas d'injection de code (DCL), pas de contournement CAPTCHA, pas de simulation artificielle de comportement humain sur les réseaux tiers.
- **Interactions Instagram** : PR BOT automatise uniquement la détection, la classification d'URL (`profile`, `post`, `reel`), la vérification anti-doublon et l'audit. Toute action sur une plateforme tierce sans API officielle autorisée déclenche `ACTION_REQUIRES_CONFIRMATION` (intervention humaine requise).

## 2. Permissions Android minimales
- `INTERNET` / `ACCESS_NETWORK_STATE` : chargement du site cible `pr.social/tasks` et vérification de connectivité réseau.
- `SYSTEM_ALERT_WINDOW` : demandée **uniquement** lorsque l'utilisateur active le panneau flottant dans les paramètres/accueil, avec explication claire et fallback non-bloquant si refusée.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` : utilisé exclusivement tant que le panneau flottant ou la supervision active est démarrée ; arrêté immédiatement lors de la fermeture du panneau ou de l'arrêt de PR BOT.
- `POST_NOTIFICATIONS` (Android 13+) : notification de service au premier plan lorsque le panneau flottant est actif.
- `BIND_ACCESSIBILITY_SERVICE` : activation manuelle volontaire par l'utilisateur dans les réglages Android.

## 3. Comportement en cas de refus du panneau flottant
Si la permission « Afficher par-dessus les autres applications » est refusée :
- PR BOT ne tente jamais de contourner les paramètres Android.
- Toutes les fonctions (démarrage sur navigateur, pause, arrêt d'urgence, compteur `0/50`, diagnostic) restent accessibles dans l'application principale.
- Un bandeau informatif non bloquant explique pourquoi l'autorisation est nécessaire pour la bulle superposée.
