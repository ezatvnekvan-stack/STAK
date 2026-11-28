# Archived instrumentation tests

These 79 Kotlin files were `app/src/androidTest` until 2026-11-28. They do **not** compile against the
current app: they still reference UI and models that were deliberately removed (the manual
watched/unwatched controls, the old `TitleScreen` signature, `LibraryAccessDialog`, the AIOStreams and
native UNIT3D settings, the retired library-approval flow).

Nothing in the build compiles them (`verify.ps1`, `build-update.ps1` and CI run JVM tests plus
`assemblePreview` only), so they cost nothing at build time — but every IDE open reported a wall of
unresolved references, which made real errors hard to see.

Why archived instead of fixed or deleted:

- **Fixed** would mean rewriting most of them against screens that changed several times; the JVM
  suite (716 tests) already covers the parsing, protocol and account rules they were guarding.
- **Deleted** would lose the intent (for example `CloudHostedIntegrationTest` is an explicit,
  opt-in hosted-cloud check that would be worth reviving with the current API).

How to revive one: copy it back under `app/src/androidTest/java/...`, update the references, and run
it with `./gradlew :app:connectedPreviewAndroidTest`. New instrumentation tests should start from the
current screens; do not restore the manual watched controls to satisfy an old test.

The measured frame benchmarks live in the separate `:baselineprofile` module and are unaffected.
