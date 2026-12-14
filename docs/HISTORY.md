# Release history (archive)

Superseded notes kept for context. The binding rules are in `AGENTS.md`; the per-release documents are under `docs/RELEASE-*.md`.

## Android 1.5.0
Read docs/RELEASE-1.5.0.md. Following is rule-only; Jellyfin library browsing stays separate. Coming Up uses explicit Auto-add rules, never watchlist consent. Preserve source cache checks and original release metadata. Activity grid counts only dated individual Jellyfin observations. No Terminal rewrite or backend changes. Next distributable code76+.

## Android 1.5.1
Read docs/RELEASE-1.5.1.md. Tracking Activity is a month-scoped dated viewing diary; Continue Watching stays on Home. Preserve legacy preference keys, full history and passive tracking. Curated Discover requests/cache include provider/type/region; never present global shelves under a selected provider or claim public lists are service-filtered. Next release code77+.

## Android 1.5.2 — current override
Owner explicitly restored original 1.4.0 Tracking and Discover. Read docs/RELEASE-1.5.2.md. Do not reintroduce the 1.5 diary, heatmap hub or Discover redesign. Following, source badges and Auto-add Coming Up remain. Original signing/cloud configuration preserved; next distributable code78+.

## Android 1.5.3 — optional Glyph background
Read docs/RELEASE-1.5.3.md. Current remains the default background. Glyph is an opt-in vector background with one-shot route/confirmed-add signals; preserve reduced motion, modal/scroll/lifecycle pausing and persisted backup-compatible preference. IMDb is compact and white; Dolby marks share other format badge styling. No Series Center shortcut on Details; Auto-add stays. The 1.5.2 original-page override still applies. Next distributable code79+.

## Android 1.5.4 — approved cinematic refinements
Read docs/RELEASE-1.5.4.md. The owner approved shared outline Movies/Series selectors, edge-to-edge centered Home hero, larger centered Details with animated seasonal entries, and shared filled classification stamps. Tracking/Discover retain 1.4 content, flows and data behavior; only their type-selector and age-rating presentation call sites adopt shared visual controls. Page tabs retain underlines. Current/Glyph settings and all acquisition/cloud/passive-tracking guards remain. No BetterPosters integration or backend changes. Next distributable code80+.

## Android 1.5.5 — approved cinematic follow-up
Read docs/RELEASE-1.5.5.md. Larger rectangular hero fades to the actual background with clipped pager layers. CertificationBadge is transparent/off-white outline everywhere, unchanged compact size. Details genres precede a compact wrapping facts/IMDb line; Sources uses the same outline treatment as secondary actions. Quick source filters remain visible and adjacent; no duplicate card quality heading. Movie library status omits video-height/HDR subtitle, retaining Media Quality. Home/Details independently prefer neutral-language textless artwork and original-resolution images/logos, top-aligned with no steady zoom. Keep ordinary grid poster URLs and metadata provider preference; null language is only a textless hint and absent art retains a fallback. No BetterPosters, backend or watched-state changes. Next code81+.

## Android 1.5.6 — approved six-step refinement
Read docs/RELEASE-1.5.6.md. Home uses a taller portrait hero without app header controls or synopsis. Continue Watching prefers original-resolution English branded backdrops, a half-next-card rail, a cached local blurred information band and a short progress bar; Home/Details remain textless. Details artwork is 20% taller and extends under metadata, with action sizes preserved. Sources uses single-frame large quick filters, upper-right size, no Recommended text row, and a plus/check action only after acknowledgement. Jellyfin sort replaces the main library chooser; the chooser remains in filters. Watchlist totals are a compact text line. Preserve public-artwork identity checks, lazy/bounded work, reduced motion, current/Glyph, restored Tracking/Discover, passive tracking and all acquisition/cloud/account guards. Next code82+.

## Android 1.5.7 — compact Home and Continue Watching
Read docs/RELEASE-1.5.7.md. Home hero is approximately half the screen, retaining the textless/original artwork, smooth fade, logo/facts and reduced-motion behavior. Continue Watching uses original English branded show/movie backdrops; episode stills are never its Jellyfin fallback. Resolve a missing show identity from its explicit account-scoped parent only. Episode/time info sits below the artwork without a separate title; no lower blur. Short progress stays on the image and half-next-card geometry/long-press remain. All 1.5.5/1.5.6 source, Details, Library, Watchlist and acquisition/passive/cloud guards remain. Next code83+.

## Android 1.5.8 — Continue Watching Nothing panel
Read docs/RELEASE-1.5.8.md. Continue Watching alone uses a single outlined panel enclosing 16:9 art and a matte footer with decorative play mark and episode/time text. No blur or repeated title. Short red segmented progress, half-next-card geometry, parent-series English art, long-press and original Details navigation remain. Home hero stays half-screen. Next code84+.

## Android 1.5.8 replacement / code84
The owner superseded the Nothing panel with original 1.4 Continue Watching geometry, status badge and overlaid information. Use neutral/textless show or movie backdrop with a separate logo, never an episode still or English branded backdrop. Short progress remains. Same v1.5.8 release is replaced with code84 for in-place updates; next code85+. See current release notes.

## Android 1.5.9 — current Home override

Read docs/RELEASE-1.5.9.md. Home hero uses TMDb's mixed daily trending order, TRENDING TODAY without a visible counter, a longer transparent artwork fade and a smaller gap to Continue Watching. Continue Watching now uses the episode's own still for series (explicit parent backdrop only on image error), a compact clean typographic wordmark instead of unverified studio-branded logos, and bottom inline NEXT UP/IN PROGRESS plus episode/time. Short segmented progress remains; the owner's final correction removes its numeric percentage. Coming Up uses a wide date-led card, full width for one item and a next-card peek for multiple items; no air time is invented. Only explicit Auto-add rules supply Coming Up. Tracking/Discover, Details, data/backup/account guards and cached-only read-only behavior remain. No server update. Next code86+.

## Android 1.5.10 — current Home refinement

Read docs/RELEASE-1.5.10.md. Hero is 10% taller (55% of screen before bounded large-text allowance). TRENDING TODAY remains 11sp, now Doto, left-aligned with the shelves, inset from the status bar with no dot/chip. Continue Watching restores small real English/neutral title logos over episode stills; explicit account-scoped parent lookup may resolve logo identity only. Prefer horizontal logo variants, without claiming provider branding can be reliably detected. Text is a missing/error fallback. Bottom status and short percentage-free progress remain. Coming Up uses compact fixed-width timeline entries even for a single item, with day/date above, artwork/logo/episode copy over a soft shade, no separate lower band or bell. Rule-only data and all existing guards remain; no server update. Next code87+.

## Android 1.5.10 replacement / code87

Owner removed TRENDING TODAY from the Home hero. Keep its 55% height, daily feed and existing lower fade, Continue Watching logos and compact timeline. Replace the existing v1.5.10 release APK; next distributable code88+.

## Android 1.6.0 — AIOStreams and private trackers

Read `docs/RELEASE-1.6.0.md`. Find Sources has three additional provider families and must keep the cached-only contract.

AIOStreams is a **REST source, not an addon**. Settings stores the manifest link's `uuid`/`password` (encrypted) and `AioStreamsClient` calls `/api/v1/search` with Basic auth, `requiredFields=infoHash` and `format=false`. Never install the manifest as a Stremio addon, never trust its `cached` flag, and never put a private tracker key on a public instance.

Private trackers use one generic **UNIT3D** adapter (`/api/torrents/filter`, Bearer API key, `perPage=100`). Presets are Seedpool, MidnightScene and OnlyEncodes. Prefer `info_hash`/`magnet_link`; fetch `download_link` only when no hash exists. API keys stay encrypted, and the RSS key inside a download link must never appear in messages, identities or logs.

Provider execution is parallel (addons, Torznab, UNIT3D, AIOStreams), streams partial results, and uses bounded deadlines. Keep the 24-hour Torznab caps cache, the 5-minute session cache memo and the fresh `checkcached` confirmation on add. TRaSH ranking and TorrentLeech are intentionally out of this release. Auto-add still uses STAK Server sources. Next distributable code90+.

## Android 1.6.1 — private-tracker IMDb fix

Read `docs/RELEASE-1.6.1.md`. UNIT3D returns `imdb_id` as an integer while IMDb ids commonly have leading zeros (`tt0468569`); never compare the raw strings. Compare numeric values and send the numeric `imdbId` without padding. Add the `tt0468569` + `468569` regression when touching this path.

The tracker editor has both `Test connection` (`/api/user`) and `Test search` (`/api/torrents/filter`). The Find Sources counter reports cached vs found candidates, but `CachedSourceSnapshot.releases` must stay cached-only.

## Android 1.6.2 — automatic private-tracker metadata

Read `docs/RELEASE-1.6.2.md`. Hashless UNIT3D results are resolved automatically up to 100 releases or 20 seconds per search; do not restore the manual eight-at-a-time primary flow. Keep the 150 ms debounced cache check so one metadata group produces one `checkcached`, and keep the progressive-publication behavior (a fast result must publish before a slow one completes).

`CachedSourceSession.resolveFilter` restricts metadata work to the selected episode or season pack; keep it wired to `episodeMatches`/`seasonPackMatches`. UNIT3D torrent downloads accept valid bencoded data regardless of MIME, retry once on I/O/408/429/5xx, and stay at two concurrent downloads per tracker.

## Android 1.7.0 — built-in AIOStreams

Read `docs/RELEASE-1.7.0.md`. On the first source search without an AIOStreams config, `AioStreamsSetup` provisions a public configuration on Yeb's via `POST /api/v1/user` with exactly Comet (`includeP2P`), TorrentsDB (default providers) and MediaFusion (`useCachedResultsOnly=false`), a 5-second addon timeout, `resultLimits.global=200`, torrent-only stream types and **no TorBox service or key**. The 200 cap is required: without it the same config returned 1017 results in ~5.8 s; with it ~0.75 s. Do not remove the cap or add a debrid service without re-measuring.

The generated UUID/password are stored encrypted and marked `managed`; removal best-effort deletes the remote config. After success, the default Torrentio addon is disabled (not deleted) and remains the fallback. Provisioning failure, timeout or the one-hour retry cooldown enables Torrentio and adds a warning. Keep the TorBox key on the device: AIO results already carry info hashes and the local `checkcached` batch is the trust boundary. Private trackers stay native.

**1.7.0 is superseded by 1.8.0; do not restore the AIOStreams provisioner or the native UNIT3D client.**

---

## Changelog entries before 1.0 (1.8.0 - 1.23.3)

# 1.23.3 (code160) - HERO: OFFSCREEN MASZK, EGY SCRIM, KULON SZOVEG

App only.

- **A maszk javitva**: a kep es a scrim egy `CompositingStrategy.Offscreen` retegben van, tehat a `DstIn` csak ezt a reteg halvanyitja. Korabban a teljes vaszonra hatott, ezert a kep elesen vegzodott es alatta fekete sav maradt. Most a poszter tenyleg beleolvad a lap sajat hatterebe.
- **Egyetlen scrim**: kikerult az oldalakbol, a pager fole kerult, egy maszkolt retegben - igy lapvaltasnal nincs dupla sotetedes (ez volt a villanas).
- **Logó es facts kulon**: kikerultek a pagerbol, `AnimatedContent`-tel cserelodnek a megallapodott lapra (8 dp emelkedes + fade). Tehat nem csusznak a swipe-pal es nem villannak.
- A wordmark Coil-crossfade-je tovabbra is 0, a fenyaszma laponkent egyszer fut (a logo valtasa inditja).

# 1.23.2 (code159) - HERO EGYBEN OLVA D, LOGO VILLANAS NELKUL

App only.

- **Nincs tobb elvalasztas**: a korabbi 84 dp-es `#080808` hid (ami uj elt huzott a tintelt lapon) torolve. A poszter maszkja 60%-nal kezd halvanyulni es 100%-nal er 0-ba, tehat a hero alsó ~180 dp-je fokozatosan a lap sajat hatterebe olvad - nincs semmilyen tomor reteg, ami elvalasztana.
- **Logo villanas javitva**: a wordmark megjeleneset mar csak egyetlen tween vezeti (`animateFloatAsState` 0->1, 620 ms, 10 dp emelkedes). Kikerult a Coil sajat crossfade-je (`crossfade(0)`) es a blur, amik ugyanabban az idoben futottak, es a `settledPage` billenese miatt indult dupla reveal is (most a pager settled lapjahoz kotott, egyszeri).
- A fenyaszma tovabbra is egyszer suhan at a logon a megallapodas utan (1100 ms), reduced motion eseten semmi.

# 1.23.1 (code158) - HERO VARRA: NINCS CSIK, NINCS KIKANDIKALAS

App only.

