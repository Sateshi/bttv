# Mapping Twitch 19.0.1 → 32.2.0

Correspondances entre les classes, méthodes et points de patch de la 19.0.1 (cible du mod d'origine) et de la 32.2.0.

- **Source de vérité machine** : [`mapping.tsv`](mapping.tsv), lu par `porting/tools/match.py`. Une correspondance confirmée sert ensuite d'ancre pour trouver ses voisines.
- **Ce fichier** explique les correspondances, les points de patch et les cas où le code a été réécrit.
- Confiance : **high** (indice unique : chaînes, noms d'enum, ressource, ou structure vérifiée à la main), **medium** (déduit de la position ou du type, cohérent mais pas prouvé seul), **low** (candidat à vérifier).

## Méthode et outils

| Outil | Rôle |
|---|---|
| `tools/decompile.sh` | vérifie la signature Twitch, fusionne les splits, décode avec un apktool donné (3.0.3 pour les deux versions) |
| `tools/survey.py` | compte les cibles (patches, stubs) qui gardent leur chemin |
| `tools/smali_index.py` | indexe chaque classe : chaînes, noms de ressources (résolus depuis les ID), champs, méthodes, appels, types référencés |
| `tools/match.py` | propose les candidates 32.2.0 d'une classe 19.0.1 avec les preuves ; `--grep-string`, `--grep-res`, `--show-new` |

```bash
python -I porting/tools/smali_index.py ../work/decompiled/19.0.1 ../work/index/19.0.1.pkl
python -I porting/tools/smali_index.py ../work/decompiled/32.2.0 ../work/index/32.2.0.pkl
python -I porting/tools/match.py ../work/index/19.0.1.pkl ../work/index/32.2.0.pkl tv.twitch.Foo -n 3 -v
```

Indices fiables dans la 32.2.0 (R8 a tout renommé, `.source` effacé) :
1. **Noms d'enum et `toString()` générés** (`"State(isVisible="`) : très fiables.
2. **ID de ressources** : comparer par *nom* de ressource (les ID changent d'une version à l'autre).
3. **Littéraux** : version (`"32.2.0"`), URLs, clés d'analytics. Les noms de paramètres Kotlin (`checkNotNullParameter`) ont été **supprimés** par R8.
4. **Types restés lisibles** : `android.*`, `java.*`, une partie de `tv.twitch.*` (3 545 classes), quelques androidx (`RecyclerView`, `SwitchCompat`, `ConstraintLayout`).
5. **Propagation** : une fois `khz` = `SettingsDestination` confirmé, les classes qui le référencent deviennent comparables.

Pièges :
- **Fusion de classes par R8** : une classe peut implémenter plusieurs interfaces sans rapport et porter un champ générique `a:Object`. Exemple : `wbn` implémente 9 interfaces, et sa méthode `n(khz)` est l'ancien `MainSettingsPresenter$navController$1`.
- **androidx est en partie obfusqué** : `FragmentActivity` = `Landroidx/fragment/app/s;`, `Fragment` = `…/n;`, mais les noms de méthodes publics sont gardés (`requireActivity()`). Le code du mod **ne doit pas caster un objet Twitch vers un type androidx obfusqué**. Il doit utiliser `android.app.Activity`, `Object` ou un stub portant le nouveau nom.
- **Registres** : beaucoup de méthodes ont `.locals` > 15. Un hook `invoke-static {p0}` doit alors devenir `invoke-static/range {p0 .. p0}`.

## 1. Socle

### Manifest — `AndroidManifest.xml.patch` (mécanique)

| Changement | 19.0.1 | 32.2.0 |
|---|---|---|
| `package` | `tv.twitch.android.app` → `tv.twitch.bttvandroid.app` | idem |
| autorités / permissions `tv.twitch.android.app.*` | 6 | **10** : `provider`, `fileprovider`, `androidx-startup`, `firebaseinitprovider`, `backgrounddetector`, 3× Sentry, 2× Amazon (`MapInfoProvider.…`, `CrossAppContextProvider.…`), plus la permission `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` |
| ajouts du mod | `REQUEST_INSTALL_PACKAGES`, `bttv.updater.UpdaterActivity`, FileProvider `…bttvandroid.app.provider`, `bttv.updater.UpdaterJobService` | idem |

Règle : remplacer toutes les occurrences de `tv.twitch.android.app.` dans `android:authorities` et dans les noms de permission, et le suffixe `.tv.twitch.android.app` des autorités Amazon. Les noms de classes (`tv.twitch.android.app.consumer.TwitchApplication`…) ne changent pas. À faire : vérifier que le smali ne code pas en dur une de ces autorités (`grep "tv.twitch.android.app.fileprovider"`).

### Init du mod — `TwitchApplication.smali.patch`

| | 19.0.1 | 32.2.0 | Confiance |
|---|---|---|---|
| classe | `tv.twitch.android.app.consumer.TwitchApplication` | **même nom** (`smali_classes2`) | high |
| hook | après `Hilt_TwitchApplication.onCreate()` | début de `onCreate()` (Hilt est fusionné dans la classe, `.locals 27`) | high |

Patch : `invoke-static/range {p0 .. p0}, Lbttv/Data;->setContext(Landroid/content/Context;)V` en tête de `onCreate()`.

### User-Agent — `ApplicationDelegate$Companion.smali.patch`

En 19.0.1, `beforeSuperOnCreate` appelle `UserAgentHolder.setUserAgent(ua, context.getPackageName(), "19.0.1", 1900016)`. Le patch force `packageName = "tv.twitch.android.app"`, pour que Twitch voie l'app officielle malgré le package renommé.

| | 19.0.1 | 32.2.0 | Confiance |
|---|---|---|---|
| site | `ApplicationDelegate$Companion.beforeSuperOnCreate` | **`Lrn60;-><init>(Landroid/app/Application;Lg9l;Ltv/twitch/android/util/DeviceUtil;)V`** (`smali_classes2/rn60.smali`) | high |
| indices | | construit `packageName + "/32.2.0/" + versionCode`, puis le même filtre ASCII (`codePointAt`, `0x1f..0x7f`, `'?'`) que `UserAgentHolder.toHumanReadableAscii` | |

Patch : après `invoke-virtual {p1}, Landroid/content/Context;->getPackageName()` / `move-result-object p1`, ajouter `const-string p1, "tv.twitch.android.app"`.

### Ressources

| Patch | 32.2.0 | Note |
|---|---|---|
| `res.values.public.xml` | à régénérer | les ID du mod doivent suivre les max de la 32.2.0 (`build-companion ids`) |
| `res.values.colors.xml` (`bttv_mega`, `bttv_sonic`) | ok | append |
| `res.values.ids.xml` | ok | format apktool 3 : `<id name="…" />` |
| `res.values.styles.xml` (fond du splash) | **à revoir** | le style splash utilise `?android:colorBackground` / `@color/black`, plus `twitch_purple` |
| `ui/res.mipmap-anydpi-v26.ic_launcher.xml` | `res/mipmap-anydpi/ic_launcher.xml` | dossier renommé |
| `ui/res.layout.settings_logout_footer.xml` | ok | `app_settings_version` toujours là |
| `settings-bottom/res.layout(-v22).chat_settings_bottom_sheet.xml` | `layout/` seulement | plus de `layout-v22` |

### Cookie consent, badges — à faire

| 19.0.1 | 32.2.0 | État |
|---|---|---|
| `tv.twitch.android.settings.cookieconsent.CookieConsentBottomSheetDialogPresenter` | ? | aucun candidat fiable (classe sans chaînes) : partir de sa ViewDelegate / de son layout |
| `tv.twitch.android.shared.badges.ChatBadgeProvider.getChatBadgeImageUrl(ILString;String)` | ? | à chercher par l'URL des badges |

## 2. Settings et menu du mod

### Réécriture côté Twitch

- L'écran principal des settings existe en **deux versions** :
  - `MainSettingsFragment` (V1), presenter `pio` : une liste de modèles, comme en 19.0.1 ;
  - `MainSettingsFragmentV2` : **Jetpack Compose** (`ComposeView`). Les lignes sont codées dans une fonction composable et leurs clics passent par la lambda `mio` → `rio.a(activity, khz)`.
- Le choix se fait dans `tv.twitch.android.settings.SettingsActivity` selon une expérience (champ `v:Lp9o`, `p9o.a()` ; chaîne `"loggedOutExperiment"`) : `true` → V1, sinon V2.
- **Plan** : forcer V1 dans `SettingsActivity`, puis réutiliser le mécanisme d'origine (entrée `SubMenuModel` + destination `BTTV` dans l'enum). Ajouter une ligne dans le Compose de V2 n'a pas d'équivalent direct en smali.
- Le patch Dagger `DaggerTwitchApplication_HiltComponents_SingletonC$ActivityCImpl` (injection des dépendances du fragment BTTV) **n'a plus d'équivalent direct** : Hilt a été fusionné et renommé. **Plan** : le mod récupère `activity`, `MenuAdapterBinder` et `SettingsTracker` sur l'instance `pio` (champs `mm2.f`, `mm2.g`, `mm2.h`) au moment où la destination `BTTV` est demandée.

### Classes

| 19.0.1 | 32.2.0 | Confiance | Indice |
|---|---|---|---|
| `tv.twitch.android.models.settings.SettingsDestination` (enum) | `khz` | high | noms d'enum |
| `tv.twitch.android.settings.main.MainSettingsPresenter` | `pio` | high | étend `mm2`, ajoute des `zf20(…, khz.X, …)` |
| `tv.twitch.android.shared.settings.BaseSettingsPresenter` | `mm2` | high | abstraite, ctor `(s, eic, lno)`, `ArrayList` des modèles, `u2():ciz` |
| `tv.twitch.android.shared.ui.menus.subscription.SubMenuModel` | `zf20` | high | ctor `(String, String, khz, int)` |
| `tv.twitch.android.shared.settings.SettingsNavigationController` | `ciz` | high | interface `n(khz)`, rendue par `mm2.u2()` |
| `MainSettingsPresenter$navController$1` | **`wbn.n(khz)`** (classe fusionnée, `a` = `pio`) pour V1 ; `rio.a(s, khz)` pour V2 | high | même suite de `if-ne p1, khz.X` |
| `tv.twitch.android.shared.ui.menus.core.MenuAdapterBinder` | `eic` | medium | 2ᵉ param de `mm2` |
| `tv.twitch.android.shared.settings.SettingsTracker` | `lno` | medium | 3ᵉ param de `mm2` |
| `tv.twitch.android.shared.ui.menus.SettingsPreferencesController$SettingsPreference` (enum) | `diz` | high | noms d'enum |
| `tv.twitch.android.shared.settings.BaseSettingsFragment` | même nom | high | gardé |
| `androidx.fragment.app.FragmentActivity` | `androidx.fragment.app.s` | high | |
| `androidx.fragment.app.Fragment` | `androidx.fragment.app.n` | high | |

Implémenté (patches `patches/settings/`), plus simple que le plan initial :
1. `SettingsActivity.onCreate` : `p9o.a()` forcé à `true` → toujours `MainSettingsFragment` (V1).
2. `pio.x2()` : une entrée `zf20("BTTV", "Emotes, highlights, chat", null, 0x14)` juste après « Account », enregistrée par `bttv.settings.SettingsMenu.setEntry`.
3. `lm2.E(zf20)` (listener des clics de sous-menu de `mm2`, classe fusionnée, cas `a == 0`) : `SettingsMenu.onSubMenuClicked(mm2.f, model)` d'abord ; `true` → l'activité BTTV est ouverte.
4. **Pas** de nouvelle valeur dans l'enum `khz` (chirurgie de `<clinit>`/`$VALUES`/`EnumEntries` évitée) ni de patch de `wbn.n` : `lm2.E` ignore déjà les entrées sans destination.
5. L'écran BTTV est une **activité framework** du mod (`bttv.settings.SettingsActivity`, construite depuis l'enum `Settings`), plus un fragment Twitch : rien à remapper quand Twitch change. `Settings`/`UserPreferences` utilisent maintenant l'enum du mod `bttv.settings.Destination` au lieu de `SettingsDestination` (sinon l'init de `Settings` plantait faute de classe).

