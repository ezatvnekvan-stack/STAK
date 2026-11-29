# Source probe — measuring candidate providers before they reach the UI

The Find Sources stack currently leans on Torrentio. Before replacing it with direct, account-free
providers, the candidates are measured on a fixed question bank with the same matcher and the same
tier rules the app will use. Nothing of this is wired into the UI yet.

## Providers

| id | endpoint | shape |
| --- | --- | --- |
| `knaben` | `POST https://api.knaben.org/v1` | meta index over many public trackers (TPB, Nyaa, …); `query`, `order_by=peers`, `size` |
| `apibay` | `GET https://apibay.org/q.php?q=` | The Pirate Bay JSON; `name`, `info_hash`, `seeders`, `size`, sometimes `imdb` |
| `torrentscsv` | `GET https://torrents-csv.com/service/search?q=` | DHT aggregate; `infohash`, `name`, `size_bytes`, `seeders` |

`eztv` was evaluated and **removed**: `eztv.re` answers with a 301 to another host and the `imdb_id`
filter is ignored (it returns the latest feed), so it contributed zero matches.

**apibay needs a browser User-Agent.** With OkHttp's default UA the host accepts the connection but
never sends a body (12 s read timeout); with a Chrome UA the same query returns in ~30 ms.

## Contract

`SourceProvider.search(client, query)` returns `ProviderRelease(provider, name, infoHash, sizeBytes,
seeders, imdb?, season?, episode?)`. The client is injected: the app passes
`HttpNetwork.derived{...}`, the JVM probe a plain `OkHttpClient`, so the providers need no Android.

`ProviderQuery.searchText()` decides what a provider is asked for: `Title SxxExx` for an episode,
`Title Sxx` for a pack, `Title Year` for a film. Asking Knaben for "The Boys 2019" returns season
packs; asking for "The Boys S04E01" returns the episode — the probe measures the query shape, not
only the provider.

## Matching and tiers

- `providerMatches` requires the normalised release name to **start** with the normalised title (so
  "Planet Dune" never answers "Dune"), the year for films, and the requested season/episode for
  series (a single episode never answers a pack request).
- `releaseTier`: T1 = 2160p REMUX, T2 = 2160p WEB-DL/BluRay, T3 = 1080p REMUX/WEB-DL, T4 = the rest,
  0 = cam/ts/3d. Facts come from the name only; an unknown stays unknown.
- `TRUSTED_GROUPS` is a small TRaSH-derived list (FGT, FraMeSToR, BHDStudio, PmP, 3L, TayTo, NTb,
  FLUX, playWEB, …), used as an informational metric, never to hide a result.

## Running it

```
New-Item app/build/probe.enabled            # opt in
.\gradlew.bat :app:testPreviewUnitTest --tests "*SourceProbeTest*" --console=plain
Remove-Item app/build/probe.enabled          # opt out again
```

The test is skipped unless `app/build/probe.enabled` exists. It is a file rather than an environment
variable on purpose: test workers inherit the Gradle daemon's environment, so a variable set later in
a shell is not a reliable switch. It writes
`app/build/reports/source-probe.md`: a per-title table (tier, group, resolution, size, seeders,
provider, release) and a summary.

## Result, 2026-11-29 (16 titles: 8 films, 6 episodes, 2 packs)

| metric | value |
| --- | --- |
| coverage (≥1 match) | 16 / 16 |
| has T2+ | 15 / 16 |
| has T1 (films only) | 6 / 8 films; 0 / 6 episodes (expected: episode remuxes are rare) |
| trusted group in top 5 | 10 / 16 |
| p95 latency | knaben 466 ms · apibay 26 ms · torrentscsv 64 ms |

Matches contributed: knaben 936, apibay 88, torrentscsv 81. Knaben carries the result set; apibay and
Torrents-CSV add hashes Knaben does not have, and both are cheap.

## Next

Wire the providers into `SourceSearch` (behind the existing Torrentio switch), show the provider,
the tier stamp and the group on each release row, and keep the cached-only check unchanged. The
probe stays as the regression harness: any provider or matcher change is re-measured before release.
