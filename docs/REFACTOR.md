# Refactor roadmap

The goal is not a rewrite: the app works, and every step below has to end with a green build, a
working APK and no behaviour change. Each stage is independently useful and can be stopped at any
point.

Status: **all six stages done.** Stages 2 and 3 keep their shape for new code (narrow interfaces,
state holders); stage 5 is complete for `data/`.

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

Converted so far, each with a plain JVM test:

| Screen | State file | What moved out |
| --- | --- | --- |
| Search sources | `SourcesState.kt` | switch state, status copy, save failure |
| Find Sources | `FindSourcesState.kt` | release counter, empty state, provider progress, filter counts, remaining copy |
| Auto-add sheet | `AutoAddState.kt` | follow state, start season, skipped seasons, profile label, action label |
| Title | `TitleState.kt` | initial season/episode, missing seasons, source fingerprint, refresh/interrupt rules, request filter |
| Settings | `AccountState.kt` | TorBox/Jellyfin row copy and ok state, card summary, top-bar title |
| Library | `LibraryState.kt` | count line, empty state, watched percent, row meta, versions label, sync state |
| Home | `HomeState.kt` | Up next state machine, placeholder copy, shelf slot rules |

Remaining candidates are mostly forms (`ProviderSettings`, `QualityProfileSettings`,
`TrackingSettings`, `TorBoxScreen`) where the inline logic is validation; convert them when a bug or a
change touches them rather than in one sweep.

## 4. Palette — done (ratchet)

`ui/theme/Color.kt` is the only file allowed to define literal colours. Common literals were replaced
with tokens (`StakSurface`, `StakSurface2`, `StakCardTint`, `StakHairline`, `StakSuccess`,
`StakBackground`, ...) with identical ARGB values, so nothing changed visually.
`PaletteBudgetTest` caps the remaining literals at 118 and may only be lowered: a new
`Color(0x...)` in a screen fails the build until it becomes a token.

## 5. Package structure — done

`data/` went from 103 flat files to nine subpackages (`net`, `settings`, `cloud`, `catalog`,
`library`, `acquisition`, `tracking`, `rules`, `db`) plus nine shared files in the root. The move was
scripted (declaration scan, package rewrite, import repair) and then fixed by hand for the two name
collisions (`activityDays` lives in both `data` and `data.tracking`; `TrackingOverview` has a UI
twin). Behaviour is unchanged: 678 tests green, the APK installs and the app is verified on the
phone.

`ui/screens` deliberately stays flat: screens are already named per feature and are reached through
`Dest`, so grouping them would add imports without improving navigation. `docs/ARCHITECTURE.md` has
the package table; new code goes into the matching subpackage.

Rules that keep it that way: a new data file goes into the subpackage that owns its responsibility,
`data` root only holds shared models and the composition root, and a name that exists in both a data
and a UI package gets a distinct name instead of a second overload set.

## 6. Documentation and version — done

- `AGENTS.md` no longer hardcodes a version; `app/build.gradle.kts` is the single source and
  `verify.ps1` reports drift.
- `docs/ARCHITECTURE.md` was corrected where it contradicted the current app (Hanken Grotesk, the
  dot-matrix background).
- Development workflow (build, seams, palette rule) lives in `docs/ARCHITECTURE.md`.

## What is deliberately not part of this

Compose navigation rewrite, Hilt or another DI framework, a Gradle module explosion, and any change
that cannot be installed on the phone at the end of the session.

## Housekeeping (1.19.9)

- The superseded 1.5.0 - 1.7.0 notes moved from `AGENTS.md` to `docs/HISTORY.md`; `AGENTS.md` is now
  215 lines of binding rules instead of a mixed 285-line changelog.
- The 79 instrumentation sources that no longer compile moved to `tools/androidTest-archive/` with a
  README explaining how to revive one. Nothing built them before either, but they flooded the IDE.
- Version is 1.19.9 (code130); `verify.ps1` warns when the top `CHANGELOG.md` entry drifts from it.
- The baseline profile has **not** been regenerated after the Compose work of 1.19.x. It needs an
  idle phone for a few minutes (`:app:generateReleaseBaselineProfile`). Until then, the frame numbers
  in `AGENTS.md` describe the older profile.
- The Comet Torznab patch (respecting `limit`/`offset`, season scope) was dropped by the owner; the
  server keeps the stock endpoint.