- **Nincs csik**: a poszterkep maszkja mar 90%-nal 0-ba fut, es a hero aljan egy 84 dp-es hid viszi a szint a lap sajat alapjaba (`StakPage`, #080808). A logó/facts 92 dp-re kerult a hero aljatol, hogy a hid ne mossa el oket.
- **Nincs kikandikalas**: a pager `beyondViewportPageCount = 0`, a pager es minden oldal `clipToBounds()`-szal zar, tehat a szomszed poszter nem log be a jobb szelen.
- **Javitas**: a `HeroTakeoverStage` ket `joinToString`-jaban duplan kodolt `AÂ·` volt (az en korabbi PowerShell-korutem miatt) - vissza ` · `-ra, es a projektben nincs tobb ilyen.

# 1.23.0 (code157) - TAKEOVER HERО: MASZK, NAGYOBB LOGO, TICK-LETRA, KET SZINTU FACTS

App only.

- **Nincs tobb csik**: a poszterkepre `DstIn` maszk kerul (1 -> 0 alfa az also ~30%-ban), igy a kep magaba a lapba olvad; a szovegblokk eles marad.
- **Nagyobb logo**: 78% szelesseg, 72 dp magassag.
- **Lapjelzo (B)**: tick-letra - laponkent egy 2x5 dp tick, az aktualis feher es 9 dp magas; 8 dp szeles, 26 dp magas koppintofelulet lapugrassal; alatta `10 / 19`. Nyilak nincsenek.
- **Facts (C)**: ket szint - `2015 · CRIME`, majd `51M · 4 SEASONS [TV-MA]` (7 sp, muted, a pecset inline).
- **Uj mozgas**: lapvaltasnal a bejovo poszter 26 dp-t emelkedve, 1.02 scale-bol erkezik (curtain), a logo `projector focus`-szal jelenik meg (6 dp blur -> 0, 10 dp emelkedes, 620 ms) es utana egyszeri ferde fenyaszma suhan at rajta (1100 ms). Reduced motion: nincs blur/paszma/emelkedes.

# 1.22.9 (code156) - POSZTER-TAKEOVER HERO

App only.

- **Poszter-takeover**: a kiemelt cim textless artworkja kitolti a hero teljes szelesseget (felulrol vagva), a wordmark a kep also harmadan, alatta egy factsor (`2023 · SCI-FI · 49M [TV-MA]`), legalul az animAlt lapjelzo. Nincs keret, nincs doboz, nincs tiltas.
- A hero magassaga a kepernyo 58%-a (430-600 dp kozott), a poster `ContentScale.Crop`, `TopCenter`.
- Lapozasnal a kep 26 dp-t emelkedve + fade cserelodik (a pagerrel huzhato); a lapjelzo huzasra osszehuzodik, lap megallapodasnal 320 ms fenyfutas.
- Felso es also scrim a masthead es a wordmark olvashatosagahoz; a cimekkel nem rendelkezo poszter helyett Unbounded cim.
- Nincs IMDb/RT/MC pont a heron (a Details pontsora marad).
- Kapcsolo: Settings -> Appearance -> `Poster hero` (alapbol be); kikapcsolva a korabbi editorial hero. A ticket es cover-flow hero torolve.

# 1.22.8 (code155) - MOZI JEGY HERO

App only.

- **Ticket hero**: a kiemelt cim mozijegykent - bal felén a poszter a **logoval az also elen**, jobb felén a leszakithato szelveny a tenyekkel. A cover flow hero torolve.
- **Tobb fact**: a szelveny `YEAR` / `SEASONS` / `EPISODES` / `RUNTIME` / `STATUS` / `RATED` sorokat mutat, a hiányzó sor kimarad. Ehhez a `MediaItem` megkapta a `seasonCount` / `episodeCount` / `status` mezoket, a `heroMetadata` tolti oket a TMDb payloadbol.
- **Nincs cím a szelvenyen** (a logo a poszteren van), es **nincs IMDb/RT/MC pont** a heron.
- A jegy alatt egy sor mufaj, alatta az animált lapjelzo (`‹ • ▬ • › 05 / 20`, huzasra osszehuzodo pirula, 320 ms fenyfutas).
- Lapozasnal a jegy 18 dp-t emelkedve + fade cserelodik (a pagerrel egyutt huzhato); autoplay 9 s; reduced motion azonnali.
- Kapcsolo: Settings -> Appearance -> `Ticket hero` (alapbol be); kikapcsolva a korabbi editorial hero.

# 1.22.7 (code154) - COVER FLOW HERO ES ANIMALT LAPJELZO

App only.

- **Uj Home hero (E)**: 132x198 dp-os 2:3 kartyak 3D cover flow-ban. A lap oldalankent 72%-ot lep, a szomszedok `rotationY = -offset*34°`-kal fordulnak el (cameraDistance 18f), 0.14 scale es 0.5 alpha esessel; az aktiv kartya z-index 1. Minden transform `graphicsLayer`-ben olvasodik, tehat a hero nem recomponal.
- **Tukorzo feny a kartya alatt**: a poszter also savja tukrozve (34 dp, 18% alfa, felfele 0-ra halvanyulva `StakSurface`-be).
- **Logo es facts**: a wordmark (metahub/override) laponkent athalvanyul+emelkedik, alatta egy sor `2015 · CRIME · 51M [TV-MA]` a hairline pecsetttel.
- **AnimAlt lapjelzo**: az aktiv pirula kozvetlenul a pager offset-jebol szamol (`fraction`), huzasnal osszehuzodik es a kovetkezo oldal fele csuszik; a ket szelso pont vilagosodik; lap megallapodasakor egy 320 ms-os fenyfutas suhan at a pirulan. Minden `Canvas`-ban, draw-fazisban (nincs recomposition). A `‹ ›` nyilak 0.92-re kicsinyulnek nyomaskor.
- **Kapcsolo**: Settings -> Appearance -> `Cover flow hero` (alapbol be). Kikapcsolva a korabbi editorial hero jon vissza.
- Reduced motion: sik kartyak, nincs tukorzes/fenyfutas, azonnali lapvaltas.

# 1.22.6 (code153) - VISSZA A 1.22.3 DETAILS KINÉZETÉRE

App only.

- **Facts layout vissza**: a spec panel (GENRE / YEAR / STATUS / RATED) helyett újra a középre igazított blokk - műfajsor, `2022 · 3 seasons · Returning` + hairline pecsét, majd a pontok sora. A hairline rating pecsét marad.
- **Színes háttér vissza**: a `DetailBackdrop` újra a régi tint-mező (13% / 6% / 0%), a vignetta 45%.
- **Frost alapból ki**: a `FrostedSurface` megmarad a kódban és a Settings -> Appearance -> Frosted glass kapcsoló is, de az alapértelmezés `false`, tehát a sávok, a panel és a crew chipek újra tömör `#0C0D0F` felületek.
- Változatlan: a hero színes artworkja, a lapjelző, a hairline pecsét, a crew `·` javítás.

# 1.22.5 (code152) - SZINES HATTER ES FROSTED GLASS

App only.

- **Szines Details hatter**: a lap a cim sajat szinet hordozza. A `DetailBackdrop` a hero alatt radiális poolt es fuggoleges mezot fest (fent 46% -> 20% -> 9% -> 0%), alul lagyabb vignetta (34%), a pöttymezo marad. Igy a poszter es a lap kozott nincs tobb fekete vagas.
- **Frosted glass mindenhol a Detailsen**: a fejlec mar haze-elt, most a FIND/TRAILER/WATCHLIST sav, a library/Auto-add sav, a tenypanel es a crew chipek is blur-olt hatteret mintaznak (`FrostedSurface` / `FrostedBarSurface`), 14 dp blur + 52% ink (`StakGlassScrim`), 1 dp hairline, 12 dp radius.
- **Egy blur**: minden felulet ugyanazt a rogzitett hatterretget (`GlassSource`) mintazza, tehat a koltseg egy passz/frame, nem feluletenkent egy.
- **Fallback + kapcsolo**: ha nincs rogzitett hatter (Home), ha a `Frosted glass` kapcsolo ki van kapcsolva (Settings -> Appearance, uj, alapbol be), vagy ha nincs blur path, a mai tömör `#0C0D0F` sav marad.
- **Javitas**: a crew sor elvalasztoja duplan kodolt `AÂ·` volt (a kepernyon is `AÂ·` latszott); most ` · `. Erintett: `TitleExtras.kt`, `EpisodeRail.kt`.

# 1.22.4 (code151) - DETAILS SPEC PANEL ES HAIRLINE PECSET

App only.

- **Details facts panel**: a logo alatt a harom kozepre igazitott sor helyett egy spec panel - 72%-os felulet, 10% hairline, 12 dp radius. Benne: `GENRE` sor, ketoszlopos racs (`YEAR` / `RUNTIME` vagy `SEASONS`, majd `STATUS` / `RATED`), hairline, es a pontok balra igazitva. Igy vilagos poszter felett is olvashato, es van hierarchia.
- **Rating pecset vissza hairline-ra**: 1 dp, 45% feher keret, 3 dp radius, feher felirat; a hero es a Home facts kartya `scrim = true`-val kap halvany sotet alapot, a parental/Discover nem.
- A genres sor a panelbe kerult, a `title-facts-line` kulon sor megszunt; a rating slot `min 20 dp` magassaga marad, tehat nincs ugras, amikor a pontok megjonnek.
- A szemelyes TTF tovabbra is `assets/fonts/rating_personal.ttf`-bol jon (gitignore-olt).

# 1.22.3 (code150) - PECSET BETUJE A HELYI FONTBOL

App only.

- A `StakRatingBadge` betuje futasidoben jon: ha letezik `assets/fonts/rating_personal.ttf`, azt tolti (`Font(path, assets)`), kulonben a bundle-olt Unbounded Black marad. Igy egy friss clone ugyanugy fordul es renderel, mint eddig.
- A szemelyes TTF a repon kivul el: `.gitignore` kizarja (`app/src/main/assets/fonts/rating_personal.ttf`), tehat a GitHub-on nem jelenik meg, a gepeden viszont ott van, es minden build hasznalja.
- A lemez magassaga a betuhez igazodik: `lineHeight = 1.06 em`, 1.5 dp fuggoleges margo, hogy a pecset ne legyen ures feher sav.
- A licenc a tulajdonos felelossege; a repoban csak a betolto kod van.

# 1.22.2 (code149) - HERO ADATKARTYA, LAPJELZO, RATING STAMP

App only.

- **Hero facts (C)**: a bal oszlop egy halvany adatkartya lett - a poszter sajat tone-ja a kartya felso ele (3 dp), majd EV / GENRE / RUNTIME + rating, hairline-okkal. A szinopszis a kartya aljan, 4 sor. A regi arany vonalka megszunt.
- **Hero lapjelzo (C)**: a teljes szelessegu hairline + feher jelolo helyett `elozo - harom pont - kovetkezo` + `06 / 20` a hero aljan, kozepen. A felso jobb sarok szamlalo ide koltozott, a hero 16 dp-vel alacsonyabb. A nyilak 24 dp korben kattinthatok, reduced motion eseten azonnali.
- **Rating stamp**: egyetlen komponens (`StakRatingBadge`) mindenhol - feher lemez, fekete Unbounded Black felirat, 2 dp radius. Hasznalja a hero, a Details facts sor, a parental belepo es a parental sheet kor-doboza, valamint a Discover szuro chipek.
- A Details facts sorbol a kod kikerult a mono szovegbol: a sor `year · runtime` marad, mellette all a pecset.
- **Jogi ok**: a felajanlott `Motion Picture Ratings.ttf` copyrightja "All Rights Reserved", tehat nem kerulhet az APK-ba. A pecset tipografiaja a mar bundle-olt Unbounded (OFL) Black, tehat a megjelenes jogtiszta.

# 1.22.1 (code148) - POSZTER = FO KEP, LOGO MINDENHOL

App only, local.

- **POSTER ful javitva**: mar nem a kartya poszteret (`item.poster`) irja, hanem a **fo kepet** (`cinematicArtwork`) - vagyis a Details hero es a Home hero kepet. A kartya poszter valtozatlan marad.
- **BACKDROP ful**: a `background` mezot irja (Continue/Coming feluletek), nem a heart.
- **LOGO mindenhol**: egy kozos feloldo (`artworkLogo`) megy be a Details heroba, a Home hero metadata-ba, a Continue kartya fallbackjebe, a Coming up thumbba, a naptarba es a heroMetadata-ba, tehat a valasztott logo ott is marad, ahol a hatterben a metahub wordmark jon.
- **Logo valaszto**: `ContentScale.Fit` + 10/8 dp margo a csempen, igy a feher, atlatszo hatteru wordmark nem vagodik le es latszik valasztas elott.
- A `POSTER`/`BACKDROP` feluliras a kartyakra is atfut (`withArtworkOverrides`), es a heroMetadata is ezt alkalmazza.

# 1.22.0 (code147) - KEPVALASZTO ES TEXTLESS EVADPOSZTEREK

App only, local (nothing is written to Jellyfin).

- **Season rail tisztult**: a poszterekrol lekerult a `SEASON 1` / `SPECIALS` felirat es az alsó scrim, a piros kiválasztas-keret is megszunt. A poszter mar tiszta artwork; a nev es a `9 eps` a kep alatt olvashato, a nyitott evadot a blokk fejlece nevezi meg (`SEASON 1 · 9 EPS`).
- **Runtime kikerult** a season metabol (csak epizodszam maradt), es vele a `episodeRuntimeMinutes` mezo is.
- **Textless evad-poszterek**: a rail minden evadhoz a TMDb textless poszteret keresi (`/tv/{id}/season/{n}/images`), a legtobb szavazatu/legnagyobbat valasztja; het napig cache-elve, a "nincs textless" valasz is. Ha nincs, marad a feliratos, ha az sincs, a halvanyitott sorozat-poszter.
- **Kepvalaszto**: hosszu nyomas a hero artworkre, egy evad-poszterre vagy egy epizodkartyara -> `ARTWORK` lap. Fulek: `POSTER / BACKDROP / LOGO` (+ `SEASON n` / `Enn STILL`). Szuro: `ALL / EN / TEXTLESS`, 3 oszlopos racs, a jelenlegi kepen pipa, `RESET` a provider valasztasahoz.
- Barmely kepre valtva a hero, a kartyak (Home, Library, Search, Discover) es az evadok azonnal azt mutatjak; a valasztas a keszuleken marad (`artwork_overrides_v1`) es bekerul a felho-mentesbe.
- Tesztek: `SeasonMetaTest` az uj meta formatumra es a stabil artwork kulcsokra.

# 1.21.3 (code146) - SEASON RAIL, LENYILO EPIZODOK

App only.

- A SEASONS blokk **egy sorban** all: 96 dp-es 2:3 poszterek, alattuk a nev es egyetlen sor meta: `10 eps · 8h 20m`. Minden poszter aljan ott a sajat felirata (`SEASON 2`, `SPECIALS`), akkor is, ha a kep maga nem irja.
- Sajat evad-poszter nelkul a sorozat posztere all be **halvanyitva**, tehat latszik, hogy helyettesito.
- Koppintasra az evad **helyben nyilik le** a rail alatt: magassag-animacio + az epizodok 8 dp-t csuszva/fade-elnek be; masik evadra valtasnal a blokk helyben athalvanyul. Ugyanarra koppintva osszecsuk. A korabbi sheet megszunt.
- A meta sor **nem tor el**: rovid `eps`/`ep` alak, `maxLines=1`, `softWrap=false`.
- Az evad-pont (a TMDb `vote_average`, a ket szam kozul a masodik) kikerult a railbol.
- Runtime javitas: ha a show `episode_run_time` tombje ures (pl. Silo), a `last_episode_to_air.runtime` adja az atlagot, igy az osszido nem tunik el.
- Tesztek: `SeasonMetaTest` az uj formatumra (6 eset, a felirat es a hosszkorlat is).

# 1.21.2 (code145) - SEASON POSZTER RACS

App only.

- A SEASONS blokk **kétoszlopos poszter-rács**: minden évadnak a saját TMDb posztere (w342), alatta a név es a meta sor: `10 episodes · 8h 20m · 8.7`.
- Koppintasra a szezon **sheetben** nyilik (epizod-rail, skeleton a toltes alatt), az epizodra koppintva a meglevo epizod-lap jon.
- Ha egy evadnak nincs sajat posztere, a sorozat poszter + `S2` badge a fallback; a kivalasztott evad 2 dp accent keretet kap.
- A show `episode_run_time` atlagabol szamolt teljes hossz (a pontos osszeg a betoltott epizodokbol jon).
- Uj teszt: `SeasonMetaTest` (4 eset).

# 1.21.1 (code144) - 120 HZ KERES A KIJELZOTOL

App only.

- A `RefreshRatePolicy` mar nem 90 Hz-re optimalizal: a jelenlegi felbontas mellett a **legmagasabb** tamogatott frissitesi ratat valasztja (pl. 120), es a `preferredRefreshRate` + `preferredDisplayModeId` hintet allitja be.
- Uj kapcsolo: Settings -> Appearance -> **120 Hz display** (alapbol be). Kikapcsolva torli a kertest, es a rendszer dont.
- Indulaskor/eloterkor a StakLog `display` tagbe irja: mit kertunk es mit ad a panel (`requested 120.0 Hz, display now 120.0 Hz`), igy merheto.
- A teszt frissult: a legmagasabb rata nyer, a felbontast soha nem valtja.

# 1.21.0 (code143) - HERO PARALLAX ZOOM, UGRASTALAN FEJLEC

App only.

- **Hero animacio B**: a felső artwork a gorgetesre **közelít** (1 -> 1.32, a felső élhez horgonyozva), lejjebb csuszik es 0.55-re halvanyul, a logo felfele emelkedik es 70% korul eltunik. Minden ertek `graphicsLayer`-ben olvasodik, gorgetes kozben nincs recomposition.
- **Fejléc-ugras javitva**: a fejléc mar nem a layoutban ul a lista felett, hanem **overlay** a listát tartalmazo Box tetejen - megjeleneskor es eltuneskor sem tol el semmit.
- Reduced motion eseten minden azonnali allapot.

# 1.20.9 (code142) - PARENTAL SHEET, HERO SCROLL ANIMACIO

App only.

- **Parental guide a lapon kivul**: a Details oldalon mar csak egy csendes `PARENTAL GUIDE · 16+` sor van a statusz-bar alatt; a guide egy sheetben nyilik. Piros csak a Severe szinten van (Mild zold, Moderate borostyan), a szint szine a tickeken es a szon.
- **Hero scroll animacio**: a felső poszter es logo a gorgetesre osszecsuklik - az artwork 1 -> 0.90 skala, felfele csuszik es 0.32-ra halvanyul, a logo 1 -> 0.66 skala, 45%-nal eltunik, a fejleczben a cim crossfade-el be. Minden ertek `graphicsLayer`-ben olvasodik, tehat gorgetes kozben nincs recomposition; reduced motion eseten azonnali allapot.
- A parental szekcio kikerult a TitleExtras-bol (nincs tobb gyurusor a lap aljan).

# 1.20.8 (code141) - PARENTAL GYUROK EGY SORBAN, VISSZAFOGOTT ACCENT

App only.

- **Parental guide**: kartyak helyett egy sorban negy gyuru (24-tickes `StakRing`), alatta a kategoria es a szint. Koppintasra az adott gyuru alatt nyilik a magyarazat.
- **Kevesebb piros**: a szint szovege semleges (faint), es csak a **Severe** kategoria gyuruje kap accentet; a tobbi gyuru feher.
- Nincs kor-chip es nincs forras-felirat a szekcio fejleceben.

# 1.20.7 (code140) - KOMPAKT PARENTAL GYUROK, AWARDS KI, FEHER LETTERBOXD METSZETEK

App only.

- **Awards kivéve** a Details oldalról (a blokk, a glyph-ek és a parser is).
- **Parental guide**: 2x2 rács, kategóriánként a watched-state 24-tickes `StakRing` gyűrűjével (Severe = accent), mellette kategória + szint; koppintásra a magyarázat a cellában. Nincs kor-chip, nincs forrás-felirat.
- **Letterboxd mark**: a két metszet fehér (nem átlátszó), 36x16 dp — a többi mark magasságában, kicsit kisebb.
- **MDBList cache v3**: a régi cache-ek egyszer újratöltődnek, így a sorozatok Letterboxd pontja is megjelenik (Chernobyl 4.6, Shogun 4.5, Cosmos 4.4).
- A státusz-tesztek külön `TitleStatusTest`-be kerültek.

# 1.20.6 (code139) - AWARDS BLOKK, PARENTAL KARTYAK, STATUS A FACTS SORBAN

App only.

- **Awards blokk**: szervezetenkent egy sor (feher vonalas glyph + nev + darabszam/ev), alatta a hivatalos mondat 2 sorban, koppintasra teljes. Az MDBList mondatat a `data/Awards.kt` olvassa (Oscars, Emmys, Golden Globes, BAFTA, SAG, Critics Choice, Cannes, Venice, Berlin, Sundance, Tony, Grammy).
- **Parental guide 2x2 kartya**, alapbol nyitva: kategoria, szint, 3 px-es intenzitas-sav; a kartya koppintasra nyitja a magyarazatot. Csak a Severe piros.
- **A DETAILS blokk kikerult** a Details oldalrol; a sorozat statusza a facts sorba kerult (TMDb `status` + `type`): Returning / Ended / Limited / Canceled / In production / Planned. Filmeknel a `Released` nem jelenik meg.
- **Letterboxd mark javitva**: a harom kor metszete kivagva (atlatszo), 40x18 dp, ahogy a hivatalos logo.
- Uj tesztek: awards parser + status cimkek (7 teszt).
- 800+ teszt zold.

# 1.20.5 (code138) - LETTERBOXD, AWARDS, PARENTAL GUIDE

App only.

- **Letterboxd pont** a Details rating sorban: a hivatalos harom-pötty mark (brand szinek a `Color.kt`-ban) + a pont, a Metacritic utan.
- **Awards** a DETAILS blokk utolso sora (max ket sor).
- **Parental guide**: uj szekcio a DETAILS utan, alapbol osszecsukva; kategoriankent ot pontos erosseg-skala es egy soros indoklas, csak a Severe kap pirosat. Forras: Common Sense Media (MDBList).
- **Az IMDb pont elsodlegesen MDBListrol jon** (szavazatszammal); a napi IMDb adatbazis fallback, es tovabbra is az egyetlen forras az epizod-gridhez.
- Az MDBList keres most `append_to_response=parental`-t is ker; a cache **v2** lett, ezert a regi (7 napos) cache-ek egyszer ujratoltodnek.
- Uj kapcsolo: Metadata & ratings -> **Letterboxd**.
- Uj MDBList decode tesztek (parental, Letterboxd, awards).

# 1.20.4 (code137) - ZILEAN ELTÁVOLÍTVA

App + szerver.

- **A Zilean kikerült az appból.** A beépített forrás, a `/dmm/filtered` provider, a Settings -> Search sources kártya, a `zilean_source_v1` kulcs és a hozzá tartozó tesztek törölve. A Find Sources továbbra is Torrentio + Comet + Torznab indexerek között keres, a Comet viszi a DMM hashtlistákat, tehát nem maradt lyuk.
- **A szerverről is lekerült.** A `~/stak-server/torznab.json`-ból törölve (maradt az aiostreams és a Comet), a `zilean` + `zilean-postgres` konténer, a három volume (`data`, `hashlists`, `pg`) és az `ipromknight/zilean` image törölve: **~4 GB lemez és ~70 MB RAM** szabadult fel. A szerver újraindítva, `/health` ok.
- **Miért:** a TorrentLeech feedje nem ad infohasht, a Zilean pedig csak a `.torrent` letöltés után tudja ellenőrizni a cache-t; a DMM utat a Comet saját ingestje fedi.
- **807 teszt zöld**, APK **3,98 MB**.

# 1.20.3 (code136) - CÉLZOTT KÖNYVTÁR-FRISSÍTÉS, GYORSABB MEGJELENÉS

App only. 776 unit tests green.

- **A hozzáadás után csak a szükséges mappa frissül.** Az app megjegyzi, hogy a film vagy a sorozat mappájába került-e a torrent, és `POST /Library/Media/Updated`-del csak azt a mappát frissíti a teljes `/Library/Refresh` helyett. A teljes frissítés marad a tartalék, ha a célzott hívás nem megy.
- **Gyorsabb poll**: az első 5 másodpercben 500 ms, utána 1,5 s — a plugin néhány másodperc alatt válaszol.
- **Eredmény**: cache-elt hozzáadásnál a megjelenés **5–15 s helyett kb. 3–6 s**, és az első lejátszás nem akad meg a StrmFix előmelegítés miatt.
- Szerver oldal (nem az APK-ban): a `torznab.json` most a Comet + Zilean indexert is tartalmazza az Auto-addhoz; a Jellyfin Open Subtitles plugin (25.0.0.0) telepítve, a két könyvtár `eng` + `hun` felirattal.
- **776 teszt zöld**, APK **3,77 MB**.

# 1.20.2 (code135) - CSAK VALÓDI 1080p/4K, VARIÁNS-ÖSSZEVONÁS, FORRÁS BADGE-EK

App only. 776 unit tests green.

- **Csak 1080p és 4K.** A 720p/480p, az ismeretlen felbontás, az `upscaled`/`trash` jelző, az „AI Upscaled" nevű és a `2160p BRRip` találat nem jelenik meg. A `2160p BDRip` marad, mert az UHD-lemez átkódolása, nem nagyítás.
- **Egy release = egy sor.** Az azonos nevű, azonos méretű (0,1 GB-on belül) torrent-változatok összevonódnak: a cache-elt nyer, majd a több forrásból jövő, majd a PROPER/REPACK. A sor megmutatja, hány változat volt (`4 torrents`), és 2+ forrásnál a `SOURCES` sor a neveket is (`COMET · ZILEAN · TORRENTIO`). A fejléc számlálója így valós lesz a korábbi duplikált 460 helyett.
- **Rangsor:** HDR-létra (DV > HDR10+ > HDR10/HLG), a TRaSH LQ group egy forrás-szintet lecsúszik, a 0 seederes uncached kicsit hátrébb kerül, a 2160p epizód küszöbe 2,0 GB.
- **A Comet season keresése működik**: `season=1` a Breaking Badre 265 tétel, ebből 148 pack — a régi „üres feed" jegyzet elavult.
- **776 teszt zöld**, APK **3,77 MB**.

# 1.20.1 (code134) - COMET BEÉPÍTVE, 500-AS OLDALPLAFON

App only. 768 unit tests green.

- **A Comet beépített forrás lett** a Zilean mellé (Settings -> Search sources → Comet kártya, alap `http://192.168.0.5:8000/torznab/api`, szerkeszthető, kikapcsolva). A keresésbe `comet-builtin` Torznab indexerként kerül be, tehát ugyanazt az utat és infohash-összevonást használja, nem második implementációt.
- **Szélesebb oldalak:** az indexer-plafon 200 → **500** tétel. A Comet eddig is a teljes feedjét adta (293 Oppenheimerre), a Zilean viszont 500-ig tud adni, ha a szerveren a `MaxFilteredResults` is 500.
- **A Sources összegzés** most `Torrentio + Comet + Zilean + n indexer` alakban olvas, és a készenlét-ellenőrzés mindhármat számolja.
- **768 teszt zöld**, APK **3,77 MB**.

# 1.20.0 (code133) - ZILEAN, TRaSH RANGSOR, CACHED / ALL

App only. 768 unit tests green (a próba külön fut).

- **A Zilean beépített forrás lett.** Settings -> Search sources alatt saját kártyája van (cím szerkeszthető, alapból `http://192.168.0.5:8181`, kikapcsolva). A Find Sources a Torrentióval és a Torznab indexerekkel párhuzamosan kérdezi, és infohash szerint vonja össze: a sorok mellé bekerül, hány forrás hozta ugyanazt.
- **Epizód és évadpack nem keveredik.** A provider a strukturált `/dmm/filtered` végpontot használja: a `seasons`/`episodes` tömbök döntenek, a pack soha nem lesz epizód. Ha az IMDb-id nem ad találatot, `t=search&q=` a tartalék — így a régi sorozat-ID-ra mutató metaadat sem hoz üres listát.
- **A rangsor most a TRaSH-t ismeri.** 12 hivatalos tier JSON + az LQ lista generált, statikus táblába került (`TrustedGroups.kt`, 2026-11-30). Sorrend: felbontás -> forrás (remux > Blu-ray > WEB-DL > WEBRip) -> group-tier -> méret-józanész -> HDR/hang -> források száma -> cache -> valódi seeder. Az FGT/GHD/BTM/YIFY/GalaxyRG az LQ listáról hátrébb kerül, de nem tűnik el.
- **Hamis 4K nem nyer.** A 2160p BRRip/BDRip és a Zilean `upscaled` jelzője 1080p-kosárba esik, a 4 GB-os „2160p" pedig a méret-józanész miatt csúszik lejjebb.
- **CACHED / ALL.** A Source filters alatt új `Show uncached` kapcsoló: a nem cache-elt sorok is látszanak, hozzáadásuk külön megerősítést kér (TorBox letöltés, 2 nap előrelépés nélkül törlés). Az Auto-add változatlanul csak cache-eltet venne fel.
- **768 teszt zöld**, APK **3,77 MB**.

# 1.19.11 (code132) - HOME WALL

App only. 739 unit tests green.

- **The home is a poster wall.** No hero, no shelves, no autoplay: three columns, 3 dp gaps, 135 x 202 dp tiles, and the library itself is the screen. A continue insert opens the wall (16:9, progress ring and a 2 dp accent line), the Coming band sits after the third row, and a closing row reads `24 CÍM · KÖNYVTÁR` with `ÖSSZES`.
- **Long press expands a tile in place.** The tile grows to two columns (16:9) with two real actions (`MEGNYITÁS` / `BEZÁRÁS`), everything else dims to 35%, a light haptic tick confirms it, and scrolling or back closes it. Reduced motion makes it instant.
- **Ordering is deterministic and curated:** titles added in the last 14 days, then unwatched by last played, then watched by last played; identical timestamps keep a stable order. No shuffle.
- **Nothing is invented.** The caption is the year plus one fact (`2026 · 4K`, series: `2024 · S03`), the corner stamp shows a resolution only when the item really has one, and a title without artwork gets a placeholder tile instead of a grey box. Empty library: one concrete "FORRÁS KERESÉSE" tile, not an empty grid.
- **Switchable.** Settings -> Appearance -> `Home style` (`Wall` / `Classic`), stored in `home_style_v1`; Classic is the previous six-block home, untouched. The projector hero applies to the wall's continue insert and to the classic hero.
- **739 tests green**, APK **3.76 MB**.

# 1.19.10 (code131) - PROJEKTOR hero

App only. 724 unit tests green.

- **The home artwork is now a halftone print.** The hero renders the textless artwork as a dot field on a hexagonal 2.2 dp grid: dot size follows luminance between a clamped black and white point, and the colour is the artwork's own, desaturated to a whisper (`SATURATION = 0.12`) so it reads as a monochrome print with a faint temperature instead of a coloured LED wall.
- **It assembles, then lives.** A page's dots gather out of a horizontal light slit when the artwork is ready (620 ms), and the photograph underneath dissolves into them. Afterwards the field breathes by 0.4% over 12 s with a half-dp gate weave and a faint static grain - the film-print texture, never a flicker. Everything is drawn in the draw phase, so the hero does not recompose while it moves.
- **The title stays sacred.** Inside the title safe zone the dots dim to 22% of their brightness (and are bucketed separately), which opens the field under the logo instead of laying a grey gradient over it. Reduced motion draws a static field and skips the assemble.
- **Switchable.** Settings -> Appearance -> `Projector hero`. Off returns the plain photograph immediately; the choice is stored in `projector_hero_v1` so it survives updates and backups.
- **724 tests green**, APK **3.74 MB**.

# 1.19.9 (code130) - structural refactor, no visual change

App only. 716 unit tests green (42 files touched, +74 tests since 1.19.8).

- **`data/` is grouped by responsibility.** 103 flat files became `net`, `settings`, `cloud`, `catalog`, `library`, `acquisition`, `tracking`, `rules` and `db`; the root keeps only shared models, `AppServices`, `StakLog`, `DatabaseProvider` and `SampleData`. Behaviour is unchanged.
- **Screen decisions moved out of composables.** Sources, Find Sources, Auto-add, Title, Settings, Library and Home keep only layout plus the coroutine that runs a blocking write; their copy and state rules live in `*State.kt` files with plain JVM tests (season/episode defaults, source fingerprint and refresh window, request filtering, shelf and continuous-rail states, watched percent, connection row copy, sync state).
- **Two seams in front of `SettingsStore`**: `AcquisitionSettings` (TorBox key + the single add gate `canAddSource`) and `LibrarySettings` (Jellyfin connection). Feature rules are now testable with a fake.
- **Housekeeping.** `AGENTS.md` was split: the superseded 1.5.0 - 1.7.0 notes moved to `docs/HISTORY.md`, and the version now comes only from `app/build.gradle.kts` (`verify.ps1` warns on drift). The 79 non-compiling instrumentation sources moved to `tools/androidTest-archive/` with a README; nothing builds them, but they no longer flood the IDE with errors. Palette tokens replace raw colours where the values matched exactly, and `PaletteBudgetTest` ratchets the remaining 118.
- **No behaviour, copy or layout change intended.** 716 tests green, APK **3.73 MB**.

# 1.19.8 (code129) - Torrentio switch, Comet (DMM) indexer

App only. 642 unit tests green. Supersedes the carousel 1.19.6/1.19.7 previews; the hero is the restored full-bleed version.

- **Torrentio can be switched off.** Settings -> Search sources shows the built-in Torrentio with a real switch instead of "always enabled". The choice is stored with the addon entry, so it survives restarts and updates; the Sources card in Settings reads `Torrentio off + n indexers` and its status dot turns green when any Torznab indexer is on. A search with everything off still refuses with the existing "enable a source" message rather than searching nothing.
- **Why.** The DMM catalogue is reachable through a self-hosted Comet instance (`http://192.168.0.5:8000/torznab/api`) added as a plain Torznab indexer; switching Torrentio off is how you tell the two apart while testing.
- **No behaviour change with Torrentio on.** The cached-only contract, the fresh `checkcached` confirmation, partial-result streaming and the 24-hour caps cache are untouched.
- **642 tests green**, APK **3.73 MB**.

# 1.19.7 (code120) - hero masthead and ambient background

App only. 642 unit tests green.

- **Something above the hero.** Home opens with a 42 dp masthead: the STAK wordmark on the left, Search and Settings on the right, under the status bar. It scrolls with the content rather than staying pinned. The hero moved from 47% to 43% of the screen so Up Next and Coming Up keep their place.
- **The background is the artwork's colour, not the artwork.** The poster bleed is gone; a radial glow plus a vertical fade in the poster's dominant colour sits behind the cards and crossfades per page (one colour, no image, cheaper than before).
- **No more cut edge.** The hero's bottom fades into the page background through the ambient gradient, and the card sits a little higher inside its block, so neither the side cards' rounded corners nor the block itself end on a hard line.
- **Card details.** The certification stamp moved to the card's top-right corner, so the facts line shows the full year, runtime and genre; the card gained a soft shadow, a 14 dp radius and a slight artwork parallax while swiping.
- **642 tests green**, APK **3.72 MB**.

# 1.19.6 (code119) - hero carousel, second pass

App only. 642 unit tests green.

- **The neighbours were off screen.** A full-width pager step put the rotated cards ~7 dp past the screen edge, so the hero read as one floating card on grey. The step is now 82% of the card: the neighbours tuck under the active card, keep the same visual height (the rotation hinges on their inner edge) and lose the oversized, slab-like tops and bottoms.
- **The card was squeezed.** `Modifier.size` clamps to the narrower pager page; the card now uses `requiredSize`, so it is 2:3 and 62% of the screen wide again.
- **The hero is a stage.** Height 55% -> 47%, the selected title bleeds behind the cards at 38% with a scrim, the logo box is 56 dp, the facts 10 sp and OPEN 9 sp; the dots sit closer.
- **Verified on the emulator** through a debug-only harness (`HeroPreviewActivity`, not part of this APK) at every step: geometry, overlap, z-order and the arc.
- **642 tests green**, APK **3.72 MB**.

# 1.19.5 (code118) - Home hero is a 3D card carousel

App only. 642 unit tests green.

- **The hero is now a cylinder of cards.** Poster cards (2:3) sit on a 3D arc: the active card is flat and carries the logo, facts and OPEN, the neighbours turn away (+-52 degrees) and dim, the second neighbours are edge slivers. Tapping a side card centres it; tapping the active one opens the title.
- **Smooth on 90 Hz.** Every transform is computed from the pager offset inside `graphicsLayer`, so a swipe only updates three layer matrices - the hero does not recompose per frame. No blur, no shadow layer; a soft floor gradient and a hairline rim give the depth.
- **Reduced motion** flattens the cards (no rotation, no scale) and turns autoplay off; the dots, the 8.5 second autoplay and the infinite wrap still work.
- **642 tests green**, APK **3.72 MB**.

# 1.19.4 (code117) - people, properly

App only. 642 unit tests green.

- **People are a tab, not an interruption.** Discover and Search now show `TITLES n` and `PEOPLE n` above the results; the PEOPLE tab exists only when TMDb returned a name that really matches the query (every token in the name, diacritics ignored, one typo allowed for a single token of four or more letters), sorted by popularity, twelve at most. Typing returns to TITLES, so a title search is never pushed down by strangers.
- **The person page shows what the person is known for.** A 300 dp hero (portrait crop, scrim, Doto name, one facts line, monogram fallback), then a six-poster KNOWN FOR rail, role tabs with counts (ACTING / DIRECTING / WRITING / PRODUCING) and the filmography sorted by score with a POPULAR / NEWEST toggle. One row per title, roles merged ("Director - Writer"), 24 rows then SHOW MORE.
- **Noise removed.** Self appearances (Self / Himself / Archive / talk shows) never count as acting and sit behind a collapsed APPEARANCES row; thanks, novel and songs credits are dropped; a one-scene cameo of someone who is not an actor is treated as an appearance; the only row indicator is an accent dot for titles already in the library.
- **642 tests green**, APK **3.72 MB**.

# 1.19.3 (code116) - person pages, Zurg cleanup

App only. 640 unit tests green.

- **Person pages.** Discover's search shows a PEOPLE block above the title results (2+ characters, 320 ms debounce, up to eight rows, cleared for shorter queries). A row opens a person page: portrait, Doto name, one facts line (department, birth/death years, country, film and series counts), ALL / FILMS / SERIES segments, then the filmography year by year with "year - role" and an IN LIBRARY dot. Cast keeps the character ("as X"); crew keeps directing/writing work only, duplicates collapse per title and rows sort newest first. TMDb `w185`/`w342` portraits; the shared metadata cache answers repeats.
- **Zurg leaves the app.** The Library overflow entry, the Media Center/Zurg browser screen, its view model, the Settings card and the `Dest.MediaCenter` destination are gone (the Zurg container was deleted on the server). The add flow's delivery record (`DeliveryTracking`) stays, because it is what the add path writes.
- **Startup chain restored.** MainActivity was rebuilt from the last source snapshot after a tooling accident: splash hold until the first real frame (recreated activities skip it, 160 ms fade), fullscreen system-bar/cutout handling re-applied on resume and focus, both restore intents (`stak_cloud_restored`, `stak_data_restored`), the metadata cache directories, adaptive Coil memory (12% at <=256 MB, 22% above) and debug-only StrictMode/JankStats.
- **640 tests green**, APK **3.72 MB**.

# 1.19.2 (code115) - instant STAK library after an add

App + STAK Server 1.3.2. Verified on the owner's Jellyfin 12.4.

- **One shared sync chain.** `TorviaLibrary` runs a single background chain - tag, `POST /PhoenicxTorBox/Sync`, wait for the plugin's `finishedUtc`, `Library/Refresh`, Library list reload - and both the Find Sources add and the header button use it. The add no longer waits for Jellyfin: the entry is written while you are still on the title screen, and the Library screen reloads itself when the chain finishes. The header button shows the same spinner, green check or red mark, so an add and a manual tap never run two syncs.
- **Server-side instant sync.** `stak-server-1.3.2.zip` calls the Torvia `/Sync` endpoint right after it tags its own Auto-add (`Jellyfin.sync_library`, `pipeline._sync_library`), so server additions no longer wait for the plugin interval. Best effort: a missing plugin or a Jellyfin outage records `library_sync_failed` and never fails the add. `STAK_JELLYFIN_URL` + `STAK_JELLYFIN_TOKEN` are enough (the user id is only needed for library verification).
- **Plugin interval 30 -> 5 minutes** as a safety net only, for downloads that finish later or adds made from other clients.
- **634 tests green**, APK **3.72 MB**.

# 1.19.1 (code114) — Library sync button + Zappy fix

App + patched Torvia plugin (DLL in `STAK-APK/torvia-patch`). Verified on the owner's Jellyfin 12.4.

- **Library sync button.** The top-right Zurg/player icon on the Library screen is now the Jellyfin mark from the poster badges with a sync badge. One tap queues a Torvia sync, waits for it to finish, runs a Jellyfin `Library/Refresh`, then refreshes the list; the badge spins while syncing and turns into a green check or a red mark. The Zurg browser moved into the ⋮ menu.
- **Zappy (and Infuse) fix.** The Torvia plugin handed every non-web client the server's own `http://127.0.0.1:8096/...` play link, so clients that open the media source path directly (Zappy, Infuse) could not reach it. The patched `DirectPlayFilter` rewrites the path to the public address (the address the client used, `http://192.168.0.5:8096`), exactly like the web path already did. The DLL was built from the current Torvia source with the .NET 10 SDK (0 warnings) and deployed over the installed 1.20.0 build (backup at `/config/data/plugins/Torvia_1.20.0.0/PhoenicxTorBox.dll.bak`), then Jellyfin was restarted; the plugin is Active and the PlaybackInfo now returns the LAN address for Zappy, JellyTV and Infuse.
- **634 tests green**, APK **3.72 MB**.
- Torvia's automatic plugin update can overwrite the patched DLL: disable auto-update for Torvia, or re-copy `STAK-APK/torvia-patch/PhoenicxTorBox.dll`.

# 1.19.0 (code113) — automatic STAK library through Torvia

App + STAK Server 1.3.1 (zip in the handover folder). Verified on the owner's Jellyfin 12.4.

- **Find Sources is fully automatic now.** After TorBox confirms an add, the app tags the torrent (`stak-movies` / `stak-shows`) through `PUT /v1/api/torrents/edittorrent` and asks the Torvia plugin to sync (`POST /PhoenicxTorBox/Sync`), so the title lands in the STAK Jellyfin libraries within seconds.
- **Auto-add is tagged on the server.** `stak-server-1.3.1.zip` adds the same tag right after its confirmed, cached add (optional `STAK_MOVIE_TAG` / `STAK_SERIES_TAG` env override), so server-added episodes reach Jellyfin too. The server test suite passes (43 tests).
- **Old library-organization UI removed.** The approvals/legacy-filter dialog, the queue and the "Include torrent in Jellyfin" approval button are gone; that also removes the HTTP 503 path. The TorBox screen now offers `Add to STAK Movies` / `STAK Shows`.
- **Settings → STAK Server** shows the Torvia version and a `Sync Jellyfin library` action; the plugin sync interval is set to 30 minutes as a fallback.
- The Jellyfin libraries (`STAK Movies`, `STAK Shows`) point only at the tag folders; untagged family Stremio downloads stay out.
- **634 tests green**, APK **3.72 MB**.

# 1.18.1 (code112) — network marks removed

App only. Verified on the owner's phone (A059).

- **The streaming/network marks are gone from the details facts line.** A half-supported provider set (Disney+ and Peacock are not available as CC0 vectors) looked incomplete, so the line is text only again: `2026 · 1 season · TV-14`. The `BrandMarks` composable, the `brand_*.xml` drawables and the `MediaItem.brands` field are removed; nothing else uses them.
- Everything from 1.18.0 stays: textless-artwork prefetch, logo-only brand block, one accent red, centred dock underline, splash, tokens and the frame benchmarks.
- **634 tests green**, APK **3.72 MB**, no crash.

# 1.18.0 (code111) — textless artwork first, network marks, one red

App only. Verified on the owner's phone (A059).

- **The details hero now opens on the textless artwork.** `data/ArtworkIndex` prefetches the TMDb images (textless art, logo, network) for the Home cards that are on screen, so the tapped item already carries them and the first frame is the final picture. Until the artwork exists, the hero shows the poster-derived atmosphere — the card's own picture never appears, so there is no flash to hide.
- **Network marks, removed in 1.18.1.** The facts line is text only again; a half-supported provider set was worse than none. Do not reintroduce `BrandMarks` or a text fallback without a complete vector set.
- **Logo-only brand block.** The title is no longer drawn as text and swapped for the logo; only the logo appears, and the text is a fallback for titles whose metadata has no logo. Logo selection prefers branded lockups (HBO Original / studio style) and the area is 92 dp tall.
- **One red.** `StakAccentInk` is now exactly `StakAccent`; the lighter 25% blend is gone, so dock labels, small icons, chips, counts and error text share `#D71921`.
- **Dock underline centred.** The active-tab line now includes the bar's 4 dp horizontal padding (measured: line centre 124.5 px vs label centre 126 px on a 1080 px screen).
- **634 tests green**, APK **3.75 MB**, no crash.

# 1.17.0 (code110) — design tokens, splash, frame budget

App only. Verified on the owner's phone (A059).

- **Details artwork fixed for real.** The hero now keeps the picture the tapped surface showed and never adopts the detail payload's later choice, and the poster→hero shared-element morph is removed (it was what swapped the picture and scaled a portrait poster up into the hero). The screen enters with its own fade + 24 px rise; back fades and drops slightly. Opening a poster card and the Home hero now shows one stable image from the first frame.
- **Design tokens**: `ui/theme/StakTokens.kt` defines `StakSpace`, `StakRadius`, `StakLine` and `StakType` (Display / Section / Group / Title / Body / BodyWide / Meta / Label). Section headers, group headers and the shared state block already draw from the scale.
- **Splash**: `core-splashscreen` holds the STAK mark on `#080808` until the first real frame is committed, then fades it out in 160 ms; a recreated activity skips the hold. No blank frame, no text flash. `am start -W` now reports time to a usable screen (~720–770 ms) instead of time to a blank one.
- **State language**: the Lists and Jellyfin-collections loaders use skeletons instead of "Loading…" text; the TorBox error action now says "Retry TorBox" instead of "Retry library".
- **Haptics**: the semantic set gains `Reject` (API 30 `REJECT`, long-press weight below); the watchlist toggle now uses the toggle pattern instead of the generic tap tick.
- **Measurement**: debug builds run JankStats and write slow frames to `StakLog` (`jank`). New `FrameBenchmarks` measure Home scroll and details open with `FrameTimingMetric` on the phone: Home scroll CPU **p50 5.6 ms / p99 13.0 ms**, details open **p50 7.9 ms / p99 16.7 ms** (5 runs each).
- **632 tests green**, APK **3.73 MB**, no crash.

# 1.16.1 (code109) — smooth transitions, no artwork flashes

App only. Verified on the owner's phone (A059).

- **Details no longer pops in.** The hero's shared-element host started at alpha 0 (a 600 ms reveal), so the flight was invisible for its first frames; the reveal is gone and the host is opaque for the whole flight.
- **No second picture during the flight.** The tapped surface's exact URL is now handed to the details screen (`entryArtwork(item, sharedKey)`), so the hero carries the same bitmap it started from; the details artwork dissolves in above it only once it has decoded. On the way back the host still shows the source image, so the return flight lands on the poster instead of the backdrop.
- **New tested contract.** `data/EntryArtwork.kt` maps `hero-`/`discover-feature-`/`continue-`/`coming-`/poster-card keys to the URL each surface actually draws; 5 new tests cover it.
- **Artwork swaps keep the old bitmap.** `StakArtwork` now passes the last drawn image as Coil's placeholder memory cache entry, so a model change dissolves instead of blanking for a few frames.
- **No layout jumps while metadata lands.** The hero logo and name crossfade, the rating slot keeps its 20 dp height, and the synopsis, action block and metadata block animate their size.
- **Home**: the hero shimmer and the carousel crossfade in the same height, the first-load skeleton now reserves the hero, and the Up next state changes crossfade with an animated height.
- **First frame**: the "Opening STAK…" line is gone; recovery holds a blank app surface, so nothing flashes between the system splash and Home.
- **637 tests green**, APK **3.72 MB**, cold start on the phone **440–457 ms**, no crash. Shared elements are also verified from a Home poster card and from a Coming up card, including back.

# 1.16.0 (code108) — upgraded toolchain, real baseline profile

App only; no server change. Verified on the owner's phone (A059).

- **Toolchain**: AGP 8.5.2 → **8.10.1**, Kotlin 2.0.21 → **2.2.21** (KSP 2.2.21-2.0.5), Compose BOM 2024.10.01 → **2025.09.01**, core-ktx 1.16, activity-compose 1.10.1, lifecycle 2.9.2, coroutines 1.10.2, Room 2.7.2, WorkManager 2.10.1. The only source change needed was Compose's shared-element parameter rename (`state` → `sharedContentState`).
- **Baseline profile**: a new `:baselineprofile` module (macrobenchmark + `BaselineProfileRule`) profiles startup and the first Home scrolls; the generated **19,986-rule** profile is committed at `app/src/main/baseline-prof.txt` and packaged into the APK (`assets/dexopt/baseline.prof`). Generated on the phone, not the emulator.
- **Macrobenchmark numbers on A059**: TTID median **557.2 ms** with `CompilationMode.None`, **543.7 ms** with the baseline profile (runs 526–672 ms; ~2.4% median improvement). The benchmark module is kept for future measurement (`:baselineprofile:connectedBenchmarkReleaseAndroidTest`).
- **Signing fallback**: a release build without the private keystore now signs with the local debug key instead of failing, so contributor and profile-generation builds work; the official key still takes precedence when present.
- APK **3.72 MB**, cold start on the phone **461–473 ms**, no crash; **632 tests green**.
- Still on Coil 2.7 and OkHttp 4.12: moving to Coil 3/OkHttp 5 is an API rewrite with no measured user benefit yet, so it stays a separate change.

# 1.15.0 (code107) — performance pass

App only; no server change. Not tested on the owner's phone this round.

- **One HTTP stack**: the 13 separate `OkHttpClient` instances (catalog, Jellyfin, WebDAV, TorBox, Torznab, cloud, approvals, watch rules, addons, Coil) now derive from a single shared client — one connection pool (8 sockets, 5 min) and one dispatcher (24 requests, 8 per host). Sockets, DNS and TLS sessions are shared; per-service timeouts and headers are unchanged.
- **Metadata cache**: the TMDb/Cinemeta client has a 32 MB disk cache, and successful TMDb GETs without cache headers get `public, max-age=600`, so returning to a screen does not refetch the same JSON.
- **Images stay original**: every artwork URL is unchanged (`/original/`), while the decode size is the view size (Coil `AsyncImage` size resolution), hardware bitmaps are allowed by default, the memory cache is 12% on 256 MB devices and 22% above, and the artwork disk cache grew to 256 MB.
- **Startup path**: only the first frame's prerequisites remain in `onCreate`; addon pruning, reminder scheduling, the retired-acquisition cleanup and the IMDb ratings sync moved to a post-start IO coroutine.
- **Main-thread work**: the search index is rebuilt on `Dispatchers.Default` from Home, Library, Watchlist and Discover results instead of during composition.
- **Diagnostics**: `StakLog` keeps a 240-entry in-memory ring buffer, logs request code/host/path (never query strings or tokens) with timings, and records image failures; release builds stay silent. `StrictMode` (disk/network/leaks) is enabled in debug builds.
- **Measured on the emulator**: cold start 395–438 ms after the change (355–391 before, within run-to-run noise); PSS ~31 MB; **632 tests green**.
- **Deferred, device-dependent**: Baseline/Startup Profile generation and Macrobenchmark (they need a physical device run), plus the AGP/Kotlin/Compose/Coil major upgrades — each is a separate, verifiable step.

# 1.14.2 (code106) — search ghost no longer crashes

App only; no server change.

- Fixed the crash on the first keystroke: the ghost text is drawn through a `VisualTransformation` whose offset mapping now clamps to the real text length (`OffsetMapping.Identity` reported indices beyond the original text, which Compose rejects with `IllegalStateException`). The ghost still renders after the cursor, the typed value is unchanged, and the IME Search action accepts it.
- Verified on the phone: typing in the Discover search no longer throws; the crash buffer is empty.
- Tests: **632 green**.

# 1.14.1 (code105) — the Discover field gets the same search help

App only; no server change.

- The **live Discover search field** (the one behind the magnifier) now has the ghost completion and accepts it with the keyboard Search action; the previous ghost only reached the standalone Search screen and an unused header.
- **Silent correction now reacts to bad matches, not only empty ones**: if the best provider result scores below the strong-match threshold — or fewer than three results arrive — the search retries once with the closest local title and puts the corrected results **in front** of the raw provider list.
- Watchlist publishes into the same local index as Home and Library, so completion and correction are available the first time Discover opens.
- Tests: **632 green**.

# 1.14.0 (code104) — typo-tolerant search, ghost completion

App only; no server change.

- **Typo tolerance**: the matcher now uses an optimal-string-alignment distance (transpositions count as one edit), allows two edits on tokens of seven or more letters, one edit on four to six, and also matches a compact form (`br2049` → *Blade Runner 2049*). A typo such as `severence` or `odessey` still finds the title.
- **The best match comes first**: text score plus personal signals — a library hit adds 60, a watchlist hit 30, and the rating contributes up to 40 — so the owned/known title beats an unrelated provider match with the same words.
- **Silent correction**: when a query returns fewer than three results, the search retries once with the closest title from the local index (library, watchlist, previously seen results) and merges both result sets. The input is never rewritten and no "did you mean" text appears.
- **Ghost completion**: while typing, the most likely continuation appears faintly inside the field (`sever` → `severance`); the Search keyboard action accepts it and runs the search. It is drawn through a `VisualTransformation`, so the real query stays untouched.
- **Local index**: Home publishes the library and watchlist, Library publishes its items, and search results feed back into the same index, so correction and completion work offline and improve as you browse.
- Four new unit tests (transposition/two-edit matching, completion, silent correction, library-first ranking); 632 green.

# 1.13.0 (code103) — Details facts, one red

App only; no server change.

- **Details gained a `DETAILS` block below Similar titles**: `BUDGET`, `BOX OFFICE`, optional `RETURN` (revenue / budget, one decimal), `ORIGINAL TITLE`, `LANGUAGE`, `COUNTRY` and `STATUS`, as hairline label/value rows in the existing Details language. Every row exists only when TMDb returned the value; series skip the three box-office rows; the Cinemeta fallback simply hides the block when it has nothing.
- **One red**: `StakAccentInk` is now the same `#D71921` as the fill accent, so the dock label, chips, small labels and the rings/underlines are the identical shade. The destructive button's pink (`#FF969C` / `#AD555B`) and the error pink (`#FF7A80`) were replaced by the tokens, and `StakProgress` now defaults to the accent instead of the lighter ink. The only other red left is the accent palette entry and the stored default value.
- Tests: **628 green**.

# 1.12.2 (code102) — standard poster size on the new rows

App-only.

- `Most anticipated` and `Recently added` now use the app's standard poster rail size (**120 × 180 dp**, 12 dp gap, 11.5 sp two-line title, 9.5 sp year) instead of the smaller 96/92 dp cards, so they line up with the trending and watchlist rails.
- Tests: **628 green**.

# 1.12.1 (code101) — Most anticipated fixes, Recently added

App only; no server change.

- **Movies tab fixed**: ranks are computed inside each type, so the show list can no longer push every movie out of the shared top 10.
- **Source**: Trakt's `anticipated` list per type is preferred (real anticipation, ordered); TMDb discover (60-day window, popularity, `vote_count >= 40`) supplies the dates and is the fallback when Trakt is not configured.
- **Simpler cards**: no rank number and no `MOVIE`/`SERIES` badge on the artwork, no type line under the poster; only the release date on the image and the year under it. The `60 days` subtitle and the `ALL` tab are gone — only `MOVIES` / `SERIES`.
- **`Because you watched X` → `Recently added`**: the block now shows Jellyfin's newest library arrivals (most recent `addedAt` first) with a Jellyfin label; it hides when the library is empty.
- **Details wording**: a watched movie reads `Watched` (and an episode `Watched` / `Not watched`) instead of `Watched on Jellyfin`.
- Tests: **628 green**.

# 1.12.0 (code100) — Home rebuilt

App only; no server change.

- **Five content blocks under the hero**: `Up next` (continue cards with the ring), `Coming up` (moved, unchanged name), **`Most anticipated`** (new), `For you` (new), `Trending · Top 10` (ranked rail). The hero keeps the large textless poster, facts line, `OPEN` and pager.
- **Most anticipated** is global, not personal: TMDb `discover` for movies and series inside a 60-day window, ranked by popularity, with an `ALL / MOVIES / SERIES` segment inside the block. Cards carry the release date, rank number, type and a `TODAY` accent. The block hides itself when TMDb is not configured.
- **For you** mixes the watchlist and trending with explicit reasons (`ON YOUR LIST`, `TRENDING NOW`) and a `Because you watched X` heading when a continue item exists.
- **Coming up now includes movie releases from Auto-add rules** (previously only series), while still following the explicit-rule rule; watches/season filters are unchanged.
- Removed the eight-row shelf soup: Watchlist, Trending series, the old anticipated pair, Top rated, Released in 2026 and the Trakt setup banner are no longer default rows. Stored row preferences without the new `most_anticipated` id migrate to the new defaults once; later toggles are preserved.
- Accents: dock active tab, hero pager dot, `TODAY` in both release rows, the ring and the reason tags.
- Tests: **628 green**.

# 1.11.0 (code99) — red accents across every screen

App only; no server change.

- **Two accent tokens**: `StakAccent` (#D71921) for fills, rings, lines and dots; `StakAccentInk` (the 25% lighter ink) for small text and icons. No raw reds are used for accents.
- **Bottom dock**: the active icon and label now use `StakAccentInk` and the 2 dp indicator is `StakAccent` — the app shows its current place on every screen. The other labels stay grey.
- **Home**: hero pager's active dot, the `TODAY` label in Coming Up (not just its dot), the Continue Watching ring, and the saved-watchlist marker.
- **Discover**: the selected service dot, active filter chips (text and border), the selected category underline and the active filter count in the header.
- **Watchlist / Library**: the watched check and the watched count read accent; the selected-torrent count already did.
- **Details**: `N / M watched` is accent above zero (ring, action glyphs and the saved bookmark already were), and `NEXT UP` / `IN PROGRESS` in the episode rows.
- **Selection chips** (`StakChip`): the selected chip uses an accent border and ink, so quality defaults, genre picks and filter chips share one signal.
- **Settings and subpages**: signed-out STAK account, failed connection rows (`Not configured`, `Not verified`), current setup step, default quality profile and attention statuses read accent.
- **Auto-add**: the `Waiting for a cached release` group now shares the attention styling.
- Ratings keep their brand colours; section headings, card borders, `SEE ALL` and button base states stay monochrome.
- Tests: **628 green**.

# 1.10.0 (code98) — dock, logos, Continue Watching, Coming Up, hero

App only; no server change.

- **Taskbar**: solid `#0C0D0F`, 12 dp corners, 10% hairline, 60 dp, 18 dp icons, 9 sp / +0.8 labels and a white 2 dp selection line. The blurred backdrop and the permanent red dot are gone; the label scale stays capped so 1.3x text cannot collide.
- **Logos**: a clean single-line wordmark wins over a lockup; a lone lockup is still used; when TMDb has no logo at all the Cinemeta/metahub wordmark is used; the generated fallback is Doto. `heroTextless` records whether the chosen poster is textless, so a labelled poster never gets a second logo on top.
- **Continue Watching**: 16:9 card with a `NEXT UP` / `IN PROGRESS` chip, logo (or Doto wordmark), `S01 E01 · 42 MIN LEFT`, and the shared 24-tick **StakRing** with the percentage at the bottom right. The old 2 dp progress strip is retired; Details and Home now draw the same ring.
- **Coming Up**: the partial-failure block and `RETRY RELEASES` are removed; only an empty shelf with a hard error shows a quiet `RETRY` in the section header.
- **Home hero**: still a poster (never a backdrop), preferring textless art; series show `SERIES · S01`, movies their runtime; the pager marks are 4 dp dots (active 16 dp) with 44 dp targets; deeper bottom fade, top scrim and an `OPEN ›` affordance.
- Tests: **628 green**; must still be verified on the phone (hero, ring, logos with real data).

# 1.9.2 (code97) — button scale and Lists verification

App only; no server change.

- **Buttons**: `StakButton` uses the 12 dp corner of the app's bars, 14/18 dp horizontal padding and a 10.5 sp / 0.3 sp label instead of 11 sp bold, so buttons sit at the same optical weight as the 8.5 sp bar labels without losing legibility. Ghost buttons draw no edge.
- **Lists / Collections verified on the phone**: the search is the glass tool row, POPULAR/TRENDING/SAVED is the glass segment bar, list cards are flat 12 dp hairline blocks with a three-poster strip, and the opened list shows the Doto title, meta and the 3 dp poster grid.
- **Series Center is currently unreachable from the UI** (only `Dest.SeriesCenter` and an unused `onOpenSeriesCenter` parameter exist; nothing pushes it). The screen itself uses the new chrome. An entry point is a product decision, not a style change.
- Tests: **624 green**; verified on the phone.

# 1.9.1 (code96) — corners, fields and filter popups

App only; no server change.

- **Poster corners match everywhere**: `StakPosterCard` uses the 3 dp artwork corner and the 10% hairline of the library tiles, so Home, Discover, Search and Watchlist posters look like Library. Landscape cards (Continue Watching, Coming Up) stay at 12 dp.
- **Inputs and selects are the same surface language**: `StakTextField` is the opaque `#0C0D0F` bar with a 10% hairline (70% on focus); `DiscoverySelect` is a hairline sheet row (8.5 sp uppercase label, 12 sp value, chevron, 1 dp rule) instead of a boxed 48 dp field.
- **Both filter sheets are popup cards**: the Discover filter and the Search filter now open the same `PopupCard` as the trailer and Auto-add popups (Doto 18 title, sheet rows, glass fields, Reset / Show results).
- **Empty states**: the legacy rounded `StakEmpty` block is the hairline `StakState` language; poster skeletons use a 3 dp corner.
- Discover and Search no longer show "Load more" when there are zero results.
- Verified on the phone: Home hero and poster shelves, Discover filter popup, search empty state. Tests: **624 green**.

# 1.9.0 (code95) — one visual language across the app

App only; no server change. Everything now uses the Details surface, type scale and accent rules.

- **One kit**: the library components became `StakToolRow` (search | filters | view), `StakSegments`, `StakTabs`, `StakRow`, `StakPosterTile`, `StakSheetRow`, `StakState`, `StakGroupHeader`, `StakSkeleton`, `StakActionCell`, `StakCountLine` and `StakSortAction`.
- **Tabs and filters are glass bars everywhere**: Tracking, Discover, Watchlist, Library, Series Center, Lists, Find Sources and Cloud now share the 40 dp `#0C0D0F` bar with hairline dividers, 8.5 sp labels and a white underline. The oversized bordered pill selectors are gone.
- **Discover**: search/filters in one bar, category and sort as spec-line actions (`POPULAR ⌄`, `RECOMMENDED ⌄`), 12 dp hero, uniform Doto 15 section headings, library poster tiles in results and shelves.
- **Watchlist**: tool row with a grid/list cell, glass ALL/MOVIES/SERIES, count line, hairline empty state, filter popup card with sheet rows, library tiles.
- **Search**: one bar with a filter dot, compact suggestion chips, tiles, `StakState`.
- **Series Center / Lists / Zurg**: same header, tool row, rows and state blocks.
- **Settings**: the raised `CONNECTIONS` panel and the account card are flat hairline rows; every settings entry and the setup list use the new `ServiceRow`; provider panels lost their filled background.
- **Tracking**: heat is now a white numeral with a 2 dp bar under it (width and opacity carry the intensity), today is an accent outline, the selected day is accent, active days is white again.
- **Dialogs**: `GlassAlertDialog` now renders the app's opaque popup card (18 dp, hairline, Doto 18 title), so confirmations match the trailer and filter popups.
- **Accessibility**: the bottom navigation caps its label font scale, so 1.3× text no longer collides the six labels; content still scales.
- Verified on the phone (A059) across Home, Discover, Search, Watchlist, Tracking, Library, Settings, Metadata, dialogs and 1.3× font scale. Tests: **624 green**.

# 1.8.1 (code93) — Library in the Details language

App only; no server change.

- **One library chrome.** Jellyfin, TorBox and Auto-add render the same header and the same **40 dp glass section bar** the Details page uses (hairline dividers, 8.5 sp uppercase labels, white underline on the selected section, red only as an attention count). The underlined tab strip is gone from all three.
- **Hairline rows instead of glass cards.** The Jellyfin list view, TorBox torrents and Auto-add follows are 1 dp-ruled rows with a 44x66 / 42x63 artwork rail, a title at 12.5 sp and a meta line at 10–10.5 sp. Torrent selection is a 5% wash, not a rounded card.
- **Spec lines and section headings.** Counts read `128 TITLES … GRID`; group headings (`NEEDS ATTENTION`, `ACTIVE`, `ACTIVITY`) use the Details `Doto` 15 sp / 0.675 sp scale with a count on the right.
- **One state block** (`LibraryState`) covers disconnected, empty, no-match and error on every tab; all three use the same `Doto` 20 sp title, mono body and one outlined action.
- **The whole page, not just the bar.** Search, filters and the grid/list switch share one 46 dp glass bar; the type and TorBox status filters are a glass segment row with the same sliding white underline; sorting is a spec-line action (`TITLE A–Z ⌄`) instead of a boxed dropdown; the library scan moved to the overflow menu with a 2 dp progress line. First loads show six shimmer rows.
- **Poster grid without card chrome**: 3 columns, 3 dp corners, 10.5 sp two-line title, 9 sp meta, a watched dot or a 2 dp progress line on the artwork.
- **TorBox selection is a glass action bar** (select visible / cancel, then pause/resume/delete) instead of scattered text buttons.
- **Auto-add rows** use the same row shape; the status sits in the meta line (`Auto-add · Active`) with a red dot only when attention is needed; Pause all / Resume all are one two-cell bar.
- **Filters are a popup card** (same surface, 18 dp corners and fade+scale as the trailer and Auto-add popups) with sheet rows instead of 48 dp selects.
- Fixed the double-encoded separators (`Â·`, `â€“`, `â€¦`) that were visible in the Library, TorBox and Series Center copy.
- Tests: **624 green**; `:app:assemblePreview` passes.

# 1.8.0 (code92) — simplified search sources

Read [docs/RELEASE-1.8.0.md](docs/RELEASE-1.8.0.md).

- **Search sources are Torrentio + Torznab only.** Torrentio is built in and always enabled; Torznab keeps add/configure/test/remove with its caps cache.
- **Removed:** AIOStreams (client, provisioner, settings, stored credentials) and the native UNIT3D private-tracker connections.
- **Custom Stremio addons are deleted** from the saved list; the store keeps exactly one Torrentio entry and re-enables it if 1.7.0 had disabled it.
- The 1.6.2 Torznab metadata behavior (episode/pack filter, debounced cache checks, one retry) is unchanged; Find Sources stays cached-only.
- Tests: **624 green**; `:app:assemblePreview` passes.

# 1.7.0 (code91) — built-in AIOStreams

Read [docs/RELEASE-1.7.0.md](docs/RELEASE-1.7.0.md).

- **AIOStreams is provisioned automatically** on Yeb's with Comet, TorrentsDB and MediaFusion, P2P only, no TorBox key, 5 s addon timeout and a 200-result cap. A live check returned 200 results in ~0.75 s.
- **Torrentio is disabled after provisioning** but kept as the fallback; failure/timeout/cooldown enables it automatically with a warning.
- The generated configuration is managed and can be deleted from the public instance when removed in STAK.
- TorBox cache checks stay on-device; private trackers remain native.
- Tests: **637 green**; `:app:assemblePreview` passes.

# 1.6.2 (code90) — faster private-tracker results

Read [docs/RELEASE-1.6.2.md](docs/RELEASE-1.6.2.md).

- Hashless UNIT3D results are resolved automatically (up to 100 releases / 20 s); the manual eight-at-a-time flow is only a fallback.
- Only the selected episode or season pack is metadata-resolved.
- Cache checks are debounced, so a metadata group produces one `checkcached` instead of one per release.
- Torrent metadata accepts valid bencoded data regardless of MIME, with one retry for I/O/408/429/5xx.
- Tests: **635 green**; `:app:assemblePreview` passes.

# 1.6.1 (code89) — private-tracker IMDb fix

Bug-fix build on 1.6.0. Read [docs/RELEASE-1.6.1.md](docs/RELEASE-1.6.1.md).

- **Leading-zero IMDb ids are compared numerically.** UNIT3D returns `imdb_id` as `468569`, while `tt0468569` was compared as `"0468569"`, so every result for The Dark Knight and other zero-padded ids was discarded. The search request now sends the numeric id and the result filter compares numbers.
- **Test search** in the private-tracker editor calls `/api/torrents/filter`, not only `/api/user`.
- Find Sources shows `0 cached · N found`; the empty state explains when releases exist but none are TorBox-cached.
- The first hashless metadata pass resolves up to 24 releases, with two concurrent requests per UNIT3D tracker; cached-only output is unchanged.
- Tests: **632 green**; `:app:assemblePreview` passes.

# 1.6.0 (code88) — AIOStreams and private trackers

App only; no server change. Read [docs/RELEASE-1.6.0.md](docs/RELEASE-1.6.0.md).

- **AIOStreams is a built-in source, not an addon.** Settings → Search sources → AIOStreams takes a public instance's manifest link, extracts the UUID/encrypted password and queries `/api/v1/search` directly. Yeb's and ElfHosted presets are provided; the instance's own cached flag is ignored and TorBox verification stays authoritative.
- **Generic UNIT3D private trackers.** Seedpool, MidnightScene and OnlyEncodes presets plus a custom tracker editor. `/api/torrents/filter` returns the release, seeders, size and, where available, `info_hash`/`magnet_link`, so most results are cache-checked and added without downloading a `.torrent`. API keys stay encrypted and RSS keys in download links are never logged.
- **Faster, progressive sources.** Addons, Torznab, UNIT3D and AIOStreams start together and publish partial results. Per-provider deadlines, a 24-hour Torznab caps cache, six parallel addons and a five-minute session cache memo keep one slow source from holding up the list.
- Cached-only filtering, fresh cache confirmation, mutation guards and Auto-add's server sources are unchanged. TRaSH ranking and TorrentLeech are not part of this release.
- Tests: **631 green**; `:app:assemblePreview` passes.

# Preview — Plain-dark surfaces and a calmer backdrop (unreleased)

- **Plain-dark surfaces and a calmer backdrop**: the bars are one solid near-black (`#0C0D0F`) with a 10% hairline and no gradient at all, so no cell is a different shade. The selected season is a **sliding 2 dp underline** instead of a filled cell. The dot field is sparser (12 dp pitch, 1.1 dp dots) and its motion is a restrained interference field (5.5–7.5% brightness, 24 s diagonal drift) computed from a phase that is never reset - scrolling only freezes the frame, so nothing jumps back to the centre.
- Tests: **601 green** (UI-only round).

# Preview - Official rating marks, instant ratings, one grid background (unreleased)

App only; no server change.
- **The rating marks are the official artwork now.** IMDb uses the **2016 wordmark** (yellow tile, the real letter paths - not a square icon and not text), Rotten Tomatoes the official tomato (Wikimedia paths, red body + green calyx), and Metacritic its badge built from the official glyph: yellow ring, black disc, white "m" - drawn from the path, so the letter is optically centred in the ring instead of sitting on a text baseline. Marks are 18 dp (the wordmark 30 x 17 dp), scores 13,5 sp, rules 1 x 14 dp.
- **Ratings arrive immediately.** The IMDb score is applied the moment it is known and the two critic scores follow separately, so the line no longer waits for the MDBList round trip; when the identity is already an IMDb id the critic cache is warmed while the metadata loads, and parallel requests for the same title share one call.
- **One background for the whole app.** The shell draws the sparse dot grid on every screen (static, one `drawPoints` pass); Home tints it from its hero artwork with the same pipeline as Details; every other screen stays grey. The Appearance "Background" picker (Current / Glyph) and the "Atmosphere" toggle are gone from the UI.
- **Find sources speaks the Details language**: the filters are two glass bars with hairline cells (4K / 1080P, then HDR / DV / ATMOS / WEB-DL / REMUX, selected cell filled white) instead of six separate chips, the release rows lost their card fill and border (hairline separators, the 32 dp plus and the white `4K` stamp stay), the counter is a Doto `RELEASES` heading with the number on the right, and the header keeps the 46 x 62 dp poster with the Doto title.
- **Seasons block**: the watched counter now counts the **whole series** (`12 / 27`), the rating-grid trigger is its **own tile before the first season** (separate surface, 8 dp gap, white underline while open, panel still expands underneath), and the season bar is untouched.
- **Trailer**: header is `TRAILER` + close, then the title in Doto and `Official trailer · YouTube`; retry only appears on error, and the stray bottom label became an `OPEN ON YOUTUBE ↗` link.
- **Auto-add**: the duplicate "Off" badge is gone and the quality picker offers **only the user's own profiles** (one `DEFAULT` chip when none exist yet).
- **Quality profiles**: the built-in presets are no longer listed in Settings — the screen shows only the user's profiles and the create action.
- **Popups use one surface language**: a new `PopupCard` (opaque `#0F1011`, 1 dp hairline, 18 dp radius, fade + scale entrance) replaces the blurred glass in the Auto-add and trailer dialogs. The Auto-add sheet lost the server line, the "new series start from" note, the separate Save-profile and Customise rows and the text Close - it is now three blocks (state, profile, primary action) with an ✕ in the header.
- **Trailer is a card with the player inside**: one slim header row, hairline, the video edge-to-edge inside the card (about 15-20% larger than the padded frame), hairline, then the title, `Official trailer · YouTube` and the external link on the right. Retry only appears on error.
- **Rating-grid trigger has no frame**: just the mono IMDb + 3x3 mark and a small chevron that flips when the grid opens; the panel still expands under the season bar.
- **Auto-add is a decision, not a form** (full redesign): poster thumb + title, then a **status row** (`● ACTIVE · 12 episodes tracked`, with a single contextual action `PAUSE` / `RESUME`) instead of the three ON/PAUSED/OFF chips, then **one quality-profile row** that opens a small chooser popup (user profiles only, `Default` when none exist), the profile summary, one full-width primary (`FOLLOW SERIES` / `SAVE CHANGES`), and quiet `Turn off Auto-add` / `Manage profiles` links. The server warning only appears when it is not paired.
- **Rating-grid trigger sits in the SEASONS header** as a small pill (mono IMDb + 3x3 mark and a chevron that flips), next to the watched count; the season bar is full width again, so nothing floats beside it.
- **Movies got the same Auto-add as series**: the movie sheet was still the old layout — it now uses the poster header, the status row (with `PAUSE` / `RESUME`), one profile row with the chooser, one full-width primary (`FOLLOW MOVIE` / `SAVE CHANGES`) and quiet `Stop following` / `Manage profiles` links.
- **Series Auto-add can start from a season**: a `START FROM` row (`S1`…`Sn`, with a chooser popup) writes the earlier seasons into `watchedSeasons`, so an existing season is never searched again — no protocol change needed.
- **The rating-grid trigger is a pure grid glyph** (hairline table with one filled cell, no IMDb mark) sitting in a row under the season bar with a small chevron under it; the watched counter moved into that row, and the grid still expands under it.
- **Trailer popup is larger**: the card keeps 8 dp from the screen edge, the player has a 10 dp inset and 12 dp rounded corners (it no longer touches the card edge), and the footer is one line.
- **Watched is a block above the synopsis, and the counter bug is fixed**: the total now comes from TMDb's `number_of_episodes` and the watched count from the series-wide state maps, so opening a series shows `12 / 27` immediately instead of only the episodes of the already-loaded season. The block uses a **segmented ring** (24 dashes, the Nothing way of showing a fraction, accent red for the watched part, animating from 0 in ~900 ms) plus `12 / 27 · episodes watched` and the grid trigger (hairline table with an accent cell and a chevron) on the right; the rating panel expands directly under the block.
- **The watched row is compact now**: ring 24 dp / 2.2 dp stroke, the count at 13 sp with `watched` inline, one ~32 dp row with the 18 dp grid trigger on the right (and the panel still expands under it). **Movies use the same row**: the ring is playback progress with `42 min left · 33%`, a finished film shows a full accent ring and `Watched on Jellyfin`, and an unstarted film hides the block entirely (the old striped progress bar is gone).
- Tests: **612 green**.

# Preview - Tracking redesign (1.8.0 / code92)

App only; no server change.
- Tabs are back to `Overview` / `History` / `Calendar`; the month grid's heat cells now always keep their number readable (dark numerals on the mid and bright levels, light numerals on the faint level).
- **Tracking is three lenses**: `Now` (this month), `Diary` (the full log), `Upcoming` (releases); the month is shared by all three, and a saved "stats" view opens the Diary.
- **Now**: `‹ NOVEMBER 2026 › TODAY` month navigation (animated), four numbers (movies / episodes / watched / active days) with a delta line, a compact numbered month grid (22 dp cells, heat as a background level, today outlined, selected day filled, cells cascade in), two insight lines (binge days, dominant genre), six monthly bars (tap to switch month) and the selected day's entries.
- **Diary**: an infinite log with month sections (`NOVEMBER 2026 · 22 entries · 34h`), day headers with counts and summed runtime, a year switcher and a month scrubber that scrolls to the month; type filter and search, always all-time.
- **Upcoming**: the release calendar behind the same tab bar and header.
- **Long-press a day** in the month grid to open its day summary (entries, minutes, open-title).
- Motion: count-up numbers, cascading grid, growing bars, animated month title, all reduced-motion aware. Accent red is reserved for today, the current month, streak and the selected day.
- Tests: **638 green** (9 pure stats tests).

# Preview - Tracking, month by month (unreleased)

App only; no server change.
- **A pure stats engine** (`data/TrackingStats.kt`): month totals (movies, episodes, minutes, active days, best day, unique titles), streak, per-day minutes, heat levels, six-month bars, weekday distribution, rewatch keys, and estimated minutes when a runtime is missing. Eight unit tests cover it; nothing here touches playback.
- **Overview is month-scoped and interactive**: `‹ NOVEMBER 2026 › TODAY` navigation (animated), four numbers with a delta line (`+2h10 vs October · best day 3h05`), a **compact numbered month grid** (22 dp cells, every day carries its number, heat as a background level, today outlined in accent, selected day filled, cells cascade in), six monthly bars (tap to switch month, current month accent) and the selected day's entries (or the month's last six). The WEEK/MONTH/YEAR switch and the poster grid are gone, and the in-progress block stays on Home.
- **History is an infinite diary**: month sections (`NOVEMBER 2026 · 22 entries · 34h`), day headers, a horizontal month scrubber that scrolls to the month, type filter and search; always all-time.
- **Calendar** keeps the month grid, release dots and the selected-day list.
- Motion and accessibility: month slide, cascading heatmap, growing bars, reduced motion honoured; the heatmap cells carry the day as their label.
- Tests: **620 green** (8 new).

# Preview - Brand ratings row, MDBList, no OMDb (unreleased)

App only; no server change.
- **One ratings row with the real marks**: `[IMDb] 8.1 │ 🍅 94% │ [MC] 71` under the facts line, separated by a 1 dp hairline rule. IMDb keeps its yellow stamp, Rotten Tomatoes its tomato (green splat below 60%), Metacritic its tile in the verdict colour (green ≥ 61, yellow 40–60, red below). Sizes are fixed at 15–16 dp marks and 13.5 sp scores.
- **Rotten Tomatoes and Metacritic come from MDBList**, one request per title, cached 7 days (1 day for "no score"). Note the API names the critics score `tomatoes` and the audience one `popcorn`; the app reads the critics value and never invents a missing one.
- **The MDBList key is baked into the build** (`local.properties` → `BuildConfig.MDBLIST_KEY`); Settings → Metadata & ratings shows "built-in" and still accepts an override key. The key is never committed.
- **Per-source switches**: Settings → Metadata & ratings → Rating sources has IMDb / Rotten Tomatoes / Metacritic. Turning both critic sources off means MDBList is never called.
- **OMDb is gone**: no key, no card, no quota. IMDb comes from the daily dataset (then the provider value, then Cinemeta); the Discover IMDb filter uses the local dataset first and MDBList only when it is missing. `DirectRatings`, `VerifiedRatingCache` and the OMDb connection probe were removed.
- **Find sources is flat dark again**: the poster tint stays on the Details background only.
- Tests: **612 green** (new MDBList parser tests, reworked Discover rating tests).

# Preview - Details header line and accent placement (unreleased)

App only; no server change.
- **The facts line under the artwork is one sentence again**: `2008 · 5 seasons · TV-MA · IMDb•9.5`. The age rating moved into the same Space Mono run, so the serif `TV-MA` stamp and the extra frame are gone, and the vertical rule between the facts and the score was removed. `data/TitleFacts.kt` (`titleFactsLine`) builds the string, so a missing year, runtime or rating never leaves a dangling separator.
- **The age stamp itself is Space Mono now** (`CertificationBadge`, 9.5 sp bold, 4 dp corner, 1 dp outline) wherever a clickable stamp is still needed (Discover filters, hero); the Details line does not use it.
- **Three action icons in the accent**: FIND / TRAILER / WATCHLIST glyphs use `StakAccent` while the labels stay white, so the bar has one colour language. The saved watchlist state keeps its own signal (outline vs filled bookmark), and the library/Auto-add bar stays grey.
- **The IMDb dot follows the theme**: the hardcoded `#D71921` is now `StakAccent`, so Red / Amber / Green / Blue in Appearance re-tints it instead of leaving one red dot behind.
- **The watched counter takes the accent only when it matters**: `3 / 13 watched` turns the number accent once at least one episode is watched; at `0` it stays muted.
- **Find sources borrows the poster colour**: the sheet body is no longer a flat `#101010` — the same pipeline Details uses (artwork histogram → cinema palette → one fixed vertical tint) washes the top of the sheet, and the container colour is derived from it so the drag handle and the list never show a seam.
- Tests: **613 green** (4 new for the facts line).

# Preview - Find sources result card as a spec sheet (unreleased)

App only; no server change.
- **The release card is now a spec sheet.** The left rail holds only the resolution stamp (`4K` / `1080P`), then the release name, then three fixed rows — `RESOLUTION`, `AUDIO`, `HDR` — so every row in the list is the same height. The cache state, the size, the source (`WEB-DL` / `REMUX`) and the pack label share the last line, and the add control is a 32 dp circle in the top-right corner.
- **The Dolby marks moved into the grid** (a small arc pair before the `AUDIO` value when the release is Atmos, and before the `HDR` value for Dolby Vision), so a card no longer prints the same fact twice and no chip row competes with the name.
- New pure parser `data/SourceSpecs.kt` (`sourceSpecs`) reads codec (`H.265` / `H.264` / `AV1` / `VP9`), audio (`DDP 5.1` / `E-AC3` / `TrueHD 7.1` / `DTS-HD MA` / `DTS:X` / `AAC` / `FLAC`), the HDR flavour (`Dolby Vision · HDR10+` / `· HDR10` / `· HDR`, `HDR10+`, `SDR`) and the source. Anything the name does not carry stays `null` and the row shows `—` instead of a guess. Eight unit tests cover it.
- Dead sheet code removed (`BestReleaseHero`, `ReleaseMark`, `ReleaseBadgeMark`, `QualityTile`, `SourceMark`, `SourceSelect`, `SourceTag`).
- Tests: **609 green**.

# Preview - whole app on the Details typography (unreleased)

App only; no server change.
- **One typeface for the whole product.** Every screen (Home, Discover, Tracking, Watchlist, Library, Settings, dialogs, sheets, Find sources, setup) now uses **Space Mono**, the same face Details was built on; **Doto** stays for display and section headings. Hanken Grotesk is removed from the app (347 call sites, the font asset is gone), so no screen falls back to a different face any more.
- Sizes were rebalanced for a monospaced face (~15-20% wider per character): body 12-12.5 sp, card names 11 sp, labels/meta 9.5-10.5 sp, display headings 16-20 sp, and negative tracking on mono display text was dropped.
- Screens were walked on the emulator (Home, Discover, Watchlist, Tracking, Calendar, Collections, Library, Details + episode rail, Find sources, Settings and all of its sub-screens, Auto-add, Quality profiles, Appearance, Data & app, account) with no truncated or overflowing labels.
- Tests: **601 green** (UI-only round).

# Preview - Find sources redesign (unreleased)

App only; no server change.
- **Fixed: scrolling in Find sources (for real this time).** The flexible bottom sheet gave its content window-sized constraints, so the fixed-height list was always clipped and the sheet's drag swallowed the gesture. The sheet now uses Material 3 `ModalBottomSheet` (opened fully) with the list capped at 85% of the screen, so the list scrolls natively. Verified by scrolling 30 synthetic rows from E01 to E30 and back.
- **Rows show the whole file name and every badge**: up to four lines of the release name, then all characteristic marks (4K filled, DOLBY VISION/ATMOS with the Dolby arcs, HDR/HDR10+, WEB-DL/REMUX), then the cached state and size, with the circular add on the right. The sort selector, the season dropdown and the best-match hero are gone; season and episode pickers use the shared `SegmentedBar`.
- **New sheet layout**: poster-tinted header with the artwork, two filter rows in the release-badge language (4K/1080p filled quality marks, then HDR / DV / ATMOS / WEB-DL / REMUX), tabs, then the uniform rows.
- Tests: **601 green** (UI-only round).

# Preview - Details backdrop and one glass language (unreleased)

App only; no server change.
- **Animated dot backdrop**: the blotchy artwork atmosphere on Details is replaced by `DetailBackdrop` — a vertical tint from the title palette fading into black, a 5 dp dot field (one repeated shader, no per-frame dots), a 24-second wave that only brightens the dots (a radial gradient clipped with `DstIn`), and a soft vignette. The wave pauses while scrolling or when an overlay is open, and reduced motion keeps the grid static.
- **One glass surface everywhere**: `GlassBarSurface`/`glassSurface` (opaque `#17181A → #0C0C0D`, 1 dp white 14% border, 12 dp corners, 40 dp) now drives the action bar, the **state bar** (`● IN LIBRARY | ● AUTO-ADD · SET UP ›` in one bar with a divider), the **season bar** (fixed 54 dp cells, content width, dividers, sliding white pill, scroll-into-view) and the **crew chips**. Nothing on the page is translucent any more, so no artwork bleeds through.
- Tests: **601 green** (UI-only round).

# Preview - Details typography and refinements (unreleased)

App only; no server change.
- **One primary typeface on Details**: Space Mono now carries titles, names, roles, dates, runtimes, chips, links, the synopsis and the IMDb mark; Doto stays only for section headings. The system-sans IMDb wordmark and Hanken on this screen are gone.
- **Action bar (D)**: FIND / TRAILER / WATCHLIST is one 40 dp glass bar with hairline dividers and inline icons, instead of three tall columns.
- **Season bar**: cells stay a fixed 54 dp and the bar now wraps its content (three seasons are three cells wide, never a stretched bar); many seasons still scroll. The selected season is a **white pill** that slides between cells, with dark text and a thin divider set, like the reference.
- **Dot backdrop is much more present**: the grid is a single `drawPoints` call (6 dp pitch, 10% white, 1.2 dp dots) and the 24-second wave brightens it to 85% at its centre; the dots are no longer a faint sub-pixel texture. The status cells are visually identical (no fill on either half).
- The IMDb grid button lost its outline and uses the Space Mono wordmark; crew chips grew (40 dp, 10/11 sp); cast and episode cards no longer clip the whole card, so the image's rounded corner cannot cut into the text (6/8 dp gaps).
- Tests: **601 green** (UI-only round).

# Preview - Details redesign: seasons block, top block, lower sections (unreleased)

App only; no server change.
- **Seasons block**: the section is titled `SEASONS`. The dropdown became a segmented, scrollable bar (`S1 S2 S3…`) that stretches to the full width when the seasons fit and scrolls when they do not; the selection pill slides and the active season scrolls into view. The grid button is the borderless IMDb+grid mark (46 dp touch area, no outline), the panel opens with a fade + 12 dp slide instead of a height reveal, and the panel now contains only the grid and the AVG line (no duplicate mark, legend, refresh or footnote).
- **Episode rail**: no card outline, no `NEXT UP` label, the release date includes the year (`AUG 9, 2025`), tighter text spacing (3/1/2 dp, fixed line heights) and larger 190 dp cards.
- **Top block**: the three stacked action buttons are now one floating glass bar (FIND / TRAILER / WATCHLIST) under the facts. Library state and Auto-add are compact chips (`● IN LIBRARY`, `AUTO-ADD · ACTIVE`), with animated dot colours and label cross-fade; the movie progress line stays under them. The synopsis moved up.
- **Lower sections (TMDb data)**: cast portraits use one 2:3 crop, soft desaturation, two-line names and a character line, with `ALL CAST ›` opening the full list; crew is a horizontally scrolling chip row (`CREATED BY · …`, `WRITER · …`, `COMPOSER · …`) with `ALL CREDITS ›`; the gallery is a fixed mosaic (one large 16:9 plus two stacked) with the photo count in the heading; similar titles keep the plain poster + title + year.
- Tests: **601 green** (unchanged; UI-only round).

# Preview - Daily IMDb ratings, episode rail and rating grid (unreleased)

App only; no server change.

## Speed and UI round

- **No manual refresh.** The daily files (ratings + episodes) stay in the cache directory for the 48-hour window, so a title opened between downloads is read locally: a score in a fraction of a second, a whole series' episodes in about a second on a fast device. The extracted rows are merged into the snapshot, so the next open is instant. A background sync is queued automatically when the snapshot is older than 20 hours or the files are missing; `Update now` in Settings is only troubleshooting.
- **Prefetch**: opening a series starts its episode extraction, so the grid is usually ready before the button is tapped, and the panel now follows the cache revision — the grid fills itself, no button.
- `ImdbLocalIndex` + `ImdbRatingsCoordinator` hold the local reads (one extraction per series at a time); `ImdbRatingsCache.hasFiles/merge/removeRawFiles` manage the stored datasets, and `imdbRatingsKeepFiles` (Settings, default on) decides whether they are kept.
- **Grid trigger is a mark, not text**: the monochrome IMDb badge used in the title header, with a 3×3 grid underneath, inside a 58 dp header button. The panel opens with an animated expand (reduced motion: instant), shows the same mark and then only the grid and the AVG line — no header text, no colour legend, no footer note, no cell tooltip.
- **Episode rail**: no outline on any card (the selected episode is not framed), no `NEXT UP` label, release date now includes the year (`AUG 9, 2025`), tighter text spacing and larger cards (190 dp, 14sp titles).
- **Daily IMDb ratings on device**: the official `title.ratings.tsv.gz` (and, when episode ratings are on, `title.episode.tsv.gz`) is downloaded once a day by WorkManager, filtered to the titles this device follows, watchlists, follows or opens, and stored as one small JSON file. The raw files are streamed and never written; the snapshot expires after 48 hours and is then deleted. Wi-Fi-only and an on/off switch per feature live in Settings → Metadata & ratings, with last-updated, `Update now` and `Clear cache`.
- Ratings order is now: daily IMDb dataset → OMDb (only when configured) → title provider → Cinemeta. The watchlist rating loader and the Discover "IMDb 7+" filter use the local snapshot first, so the OMDb quota is only touched for missing titles.
- **Episode rail**: the Details page shows the selected season as a horizontal `LazyRow` of 16:9 episode cards (still, number, title, release date, IMDb score, progress, watched mark, NEXT UP). The old vertical rows remain in other lists.
- **Rating grid panel**: the `Rating grid` chip in the Episodes header expands an inline panel (no dialog, no new screen) with season columns, episode rows, per-season averages and a legend. Colours follow the reference grid: 9.5+ Absolute Cinema (blue), 9.0–9.4 Awesome, 8.0–8.9 Great, 7.0–7.9 Good, 6.0–6.9 Regular, 5.0–5.9 Bad, below 5.0 Garbage; scores are rounded to one decimal first. Missing episodes stay blank, known-but-unscored ones show a dash, and a cell tap explains the number and vote count.
- Opening the grid loads the remaining seasons without changing the visible season, and the trigger explains itself when no dataset is available yet.
- **Fix found on device**: parsing the datasets called `Regex.matches` per line; on Android that reaches ICU's native matcher and the process was killed with `Scudo ERROR: internal map failure`. Parsing now uses a plain character check (plus a fast path that only parses votes for kept rows), and an empty wanted list never downloads at all.
- Tests: **596 green** (+19: dataset parsing, filtering, JSON round-trip, 48-hour expiry and deletion, empty-list short-circuit, episode-key mapping, rating bands and rounding, grid build/averages/specials).

# Preview - Quality profiles in Settings (unreleased)

App only; no server change, no protocol change.
- **Quality profiles are managed in Settings → Quality profiles.** Built-in presets stay code-defined (4K first, HDR/DV first, Balanced, Small files) and every profile can be duplicated. A saved profile has a name, a one-line summary of exactly what it accepts, `Edit` / `Duplicate` / `Delete`, and independent `Movies` / `Series` default switches.
- **Auto-add only picks a profile.** Both sheets (series and movie) show the profile row with the chosen profile first, the plain-language summary and the warnings, plus `Customise for this title` for a one-off change and `Manage profiles`. The Save-as-default row is gone from the sheet.
- **Snapshot semantics:** a follow copies the profile into its own rule, so editing or deleting a profile never changes a title that already follows it. Deleting the profile that is a kind's default falls back to "4K first".
- The profile editor fills the screen instead of a dialog (the long editor could not scroll reliably in a dialog), validates the name (blank, too long, matches a preset, taken, 12-profile limit) and keeps seasons/specials/"only new" with the title rather than the profile.
- Profiles remain on-device (max 12) and are part of the encrypted local backup. 12 new unit tests (`QualityProfileDocumentTest`): defaults, overwrite, preset-name refusal, limit, rename/delete, scope preservation, copy names, JSON round-trip and broken JSON.

# Preview - STAK Server queue, manual import and self-test (unreleased)

Server 1.3.0:
- Stable reason codes on every approval plus `GET /library/v1/queue` and `POST /library/v1/approvals/{id}/retry`, so a stuck release is visible and retryable instead of silent.
- `GET /library/v1/approvals/{id}/candidates` lists the release's video files with parsed season/episode; `POST .../resolve` stores a user-confirmed `file_mappings` row (whole packs in one request). The organiser prefers that mapping, so an ambiguous release never blocks again.
- `GET /library/v1/selftest` returns the onboarding checklist: source mount, output permissions, database, TorBox credentials, Jellyfin reachability, free space.
- **Pairing by one-time code**: `python -m server.admin pair` prints a 10-minute code; the app exchanges it for the token via unauthenticated `POST /v1/pair` (single use, 8 attempts/minute per IP). Manual token entry still works.
- **Movie Auto-add**: a rule can carry `kind: "movie"`; the server searches addons (`/stream/movie/<imdb>.json`) and Torznab (`t=movie`), accepts only confirmed-cached releases that satisfy the quality profile, and hands the approval to the organiser as `type=movie`. 1080p waits for the 4K window. The app offers "Follow movie" on a movie's Details page.
- **Source health + backoff**: per addon/indexer success/failure counters and exponential backoff (60s → 1h); a failing source is skipped instead of slowing every check, and the state is reported in `/v1/diagnostics` (`sources`).
- **TorBox quota**: `/v1/status` carries a cached (5 min) storage snapshot when the account endpoint reports it; unknown values never block an addition. The app shows usage on the server card.
- **SSE activity stream**: `GET /library/v1/events/stream` pushes new events as `text/event-stream` in 30-second slices with `Last-Event-ID`; the Auto-add screen consumes it live and falls back to polling.
- **Auto-add redesign (app)**: the tab is "Auto-add" everywhere; a summary line (`N followed · M movie · K need attention`), automatic groups (Needs attention / Waiting for a cached release / Active / Paused), per-title **next check** and **last added** from the enriched `/v1/status`, bulk **Pause all / Resume all**, one-tap **Follow series** with the default profile (detailed sheet behind Options), and named quality profiles (4K first, 1080p light, Remux only, plus saved ones).
- `/v1/status` now reports `nextCheck`, `lastCheck` and `lastAdded` per rule; `VERSION` is 1.3.0.
- **Quality settings redesign (app)**: one shared editor for series and movies — four preset cards (4K first / HDR/DV first / Balanced / Small files), a live plain-language summary, warnings inline, resolution + 4K fallback window, release types, per-episode/per-movie size, audio, HDR/DV/Atmos with **Prefer** defaults, dynamic-range priority toggle, episode scope (series only) and check frequency. Profiles can be saved and set as the default for series or movies.
- **One Auto-add row** on every Details page (series and movie); the separate Follow/Options buttons and the movie-only block are gone. Movies get the same sheet as series.
- New rule field `preferDynamicRange` (server + app): when set, Dolby Vision/HDR outranks resolution; default is resolution-first with DV/HDR preferred.
- **Fix: movie rules now start.** A movie has no series metadata, so the metadata job skipped the Cinemeta fetch and created the single placeholder row (`S00E01`); previously the fetch failed and the rule never got any work. The server also repairs existing movie rules at startup (creates the missing row), and the status card says "N tracked" instead of "N episodes".
- The schema migrates itself on start (`reason`, `updated`, `file_mappings`); existing approvals, links and media are untouched.

App:
- Library access shows **NEEDS ATTENTION** with readable reasons, **Retry**, and a **manual import** dialog (season/episode per file, several files at once).
- The STAK Server card gained **Self-test**, rendering the server's checklist.
- **Pairing by code**: the Connect form accepts a one-time code next to the token field; `WatchRules.pairWithCode()` exchanges it and saves the returned token.
- **Movie Auto-add**: a movie's Details page offers **Follow movie**. It creates a `kind="movie"` rule (quality defaults, 2160 preferred, 1080p after the 72h window); the Auto-add list and detail treat it as one release instead of episodes. `watchRuleMatches` treats a missing remote `kind` as `series`, so older servers keep working.

# Preview - one STAK Server connection and reachable Zurg tools (unreleased)

- Settings -> STAK Server is the single place: one **Connect** action tests, saves and pairs the library, accepts a bare host (defaults to port 8055) and cleans a pasted `STAK_WATCHER_TOKEN=...` line.
- The connection card shows version, layout, worker state, rule/episode counts and last check, with **Refresh** and **Check now** (`POST /v1/reconcile`). A series detail adds its own **Check now** (`POST /v1/rules/{id}/check`).
- Library organization derives its endpoint and token from that connection; the dialog no longer asks for them. A separate legacy filter stays behind "Use a separate legacy filter instead".
- **Disconnect** stops Auto-add and library organization together; rules and approvals are kept.
- Zurg: removed the unreachable legacy Media Center screen. Advanced options (Jellyfin library id, Linux mount path, scan on appear) and the TorBox -> Zurg -> Jellyfin delivery list are now on the reachable Zurg screen, with the last WebDAV check time.
- The Auto-add list refreshes with **one** `GET /v1/status` request instead of two per series; episode detail (`/v1/episodes`) loads only when a series is opened, and rules not yet confirmed still compare their canonical payload.
- The Auto-add screen shows the latest server **activity** (`GET /v1/events`), so additions, cache waits, scan requests and failures are visible without server logs.
- Error and empty-state wording is unified on "STAK Server".

# Preview - local encrypted backup (unreleased)

- Settings -> Data & app now offers **Export data** and **Import data**: a password-protected `.json` file holding settings, credentials, watchlist, tracking and preference documents.
- The file is AES-256-GCM encrypted with a PBKDF2-SHA256 key (600k iterations) under its own `STAK-LOCAL/1` scope, so local files and cloud envelopes can never be exchanged. Cloud accounts are not required.
- Import validates the whole snapshot before writing, reuses the existing rollback journal, and reloads the app with the restored data.
- Restoring on a fresh install is what keeps credentials and history across reinstall or signing-key changes.

# Preview - immersive fullscreen (unreleased)

- STAK now owns the whole display: status and navigation bars are hidden and reveal transiently by swiping, while content, artwork and backgrounds extend to every edge including the display cutout.
- Headers, controls and sheets keep a minimum safe inset, and dialog/popup windows extend under the cutout so no undimmed band remains above a sheet's scrim.
- Home's Jellyfin empty-state row keeps its text clear of the Connect button.
- versionCode stays 87 for this preview; the next distributable release must use code 88 or greater.

# 1.5.10 replacement (code87)

- Remove the Trending Today heading from the Home hero; its height and daily feed remain.
- Replaces the existing v1.5.10 APK, with a higher code for in-place updates.

# 1.5.10 (code86) — Home artwork and timeline refinement

- Hero is 10% taller; the existing-size Trending Today heading uses left-aligned Doto without a dot or chip.
- Continue Watching restores small real logos, retaining episode stills, bottom inline information and short progress without percentages. Missing/error logos retain a text fallback.
- Coming Up uses compact timeline entries with dates above the artwork; no separate lower band or notification bell. Single entries remain compact.
- Original signer/cloud inputs and existing passive tracking, cached-only acquisition and account guards remain. No server update.

# 1.5.9 (code85) — Daily Home and episode cards

- Daily mixed TMDb trending hero, TRENDING TODAY heading, softer artwork fade and tighter shelf spacing.
- Continue Watching uses episode stills, compact clean wordmarks and bottom inline status/episode/time, retaining short progress without a percentage label.
- Coming Up becomes a wide date-led card: full width for one item, a next-card peek for several; existing rule-only data and date accuracy retained.
- Original signer/cloud settings, passive playback tracking and cached-only acquisition preserved. No server update.

# 1.5.8 replacement (code84) — Original Continue Watching restored

- Original 1.4 Continue Watching layout, with a short progress bar.
- Highest-resolution neutral movie/show backdrop with a separate logo; parent series artwork replaces episode stills.
- Replaces the existing v1.5.8 release APK. Home and other screens unchanged.

# 1.5.8 (code83) — Continue Watching Nothing panel

- A shared rounded outline joins 16:9 artwork and a matte information footer with a small play mark.
- Larger episode/time text, no repeated title or blur; short red segmented progress remains on the image.
- Existing English show artwork, half-next-card rail, long-press, reduced motion and data/signing/cloud guards retained. Home hero unchanged.

# 1.5.7 (code82) — Compact Home and Continue Watching

- Home hero uses approximately half the screen; retains seamless fade, textless high-resolution art, logo and facts.
- Continue Watching uses the show backdrop for episodes, with original-resolution English branded art preferred. Missing public identity resolves from the explicit Jellyfin parent with account guards.
- Episode/time information moves below the artwork without a repeated title. Lower blur removed; short progress stays on the image.
- Half-next-card rail, long-press, data/signing/cloud compatibility and the six 1.5.6 refinements remain. No server update.

# 1.5.6 (code81) — Six approved refinements

- Taller portrait Home hero without app header controls or synopsis.
- Continue Watching: original English branded artwork, half-next-card rail, local blurred information band and short progress.
- Taller Details image extending beneath centered metadata; unchanged action sizes.
- Larger single-frame source filters; recommended edge/marker without a text row, upper-right size and acknowledged plus-to-check action.
- Jellyfin Sort by replaces the main library chooser; libraries/collections remain inside filters.
- Compact single-line Watchlist totals. Original signing/cloud/data, Current/Glyph and passive/cached-only guards retained.

# 1.5.5 (code80) — Cinematic refinement

- Larger seamless Home hero; top-aligned high-resolution artwork and bounded transition depth.
- Independent textless artwork preference, original TMDb resolution, separate logos and image-failure fallback for Home/Details.
- Compact outline classification badges globally; centered genres and compact facts/IMDb on Details.
- Sources shares the other action outlines; quick filters are adjacent and use consistent marks. Cards omit duplicate quality headings.
- Movie library status drops redundant quality text, retaining Media Quality and passive playback state.
- Grid posters, restored Tracking/Discover, Current/Glyph, accounts and cached-only acquisition protections remain. No server update.

# 1.5.4 (code79) — Cinematic Home and Details

- Shared transparent outline Movies/Series/All controls across browsing surfaces, including Home anticipated shelves and Tracking.
- Edge-to-edge Home hero with overlay header, centered title branding and facts, compact synopsis and touch-driven cinematic dissolves.
- Larger Details artwork, centered metadata/IMDb, separate primary and secondary action rows, bounded parallax and season-entry motion.
- Shared compact off-white film-classification stamps replace outline age chips, preserving exact provider values.
- Current/Glyph backgrounds, original Tracking/Discover functionality, original signing/cloud settings and all acquisition/passive-tracking guards retained. No poster-provider or server changes.

# 1.5.3 (code78) — Optional Glyph background

- Settings → Appearance adds Current / Glyph. Existing installations keep Current.
- Glyph uses a matte black canvas, quiet broken graphite arcs/lines and short signals on navigation or confirmed source additions. No continuous loop; respects reduced motion, scrolling, modal surfaces and lifecycle.
- Details removes the Series Center shortcut while retaining Auto-add. Compact IMDb marks/scores are whiter.
- Dolby Vision and Atmos badges share the same typography, contrast and surfaces as other format badges, with a smaller Dolby mark.
- Original 1.4 Tracking and Discover pages remain restored. No server, acquisition, watched-state or database behavior changes.

# 1.5.2 (code77)

- Restore exact original 1.4.0 Tracking and Discover pages, including calendar, list cards and discovery behavior.
- Retain Following, source badges and Auto-add Coming Up.
- Increasing versionCode and original signer allow updating existing installations without uninstalling.

# 1.5.1 (code76)

- Month-selectable poster viewing diary replaces the Tracking hub heatmap and duplicate Continue Watching section.
- Same-day series episode groups expand in place; monthly statistics follow the selected month.
- Cinematic Discover genres, shorter featured cards, compact list bookmarks and deduplicated shelves.
- Service selection scopes curated requests, cache and streaming verification.

# 1.5.0 (code75)

- Simplified rule-only Following in Library.
- Compact Find Sources, Nothing format marks and explicit Add feedback.
- Coming Up from Auto-add series only.
- Twelve-week daily activity grid and cleaner monthly release calendar.
- Existing original signing, account isolation, passive tracking and cached-only protections retained.

# 1.4.0 (Android code70)

- Library Series tab replaces the Auto-add entry point with a unified series list: library titles and existing Auto-add rules, search, library/automation/attention filters.
- Season/episode availability view joins public metadata, read-only Jellyfin episodes and watcher states. Failed verification stays unknown; provider/series IDs drive merging, never title guesses.
- Episode quality/version selection and episode-specific Find Sources retain the existing cache-only confirmation flow.
- Existing Auto-add management, consent, pause/resume and named stop confirmation remain available; Details links to Series Center.
- No backend migration, manual watched writes, subtitle feature or unrelated visual redesign.

# 1.3.4 (Android code69)

- Tracking cards fall back from failed backdrop/still images to posters, with lighter artwork scrims.
- History uses fresh same-account artwork while preserving original viewing records.
- Episode poster selection uses the known parent series even without a SeriesPrimaryImageTag.

# 1.3.3 (Android code68)

- Smaller, muted IMDb rating matching the surrounding metadata; removed the vertical divider. Button spacing unchanged.

# 1.3.2 (Android code67) — 2026-11-04

- Movie/series metadata alignment and monochrome IMDb badge with a small static red dot, without /10.
- Separate Trailer and Watchlist buttons with 12dp spacing and narrow-screen wrapping.
- Regression, UI checks and signed optimized build verified; no backend changes.

# 1.3.1 (Android code65) — 2026-11-04

- IMDb-only ratings with exact Cinemeta fallback; labelled Trailer action.
- Compact landscape Continue Watching cards with aligned title, progress and episode metadata.
- Verified regional streaming For tonight picks sorted by popularity, with title logos; first Home Trending Movies logo enrichment.
- Progressive provider/metadata/cache checks and scoped short-lived search reuse. Fresh pre-add checks and original private torrents preserved.
- Fixed stale remaining-source count after verification failure. Backend1.2.3 unchanged.

# 1.3.0 (Android code64) — 2026-11-04

- Discover rebuilt as a compact editorial explore page with a top-rated selection, trending, genre/mood entry points, community collections and supported hidden-gem results. Search/filter actions switch to a dedicated three-column grid.
- No top-level Titles/Lists tabs. Public lists are reachable through Browse all lists; existing saved lists/ranking/scroll remain available.
- Movie/series Details rebuilt with a cinematic header, one compact source/trailer/watchlist row, neutral library status, read-only quality/progress and a separate Auto-add status row.
- Three-line expandable synopsis, real season dropdown and virtualized vertical episode rows, with read-only watched, next-up and resume presentation.
- Compact creator/director line, separate full credits, larger gallery carousel and related-title rows.
- Continue Watching width follows measured title/metadata text, with two-line title and viewport caps; narrow singletons retained.
- Continue episode selection is preserved during season restoration. Zero/invalid TMDb scores are omitted.
- Original signer, account/history/cloud settings, server compatibility and acquisition/read-only tracking protections preserved.

# 1.2.3 (Android code63) — 2026-11-04

- Narrow Continue Watching cards, including a singleton; next-card peek and compact thumbnail layout.
- Separate global-search state from Discover; consistent three-column results; stable tabs and return positions.
- Title-specific, account-scoped models preserve selected seasons; saveable synopsis and season state.
- Consistent filter pills, accessible selections/touch targets, clearer Discover category dropdown and metadata.
- Shared glass dialogs with a fixed action footer; unified episode/person panels and correct incomplete filmography rows.
- Watching content first, clearer chart dates and 44dp day/month navigation, accurate twelve-month chart label and stronger calendar cues.
- Central STAK Server settings with library management, explicit source-scope wording and clearer background Auto-add explanation.
- Cloud-backup retry without forcing reauthentication; retained conflict/isolation protections.
- Original update identity, signer, encrypted storage, cloud configuration, cached-only acquisition and passive tracking retained.

# 1.2.2 (Android code62) — 2026-11-04

- Smaller dark outlined Find Sources action at the top of Details.
- Smaller Home hero, no View details button; image tap and cinematic paging preserved.
- Compact thumbnail Continue Watching cards with episode/progress and context menu.
- Original update identity, signer, account/history, cloud deployment and source guards preserved.

# 1.2.1 (Android code61) — 2026-11-04

- Premium Home with compact expandable search, large cinematic hero, full-width singleton Continue Watching and a wide leading Trending movie.
- Hero dissolve/parallax with separate title/logo transitions and continuous last-to-first paging; lifecycle/visibility/dialog/reduced-motion gating retained.
- Adjacent enabled anticipated rows share Movies/Series tabs; custom section order and hidden rows remain intact.
- Decorative Trakt/Jellyfin/TorBox labels removed from Home; connection remains available through the settings indicator.
- Find Sources moved from the bottom footer into a highlighted top primary action with a one-time sweep and touch feedback.
- Existing source/cache guards, optional Auto-add, private accounts/history/cloud configuration and original signing identity preserved. STAK Server1.2.3 is unchanged.

# 1.2.0 (Android code60)

- Discover public Trakt Lists: popular, trending, search, local favorites, ranked movie/show grids, progressive artwork and pagination.
- Core Details opens independently of seasons and ratings; selected seasons load and retry on demand. Full tracking metadata remains separate.
- Progressive Home/Trakt rows, public metadata caching, bounded artwork caches and smaller gallery/cast/episode thumbnails.
- Faster shared touch/navigation motion, matching search results retained during typing, compact floating Find Sources action.
- Original application identity, signer, cloud configuration and read-only Jellyfin tracking preserved. No server update required.

# Current release — 1.0.2

- Username/password STAK accounts with encrypted automatic cloud backup and restore.
- Nothing motion system: artwork shared transitions, staged Details, animated metrics/dot graphs, calendar movement, navigation reactions and red bookmark confirmation.
- Reduced-motion support and lifecycle-aware loading motion.

Android versionCode49, package app.stak.nativeapp.parity. Current APK only is in distribution/; earlier releases and Git history are omitted from this handoff.
