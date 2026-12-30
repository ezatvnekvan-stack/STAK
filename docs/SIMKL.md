# Simkl integration

STAK 1.1.0 adds an optional Simkl connection. When connected, Simkl is the writable tracking
authority for watch history, ratings, watchlist statuses, continue-watching playback, custom lists
and statistics. Jellyfin stays the library and playback source; the app still never writes watched
state to Jellyfin.

## Configuration

- Register a Simkl API app (AUTH V2). The client id is public, not a secret.
- Provide it as `SIMKL_CLIENT_ID` in the environment or `local.properties` (git-ignored). It is baked
  into `BuildConfig.SIMKL_CLIENT_ID`. An empty value hides the Simkl connection UI.
- A Simkl account (Google sign-in works) is connected from **Settings -> Simkl** with the device
  flow: open `simkl.com/pin` (or the returned complete URL), enter the shown code and approve.

## Auth and tokens

- `POST https://api.simkl.com/oauth2/device` with `client_id` and `scope=media:read media:write`.
- Poll `POST /oauth2/token` with `grant_type=urn:ietf:params:oauth:grant-type:device_code`
  every `interval` seconds (`slow_down` adds 5 s; `authorization_pending` keeps waiting;
  `expired_token` / `invalid_client` end the flow). The flow also times out at `expires_in`.
- The returned scope is checked for `media:write` before tokens are stored.
- Access tokens live 7 days; refresh tokens live 180 days (sliding, non-rotating). The app refreshes
  proactively within 24 h of expiry and once on a 401, then retries the call once.
- Tokens are stored in the existing encrypted `SecureStorage` (`simkl_access_token`,
  `simkl_refresh_token`, `simkl_token_expires_at`, `simkl_token_scope`). `cloudBackupKey()` excludes
  them from cloud/local backups and `StakLog` never receives tokens.
- Disconnecting calls `POST /oauth2/revoke`, clears the tokens and wipes the local Simkl cache.

## Storage

- `SimklDatabase` (`simkl.db`) is separate from the main Room database: items, episodes, playback,
  lists/list items, activities snapshot, profile, stats and the write outbox.
- The cache is rebuildable from Simkl and is not part of `CloudSnapshot`. The legacy `watchlist` and
  `tracking` tables stay untouched for the non-Simkl fallback.
- `SimklSettings` is the narrow settings/token seam used by tests (`StoreSimklSettings` wraps
  `SettingsStore`).

## Sync model

Two-phase, activities-gated sync (`SimklRepository.doSync`):

1. `GET /sync/activities`; save the whole response as the snapshot.
2. Initial sync (no snapshot / not phase 1): `/users/settings`, then sequentially
   `/sync/all-items/shows`, `/movies`, `/anime` with `extended=full`, `episode_watched_at=yes`,
   `include_all_episodes=yes`, `next_watch_info=yes`, `memos=yes`; then `/sync/playback`.
   A `400 max_items` / too-many-episodes response falls back to per-status requests.
3. Delta sync: compare the new activities with the saved snapshot and only fetch moved buckets:
   - watchlist bucket -> `/sync/all-items?date_from=<old all>&extended=full&episode_watched_at=yes&include_all_episodes=yes`;
   - `removed_from_list` -> `/sync/all-items?extended=simkl_ids_only` and diff against the cache;
   - `rated_at` -> `/sync/ratings?date_from=<old all>` (a null rating clears the score);
   - `playback` -> `/sync/playback` (replace the playback table);
   - `settings.all` -> `/users/settings` (plan changes update PRO/VIP gates);
   - `custom_lists` -> list index (PRO/VIP only).
4. The snapshot is saved only after every required fetch succeeds; a failure keeps the old snapshot
   so the next run retries the same delta.

Triggers: app start, `ON_RESUME`, pull-to-refresh / **Sync now**, throttled to 15 minutes; a quiet
foreground reconciliation every 45 s while the app is visible (the cheap `/sync/activities` snapshot);
Jellyfin live-sync events (playback/session and `UserDataChanged`); and a follow-up delta after every
successful write. There is no background polling service when the app is not visible (Simkl's
per-user daily quota is shared with the Jellyfin plugin and other apps: free 500, PRO 1000,
VIP 10000 requests/day).

## Reactive watched state

- **One authority per connection**: when Simkl is connected, every screen (Details episode checks and
  counts, Next episode card, Simkl bar, Home Continue, Tracking, Watchlist, poster watched badges and
  `PosterIdentityIndex`) reads watched state from the Simkl cache. Jellyfin's watched map is only used
  when Simkl is disconnected; its explicit `false` flags can no longer override an in-app Simkl mark
  or unmark. `simklTrackingEntities` emits every tracked title with an explicit played true/false.
