# Android 1.6.0 / code88 — AIOStreams and private trackers

Find Sources now combines Stremio addons, Torznab indexers, direct UNIT3D
trackers and an AIOStreams instance. Results remain TorBox-cache-only: every
candidate still passes `checkcached` and is rechecked when it is added.

## 1. AIOStreams as a built-in source

Settings → Search sources → **AIOStreams** connects a public (or self-hosted)
instance without installing an addon. The setup flow opens the instance's
`/stremio/configure` page; after the configuration is saved, its manifest link
is pasted once. STAK extracts the `uuid`/`encryptedPassword` pair from
`/stremio/<uuid>/<password>/manifest.json` and calls the instance's REST search
API (`/api/v1/search`, Basic auth) directly. No WebView, no manifest addon and
no separate AIOStreams app are involved.

Presets: Yeb's (recommended public instance), ElfHosted and a custom address.
The parsed result supplies the info hash, size, seeders, indexer/addon,
resolution, visual/audio tags and languages. The instance's own `cached` flag is
never trusted as proof; TorBox verification remains authoritative.

Private tracker credentials must not be entered on a public AIOStreams
instance. Those trackers belong in the native private-tracker sources below.

## 2. Generic private trackers (UNIT3D)

Settings → Search sources → **Private trackers** supports any UNIT3D site with
an API key (My Settings → API Key), with presets for Seedpool, MidnightScene and
OnlyEncodes. The client uses `/api/torrents/filter` with `perPage=100`, sorts by
seeders and asks for the IMDb/TMDb/TVDB ids plus season/episode.

The hash is taken from `info_hash` or `magnet_link` when the tracker exposes it,
so those results go straight to the TorBox cache check and are added as a magnet.
Only when neither is present is the original private `.torrent` fetched from
`download_link`; its RSS key is treated as a secret and never used in identity
strings or messages. API keys are stored in the encrypted device store.

## 3. Speed

- Providers run in parallel: addons, Torznab, UNIT3D and AIOStreams all start at
  once and publish partial results as they answer.
- Per-provider deadlines (25–35 s) keep one slow source from hiding the results
  of the others.
- Torznab capabilities are cached for 24 hours; an explicit Test forces a fresh
  read.
- Hash-first results skip torrent metadata downloads.
- TorBox cache answers are memoized for five minutes in a session; adding still
  rechecks the cache first.
- Stremio addon concurrency is six with a 20 s call timeout.
- Find Sources shows a compact per-provider progress line while searching.

## 4. Unchanged

- Find Sources is still cached-only; no uncached result can be added.
- Explicit add consent, mutation reservations, duplicate-add guards and the
  fresh `checkcached` confirmation are unchanged.
- Auto-add continues to use the sources configured on STAK Server, not these
  app-side sources.
- Ranking remains the existing resolution → source tier → HDR/DV → audio →
  cached order. TRaSH Guides and TorrentLeech are not part of this release.

## 5. Verification

- `:app:testDebugUnitTest` — PASS, 631 tests, zero failures.
- `:app:assemblePreview` — PASS (minified preview build).
- Preview artifact: `app.stak.nativeapp.parity`, versionName `1.6.0`,
  versionCode `88`, SHA-256
  `74B7E6D5F0E6AF2E0BF97C07D732DE9D293E3F6FB27E02551C1C34D998FA35DD`.
  This is the contributor debug-signed preview at
  `app/build/outputs/apk/preview/app-preview.apk`, not the owner-signed
  official release.
- New fixtures cover UNIT3D hashes/magnets/download-only rows, wrong IMDb ids,
  AIOStreams manifest parsing and parsed-file mapping.

Limitations: fixture tests do not prove a live tracker or public AIOStreams
instance integration. Real API keys, instance availability and rate limits must
be checked on a phone. No live TorBox additions or deletions were used as tests.
