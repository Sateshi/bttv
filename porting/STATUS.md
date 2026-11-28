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
| 1. Baseline 19.0.1 | à faire | APK 19.0.1 manquant (à fournir par l'utilisateur). Pas de JDK local → build via Docker. |
| 2. Version cible | choisie : 32.2.0 | bundle déjà présent. |
| 3. Cartographie | à faire | |
| 4. Port par feature | à faire | |
| 5. Ajustements fork | à faire | |

## Constats de l'étape 0

- Branche par défaut upstream : `master` (pas `main`).
- La branche upstream `update-19.9.0` contient une tentative de port inachevée (3 commits, « fix build part 1 ») : piste utile pour la cartographie.
- `Dockerfile` basé sur `debian:buster` (EOL, dépôts apt déplacés vers archive.debian.org) → à moderniser.
- Le CI upstream télécharge l'APK Twitch depuis un lien Dropbox → à remplacer (secret / artefact privé).
- L'updater (`mod/app/src/main/java/bttv/updater/Updater.java:48`) interroge `repos/bttv-android/bttv/releases/latest`.
- `build` passe `--use-aapt2` à apktool : option à vérifier avec apktool 3.x.
- `buildsource` dépend de `dx` (build-tools ≤ 30) et d'un binaire `build-companion` (repo bttv-android/build-companion).

## Prochaine action

1. Utilisateur : fournir l'APK/bundle Twitch 19.0.1 pour la baseline.
