# Ox Stream V2 — Musique

Branche du projet **Ox Stream V2** dédiée au module audio : radios, albums CC0 et
fichiers locaux, avec une barre de lecture persistante dans la webview.

L'application d'origine reste dans son propre dépôt ; ce dépôt-ci ne contient que
la version avec le module musique, pour pouvoir la garder à part.

## Contenu

| Fichier | Rôle |
|---|---|
| `app/src/main/assets/oxmusic.js` | Barre de lecture persistante (`OxMusic`) : titre, temps, ⏮ ▶ ⏭ ★ ▤ ✕, état rafraîchi depuis le lecteur natif. |
| `app/src/main/assets/style.css` | Bloc `.oxmb` : style de la barre (mode compact < 520 px). |
| `app/src/main/assets/index.html` | Charge `oxmusic.js` avant `ui.js`. |
| `app/src/main/assets/ui.js` | L'onglet **Audio** passe par `OxMusic.visit()` (ouvre le lecteur natif), repli sur `Ox.audio()`. |
| `app/src/main/java/fr/ox/v2/Catalog.java` | Pont JS → natif : `musicOpen()`, `musicState()`, `musicControl(action)`. |
| `app/src/main/java/fr/ox/v2/AudioDesk.java` | `stateJson()` (état de lecture) et `control()` (toggle / next / prev / stop). |

## Ce qui existait déjà dans Ox Stream V2

Le lecteur audio natif était déjà complet : `AudioDesk` + `AudioPlayback`
(radios Radio Browser France / Monde / FLAC, 68 albums CC0 via `MusicShelf`,
fichiers locaux, file de lecture, favoris, paroles LRC, minuteur, égaliseur).
Ce dépôt y ajoute la couche webview qui lui manquait.

## Installation de l'APK

L'APK est signé avec la clé du projet (`CN=Ox Stream V2`), donc il s'installe
par-dessus une installation existante :

- fichier : `Ox-Stream-V2-musique.apk`
- version : 2.26.5 (versionCode 73)

```powershell
adb install -r Ox-Stream-V2-musique.apk
```

## Reconstruire

```powershell
.\build.ps1
```

Le script lit `%TEMP%\OxBuild17` (JDK 21, SDK Android, Gradle 8.9 hors-ligne) et
produit un APK signé. Sans ces outils, la compilation échoue : voir `build.ps1`.

## Limites connues

- La **recherche musicale** se fait dans l'écran natif **Audio** (bouton `▤` de la
  barre, ou onglet Audio). La webview, elle, n'affiche que la barre de lecture.
- Pas de nouvel appel réseau : radios et albums passent par les mêmes sources que
  le lecteur natif (Radio Browser, `music-cc0.json`, archive.org).