### Bottom sheet des settings du chat — `ChatSettingsViewDelegate` (à faire)

Le layout `chat_settings_bottom_sheet` est utilisé par `smali_classes5/eo6.smali` (candidat ViewDelegate, à vérifier).

## 3. Emotes dans le chat

### Chemin 32.2.0

- Les messages du chat (IRC, historique, ses propres messages) passent tous par le constructeur de `u46` (`ChatMessageInfo`) : le patch y appelle `bttv.Tokenizer.retokenizeChatMessageInfo(this)` à la fin, au lieu d'accrocher la factory de rendu (`ChatMessageFactory`, plus identifiable). Les champs `e` (tokens) et `g` (messageType) perdent `final`.
- Le rendu d'un token emote demande son URL à `uz0.a(Context, id, sz0, Float)` (`AnimatedEmotesUrlUtil.generateEmoteUrl`) → patché pour renvoyer `tz0(url BTTV, setting)` si l'id commence par `BTTV-`. `EmoteUrlUtil.c(Context, id)` (URL v1) aussi.
- L'ID de la chaîne vient de `ht6.t2(ChannelInfo, String, StreamType)` = `ChatViewPresenter.setChannel` (seule méthode de l'app avec cette signature). `ChannelInfo.getTuid()` (gardé) → `Tuid.toString()` = id numérique.

