# STAK Server 1.2.3

Egy Docker-konténer a korábbi `stak-watch` és `stak-library-filter` helyett.
A Zurg és a Jellyfin továbbra is a meglévő szolgáltatásod marad.

## Mit végez?

- Sorozat Auto-add a meglévő szabályokkal, kizárólag frissen igazolt TorBox-cache alapján.
- Közvetlen, folyamaton belüli átadás a rendezőnek, külön filter URL/token nélkül.
- A STAK-ból jóváhagyott **filmek és sorozatok** rendezése.
- Egy sorozat → egy azonosított sorozatmappa → `Season 01`, `Season 02` stb.
- Külön epizódfájlokat tartalmazó csomagok epizódonként kerülnek a megfelelő évadba.
- Egy fájlban lévő több epizód egyetlen, `S01E01-E02` nevű hivatkozás marad.
- Filmek saját cím/év/provider-azonosítós mappába kerülnek. Több, bizonytalan főfilmet nem találgat össze.
- A kapcsolódó feliratok megmaradnak. A minták és trailerek nem lesznek fő epizódok.
- Rendezés után Jellyfin-scan, csak ellenőrzött Jellyfin-könyvtárútvonalak mellett.
- Eredeti videók mozgatása, átnevezése, másolása vagy megnyitása nélkül: a szerver hivatkozásokat készít.

Példa:

```text
movies/A Film (2026) [imdbid-tt1234567]/A Film (2026) [imdbid-tt1234567] - abcdef12 2160p.mkv
shows/A Series (2026) [imdbid-tt7654321]/Season 01/A Series S01E01 [stak-abcdef12 2160p].mkv
```

