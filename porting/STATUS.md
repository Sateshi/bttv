# Port status — bttv-android → Twitch 32.2.0

Branche : `port/32.2.0` (depuis `master` upstream, commit `14e991d`, mod 0.43.2-beta, Twitch 19.0.1).

## Layout local

```
D:\bttv\
├─ bttv\                     ← ce repo (origin = Sateshi/bttv, upstream = bttv-android/bttv)
├─ apktool_3.0.3.jar          ← fourni par l'utilisateur (sha256 dbf930b0…f9423)
└─ tv.twitch.android.app_32.2.0-3202006_…apkmirror.com.zip   ← bundle cible (base.apk + 10 splits)
```

APK et code décompilé restent **hors du repo** (`.gitignore` couvre `*.apk`, `twitch.zip`, `disass`, `extracted`, `decompiled`, `keystore.jks`, `.bttv-cache`, `dist`).

## Étapes

| Étape | État | Note |
|---|---|---|
| 0. Fork + prise en main | fait | fork https://github.com/Sateshi/bttv, branche `port/32.2.0` poussée. |
| 1. Baseline 19.0.1 | build OK, démarre sur OnePlus Pad (Android 15) ; **emotes dans le chat à confirmer** | bundle apkmirror 19.0.1 (8 APK vérifiés signés Twitch). 82/82 patches appliqués. APK : `D:\bttv\work\baseline\dist\twitch.apk` (package `tv.twitch.bttvandroid.app`, 0.43.2-beta, versionCode 1208000338, signé avec la clé stable, SHA-256 cert `f5998368…faf741`). |
| 2. Version cible | choisie : 32.2.0 | bundle déjà présent. |
| 3. Cartographie | à faire | |
| 4. Port par feature | à faire | |
| 5. Ajustements fork | à faire | |

## Build local (une commande)

```bash
# une fois : construire l'image
docker build -t bttv-builder:baseline .
# build : bundle .zip/.apkm ou .apk → <out>/twitch.apk
porting/tools/docker-build.sh ../tv.twitch.android.app_19.0.1-…zip ../work/baseline/dist
```

- Clé de signature stable : `D:\bttv\keys\bttv.jks` (alias `bttv-android`, PKCS12), mot de passe dans `D:\bttv\keys\keystore.env`. **Hors repo, à sauvegarder** : la perdre oblige à désinstaller l'app (et ses données) pour installer une nouvelle version.
- Caches Docker (volumes nommés) : `bttv-cache-<hash>` (APK désassemblé), `bttv-gradle-caches`, `bttv-gradle-wrapper`.

## Toolchain (image `bttv-builder`)

| Outil | Upstream | Maintenant | Pourquoi |
|---|---|---|---|
| Image de base | debian:buster + openjdk-11 | eclipse-temurin:11-jdk-jammy | buster EOL ; JDK 11 requis par Gradle 7.2 / AGP 4.1.3 |
| cmdline-tools | 6858069 | 6858069 | dernière version compatible JDK 11 |
| build-tools | 30.0.0 (+30.0.3 auto) | 30.0.3 + android-30 préinstallés | ce que demande `mod/*/build.gradle` |
| apktool | 2.9.3 | 2.9.3 | le smali produit doit correspondre aux patches |
| uber-apk-signer | 1.2.1 | 1.3.0 | même CLI, apksigner plus récent |
| APKEditor | — | 1.4.9 | fusion des splits avant décodage |
| baksmali | 2.4.0 | 2.4.0 | |
| build-companion | 5.2.0 | 5.2.0 | |

Téléchargements des jars via curl (Bitbucket refuse wget).

Corrections nécessaires pour la baseline (bundle apkmirror au lieu de l'APK upstream) dans `disassemble` :
- **fusionner les splits en un seul APK avec APKEditor 1.4.9 avant apktool** (vérification de signature Twitch faite avant, sur les APK d'origine). Décoder `base.apk` seul puis recopier les splits (méthode upstream) transforme en `@null` toutes les références vers des ressources de densité : 86 drawables cassés, crash au lancement (`Resources$NotFoundException: mr_button_dark_static`) ;
- conséquence : `res/xml/splits0.xml` n'existe plus → contexte du patch `res.values.public.xml.patch` ajusté ;
- retirer `xmlns:n1=".../apk/distribution"`, `n1:requiredSplitTypes` et `n1:splitTypes` du manifest (APKEditor le fait déjà ; garde-fou) ;
- retirer `android:isSplitRequired="true"` **avec** son espace (sinon double espace → le patch du manifest échoue).

Debug sur la tablette : adb installé (`winget Google.PlatformTools`), débogage USB actif. Tag logcat du mod : `LBTTV*`.

`docker-build.sh` monte les scripts du repo dans le conteneur : une modif de `disassemble`/`build`/… ne demande pas de reconstruire l'image. **Après une modif de `disassemble`, supprimer le volume `bttv-cache-*`** (le cache est indexé sur le hash des APK seulement).

Le package du mod est `tv.twitch.bttvandroid.app` : il s'installe à côté de l'app Twitch officielle. Si une ancienne release upstream de bttv est installée, elle est signée avec une autre clé → la désinstaller d'abord.

## Constats de l'étape 0

- Branche par défaut upstream : `master` (pas `main`).
- La branche upstream `update-19.9.0` contient une tentative de port inachevée (3 commits, « fix build part 1 ») : piste utile pour la cartographie.
- `Dockerfile` basé sur `debian:buster` (EOL, dépôts apt déplacés vers archive.debian.org) → à moderniser.
- Le CI upstream télécharge l'APK Twitch depuis un lien Dropbox → à remplacer (secret / artefact privé).
- L'updater (`mod/app/src/main/java/bttv/updater/Updater.java:48`) interroge `repos/bttv-android/bttv/releases/latest`.
- `build` passe `--use-aapt2` à apktool : option à vérifier avec apktool 3.x.
- `buildsource` dépend de `dx` (build-tools ≤ 30) et d'un binaire `build-companion` (repo bttv-android/build-companion).

## Prochaine action

1. Utilisateur : installer `D:\bttv\work\baseline\dist\twitch.apk` sur la tablette et confirmer que ça marche (emotes BTTV dans le chat, menu BTTV dans les settings).
2. Étape 2 : décompiler 19.0.1 et 32.2.0 avec la même version d'apktool dans `D:\bttv\work\{old,new}` (hors repo).