### Classes

| 19.0.1 | 32.2.0 | Confiance | Indice |
|---|---|---|---|
| `tv.twitch.chat.library.model.ChatMessageInfo` | `u46` | high | toString ; champs `e`=tokens, `g`=messageType |
| `tv.twitch.chat.library.model.MessageToken` | `dpp` | high | super de `bpp`/`yop` |
| `…MessageToken$TextToken` | `bpp` | high | toString `TextToken(text=`, `b()`=text, `a()`=flags |
| `…MessageToken$EmoteToken` | `yop` | high | toString `EmoteToken(text=`, `b()`=text, `a()`=id |
| `tv.twitch.chat.library.model.AutoModFlags` | `mw1` | high | toString ; ctor `(IIII)` |
| `tv.twitch.android.shared.emotes.utils.AnimatedEmotesUrlUtil` | `uz0` | high | chaîne `https://static-cdn.jtvnw.net/emoticons/v2/` |
| `…AnimatedEmotesUrlUtil$EmoteUrlAnimationSetting` | `sz0` | high | enum `DEFAULT`, `STATIC` |
| `…AnimatedEmotesUrlUtil$EmoteUrlDetails` | `tz0` | high | `(String url, sz0)` |
| `tv.twitch.android.shared.chat.ChatViewPresenter` | `ht6` | high | `setChannel` = `t2(ChannelInfo, String, StreamType)` |
| `tv.twitch.android.util.EmoteUrlUtil` | même nom | high | gardé |
| `tv.twitch.android.models.channel.ChannelInfo`, `…models.Tuid`, `…models.streams.StreamModel` | mêmes noms | high | gardés (ids : `Tuid` au lieu de `int`) |
| `tv.twitch.android.models.emotes.EmoteModelType` | `vof` | high | enum |
| `tv.twitch.android.models.emotes.EmoteModelAssetType` | `tof` | high | enum |
| `tv.twitch.android.shared.emotes.emotepicker.models.EmoteImageDescriptor` | `mof` | high | enum |
| `tv.twitch.android.shared.emotes.emotepicker.models.EmotePickerSection` | `jqf` | high | enum |
| `tv.twitch.android.shared.emotes.models.EmoteMessageInput` | `pof` | high | toString |
| `tv.twitch.android.shared.emotes.emotepicker.EmotePickerTrackingMetadata` | `pqf` | high | toString |
| `tv.twitch.android.models.chomments.ChommentModel` | `u27` | high | toString |
| layout `chat_message_item` | utilisé par `rop` | high | ID de ressource |
| layout `chat_view_delegate` | utilisé par `jvb` | high | ID de ressource |
| layout `emote_picker` | utilisé par `gx` | high | ID de ressource |
| `tv.twitch.android.models.emotes.EmoteCardModel` | `a800` ? | low | forme seulement |