A szabványos struktúra a [Jellyfin dokumentációját](https://jellyfin.org/docs/general/server/media/shows/) követi.
A több minőségben meglévő ugyanazon epizód külön, azonosítható verzió marad. Nincs automatikus minőségcsere vagy törlés.

## Meglévő két szolgáltatás összevonása

Linuxon Python 3 és Docker Compose szükséges. A meglévő konténerek neve legyen `stak-watch`, `stak-library-filter`, `jellyfin`.
**Ne töröld a régi mappákat, konténereket vagy adatbázisokat.** A migráló ezekből dolgozik.

1. Csomagold ezt a könyvtárat `~/stak-server` alá. A kész privát `.env` és `torznab.json` fájlokat nem kell kézzel másolni.
2. Előkészítés:

```bash
cd ~/stak-server
sudo python3 migrate.py prepare
```

Ez a Dockerből kiolvassa a meglévő beállításokat, ellenőrzi az azonos TorBox-fiókot,
600-as jogosultságú beállításokat és ellenőrzött SQLite-mentéseket készít, majd felépíti az új képet.
**A régi szolgáltatásokat még nem állítja le, és a médiakönyvtárat nem rendezi át.**

3. Rendezési terv, videófájlok módosítása nélkül:

```bash
docker compose run --rm --no-deps -T stak-server python -m server.admin plan
```

A `sudo` a régi, privát adatfájlok olvasásához kell; az új beállítások a bejelentkezett felhasználód tulajdonában maradnak.

A `ready` sorok rendezhetők. A `needs_attention` soroknál hiányzik egy értelmezhető epizódszám vagy egyértelmű forrás; meglévő hivatkozásaik megmaradnak. Az új Android-frissítés
a korábbi STAK-hozzáadások eltárolt médiaazonosítóit is át tudja adni.
A terv a másolt adatbázisokat dúsíthatja az ismert watcher-azonosítókkal; nem ad hozzá torrentet és nem készít médiahivatkozásokat.

4. Átállítás:

```bash
sudo python3 migrate.py apply
docker compose exec -T stak-server python -m server.admin status
```

Az `apply` a mentés idejére leállítja a Jellyfint, teljes privát `/config`-mentést készít,
majd újraindítja. Utána leállítja a két régi szolgáltatást, azok legfrissebb adatbázisát ismét
ellenőrzötten átmásolja, és elindítja az egyetlen `stak-server` konténert.
Sikeres indulás után a régi konténerek automatikus újraindítását kikapcsolja, de nem törli őket.

A Jellyfin jelenlegi Docker-volume sorait nem kell átírni: a rendező ugyanazt a dedikált kimeneti mappát használja.
Csak a saját adatbázisában nyilvántartott hivatkozásokat cseréli le. A megszakított átrendezéshez helyreállítási napló tartozik.

## App

A mellékelt Android-frissítés: STAK 1.2.0 / code60, eredeti alkalmazásazonosítóval és aláírással.
Frissítésként telepítsd, ne töröld az alkalmazást.

- A korábbi 8055-ös watcher-cím tovább működik.
- A korábbi 8787-es filter-cím átmenetileg ugyanabban az egy konténerben elérhető, a régi tokennel.
- A közös párosításhoz a meglévő Auto-add beállításban mentsd a STAK Server címét és a meglévő watcher-tokenedet.
  Az app a rendező csatlakozását is ehhez állítja. Nem kell új tokeneket vagy szolgáltatási API-kulcsokat létrehozni.
- Új appban a szerveren létrejött jóváhagyások is megjelennek a Library access listában.
- Az app a jóváhagyott tartalmak médiaazonosítóit átadja; a csak metaadatot frissítő kérés nem hagy jóvá újra visszavont elemeket.

Az egyetlen új szervercím: `http://LAPTOP_IP:8055`. A könyvtár API-ja ezen belül `library/` alatt található.
A régi kompatibilitási port később kikapcsolható: `STAK_LEGACY_FILTER_PORT=` és `docker compose up -d --force-recreate`.

## Következő szerverfrissítés

Az új fájlokat ugyanebbe a könyvtárba bontsd ki, majd:

```bash
sh update.sh
```

Ez nem írja felül a saját `.env`, `torznab.json` és `data` fájljaidat. Mindkét adatbázisról WAL-t is tartalmazó mentést készít.
A Docker újraindításkor automatikusan indítja a szolgáltatást. Teljes laptopkikapcsolás vagy Zurg/TorBox-kimaradás alatt természetesen nem dolgozhat.

## Visszaállás

```bash
sudo python3 migrate.py rollback
```

A legfrissebb watcher-napló és jóváhagyások visszakerülnek a régi szolgáltatásokhoz, így nem egy elavult
mentésből indulnak újra a TorBox-hozzáadások. A régi filter visszaépíti a korábbi hivatkozási struktúráját.
Ez **nem** állítja vissza automatikusan a Jellyfin teljes konfigurációját.

## Nézési adatok és korlátok

A STAK beállításait és történeti megfigyeléseit nem töröljük. A szerver nem állít watched/unwatched állapotot.
**A Jellyfin a megváltozott útvonalakhoz új elem-ID-t rendelhet; a régi nézettség automatikus összekapcsolása nem garantálható.**
Ezért készül a teljes Jellyfin-konfiguráció mentése a `data/backups/*-jellyfin-config.tar.gz` fájlba.
Ha szükséges, a Jellyfin leállítása mellett ebből visszaállítható a régi konfiguráció; ez azóta keletkezett Jellyfin-változásokat is visszavonhat.
Ne töröld a mentést a sikeres ellenőrzés előtt.

Nem azonosítunk filmet/sorozatot pusztán hasonló név alapján. A rendezéshez nem kötelező IMDb/TMDB-azonosító: a jóváhagyott tartalmak tisztított címmel és explicit epizódszámokkal is automatikusan rendeződnek. Az Identify opcionális pontosítás. A hibás fájlnévből nem készül találgatott epizód.

A `.env`, `torznab.json`, `migration.json`, `data/` és a Jellyfin-mentés privát; ezeket soha ne töltsd fel GitHubra.

## 1.2.1 — Jellyfin-hitelesítés javítása

Az útvonalak ellenőrzése és az automatikus scan most a támogatott Authorization: MediaBrowser Token fejlécet használja, a watcherhez hasonlóan. A régi X-Emby-Token fejlécet a Jellyfin 12 alapból letiltja. A meglévő Jellyfin-kulcs, szabályok és jóváhagyások megmaradnak. Már összevont 1.2.0 szervernél csak a csomagot bontsd ki a meglévő mappába, majd sh update.sh; az átállító nem szükséges újra. Android-frissítés ehhez a javításhoz nem kell.

Hivatalos változás: https://jellyfin.org/posts/jellyfin-release-12.0/#http-api

## 1.2.2 — automatikus rendezés, kézi azonosítás nélkül

A hiányzó IMDb/TMDB-kód többé nem akadályozza a jóváhagyott filmek és sorozatok rendezését. A meglévő pontos azonosítók megmaradnak; új azonosítót nem találunk ki.

- A tiszta cím leválik a weboldal-előtagokról, release- és technikai jelölésekről.
- Egy sorozat külön torrentekben érkező részei közös sorozat- és évadmappába kerülnek.
- Az évszám megjelenik, ha megállapítható; a 2160p felbontás nem számít évnek.
- A meglévő és az új jóváhagyásokat is kezeli, ismeretlen kategóriánál a szokásos sorozatjelöléseket felismeri.
- Az aláhúzásos vagy tagolt epizódszámok, valamint az explicit Season 01 mappában lévő Episode 02 fájlok is működnek.
- Az eredeti film/sorozat fájlja marad a helyén; csak a saját hivatkozások rendeződnek át.

Már futó STAK Server esetén: csomag kibontása a meglévő könyvtárba, majd `sh update.sh`. Az app és a beállítások maradnak; ismételt migráció nem szükséges.


## 1.2.3: téves többepizódos felismerés javítása

Az epizódszám után álló, például e5dbdc39 kezdetű torrentazonosítót a Jellyfin E05-ként értelmezhette. Az új név:

`The Leftovers S03E01 [stak-e5dbdc39 1080p].mkv`

A valós többepizódos jelölés megmarad: `S03E01-E02 [stak-e5dbdc39 1080p].mkv`.
A meglévő jóváhagyások a következő sikeres rendezési ciklusban automatikusan átállnak; nem kell eltávolítani/újra hozzáadni a torrenteket. Csak a nyilvántartott epizód- és feliratlinkek neve változik; filmek neve, eredeti videók, mappák, tokenek, szabályok nem változnak. Bizonytalan forrás vagy ütközés esetén a korábbi linkek megmaradnak. A második ciklus már nem nevez át és nem kér új scan-t.

A frissítés előtt legyen aktuális Jellyfin /config mentés, mert az új epizódfájlnevek miatt új Jellyfin-elem-azonosítók keletkezhetnek. A STAK nem ír watched állapotot. Az update.sh továbbra is ellenőrzött SQLite-mentést készít.

Frissítés után először várd meg a könyvtárvizsgálat végét. Ha a hibás összefűzött címek maradnak, csak az érintett sorozaton kérj teljes metaadatfrissítést. Több teljes scan indítása nem gyorsítja a folyamatot. Ehhez a javításhoz új Android APK nem szükséges.

## Queue, manual import és önellenőrzés (1.3.0)

A szerver most már nem csak elakad, hanem meg is mondja, mi a teendő. Az adatbázis
indításkor magától migrál (az `approvals` tábla `reason`/`updated` oszlopot kap, létrejön
a `file_mappings` tábla); kézi lépés nem kell.

- Minden jóváhagyás **stabil okkóddal** tér vissza: `source_mapping`, `duplicate_filenames`,
  `needs_type`, `needs_episode`, `ambiguous_episode`, `multiple_movie_files`, `no_main_video`,
  `waiting_completion`, `torrent_missing`, `mount_unavailable`, `collision`, `hash_mismatch`.
- `GET /library/v1/queue` – minden várakozó vagy elakadt elem az okkal és időbélyeggel.
- `POST /library/v1/approvals/{id}/retry` – azonnali újraellenőrzés.
- `GET /library/v1/approvals/{id}/candidates` – a kiadásban talált videófájlok (méret,
  kikövetkeztetett évad/epizód) akkor is, ha az automatikus párosítás bizonytalan.
- `POST /library/v1/approvals/{id}/resolve` – `{"file": "...", "season": 1, "episode": 2}`
  vagy `{"files": [...]}` egy teljes évadcsomaghoz. A döntés a `file_mappings` táblába
  kerül, így ugyanaz a kiadás soha többé nem kérdez; a tervező ezután ezt használja.
- `GET /library/v1/selftest` – ellenőrzőlista: forrás mount, írási jog, adatbázis,
  TorBox kulcs, Jellyfin elérés, szabad hely.

A biztonsági szabályok változatlanok: nincs találgatás, nincs automatikus törlés, a média
read-only. A manuális hozzárendelés csak metaadat; a szimlink továbbra is a megszokott
módon készül, és a meglévő linkek csak sikeres ellenőrzés után cserélődnek.

### Film követés (1.3.0)

A sorozat-szabályok mintájára **film is követhető**: a szabályban `kind: "movie"`,
a `series.imdb` a film IMDb-azonosítója. A szerver egy „pszeudo-epizód” sorral
(S00E01) tartja nyilván, és ugyanazt a cached-only, minőségprofilos, megerősítéses
hozzáadást használja. A jóváhagyás `type="movie"`, a rendező a meglévő `movies/`
útvonalra készít szimlinket.

- A film-keresés a beállított Stremio addonokat (`/stream/movie/<imdb>.json`) és
  Torznab indexereket (`t=movie`) használja. Epizód-marker nincs, ezért a
  jelölt-ellenőrzés a **cache + minőség + méret + nyelv** szabályokra épül.
- 4K-first: 1080p a beállított várakozási ablak után fogadható el.
- Csak igazolt cache-elt kiadás megy fel; nincs automatikus törlés; a film a
  Jellyfin indexelés után jelenik meg (a szervező ugyanúgy dolgozik).
- Ha egy film-torrentben több videó van, az a szervezőnél „multiple movie files”
  okkal a queue-ba kerül, és a manuális importhoz lehet nyúlni.

### Forrás-egészség, kvóta és élő események (1.3.0)

- **Forrás-egészség + backoff:** addononként/indexerenként számoljuk a sikert és a hibát
  (`source_health` tábla). Sorozatos hiba után a forrás kimarad, növekvő várakozással
  (60 s → 5 → 15 → 30 → 60 perc), siker esetén azonnal visszatér. A `/v1/diagnostics`
  `sources` mezője kiadja az állapotot. Egy rossz indexer nem lassítja az egészet.
- **TorBox kvóta:** a `/v1/status` `quota` mezője 5 percre cache-elt tárhely-snapshotot ad,
  ha a fiók-végpont azt jelenti. Ismeretlen érték **soha nem blokkol** egy hozzáadást.
- **SSE élő események:** `GET /library/v1/events/stream` (`text/event-stream`) 30 másodperces
  szeletekben tolja az új eseményeket, `id:` sorokkal (`Last-Event-ID` újracsatlakozáshoz),
  közben 3 s-onként szívverés. Az app az Auto-add képernyőn élesben frissül, hiba esetén
  visszaesik a normál lekérdezésre.

### Párosítás kóddal

Nem kell a tokent kézzel másolgatni:

```bash
docker compose exec stak-server python -m server.admin pair
# {"code": "ABCD-EFGH", "expiresInSeconds": 600, "port": 8055, ...}
```

Az appban: Settings → STAK Server → „Or pairing code” → kód → **Pair**. A szerver a kódért
cserébe átadja a tokent (`POST /v1/pair`). A kód **egyszer használható**, 10 perc után lejár,
és per-IP próbálkozás-korlát védi (8 kísérlet/perc). A token bemásolása továbbra is működik,
ha valaki azt preferálja.
