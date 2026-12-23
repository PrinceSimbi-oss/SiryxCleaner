# SiryxCleaner — nettoyeur Android 13+

**Créé par Prince Simbi** · © 2026 Prince Simbi · Version **3.0** (code 5)

Application de nettoyage Android (Android 13 et supérieur) : analyse du stockage,
gros fichiers, doublons, photos/vidéos WhatsApp, applis inutilisées, fichiers
temporaires et résidus, avec un **agent IA** intégré (Grok/xAI ou Groq) qui
cherche, analyse, crée des dossiers/fichiers et nettoie — toute suppression
ou déplacement demande ton accord.

## Télécharger l’APK (version 3.0)

- **Release GitHub v3.0** : https://github.com/PrinceSimbi-oss/SiryxCleaner/releases/tag/v3.0
  (fichier `SiryxCleaner-v3.0.apk` — installe-le directement sur ton téléphone)
- Ou via **Actions → Build SiryxCleaner APK → Artifacts → SiryxCleaner-APK**
  (artefact valable 30 jours).

## Compiler

```sh
./gradlew assembleDebug
# APK généré : app/build/outputs/apk/debug/app-debug.apk
```

Prérequis : JDK 17, Android SDK 35. Le workflow GitHub Actions
(`.github/workflows/build.yml`) compile et publie l’APK à chaque push sur `main`.

## Documentation

Voir [LISEZMOI.md](LISEZMOI.md) : installation, nouveautés v3.0, autorisations,
limites d’Android et confidentialité.

Le nettoyage reste sur le téléphone. La permission Internet sert uniquement
à l’agent IA (API que tu configures, clé conservée sur l’appareil).
