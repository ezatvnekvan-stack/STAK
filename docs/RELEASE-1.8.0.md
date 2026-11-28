# Android 1.8.0 / code92 — simplified search sources

Find Sources now searches **Torrentio plus Torznab indexers only**. The
AIOStreams integration, the native UNIT3D tracker connections and all custom
Stremio addons are removed.

## 1. Search sources

Settings → Search sources now contains:

- **Torrentio** — built in, always enabled. A previously configured Torrentio
  URL is kept when it is still a Torrentio entry; otherwise the default
  `https://torrentio.strem.fun/manifest.json` is used.
- **Torznab indexers** — the existing add/configure/test/remove flow, including
  the 24-hour capabilities cache.

There is no AIOStreams card, no Private trackers card and no “Add another
addon” action.

## 2. Removal and migration

- `AioStreamsSources.kt`, `AioStreamsProvisioner.kt`, `AioStreamsSettings.kt`,
  `Unit3dSources.kt`, `Unit3dSourcesSettings.kt` and their tests are deleted.
- The first start removes the local `aio_streams_v1`,
  `unit3d_trackers_v1` and `aio_provision_attempt` values.
- The addon store is pruned to exactly one enabled Torrentio entry. Every other
  stored Stremio addon is deleted. This is a deliberate destructive migration.
- An AIOStreams configuration already created on a public instance is not
  deleted by this migration; only the local credentials are removed. The remote
  configuration remains until it is removed on that instance.
- Torrentio is re-enabled even if the 1.7.0 AIO setup had disabled it.

## 3. Acquisition behavior

- Find Sources remains cached-only.
- Torrentio results carry info hashes, so the TorBox cache check stays a single
  80-hash batch (or a few batches for large result sets).
- Torznab hashless results keep the 1.6.2 metadata handling: episode/pack
  filtering before metadata resolution, debounced cache checks, automatic
  first-pass resolution and one retry for torrent metadata failures.
- Private trackers are reached only through Torznab (for example a local
  Prowlarr or Jackett). The native API-key UNIT3D path is gone.

## 4. Verification

- `:app:testDebugUnitTest` — PASS, 624 tests, zero failures.
- `:app:assemblePreview` — PASS.
- Removed tests for AIOStreams provisioning/config and native UNIT3D; existing
  Torznab, source identity, cache-session, episode-filter and metadata tests
  remain green.
- Preview artifact: `app.stak.nativeapp.parity`, versionName `1.8.0`,
  versionCode `92`, SHA-256
  `F214888664AC93E1C633587A2A06C34D151821EDEF04089368C19F705601C341`.
  Contributor debug-signed preview at
  `app/build/outputs/apk/preview/app-preview.apk`; not the owner-signed
  official release.

Limitations: there is no public multi-addon aggregation and no automatic public
fallback beyond Torrentio. Torznab needs a reachable indexer manager and its API
key. Existing remote AIOStreams configurations are not cleaned up remotely.
