# Android 1.7.0 / code91 — built-in AIOStreams

Find Sources now provisions a public AIOStreams configuration automatically
and uses it as the default public source. Find Sources remains cached-only.

## 1. Automatic AIOStreams setup

When no AIOStreams configuration exists, the first source search (or the
**Set up automatically** button under Settings → Search sources → AIOStreams)
creates a configuration on Yeb's public instance. The request is
`POST /api/v1/user` with:

- **Comet** (`includeP2P: true`)
- **TorrentsDB** (default providers, P2P)
- **MediaFusion** (`useCachedResultsOnly: false`, P2P)
- 5-second addon timeout
- `resultLimits.global = 200`
- torrent/P2P stream types only; Usenet, HTTP, Live and external types excluded
- **no TorBox service or key**

The returned UUID and generated password are stored in the encrypted device
store. No manifest link has to be copied. The generated configuration is marked
as managed; removing it in STAK also deletes it from the public instance on a
best-effort basis.

A live check against Yeb's returned 200 results for The Dark Knight in about
0.75 s with the 200-result cap. Without that cap the same configuration returned
1017 results in about 5.8 s, so the cap is required for Torrentio-like latency.

## 2. Torrentio becomes the fallback

After successful provisioning, the default Torrentio entry is disabled, not
deleted. It stays visible in Search sources and can be re-enabled manually. If
automatic setup fails, times out, or is cooling down, Torrentio is enabled
automatically for that search and the sheet shows a warning. A failed attempt is
retried at most once per hour; the Settings button forces a retry.

## 3. TorBox stays local

AIOStreams is configured without a TorBox key. STAK checks `checkcached` with
the device's TorBox key, so the public instance never receives it. Torrentio/AIO
results already carry info hashes, so the local check is one batch per 80
results. This is equal to or faster than a server-side cache check for typical
result counts, and avoids the extra trust boundary.

## 4. Private trackers

Seedpool, MidnightScene and OnlyEncodes remain native UNIT3D sources and run in
parallel with AIOStreams. Their automatic hash resolution, episode filtering and
debounced cache checks from 1.6.2 are unchanged.

## 5. Verification

- `:app:testDebugUnitTest` — PASS, 637 tests, zero failures.
- `:app:assemblePreview` — PASS.
- New tests cover the provisioned P2P-only config, the 200-result cap, no
  TorBox service, and managed config persistence.
- The public provisioning/search path was exercised once against Yeb's with a
  temporary configuration, then deleted.
- Preview artifact: `app.stak.nativeapp.parity`, versionName `1.7.0`,
  versionCode `91`, SHA-256
  `CB4E0244F08BFE7C17C048B1254E8F83194BD4DCABBB949AF132FEF9903FE892`.
  Contributor debug-signed preview at
  `app/build/outputs/apk/preview/app-preview.apk`; not the owner-signed
  official release.

Limitations: public-instance availability, rate limits and addon changes remain
outside the app's control; a failed provisioning falls back to Torrentio. The
AIOStreams configuration is per-user and is not shared. Cached-only acquisition
and the TorBox mutation guards are unchanged.
