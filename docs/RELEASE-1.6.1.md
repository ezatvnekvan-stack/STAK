# Android 1.6.1 / code89 — private-tracker IMDb fix

This is a bug-fix build on top of 1.6.0. Find Sources remains cached-only.

## 1. The leading-zero IMDb bug

UNIT3D returns `imdb_id` as an integer (`468569`), while STAK compared it with
the raw IMDb suffix from the query (`tt0468569` → `"0468569"`). Every result
whose IMDb id starts with zero was therefore discarded after a successful
search. That is why a popular title such as **The Dark Knight** (`tt0468569`)
showed `0 cached` / “No cached releases” with no warning.

The comparison now parses both sides as numbers, and the search request sends
the numeric IMDb id without leading zeros. Seedpool and MidnightScene results
are accepted again.

## 2. Tracker diagnostics

- The private-tracker editor has a second button, **Test search**, which calls
  `/api/torrents/filter?perPage=1` instead of only `/api/user`. A successful
  account test now no longer hides a broken search endpoint.
- The Find Sources counter shows both values, for example
  `0 cached · 32 found`. The empty state explains when releases were found but
  none are confirmed in the TorBox cache.
- `CachedSourceSnapshot.found` carries the raw candidate count without exposing
  uncached rows; the cached-only data contract is unchanged.

## 3. Hashless private metadata

Seedpool/MidnightScene (UNIT3D 9.x Meilisearch results) usually return no usable
`info_hash`, so STAK must fetch the original `.torrent` to learn it. The first
automatic metadata pass is now up to 24 releases (previously 8), with two
concurrent metadata requests per UNIT3D tracker and six globally. Cached results
still appear progressively; the remaining releases stay behind “Check next”.

## 4. Verification

- `:app:testDebugUnitTest` — PASS, 632 tests, zero failures.
- `:app:assemblePreview` — PASS.
- New regression: `tt0468569` + `imdb_id: 468569`.
- Preview artifact: `app.stak.nativeapp.parity`, versionName `1.6.1`,
  versionCode `89`, SHA-256
  `C206D1A3A629B13C5CF6C3064E4E387C2FC6EA8564130D1B0F74380D4ECF6930`.
  Contributor debug-signed preview at
  `app/build/outputs/apk/preview/app-preview.apk`; not the owner-signed
  official release.

Limitations: the fix addresses the search/parse failure proven by The Dark
Knight. It does not make an uncached private-tracker release addable. Live
tracker responses still depend on the entered API keys; the Test search button
validates the endpoint, not whether a particular title exists on that tracker.
