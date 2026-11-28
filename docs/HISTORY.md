# Release history (archive)

Superseded notes kept for context. The binding rules are in `AGENTS.md`; the per-release documents are under `docs/RELEASE-*.md`.

## Android 1.5.0
Read docs/RELEASE-1.5.0.md. Following is rule-only; Jellyfin library browsing stays separate. Coming Up uses explicit Auto-add rules, never watchlist consent. Preserve source cache checks and original release metadata. Activity grid counts only dated individual Jellyfin observations. No Terminal rewrite or backend changes. Next distributable code76+.

## Android 1.5.1
Read docs/RELEASE-1.5.1.md. Tracking Activity is a month-scoped dated viewing diary; Continue Watching stays on Home. Preserve legacy preference keys, full history and passive tracking. Curated Discover requests/cache include provider/type/region; never present global shelves under a selected provider or claim public lists are service-filtered. Next release code77+.

## Android 1.5.2 — current override
Owner explicitly restored original 1.4.0 Tracking and Discover. Read docs/RELEASE-1.5.2.md. Do not reintroduce the 1.5 diary, heatmap hub or Discover redesign. Following, source badges and Auto-add Coming Up remain. Original signing/cloud configuration preserved; next distributable code78+.

## Android 1.5.3 — optional Glyph background
Read docs/RELEASE-1.5.3.md. Current remains the default background. Glyph is an opt-in vector background with one-shot route/confirmed-add signals; preserve reduced motion, modal/scroll/lifecycle pausing and persisted backup-compatible preference. IMDb is compact and white; Dolby marks share other format badge styling. No Series Center shortcut on Details; Auto-add stays. The 1.5.2 original-page override still applies. Next distributable code79+.

## Android 1.5.4 — approved cinematic refinements
Read docs/RELEASE-1.5.4.md. The owner approved shared outline Movies/Series selectors, edge-to-edge centered Home hero, larger centered Details with animated seasonal entries, and shared filled classification stamps. Tracking/Discover retain 1.4 content, flows and data behavior; only their type-selector and age-rating presentation call sites adopt shared visual controls. Page tabs retain underlines. Current/Glyph settings and all acquisition/cloud/passive-tracking guards remain. No BetterPosters integration or backend changes. Next distributable code80+.

## Android 1.5.5 — approved cinematic follow-up
Read docs/RELEASE-1.5.5.md. Larger rectangular hero fades to the actual background with clipped pager layers. CertificationBadge is transparent/off-white outline everywhere, unchanged compact size. Details genres precede a compact wrapping facts/IMDb line; Sources uses the same outline treatment as secondary actions. Quick source filters remain visible and adjacent; no duplicate card quality heading. Movie library status omits video-height/HDR subtitle, retaining Media Quality. Home/Details independently prefer neutral-language textless artwork and original-resolution images/logos, top-aligned with no steady zoom. Keep ordinary grid poster URLs and metadata provider preference; null language is only a textless hint and absent art retains a fallback. No BetterPosters, backend or watched-state changes. Next code81+.

## Android 1.5.6 — approved six-step refinement
Read docs/RELEASE-1.5.6.md. Home uses a taller portrait hero without app header controls or synopsis. Continue Watching prefers original-resolution English branded backdrops, a half-next-card rail, a cached local blurred information band and a short progress bar; Home/Details remain textless. Details artwork is 20% taller and extends under metadata, with action sizes preserved. Sources uses single-frame large quick filters, upper-right size, no Recommended text row, and a plus/check action only after acknowledgement. Jellyfin sort replaces the main library chooser; the chooser remains in filters. Watchlist totals are a compact text line. Preserve public-artwork identity checks, lazy/bounded work, reduced motion, current/Glyph, restored Tracking/Discover, passive tracking and all acquisition/cloud/account guards. Next code82+.

## Android 1.5.7 — compact Home and Continue Watching
Read docs/RELEASE-1.5.7.md. Home hero is approximately half the screen, retaining the textless/original artwork, smooth fade, logo/facts and reduced-motion behavior. Continue Watching uses original English branded show/movie backdrops; episode stills are never its Jellyfin fallback. Resolve a missing show identity from its explicit account-scoped parent only. Episode/time info sits below the artwork without a separate title; no lower blur. Short progress stays on the image and half-next-card geometry/long-press remain. All 1.5.5/1.5.6 source, Details, Library, Watchlist and acquisition/passive/cloud guards remain. Next code83+.

## Android 1.5.8 — Continue Watching Nothing panel
Read docs/RELEASE-1.5.8.md. Continue Watching alone uses a single outlined panel enclosing 16:9 art and a matte footer with decorative play mark and episode/time text. No blur or repeated title. Short red segmented progress, half-next-card geometry, parent-series English art, long-press and original Details navigation remain. Home hero stays half-screen. Next code84+.

## Android 1.5.8 replacement / code84
The owner superseded the Nothing panel with original 1.4 Continue Watching geometry, status badge and overlaid information. Use neutral/textless show or movie backdrop with a separate logo, never an episode still or English branded backdrop. Short progress remains. Same v1.5.8 release is replaced with code84 for in-place updates; next code85+. See current release notes.

## Android 1.5.9 — current Home override

