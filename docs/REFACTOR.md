# Refactor roadmap

The goal is not a rewrite: the app works, and every step below has to end with a green build, a
working APK and no behaviour change. Each stage is independently useful and can be stopped at any
point.

Status: **1 done, 2 started (sources slice), 3 started (sources screen, the reference pattern),
4 done, 6 done.** Stages 2, 3 and 5 continue incrementally.

## 1. Safety net — done

- Git history exists again (a previous session overwrote `MainActivity` with no way back).
- `verify.ps1` is the developer loop: `testPreviewUnitTest` + `assemblePreview`, then it prints the
  test count, the APK path/size, `versionName`/`versionCode` and the SHA-256. It also warns when the
  top `CHANGELOG.md` entry does not match the build.
- Release exports stay in `build-update.ps1` (certificate pinning, cloud validation). Do not merge
  the two scripts: `verify.ps1` must run without signing material or cloud configuration.

## 2. Settings seam — in progress

`NativeRuntime.settings` stays the single composition root: it is one assignment in the activity and
127 tests already swap it for a namespaced store. Rewriting that injection model would touch every
test for no functional gain, so the seam moves *in front of behaviours* instead:

- A feature takes a narrow interface with a default implementation built from the store.
- Pure rules (labels, ordering, guards) become free functions next to that interface and are tested
  with fakes, no Android.

Done: `SourceSettings` / `StoredSourceSettings`, `sourcesSummary`, `sourcesReady`,
`enabledIndexers`, `NO_SOURCE_ENABLED`, used by `SourceSearch`, `SourcesSettings`,
`TorznabSourcesSettings`, the Sources card and the setup screen.

Next slices, in this order: `AcquisitionSettings` (TorBox key/cached policy) → `LibrarySettings`
(Jellyfin connection) → `CatalogSettings` (TMDb/ratings providers) → `PlaybackSettings`.

## 3. Logic out of composables — ongoing, screen by screen

77 screens, 13 view models: most screens run IO and business rules inline (`rememberCoroutineScope`,
`withContext(Dispatchers.IO)` inside composables). Each converted screen gets a `UiState` +
`StateFlow` holder and pure tests.

The reference implementation is the sources screen: `SourcesUiState` + `SourcesPresenter`
(`ui/screens/SourcesState.kt`) own the switch state, the status copy, the read failure and the refused
write; the composable only keeps the coroutine that runs the blocking write on `Dispatchers.IO`.
`SourcesPresenterTest` covers it with a fake `SourceSettings`. Copy that shape.

Order by pain: `FindSourcesSheet` (filters, sorting, add flow), `TitleViewModel`, `AccountScreen`
sections, `LibraryScreen`, `HomeScreen`. Settings screens last: they are mostly forms.

## 4. Palette — done (ratchet)

`ui/theme/Color.kt` is the only file allowed to define literal colours. Common literals were replaced
with tokens (`StakSurface`, `StakSurface2`, `StakCardTint`, `StakHairline`, `StakSuccess`,
`StakBackground`, ...) with identical ARGB values, so nothing changed visually.
`PaletteBudgetTest` caps the remaining literals at 118 and may only be lowered: a new
`Color(0x...)` in a screen fails the build until it becomes a token.

## 5. Package structure — not started

`data/` is 103 flat files and `ui/screens/` is 77. Moving them is mechanical but produces a large
diff, so it happens last, in small groups, with the tests as the safety net. Intended groups:
`data/net`, `data/settings`, `data/catalog`, `data/library`, `data/acquisition`; `ui/screens` by
feature. No Gradle module split: the 1–2 minute build does not justify it.

## 6. Documentation and version — done

- `AGENTS.md` no longer hardcodes a version; `app/build.gradle.kts` is the single source and
  `verify.ps1` reports drift.
- `docs/ARCHITECTURE.md` was corrected where it contradicted the current app (Hanken Grotesk, the
  dot-matrix background).
- Development workflow (build, seams, palette rule) lives in `docs/ARCHITECTURE.md`.

## What is deliberately not part of this

Compose navigation rewrite, Hilt or another DI framework, a Gradle module explosion, and any change
that cannot be installed on the phone at the end of the session.
