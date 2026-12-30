# 1.1.0 (code162)

**Simkl integracio.**

- **Simkl fiok**: AUTH V2 device flow bejelentkezes (simkl.com/pin), titkos token-tarolas, automatikus refresh, leválasztasnal revoke. A tokenek nem kerulnek backupba.
- **Kovetesi forras**: kapcsolt Simkl eseten a nezettseg, ertekelesek, watchlist-statuszok, statisztika es a sajat listak a Simklbol jonnek; a Jellyfin konyvtar/lejatszas marad. Simkl nelkul minden a korabbi Jellyfin/helyi modon mukodik.
- **Teljes vezerles az appbol**: film, epizod, evad es teljes sorozat watched/unwatched jelolese, kovetkezo epizod, ertekeles 1-10, watchlist statuszok, memo, nezesi datum javitasa, playback torles, PRO/VIP eseten rewatch, custom listak es kedvencek. Optimista UI, perzisztens outbox, hibanal visszaallitas.
- **Details / Tracking / Watchlist**: a Details oldal tabokra bomlik (ABOUT / SEASONS / PEOPLE / MORE, filmnel SEASONS nelkul), sticky glass tab savval es animalt tartalomvaltassal; a Simkl sav 3 cellas (kovetkezo epizod / watched, statusz, tobb), ertekeles nelkul; az epizod pipak az evad kartyakon, az evad ring az evad fejlecben, a Next episode kartya az ABOUT tabon; minden muvelet sheetben vagy megerositett dialogusban. Uj Tracking kepernyo (Continue watching, Watching, History datumjavitas/unwatch, Calendar, Stats); watchlist statusz szurok.
- **Home**: a Continue watching es a Coming up a Simkl playback/watching/next-to-watch es a v2 naptar adataibol dolgozik; a Jellyfin plugin scrobbol a Simklbe.
- **Backfill**: a meglevo Jellyfin watch history egyszeri importja elonezettel, csak a hianyzo elemeket tolti fel, a helyi watchlist Plan to Watch-kent importalhato.
- **Interakcio javitasok**: a PopupCard / sheetek kivulre koppintasra es Close gombbal zarodnak; a watchlist toggle optimista cache-sorral azonnal frissul, csendes sync-cel es szuk flow-okkal nem villantja az egesz oldalt; a Simkl sav csak kovetett cimnel latszik; a Home Continue a Jellyfin elo resume/next-up es a Simkl playback/watching egyesiteset mutatja, a Jellyfin WebSocket playback/session esemenyeire azonnal frissul.
- **Reaktivitas javitasok**: kapcsolt Simkl mellett minden kepernyo a Simkl watched-allapotatol függ (a Jellyfin false ertekei nem irjak felul a Simkl jelolest); az epizod/evad/sorozat/film irasok optimistan frissitik a next-to-watch, watched darabszam es statusz mezoket is (rollbackkel); a kovetkezo epizod a metadata epizodokbol + helyi watched allapotbol szamolodik (jovobeli reszek nelkul); a Home Continue a Simkl next-up-ot reszesiti elonyben es kiszuri a mar nezett epizodra mutato paused playback sort; a Jellyfin UserDataChanged azonnal frissit es a Jellyfinben kezzel atallitott watched allapotot atvezeti a Simklba (hurokvedelemmel); 45 mp-es foreground csendes Simkl reconciliation; a Watchlist szuro nem nyomja el a globalis konyvjelzo-allapotot.
- **Automatikus Jellyfin catch-up es Home Wall torles**: a Home Wall teljesen torolve (HomeWall/HomeWallState/HomeStyleSetting/homeStyle beallitas es Appearance valaszto), egy Home marad a klasszikus; a Jellyfin -> Simkl catch-up app-indulaskor/eloterkbe keruleskor/playback utan es 60 mp-enkent automatikusan importalja a kihagyott Jellyfin lejatszasokat (7 nap / checkpoint, tombstone-védelemmel az appos unwatch ellen), az app-visszateres azonnal szinkronizal, a foreground Simkl poll 75 mp; History datum szerkesztes optimista + jovo ideju datum tiltas, History unwatch es Mark whole show watched megerosites, Watchlist refresh Simkl modban, Sessions idle poll 12 mp, ContinueMetadata perzisztens cache, sorozat Completed minden epizodot watchednak mutat.
- **Watchlist / Coming up / Details finomitasok**: a Watchlist Simkl modban csak a Simkl `plantowatch` (Plan to Watch) elemeket mutatja; watchlistre tetel `plantowatch`-ot allit, watched/watching jelolesnel a tetel elhagyja a Plan to Watch-ot es eltunik a Watchlistrol (nincs tobb DONE/WATCHING/HOLD/DROPPED szuro a Watchlist kepernyon); a Coming up kizarolag az aktiv Auto-add szabalyok cimeit listazza, a Simkl calendar bejegyzeseket az Auto-add cim imdb/tmdb identitasahoz rendeli es a TMDb/Cinemeta feeddel egyesiti, igy valodi datumok jelennek meg; a Detailsen Simkl modban watched filmnel a dupla Watched blokk eltunik.
- **Elo lejatszas / Continue watching**: a Home Continue watching sora a Jellyfin aktiv lejatszasat (WebSocket + `/Sessions` poll, aktivan 2 mp-enkent, idle 5 mp-enkent) elo idoben jeleniti meg; a monoton helyi ora miatt a ritka/stale szerver-jelentes sem allitja meg a gyurut; filmnel a film cime es runtime + hatralevo ido, epizodnal a sorozat cim, SxxEyy, epizodcim es runtime (Jellyfin epizod-adat, majd TMDb/Cinemeta fallback) latszik; a classic es wall Home is ezt mutatja, a `CONTINUE WATCHING` / `NOW PLAYING` / `PAUSED` / `NEXT UP` feliratokkal.
- **Tesztek**: Simkl parser, auth/gateway, backfill, repository (in-memory Room), continue merge es MediaLiveSync message tesztek.