Read docs/RELEASE-1.5.9.md. Home hero uses TMDb's mixed daily trending order, TRENDING TODAY without a visible counter, a longer transparent artwork fade and a smaller gap to Continue Watching. Continue Watching now uses the episode's own still for series (explicit parent backdrop only on image error), a compact clean typographic wordmark instead of unverified studio-branded logos, and bottom inline NEXT UP/IN PROGRESS plus episode/time. Short segmented progress remains; the owner's final correction removes its numeric percentage. Coming Up uses a wide date-led card, full width for one item and a next-card peek for multiple items; no air time is invented. Only explicit Auto-add rules supply Coming Up. Tracking/Discover, Details, data/backup/account guards and cached-only read-only behavior remain. No server update. Next code86+.

## Android 1.5.10 — current Home refinement

Read docs/RELEASE-1.5.10.md. Hero is 10% taller (55% of screen before bounded large-text allowance). TRENDING TODAY remains 11sp, now Doto, left-aligned with the shelves, inset from the status bar with no dot/chip. Continue Watching restores small real English/neutral title logos over episode stills; explicit account-scoped parent lookup may resolve logo identity only. Prefer horizontal logo variants, without claiming provider branding can be reliably detected. Text is a missing/error fallback. Bottom status and short percentage-free progress remain. Coming Up uses compact fixed-width timeline entries even for a single item, with day/date above, artwork/logo/episode copy over a soft shade, no separate lower band or bell. Rule-only data and all existing guards remain; no server update. Next code87+.

## Android 1.5.10 replacement / code87

Owner removed TRENDING TODAY from the Home hero. Keep its 55% height, daily feed and existing lower fade, Continue Watching logos and compact timeline. Replace the existing v1.5.10 release APK; next distributable code88+.

## Android 1.6.0 — AIOStreams and private trackers

Read `docs/RELEASE-1.6.0.md`. Find Sources has three additional provider families and must keep the cached-only contract.

AIOStreams is a **REST source, not an addon**. Settings stores the manifest link's `uuid`/`password` (encrypted) and `AioStreamsClient` calls `/api/v1/search` with Basic auth, `requiredFields=infoHash` and `format=false`. Never install the manifest as a Stremio addon, never trust its `cached` flag, and never put a private tracker key on a public instance.

Private trackers use one generic **UNIT3D** adapter (`/api/torrents/filter`, Bearer API key, `perPage=100`). Presets are Seedpool, MidnightScene and OnlyEncodes. Prefer `info_hash`/`magnet_link`; fetch `download_link` only when no hash exists. API keys stay encrypted, and the RSS key inside a download link must never appear in messages, identities or logs.

Provider execution is parallel (addons, Torznab, UNIT3D, AIOStreams), streams partial results, and uses bounded deadlines. Keep the 24-hour Torznab caps cache, the 5-minute session cache memo and the fresh `checkcached` confirmation on add. TRaSH ranking and TorrentLeech are intentionally out of this release. Auto-add still uses STAK Server sources. Next distributable code90+.

## Android 1.6.1 — private-tracker IMDb fix

Read `docs/RELEASE-1.6.1.md`. UNIT3D returns `imdb_id` as an integer while IMDb ids commonly have leading zeros (`tt0468569`); never compare the raw strings. Compare numeric values and send the numeric `imdbId` without padding. Add the `tt0468569` + `468569` regression when touching this path.

The tracker editor has both `Test connection` (`/api/user`) and `Test search` (`/api/torrents/filter`). The Find Sources counter reports cached vs found candidates, but `CachedSourceSnapshot.releases` must stay cached-only.

## Android 1.6.2 — automatic private-tracker metadata

Read `docs/RELEASE-1.6.2.md`. Hashless UNIT3D results are resolved automatically up to 100 releases or 20 seconds per search; do not restore the manual eight-at-a-time primary flow. Keep the 150 ms debounced cache check so one metadata group produces one `checkcached`, and keep the progressive-publication behavior (a fast result must publish before a slow one completes).

`CachedSourceSession.resolveFilter` restricts metadata work to the selected episode or season pack; keep it wired to `episodeMatches`/`seasonPackMatches`. UNIT3D torrent downloads accept valid bencoded data regardless of MIME, retry once on I/O/408/429/5xx, and stay at two concurrent downloads per tracker.

## Android 1.7.0 — built-in AIOStreams

Read `docs/RELEASE-1.7.0.md`. On the first source search without an AIOStreams config, `AioStreamsSetup` provisions a public configuration on Yeb's via `POST /api/v1/user` with exactly Comet (`includeP2P`), TorrentsDB (default providers) and MediaFusion (`useCachedResultsOnly=false`), a 5-second addon timeout, `resultLimits.global=200`, torrent-only stream types and **no TorBox service or key**. The 200 cap is required: without it the same config returned 1017 results in ~5.8 s; with it ~0.75 s. Do not remove the cap or add a debrid service without re-measuring.

The generated UUID/password are stored encrypted and marked `managed`; removal best-effort deletes the remote config. After success, the default Torrentio addon is disabled (not deleted) and remains the fallback. Provisioning failure, timeout or the one-hour retry cooldown enables Torrentio and adds a warning. Keep the TorBox key on the device: AIO results already carry info hashes and the local `checkcached` batch is the trust boundary. Private trackers stay native.

**1.7.0 is superseded by 1.8.0; do not restore the AIOStreams provisioner or the native UNIT3D client.**

