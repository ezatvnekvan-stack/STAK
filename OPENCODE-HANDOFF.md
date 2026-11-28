# OpenCode handoff

Continue this repository: **STAK Android 1.8.0 / code92**, **STAK Server 1.2.3**. The next distributable Android update must use code93 or greater.

Start with [README](README.md), [contributor setup](CONTRIBUTING.md), [agent rules](AGENTS.md), [architecture](docs/ARCHITECTURE.md) and [Series Center notes](docs/RELEASE-1.5.5.md).

All current application source, tests, resources, unified server/cloud deployment source and project-local skills are included. No SDK, cache, private signing key, completed service configuration or owner database is included.

For ordinary development, configure JDK17 and Android SDK35 and run the Gradle wrapper. Cloud configuration is optional; copy the example locally only if needed. For official updates, recover the original private signing key and existing cloud configuration from a trusted owner backup; do not generate replacements and claim update compatibility. Never uninstall the owner's application as a shortcut around a signing mismatch.

Following is Library's rule-only Auto-add entry point; library browsing remains on Jellyfin. Existing explicit-consent cached-only automation remains intact. Jellyfin tracking remains read-only. Subtitle acquisition is not implemented in this release. No Linux server update is required specifically for the Android Series Center feature.

Historical rollout/verification notes are in `docs/history/`. Treat older phase ledgers as history, not current incomplete task instructions.

Current changes: docs/RELEASE-1.8.0.md. Search sources are now Torrentio plus Torznab indexers only. The AIOStreams integration (client, auto-provisioner, settings, stored config) and the native UNIT3D private-tracker connections are removed, together with their tests. `StreamAddonStore` prunes the saved addon list to one enabled Torrentio entry and keeps a still-valid Torrentio URL; `SettingsStore.removeLegacySources()` deletes the old AIO/UNIT3D secrets on start. Removed custom Stremio addons are not recoverable from the app. Torznab keeps its 1.6.2 metadata behavior: episode/pack filtering, debounced cache checks and one retry. Cached-only verification, mutation guards and Auto-add's server sources are unchanged; TRaSH and TorrentLeech are out of scope. Original 1.4.0 Tracking/Discover remain restored; no Terminal mode.

1.5.4 implements the four owner-approved visual refinements. Shared MediaTypeSelector and CertificationBadge are the single sources for these visual rules. Home/Details alone draw under the status bar and reserve their own insets. Do not reintroduce the rejected Tracking diary/Discover redesign or add a poster provider.

1.5.5 supersedes the filled classification stamps, hero geometry/cutoff and three-line Details facts of 1.5.4. See the eight approved steps in the current release note. No new image provider is required; CinematicArtwork chooses existing TMDb alternatives while preserving grid art.

1.5.6 implements the six approved Home/Continue Watching/Details/Sources/Library/Watchlist changes in docs/RELEASE-1.5.6.md. The English backdrop preference belongs only to Continue Watching. Its artwork enrichment never changes the Jellyfin playback row.

1.5.7 supersedes the 1.5.6 tall Home hero and blurred Continue Watching information band. Home is about half-screen; Continue info is below the image, without a separate title. Parent-series artwork/identity replaces episode-still fallback. See current release notes.

1.5.10 refines only Home: 10% taller hero with left Doto daily heading, small real Continue Watching logos over episode stills, and compact Coming Up timeline cards without a separate footer or bell. Read docs/RELEASE-1.5.10.md; its rules supersede the wide 1.5.9 cards and text-only titles.

The 1.5.10 replacement removed the Home Trending Today label; hero height and other Home changes remain. Source providers changed in 1.6.0 and were simplified again in 1.8.0 — read the current release note.