# 1.0 (code161)

Elso stabil kiadas. A korabbi 1.x fejlesztesi jegyzetek a `docs/HISTORY.md` vegen olvashatok.

## Mi van benne

- **Jellyfin kliens**: bejelentkezes Jellyfin szerverre, konyvtar (filmek, sorozatok), reszletes oldal (hero, tenyek, pontok, szinopszis, szereplok, galeria, hasonlo cimek), lejatszas, nezettseg.
- **Home**: takedown hero (textless poszter, wordmark, ket szintu tenyek, tick-letra), Up next, Coming up, Most anticipated, Recently added, Trending. Az editorial hero a Settings -> Appearance -> Poster hero kapcsoloval valaszthato.
- **Reszletek**: Jellyfin/STAK Stream konyvtar, szezon-poszter rail (textless, ha van), epizodok lenyilo blokkban, parental guide sheet, IMDb / Rotten Tomatoes / Metacritic / Letterboxd pontok, kepvalaszto (poszter, backdrop, logo, evad-poszter, epizod-still; helyi feluliras).
- **Felfedezes es kereses**: TMDb katalogus, okos kereses, emberek oldal, szurok.
- **STAK Server**: Auto-add (sorozat es film), Library approvals, kovetes.
- **Tracking**: sajat naplo, statisztikak.
- **Beallitasok**: kulcsok, Jellyfin, megjelenes, 120 Hz, frosted glass (opcionalis), mentes/restore.
- **STAK Stream plugin** (kulon repo): TorBox konyvtar Jellyfinben, .strm nelkul, direkt CDN lejatszas health-checkelt kapuval.

## Tisztitas ebben a kiadasban

- Torolt holt kod: 16 nem hasznalt fajl (SampleData, regi repository-k, Watching/Tracking kiserleti komponensek, QualityProfilePicker, DirectorsPanel, MediaIntelligenceInsights, TitleManagementPanel, stb.), ~100 nem hivott fuggveny, a debug-only HeroPreviewActivity, 3 elavult harmadik fel font licenc, 1 nem hasznalt drawable, a nem hasznalt flexible-bottomsheet fuggoseg.
- ~490 nem hasznalt import eltavolitva.
- A build szemét (regi APK-k, build konyvtarak, zip, munkafajlok) torolve.
