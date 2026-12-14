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
