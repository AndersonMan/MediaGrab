# MediaGrab

Application Android (Kotlin + Jetpack Compose) de téléchargement de médias.
Deux moteurs combinés :

- **yt-dlp** (via `youtubedl-android`) : résout et télécharge depuis 1000+ sites,
  avec choix de la qualité et conversion de format (MP4, MP3, M4A…).
- **Sniffer WebView** : un navigateur intégré détecte automatiquement les flux
  média d'une page (liens directs `.mp4`/`.mp3`, flux HLS `.m3u8`, DASH `.mpd`)
  et permet de les télécharger en un tap — utile pour les sites non couverts par yt-dlp.

`ffmpeg` est embarqué pour fusionner vidéo+audio et convertir les formats, et
`aria2c` pour le téléchargement segmenté multi-thread.

---

## ⚠️ Avertissement légal (à lire)

Cet outil est fourni pour des usages **légitimes** : vos propres contenus,
le domaine public, les liens directs, et les sites qui autorisent le téléchargement.

Télécharger du contenu protégé par le droit d'auteur, ou contourner les
protections / conditions d'utilisation de plateformes (YouTube, etc.), peut être
**illégal** selon votre pays et viole leurs CGU. Vous êtes seul responsable de
l'usage que vous en faites. Ne publiez pas cette app sur le Google Play Store
sans vérifier ses règles (les « downloaders » y sont restreints).

---

## 1. Prérequis (installation détaillée)

1. **Installer Android Studio** (gratuit) : https://developer.android.com/studio
   - Pendant l'installation, laisse cocher « Android SDK », « SDK Platform »
     et « Android Virtual Device ».
2. Lancer Android Studio une première fois pour qu'il télécharge le SDK.
3. Dans *Settings → Languages & Frameworks → Android SDK*, vérifie que
   **Android 14 (API 34)** est installé (c'est la cible du projet).

## 2. Ouvrir le projet

1. Android Studio → **File → Open…** → sélectionne le dossier `MediaGrab`.
2. Patiente pendant le **Gradle Sync** (barre de progression en bas).
   La première fois, Gradle télécharge les dépendances (yt-dlp, ffmpeg, Compose…).
   Cela peut prendre plusieurs minutes.
3. Si une fenêtre propose d'installer un composant manquant (SDK, build-tools),
   accepte.

## 3. Lancer l'app

### Sur un vrai téléphone (recommandé pour tester le téléchargement)
1. Sur le téléphone : *Paramètres → À propos → appuie 7 fois sur « Numéro de build »*
   pour activer le **mode développeur**.
2. *Paramètres → Options pour les développeurs → active « Débogage USB »*.
3. Branche le téléphone en USB, autorise la connexion.
4. Dans Android Studio, choisis ton appareil en haut, puis clique **▶ Run**.

### Sur un émulateur
1. *Device Manager* (icône téléphone à droite) → **Create Device** →
   choisis un modèle (ex: Pixel 7) → une image **API 34** → Finish.
2. Lance l'émulateur, puis **▶ Run**.
   (Note : certains sites et la lecture de flux marchent mieux sur un vrai appareil.)

## 4. Compiler en ligne de commande (optionnel)

```bash
cd MediaGrab
./gradlew assembleDebug      # génère app/build/outputs/apk/debug/app-debug.apk
```
(Nécessite un JDK 17 et la variable `ANDROID_HOME` pointant vers le SDK.)

---

## Comment ça marche (parcours utilisateur)

- **Onglet « Lien »** : colle une URL → *Analyser* → choisis Vidéo/Audio et la
  qualité → *Télécharger*.
- **Onglet « Navigateur »** : ouvre un site ; les médias détectés apparaissent
  en haut, téléchargeables directement.
- **Onglet « Fichiers »** : file d'attente, progression en temps réel, historique.
- **Partage** : depuis une autre app, *Partager → MediaGrab* envoie le lien
  directement pour analyse.

Les fichiers terminés sont exportés dans **Musique/MediaGrab** (audio) ou
**Films/MediaGrab** (vidéo), visibles dans la galerie / explorateur de fichiers.

---

## Structure du code

```
app/src/main/java/com/mediagrab/app/
├── MediaGrabApp.kt         # init yt-dlp + ffmpeg, canal de notifications
├── MainActivity.kt         # navigation (3 onglets), permissions, partage
├── data/
│   ├── Models.kt           # MediaInfo, DownloadItem, formats, états
│   ├── Settings.kt         # préférences + SettingsRepository
│   └── DownloadRepository.kt  # file + historique (StateFlow + JSON)
├── download/
│   ├── MediaResolver.kt    # URL -> métadonnées via yt-dlp
│   └── DownloadService.kt  # service premier plan, progression, export
├── sniffer/
│   └── MediaSniffer.kt     # détection des flux dans le WebView
├── ui/
│   ├── DownloaderViewModel.kt
│   ├── theme/              # couleurs, typographie, thème Material 3
│   └── screens/            # Home, Browser, Downloads, Settings
└── util/
    └── MediaStoreExporter.kt  # copie vers les dossiers publics
```

---

## Fonctions avancées (intégrées)

Accessibles via l'onglet **Réglages** :

- **Multi-thread (aria2c)** : téléchargement segmenté `-x16 -s16`, activé par défaut.
- **Mise à jour de yt-dlp** : bouton qui met à jour le moteur sans republier l'app
  (suit les changements des sites).
- **Wi-Fi uniquement** : bloque les téléchargements en données mobiles.
- **Reprise automatique** : `--continue` pour reprendre un fichier interrompu.
- **Sous-titres** : téléchargement + intégration (`--write-subs --embed-subs`),
  langues configurables (ex: `en,fr`).
- **Formats par défaut** : audio (MP3/M4A/OPUS/FLAC/WAV) et vidéo (MP4/MKV/WebM).
- **Dossier de sortie personnalisé** via SAF (sinon Musique/MediaGrab, Films/MediaGrab).
- **Thème** clair / sombre / système.

## Idées pour aller plus loin

- **Lecteur intégré** (ExoPlayer/Media3) pour prévisualiser avant téléchargement.
- **Planification** (téléchargements différés) via WorkManager.
- **Verrouillage par code PIN** et dossier privé chiffré.
- **Historique exportable** et statistiques d'usage.

## Notes techniques

- `minSdk 24`, `targetSdk 34`, Kotlin 1.9.22, Compose BOM 2024.02.00, AGP 8.2.2.
- yt-dlp embarque un interpréteur Python par ABI → l'APK est volumineux
  (plusieurs dizaines de Mo). Les `abiFilters` limitent aux ABIs courantes.
- `usesCleartextTraffic="true"` autorise certains flux HTTP non chiffrés ;
  retire-le si tu veux forcer le HTTPS uniquement.