- **Optimistic watch writes**: episode, season, show and movie writes patch the local cache before
  the network call (episode rows, `watchedEpisodes`, `nextToWatch`, `lastWatchedAt`, status) and roll
  back on failure. An untracked series write creates a negative-id placeholder that is merged away
  when the real Simkl row arrives (including its placeholder episodes). Marking watched also removes
  the matching paused playback row from the server.
- **Next episode derivation**: `nextEpisodeFor()` in `SimklDetailModel.kt` derives the next episode
  from the show's metadata episodes and the local watched flags, skipping future/TBA episodes; the
  server's `next_to_watch` is only a fallback. The Simkl bar, the About Next episode card, Home
  Continue and Tracking all use the same state, so they switch immediately.
- **Continue Watching merge**: `activePlaybackRows()` hides paused rows for already watched episodes
  or completed titles. With Simkl connected `mergeContinueWatching()` keeps the Simkl row for a
  title (Jellyfin's stale Next Up row on an older episode no longer hides it); a live Jellyfin resume
  row only overlays progress when it is on the same episode, and Jellyfin rows for titles unknown to
  Simkl are appended.
- **Jellyfin `UserDataChanged`**: `MediaSyncHost` treats `"userdata"` as a watched/favourite change
  (immediate `refreshLive(ids)`, `tracking.refresh()`), mirrors a real Jellyfin-only watched
  difference into Simkl via `mirrorJellyfinWatchedChanges()` (episode/movie, both directions, no
  echo write when Simkl already matches), then runs a quiet Simkl sync. The app still never writes
  watched state to Jellyfin.

## Write outbox

Every user action is written to `simkl_outbox` as the exact Simkl endpoint/method/body with a
coalescing key (`movie_watch:<id>`, `episode:<id>:<s>:<e>`, `season:<id>:<s>`, `show:<id>`,
`rating:<id>`, `status:<id>`, `memo:<id>`, `date:<id>:<s>:<e>`, `playback:<id>`, ...). A newer
pending action with the same key replaces the older one. `flushOutbox` executes rows sequentially
(one user write at a time, 1 POST/s), retries once after 2 s on the 20-second write lock
(`400 rate_limit`), marks failures and stops. A successful write is followed by a delta sync so
server-resolved statuses (for example `completed` downgraded to `watching`, numeric rewatch
statuses, `not_found`) become the cache truth. Common actions also patch the cache optimistically
and roll back on failure.

Action map:

| Action | Endpoint | Notes |
| --- | --- | --- |
| Movie watched / unwatched | `POST /sync/history`, `POST /sync/history/remove` | `skip_auto_watching=yes`; unwatch keeps the title on Plan to Watch by default |
| Episode watched / unwatched | `POST /sync/history`, `/sync/history/remove` | `shows[].seasons[].episodes[]`, `use_tmdb_seasons=true` |
| Season watched / unwatched | `POST /sync/history`, `/sync/history/remove` | `seasons[{number}]` |
| Whole show watched / unwatched | `POST /sync/history` (`status=completed`), `/sync/history/remove` per watched season | Unwatch keeps the show in the library |
| Remove from library | `POST /sync/history/remove` | Removes history and watchlist entry; confirmed dialog |
| Rating 1-10 / clear | `POST /sync/ratings`, `/sync/ratings/remove` | Rating may auto-file an untracked title |
| Watchlist status | `POST /sync/add-to-list` | `watching`/`plantowatch`/`hold`/`dropped`/`completed`; movies have no watching/hold |
| Memo | `POST /sync/history` with `status` + `memo` | max 140 chars, private flag; read with `memos=yes` |
| Edit watch date | `POST /sync/history/edit-dates` | `1970-01-01T00:00:01Z` is Simkl's "very long time ago" placeholder |
| Delete paused playback | `DELETE /sync/playback/{id}` | Continue Watching row |
| Rewatch start | `POST /sync/history?allow_rewatch=yes` + `is_rewatch=true` | PRO/VIP only; toggle off by default |
| Custom lists | `POST /lists`, `POST /lists/{id}`, `DELETE /lists/{id}`, `POST /lists/{id}/items`, `.../items/remove` | PRO/VIP, beta; one media type per list |
| Favourites | `POST /lists/favorites`, `/lists/favorites/remove` | PRO/VIP |
| Stats | `GET /users/{id}/stats` | explicit refresh only; expensive live computation |
| Calendar | `data.simkl.in/calendar/v2/{tv|anime|movie_release}.json` | public CDN, cached 6 h; combined with the Simkl watchlist |

## Backfill and migration

`previewBackfill()` reads Jellyfin's played history (`JellyfinJournal.load()`) and the local
watchlist, compares against the Simkl cache and returns a `BackfillPlan`. Only Jellyfin played items
that Simkl does not already know as watched are sent (`POST /sync/history?skip_auto_watching=yes`,
movies and explicit episodes with `use_tmdb_seasons=true`); missing dates use the placeholder. Local
watchlist titles unknown to Simkl are added as `plantowatch` via `POST /sync/add-to-list`. The
preview dialog shows counts and samples and only runs after confirmation. Re-running is idempotent.
Partial playback positions are not backfilled.

## UI

- **Settings -> Simkl**: connect/reconnect, plan badge, sync status, Sync now, Retry pending,
  disconnect (revoke + clear cache), rewatch toggle (PRO/VIP gate), Jellyfin history import preview,
  custom lists entry / upgrade card.
- **Details (`SimklDetailBar` + tabbed page)**: the Details page keeps a shared header (hero, facts
  card, FIND/TRAILER/WATCHLIST, a compact 40 dp Simkl bar and the AUTO-ADD chips) above a sticky
  40 dp glass tab bar: ABOUT / SEASONS / PEOPLE / MORE (movies have no SEASONS). The Simkl bar has
  three cells: for series `NEXT S01E02` / `CAUGHT UP` (or `UPCOMING`), the current status, and
  `•••`; for movies `MARK WATCHED` / `WATCHED`, status and `•••`. There is no rating control on
  Details. Sheets handle status changes, notes, Simkl lists, favourites, rewatch and the confirmed
  destructive actions (movie unwatch, clear watched episodes/season, remove from Simkl library).
  Episode watched toggles live on the existing episode cards (24 dp check ring in a 44 dp target)
  and the season header has a progress ring (none/partial/full) that marks or clears the season;
  the About tab shows a "Next episode" card with an eye/check button. The old duplicate episode
  list and big Simkl buttons were removed.
- **Tracking (`SimklTrackingScreen`)**: Overview (Continue watching, Watching), History with
  long-press date editing and unwatch, Calendar (Simkl v2 files for tracked titles), Stats (load on
  request). The old Jellyfin tracking screen is used when Simkl is not connected.
- **Watchlist**: when connected, shows only Simkl `plantowatch` (Plan to Watch). Bookmarking sets
  `plantowatch`; a watched/watching title leaves Plan to Watch and disappears from the Watchlist.
  The old ALL/PLAN/WATCHING/DONE/HOLD/DROPPED status filter row is gone.
- **Home**: the single classic home shows **Continue watching** (Simkl playback + watching/next_to_watch;
  TMDb fallback remains when Simkl is not connected). Coming up lists only active Auto-add rule titles;
  Simkl calendar entries are re-keyed to the rule's imdb/tmdb media identity and merged with the
  TMDb/Cinemeta upcoming feed, so dated releases show instead of TBA. A live **Now Playing** layer
  (`data/library/NowPlaying.kt`) reads Jellyfin's playback session
  (WebSocket `PlaybackStart`/`PlaybackProgress`/`PlaybackStopped` plus `/Sessions` reconciliation while
  active): the currently playing movie/episode moves to the front of Continue watching, overlays live
  progress on the matching Simkl row (or appears as a temporary row for an untracked title), and the ring,
  bar and percentage tick every second between events. `mergeNowPlaying` keeps the local clock anchored
  when a poll repeats an unchanged server position, so a client that reports progress only occasionally
  cannot freeze the ring; the session poll runs even while idle (5 s, 2 s while active) and on resume.
  Continue rows show the movie title and runtime + remaining time, or the show title, `SxxEyy`, episode
  name and runtime: live playback and the Jellyfin library provide these first, with the cached
  `ContinueMetadata` store filling Simkl next-up/playback rows from Jellyfin episodes or the existing
  TMDb/Cinemeta metadata route. With Simkl connected the Home feed no longer mixes in Jellyfin
  resume/next-up rows at all; Jellyfin's library watched flags are also ignored by Details, Library
  badges/filters and poster state in that mode.

## Known limitations

- Playback pause points only exist when a Jellyfin plugin (or another scrobbler) sent them; free
  accounts keep them 7 days (PRO 30, VIP 90). "Next episode" is not affected by retention.
- Simkl's calendar files cover a rolling window and at most about three months ahead.
- Simkl history stores a watch date per movie/episode, not a full event log; rewatches are separate
  sessions only on PRO/VIP.
- Custom lists, favourites and rewatch tracking require Simkl PRO/VIP; free accounts get the
  upgrade card and the app does not call those endpoints.
- The app never scrobbles playback itself; install the Jellyfin Simkl plugin for real-time playback
  tracking. Do not run two scrobbling plugins at once.
- Automated tests are network-free (fake `SimklHttp`, fixture JSON, in-memory Room). A live account
  check is still required after changes to endpoints or mapping.
