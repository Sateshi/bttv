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
| 1. Baseline 19.0.1 | **fait** (2026-11-28) : testé sur OnePlus Pad (Android 15), connexion OK, emotes BTTV/FFZ/7TV OK dans le chat | bundle apkmirror 19.0.1 (8 APK vérifiés signés Twitch). 82/82 patches appliqués. APK : `D:\bttv\work\baseline\dist\twitch.apk` (package `tv.twitch.bttvandroid.app`, 0.43.2-beta, versionCode 1208000338, signé avec la clé stable, SHA-256 cert `f5998368…faf741`). |
| 2. Version cible | **fait** : 32.2.0 (versionCode 3202006, minSdk 32, targetSdk 36) | 19.0.1 et 32.2.0 décompilées avec apktool 3.0.3 (sha256 = release officielle) dans `D:\bttv\work\decompiled\{19.0.1,32.2.0}` via `porting/tools/decompile.sh`. 8/8 et 11/11 APK vérifiés signés Twitch. |
| 3. Cartographie | **fait pour socle, settings, emotes du chat** ; le reste se cartographie au fil de l'étape 4 | outils `smali_index.py` + `match.py` (propagation par ancres via `mapping.tsv`), détails dans `MAPPING.md` |
| 4. Port par feature | **en cours** : socle, settings (menu BTTV), emotes du chat portés ; voir le tableau des features | |
| 5. Ajustements fork | **en cours** : CI réécrite (`.github/workflows/ci.yml`), README/CHANGELOG/manifest (0.50.0-beta) à jour ; updater réactivé sur `Sateshi/bttv` ; **release v0.50.0-beta publiée** le 2026-11-29 (https://github.com/Sateshi/bttv/releases/tag/v0.50.0-beta, APK construit en local avec la clé stable et envoyé avec `gh`) | CI : secrets `TWITCH_BUNDLE_URL` (+ `TWITCH_BUNDLE_SHA256` optionnel), `KEYSTORE` (base64 du PKCS12), `KSPASS` ; Actions à activer sur le fork |

## Features (étape 4)

| Feature | État 32.2.0 | Patches |
|---|---|---|
| Socle : manifest (package `tv.twitch.bttvandroid.app`), init du mod, User-Agent | porté | `patches/AndroidManifest.xml.patch`, `…TwitchApplication…`, `UserAgentProvider.rn60…` |
| Settings : entrée « BTTV » (écran V1 forcé) → activité BTTV du mod | **porté, vérifié sur la tablette** (V1 forcé dans `iiz.f` et `SettingsActivity` : `x850.n()` → false, `p9o.a()` → true) | `patches/settings/` |
| Emotes BTTV/FFZ/7TV dans le chat live (+ emotes larges) | **porté, vérifié sur la tablette** (2026-11-28 : emotes 7TV affichées, emote large OK). Emotes 7TV animées en `.gif` : le Glide de Twitch ne décode pas le WebP animé (le décodeur webp du mod, feature `glide/`, n'est pas porté) | `patches/emotes/` |
| Emotes en VOD (chat rejoué) | **porté, vérifié sur la tablette** (VOD publique de xQc : emotes 7TV en image dans « Rediffusion du chat »). Le rejeu passe par `s27.a` → `o86.b` avec des tokens non obfusqués (`tv.twitch.android.shared.chat.pub.messages.data.MessageToken$TextToken`/`$EmoticonToken`), différents de ceux du live (`bpp`/`yop`) : `Tokenizer.retokenizeTokens` gère les deux. Emotes globales préchargées au démarrage (sinon le premier lot de messages rejoués partait sans elles) | `patches/emotes/ChatMessageModelFactory.o86…` |
| Highlights / blocklist (mots-clés) | côté mod actif via le Tokenizer ; rendu du highlight à vérifier | — |
| Emote picker (sets BTTV/FFZ/7TV chaîne + globaux) | **porté, vérifié sur la tablette** (sections « Émojis 7TV de la chaîne » sur Hiro_lLoL et « Global BTTV/FrankerFaceZ/7TV Emotes ») : hook sur l'événement `fqf` (NewEmoteSets), dont la liste va à l'état `aqf` **et** à l'action de rendu `ppf` (hooker `aqf` seul ne suffisait pas) | `patches/picker/EmotePickerNewEmoteSets.fqf…` |
| Autocomplétion des emotes dans la saisie | **porté, vérifié sur la tablette** (`:Feels` propose FeelsBadMan, FeelsGoodMan… avec leur image) | `patches/picker/EmoteAutoCompleteMapProvider.tce…` |
| Auto-claim des points (bonus) | **porté, vérifié sur la tablette** (bonus réclamé tout seul, log `LBTTVChannelPoints`). Le bouton (`v99`) est lié deux fois par changement d'état : clics à moins de 3 s ignorés | `patches/autoredeem/` |
| Badges BTTV/FFZ/Chatterino | porté ; en VOD les badges sont ajoutés et leur URL résolue (logs `LBTTVBadges appendToBadges` / `getUrl` sur des porteurs FFZ), rendu visuel non contrôlé. Deux types : live = `ChatMessageBadge` (`c36`, liste `u46.f`), VOD/`o86.b` = `MessageBadge` non obfusqué (confondus avant : ClassCastException corrigée). URL dans `hm5.b` | `patches/badges/`, `patches/emotes/ChatMessageModelFactory.o86…` |
| Messages supprimés visibles | porté, non vérifié : test abandonné (dépend d'une suppression par un modo, trop aléatoire). `a300.k` = `ChatUtil.createDeletedSpanFromChatMessageSpan` ; suffixe « (supprimé) » | `patches/deletedmsgs/` |
| Split chat (« Diviser le chat ») | **porté, vérifié sur la tablette** (alternance stable pendant le défilement du live) : hook en fin de `onBindViewHolder` générique (`r4.m` / `s4.m`, adaptateurs `AbstractTwitchRecyclerViewAdapter`), seules les vues `chat_message_container` sont teintées. La parité ne vient pas de la position (le buffer perd ses premiers messages) : chaque élément (`orw`, lu via `prw.b(pos)`) prend l'inverse de son voisin du dessus. Fond déjà posé par Twitch (mention…) respecté. VOD (chomments, racine `chomment_root_view`) : vérifié, le texte est teinté car `x27.i` pose toujours un fond sur la racine | `patches/splitchat/` |
| Carte d'emote | **porté, vérifié sur la tablette** : toucher une emote 7TV/BTTV/FFZ ouvre la carte avec son nom, son image et « Emote 7TV ajoutée par <propriétaire> ». La carte est construite par le mod au début de `EmoteCardPresenter.B2` (`emotecard/b`) et passée au même callback que la réponse GQL (`qw8` cas `0x1c`) ; description dans `D2`. Correctif du toucher dans `pdo.onTouchEvent` : sur la moitié gauche d'une emote, `LinkMovementMethod` cliquait le pseudo (fiche utilisateur) | `patches/emotecard/` |
| Chat anonyme | **porté, vérifié sur la tablette** : la 32.2.0 parle IRC sur WebSocket elle-même (`sp5`, plus de SDK natif) ; hook au début de `sp5.m` (setActiveUser) qui remplace l'utilisateur connecté par l'anonyme `justinfan…` (`igr.d()`), bascule immédiate depuis l'écran BTTV (reconnexion du chat), saisie masquée en anonyme (`isVisible` des états `kop`/`mnp`). Limite : après avoir désactivé l'option, la saisie revient au prochain live ouvert | `patches/anonchat/` |
| Minuterie de sommeil | **porté, vérifié sur la tablette** : bouton lune dans les contrôles du lecteur (layouts `bottom_player_overlay_controls` pour le live, `bottom_player_control_overlay_widget`), initialisé dans `z840` (racine `bottom_overlay_controls`) et `r83` ; choix 5–60 min, annulation. La fermeture de l'app à l'échéance n'a pas été attendue (code inchangé). Twitch 32.2.0 a sa propre minuterie, mais seulement dans sa partie React Native (feuille des réglages de chaîne), pas dans ce lecteur | `patches/sleeptimer/` |
| Réglages BTTV pendant le visionnage | **porté, vérifié sur la tablette** : section « BTTV » en bas des « Options » du lecteur (engrenage, `stream_settings_fragment`, vue créée par `fqo` cas 7) avec les interrupteurs utiles en direct (emotes BTTV/FFZ/7TV, diviser le chat, messages supprimés, auto-claim, chat anonyme avec reconnexion immédiate) et un lien « Tous les réglages BTTV ». La même section est ajoutée à la feuille « Paramètres du chat » (`chat_settings_bottom_sheet`, `eo6`), que la 32.2.0 ne propose plus qu'en debug (`EnableDebugChatSettingsEntry`) : non testée | `patches/chatsettings/` |
| Emotes en VOD (chomments), sleep timer, messages supprimés, bits, subs, watch parties, devtools, bottom sheet chat, stream settings, Glide webp/svg | à porter | `porting/legacy-patches/19.0.1/` |
| Updater | **porté** : vérifie `https://api.github.com/repos/Sateshi/bttv/releases/latest` (job tous les 2 jours + bouton des settings), ne propose qu'une version plus récente, 404 = pas de release. Activité framework + HttpURLConnection (OkHttp/AppCompat/Markwon obfusqués), notes de version en texte brut. Vérifié : job → « no release ». Téléchargement + installation à tester à la première release | `patches/AndroidManifest.xml.patch` (`REQUEST_INSTALL_PACKAGES`) |

Les patches 19.0.1 non portés sont dans `porting/legacy-patches/19.0.1/` (référence) ; `patches/` ne contient que ce qui vise la 32.2.0.

## Comment le mod parle à une Twitch obfusquée

- Le Java du mod garde les **stubs lisibles** (`mod/twitch`, ex. `tv.twitch.chat.library.model.ChatMessageInfo`). Après compilation, `buildsource` lance `mod/tools/remap.py` avec **`mod/twitch/obfuscation.map`** qui renomme dans le smali du mod les classes/membres vers les noms R8 de la version cible (`ChatMessageInfo` → `u46`, `tokens` → `e`). Une nouvelle version de Twitch = un nouveau `obfuscation.map` (+ patches) ; le Java bouge peu. Les membres non mappés d'une classe renommée sont signalés au build (`remap: WARNING`).
- Le mod n'utilise plus les librairies de l'hôte qui sont obfusquées (OkHttp, RxJava, Glide, appcompat) : réseau en `HttpURLConnection`, settings en activité framework.
- Les patches smali qui appellent le mod utilisent directement les noms obfusqués (`Lbttv/Tokenizer;->retokenizeChatMessageInfo(Lu46;)V`).
- `smali_classes4` et `smali_classes5` sont pleins (limite 64K références d'un dex) : `patches/dex-overflow.txt` liste ce que `./build` déplace dans un dex supplémentaire. Le mod va dans le premier `smali_classesN` libre (créé par `./disassemble`).

## Espace de travail des patches

`D:ttv\work\disass-32.2.0` : copie de l'app décodée (apktool 3.0.3) avec les mêmes corrections que `./disassemble`, en repo git avec un tag `base`. On y modifie le smali, puis `porting/tools/mkpatch.sh <workspace> <fichier> patches/<feature>/<Nom>.<obf>.smali.patch` exporte le patch. Les 4 fichiers aux noms réservés Windows (`prn.smali`, `con.smali`…) sont exclus de git (`.git/info/exclude`) : ne pas les patcher depuis Windows.

## Build local (une commande)

```bash
# une fois : construire l'image (apktool 3.0.3, python3)
docker build -t bttv-builder:32.2.0 .
# build : bundle .zip/.apkm ou .apk → <out>/twitch.apk
porting/tools/docker-build.sh ../tv.twitch.android.app_32.2.0-…zip ../work/port322
```

- Clé de signature stable : `D:\bttv\keys\bttv.jks` (alias `bttv-android`, PKCS12), mot de passe dans `D:\bttv\keys\keystore.env`. **Hors repo, à sauvegarder** : la perdre oblige à désinstaller l'app (et ses données) pour installer une nouvelle version.
- Caches Docker (volumes nommés) : `bttv-cache-<hash>` (APK désassemblé), `bttv-gradle-caches`, `bttv-gradle-wrapper`.

## Toolchain (image `bttv-builder`)

| Outil | Upstream | Maintenant | Pourquoi |
|---|---|---|---|
| Image de base | debian:buster + openjdk-11 | eclipse-temurin:11-jdk-jammy | buster EOL ; JDK 11 requis par Gradle 7.2 / AGP 4.1.3 |
| cmdline-tools | 6858069 | 6858069 | dernière version compatible JDK 11 |
| build-tools | 30.0.0 (+30.0.3 auto) | 30.0.3 + android-30 préinstallés | ce que demande `mod/*/build.gradle` |
| apktool | 2.9.3 | 3.0.3 (sha256 vérifié dans le Dockerfile) | 32.2.0 (compileSdk 37) ; `--use-aapt2` n'existe plus, `./build` l'omet |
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

## Constats de l'étape 2 (19.0.1 → 32.2.0)

Mesuré avec `python -I porting/tools/survey.py <old> <new>` :

| | 19.0.1 | 32.2.0 |
|---|---|---|
| classes smali | 89 072 | 59 937 |
| sous `tv/twitch/` | 48 702 | 3 545 |
| package par défaut (`a.smali`, `rop.smali`…) | 0 | **45 417** |
| fichiers smali patchés au même chemin | 68 | **9** |
| stubs `mod/twitch` au même nom | 105 | **17** |

- **Obfuscation bien plus forte** : R8 repackage presque tout dans le package par défaut, et `.source` vaut partout `r8-map-id-…` (plus de noms de fichiers source). Indices restants : chaînes littérales, **ID de ressources** (`public.xml` → `const` dans le smali), signatures/types de classes non obfusquées (Android, androidx, Kotlin, RxJava, Glide…), hiérarchie, les 3 545 classes `tv/twitch` encore lisibles.
- Gardés tels quels : `TwitchApplication`, `ChatUser`, `EmoteUrlUtil`, `GeneratedAppGlideModuleImpl`, les classes Amazon identity, et les classes MVP de base (`BaseViewDelegate`, `RxViewDelegate`, `EventDispatcher`…).
- **Le chat est toujours natif** : `chat_message_item` → `smali_classes5/rop`, `chat_view_delegate` → `jvb`, `emote_picker` → `gx`, `stream_settings_fragment` → `fqo`, `chat_settings_bottom_sheet` → `eo6`.
- `community_points_button_view` (layout ciblé par l'auto-claim) n'est plus référencé par aucun code → le bouton des points a probablement été réécrit (Compose ou autre) : **risque sur l'auto-claim**.
- **Une partie de l'app est en React Native** (bundle Hermes `assets/index.android.bundle`, 31 Mo, bytecode non patchable simplement) : Shouts, Stories, profil de chaîne, discovery feed, recaps, liste des vidéos, mod view. Ce n'est pas le chat.
- Pour la 32.2.0, la toolchain du pipeline passera à apktool 3.0.3 (compileSdk 37) ; les patches seront de toute façon réécrits sur la nouvelle base.

## Constats de l'étape 0

- Branche par défaut upstream : `master` (pas `main`).
- La branche upstream `update-19.9.0` contient une tentative de port inachevée (3 commits, « fix build part 1 ») : piste utile pour la cartographie.
- `Dockerfile` basé sur `debian:buster` (EOL, dépôts apt déplacés vers archive.debian.org) → à moderniser.
- Le CI upstream télécharge l'APK Twitch depuis un lien Dropbox → à remplacer (secret / artefact privé).
- L'updater (`mod/app/src/main/java/bttv/updater/Updater.java:48`) interroge `repos/bttv-android/bttv/releases/latest`.
- `build` passe `--use-aapt2` à apktool : option à vérifier avec apktool 3.x.
- `buildsource` dépend de `dx` (build-tools ≤ 30) et d'un binaire `build-companion` (repo bttv-android/build-companion).

## Prochaine action

État au 2026-11-29 : APK à jour installé sur la tablette (`D:/bttv/work/port322/twitch.apk`). Vérifiés sur l'appareil : emotes (live et VOD), écran et section BTTV des Options du lecteur, picker, autocomplétion, carte d'emote, auto-claim, split chat, chat anonyme, minuterie de sommeil, job de l'updater. Non vérifiés : rendu des badges, messages supprimés, téléchargement d'une mise à jour, fermeture de l'app par la minuterie.

1. Features restantes : décodeur webp/svg du mod (`glide/`, emotes 7TV en WebP animé), puis le reste de `porting/legacy-patches/19.0.1/` (bits, subs, watch parties, devtools).
2. Étape 5 : release v0.50.0-beta publiée (APK local + `gh release create`), l'updater la voit (« app up-to-date »). Reste : tester le téléchargement/installation par l'updater à la prochaine release (une version plus récente que celle installée) ; pour des releases par la CI, créer les secrets `TWITCH_BUNDLE_URL`, `KEYSTORE`, `KSPASS` ; fusionner la PR port/32.2.0 → master quand tu veux.
3. Logs : `adb logcat -G 16M` puis `adb logcat | grep LBTTV`. Ne pas accepter les « Règles du chat » d'une chaîne à la place de l'utilisateur.
