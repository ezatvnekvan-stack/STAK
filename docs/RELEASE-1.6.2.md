# Android 1.6.2 / code90 — faster private-tracker results

This build changes how hashless UNIT3D results are resolved. Find Sources stays
cached-only.

## 1. No more eight-at-a-time checks

The manual “Check next” flow was the visible symptom: a hashless private-tracker
result cannot be checked until its `.torrent` metadata is downloaded and its
info hash computed. The verifier now resolves matching hashless releases
automatically, up to 100 releases or 20 seconds per search, and publishes each
cached result as soon as it is confirmed. The remaining button is only a
fallback when that bound is reached.

## 2. Only the selected episode or pack

For a series episode, only releases whose name matches that `SxxExx` (or `xEE`)
identity are metadata-resolved. Season packs are excluded in episode mode and
individual episodes are excluded in pack mode. A 31-result season 2 episode no
longer downloads metadata for unrelated episodes and packs.

## 3. Batched cache checks

Previously every completed metadata result triggered a separate `checkcached`
request. A short debounce now coalesces results (150 ms) so a group of six
produces one cache check instead of six. Torrentio/AIOStreams results keep their
single-hash-batch fast path.

## 4. More resilient torrent metadata

- The strict MIME check is gone: a response is accepted when it contains valid
  bencoded torrent data, so `application/force-download`, `binary/octet-stream`
  and similar tracker headers no longer hide results.
- One retry after 600–750 ms for I/O errors, 408, 429 and 5xx responses.
- Two concurrent metadata downloads per UNIT3D tracker, six globally.

## 5. Verification

- `:app:testDebugUnitTest` — PASS, 635 tests, zero failures.
- `:app:assemblePreview` — PASS.
- New tests: episode-identity matching, selected-episode metadata filtering,
  batched cache checks, and the existing progressive-publication test.
- Preview artifact: `app.stak.nativeapp.parity`, versionName `1.6.2`,
  versionCode `90`, SHA-256
  `9C4A6E560EB6D5D5E02A17B82E0F6A250B739D436696D689AA97B62851F07C31`.
  Contributor debug-signed preview at
  `app/build/outputs/apk/preview/app-preview.apk`; not the owner-signed
  official release.

Limitations: the 100-release/20-second bound can still leave a “Check remaining”
button for very large result sets. A release that is genuinely not cached on
TorBox cannot be shown in cached-only mode. Live tracker responses still depend
on the entered API keys and tracker rate limits.