Pas encore porté : `GlideChatImageTarget` (emotes larges), `ChatMessageDelegate` (badges BTTV), `ChommentMessageFactory` (VOD), `EmoteApiImpl` (carte d'emote), `SubNoticeChatMessageFactory` (couvert par le hook `u46` a priori).

## 4. Librairies obfusquées dans l'hôte

OkHttp, RxJava (`io.reactivex.Single`…), Glide, appcompat, `androidx.core.util.Pair` n'existent plus sous leur nom dans 32.2.0. Le mod ne peut plus « emprunter » ces classes à Twitch :
- réseau : `bttv.Network` utilise `HttpURLConnection` (plus OkHttp) ;
- androidx/material/androidsvg : copies du mod embarquées dans son dex (`buildsource`, `rsync --ignore-existing`) ;
- Glide : **pas** copié (le Glide de Twitch occupe `com/bumptech/glide/*` sous des noms courts) → les features Glide du mod (webp/svg) restent à porter contre le Glide obfusqué.

## Cas réécrits sans équivalent direct (à arbitrer)

| Patch 19.0.1 | Situation 32.2.0 |
|---|---|
| Ligne « BTTV » dans les settings principaux | écran V2 en Compose → contournement : forcer V1 |
| Injection Dagger du fragment BTTV (`ActivityCImpl`) | Hilt fusionné → contournement : dépendances lues sur `pio` |
| Auto-claim : `CommunityPointsButtonViewDelegate` (layout `community_points_button_view`) | layout plus référencé par aucun code → bouton réécrit (Compose ?) : à investiguer |
| Parties en React Native (Shouts, Stories, profil de chaîne, discovery feed, recaps, vidéos) | non patchables en smali ; le chat n'en fait pas partie |

## Split chat (32.2.0)

- `AbstractTwitchRecyclerViewAdapter` = `r4` et `s4` (même corps ; chaîne `"Missing ViewHolderGenerator for resId: "`). `m(Landroidx/recyclerview/widget/i;I)V` = `onBindViewHolder`.
- `RecyclerView$ViewHolder` = `androidx/recyclerview/widget/i` (`itemView` = champ `a`), `AbstractTwitchRecyclerViewHolder` = `t4` (`u` = item, `u(orw)` = bind).
- `RecyclerAdapterItemLocator` = interface `prw` (`b(I)Lorw;` = `getItemAtPosition`), `RecyclerAdapterItem` = interface `orw`.
- Holder des messages du chat live : `r86` (sous-classe `m3d`) ← `t4`, layout `chat_message_item` (racine `chat_message_container`, TextView `chat_message_item`), config `rop` (`RegularMessageItemLayoutConfig`).

## Carte d'emote (32.2.0)

- `EmoteCardPresenter` = `tv/twitch/android/shared/chat/emotecard/b` ; `B2(emoteId, EmoteCardTrackingMetadata, ChatModeMetadata)` lance la requête GQL (`vkf` = EmoteApi, mappeur `ukf` cas 1 → `kx7`) ; la réponse arrive dans `qw8(0x1c, presenter, tracking, mode).invoke(EmoteCardModelResponse)`. `D2(xue)` construit l'en-tête (`elf`) avec la description.
- `EmoteCardModel` = `xue` (`A()` = emoteId, `B()` = emoteToken), `GenericEmoteCardModel` = `hlf` (emoteId, token, `tof` assetType, `onf` type), `ChannelEmoteCardModel` = `glf`.
- `EmoteCardModelResponse` = `mlf`, `Success` = `llf`, erreur = `klf`.
- `EmoteCardType` = `fwe` ; `GenericEmoteCardType` = `onf` : `knf` Global (`global_emote_desc`), `jnf` ChannelPoints, `nnf` Turbo, `llf` LimitedTime, `mnf` Prime. Singletons : champ statique `a`.
- `StringResource` : `tv/twitch/android/core/strings/e` (Companion), `c(String)` = depuis un texte, `d(int, Object[])` = depuis une ressource.
- Clic : span `t76` (`ClickableSpan`, cas 1 → `EmoteClickEvent` `y06`) posé par `u76.d` (contenu d'emote `gpp`, `a` = id, `b` = texte) ; `o450` → `OpenEmoteCard` `pp70` ; `xl70`/`kq5`/`n96` ouvrent `k6r` (EmoteCardDialog).
- MovementMethod du chat : `pdo` (GestureDetector + `LinkMovementMethod`) posé par `r86`.

## Chat anonyme (32.2.0)

- Plus de SDK natif (`tv.twitch.android.sdk.ChatController`) : client IRC sur WebSocket en Kotlin. `sp5` = client (champ `B` = utilisateur actif, `m(s8o)` = setActiveUser : quitte les salons, change les identifiants `pbm.h`, reconnecte), `pbm` = connexion (envoie `PASS oauth:<token>` ou `PASS listen`, puis `NICK`), `kbm` = UserCredentials(nickname, oauthToken), `fx5` = URL `wss://irc-ws.chat.twitch.tv`.
- `s8o` = LoggedInUser(userId `a`, displayName `b`, username `c`, oauthToken `d`) ; `igr.d()` = utilisateur anonyme (`"0"`, `justinfan<n>`, sans token), utilisé par le constructeur de `sp5`.
- Appelants de `sp5.m` : `xbo`, `no5` (connexion du compte).
- États de la zone de saisie : `kop` et `mnp` (`State(isVisible=, inputHint=, isMessageInputEnabled=…)`, `a` = isVisible, 1er paramètre du constructeur).

## Minuterie de sommeil (32.2.0)

- Contrôles du lecteur : `RxBottomPlayerControlOverlayViewDelegate` = `z840` (layout `bottom_player_overlay_controls`, racine `bottom_overlay_controls` 0x7f0b02d3, trouvée via `ti70.e(id, view)`), `BottomPlayerControlOverlayViewDelegate` = `r83` (constructeur Context + View, layout `bottom_player_control_overlay_widget`).
- Minuterie native de Twitch : `com.twitchrn.player.TwitchSleepTimerModule` + bundle web `sleep-timer-bottom-sheet` (partie React Native), sans lien avec ces contrôles.

## Réglages pendant le visionnage (32.2.0)

- « Options » du lecteur (engrenage `settings_button`, « Paramètres de stream ») : layout `stream_settings_fragment`, gonflé par la fabrique `fqo` (cas 7) puis passé à `c220`.
- Feuille « Paramètres du chat » : layout `chat_settings_bottom_sheet`, view delegate `eo6` (constructeur Context), créée par la fabrique `gx`. L'entrée n'est visible qu'avec le drapeau de debug `EnableDebugChatSettingsEntry` (`gy8.f`, `isChatSettingsEntryVisible`).
- `BaseViewDelegate` : `a` = Context, `b` = vue racine, `m(int)` = findViewById.
