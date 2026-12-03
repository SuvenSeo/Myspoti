# Spotify's paywall map, late 2026 — and where the web player leaks

Research for Myspoti (GPL-3.0 Android client for the official free Spotify Web Player).
Compiled 3 December 2026.

**Method.** Three evidence classes, labelled throughout:

- **[official]** Spotify support pages, newsroom, legal pages, earnings, read December 2026.
- **[measured]** Myspoti's own captures against a free account, recorded in this repo's
  `docs/api/*.md` and live tests (`base/api-spotify/README.md`: "exercised by `host-cdp`
  live tests against a free account").
- **[third-party]** press, community threads, blogs. Used only where no official or measured
  source exists, and never for a capability claim on its own.

Anything I could not verify is marked **[untested]** rather than asserted.

---

## 0. TL;DR

1. Spotify's free tier is not "shuffle-only" any more. Since **15 September 2025** free
   mobile users get Pick & Play, Search & Play and Share & Play — any song, on demand —
   against a **hidden daily allocation of "on-demand time"**, after which they fall back to
   **6 skips per hour**. Spotify has never published the allocation. [official: newsroom
   2025-09-15; TechCrunch/MBW same day]
2. The web player is the least-gated client Spotify ships. On paper it is "AAC 128 kbit/s,
   no quality setting" and nothing else; in practice a free session exposes on-demand play of
   any context, an editable queue, repeat, shuffle, playlist writes, lyrics, Canvas, Connect
   and in-person Jam — all confirmed on a free account by this repo's live tests. [measured]
3. **Crossfade moved behind Premium in 2026** for the mobile and desktop apps (support page
   now reads "For: Premium"; a Spotify moderator confirmed it on 16 Nov 2026), and free users
   report it *still working in the web player*. [official + third-party community report]
4. **Lossless launched 10 September 2025** (up to 24-bit/44.1 kHz FLAC, Premium, 50+ markets by
   6 October 2025) and is **not web-reachable at all** — the web player streams AAC 128
   (free) or AAC 256 (Premium), with no user control. [official]
5. The only hard, server-side wall the fork has hit on a free account is **Jam hosting**
   (`403 FREE_USER_NOT_ALLOWED`) and **Private Session** (`isSupported: false`). Everything
   else that failed was either a missing capture or a licence rate limit. [measured]
6. The real free-account throttle is not a skip counter: it is **audio licence 429s** after
   fast skipping. One tester logged **183 refusals in 8 minutes**, after which skips were
   queued locally until the limit expired. [measured, `SongPlayer.kt`]
7. Spotify's economics explain the paywall: Q3 2026 ad-supported ARPU ≈ **€0.97 per user per
   quarter (≈ €0.32/month)**, Premium ARPU ≈ **€14.66 (≈ €4.89/month blended, $12.99 US)** —
   a conversion is worth roughly **15× a free user**. [official earnings]
8. The ToS line is unambiguous and not a grey area: User Guidelines §9 (circumventing
   technology) and §10 (blocking ads or distributing tools that do) both name what this app
   does, and enforcement has historically been aimed at **modified clients**, not at browser
   extensions. [official]

---

## 1. The definitive Premium-only list, late 2026

Official wording where it exists. "Gate" is what actually refuses, as far as is known.

### 1.1 Core listening

| Feature | Official wording | Gate | Free reality | Web-player reality |
|---|---|---|---|---|
| Ad-free music | "Ad-free music listening — Listen to uninterrupted music. Enjoy your favorite tracks without any audio ads." | Server inserts ad states into the playback state machine | Ads on every surface: audio breaks, leaderboard banner, home/carousel | Ads *are* the state machine; see §3 |
| Offline downloads (music) | "Download songs, albums, and playlists… A maximum of 10,000 tracks across up to 5 devices." Free plan comparison table: podcasts downloadable on Free, **music downloads Premium only** | Download entitlement per device | **Podcast episodes can be downloaded for offline on Free; music cannot.** [official] | No download API at all — the web player cannot save audio even for Premium [measured: nothing captured] |
| Play in any order / unlimited skips | "Play songs in any order — Enjoy Spotify your way on every device with unlimited skips and full control over what plays next." | Mobile app: on-demand allotment then 6 skips/h. Web/desktop: no published limit | Since 2025-09-15 free mobile = on-demand until the hidden daily budget runs out, then 6 skips/h; **queueing stated as still Premium** [official/third-party] | On-demand play of any context and heavy skipping work on a free session; the brake is licence 429, not a skip counter [measured] |
| Lossless | "Stream in lossless audio… up to 24-bit/44.1 kHz FLAC" | Entitlement + client capability | None | **Not offered.** Web player = AAC 128 (free) / AAC 256 (Premium), no setting [official audio-quality table; audioutils 2026-11-15: "The web player does not offer Lossless"] |
| Audio quality control | Web player: "You can't adjust music quality on the web player." | Web UI omits it | 128 kbit/s fixed | The UI omits it, but the page's internal streamer (`setMediaPlaybackQuality`) is reachable through the bridge — see §2.4 [measured] |
| Crossfade / Automix / Mix (transitions) | "Crossfade — For: Premium"; "Automix — For: Premium"; "Mix your favorite playlists" under Premium benefits | Client + entitlement | Desktop crossfade worked for free until 2026, then stopped (moderator, 16 Nov 2026) | **Reported still working in the web player on a free plan** (user report, 15 Nov 2026); Myspoti ships its own volume-ramp crossfade regardless [measured] |
| Offline Backup | Premium benefits: "If you forgot to download ahead of time, you can still listen offline with your Offline Backup" | App-only feature | None | No web surface |
| Sleep timer | Not marked Premium in support docs; not available over Spotify Connect | App UI | Available (mobile) | Not in the web player; Myspoti implements it locally |

### 1.2 Library, sorting, AI

| Feature | Official wording | Gate | Free | Web player |
|---|---|---|---|---|
| Queue (add, reorder, clear) | Play Queue article labels **Mobile and tablet** "For: Premium"; the **Desktop and web player** section carries **no Premium label** | Mobile UI only | Mobile: Premium. Web: documented for everyone | Full queue CRUD works on a free session; Myspoti ships drag-reorder and play-next [measured] |
| Smart Shuffle | "For listeners on free (mobile): Smart Shuffle is always active on mobile… For listeners with Premium: you can turn on Smart Shuffle" | Client toggle | Always on for free mobile, can't be turned off | `context_enhancement: RECOMMENDATION` is *allowed* on some playlist types in `centralisedStatePlayerOptions` [measured]; whether a free account may set it **[untested]**. Myspoti implements its own smart shuffle from playlist-extender + radio data instead |
| "Enhanced" / Enhance | Superseded by Smart Shuffle in 2023 | — | — | — |
| AI DJ | "DJ — For: Premium" | Entitlement + server | None | Not in the web player |
| AI Playlist / "Prompted playlist" | Listed under Premium benefits; newsroom calls AI Playlist "Premium-only" | Server flag | None | No web UI; GraphQL ops for playlist prompting not in the 179-op inventory |
| SongDNA | Premium benefits: "Find out who's behind your favorite tracks… songwriters, producers, and inspiration" | App UI | None | No web surface (Myspoti ships Genius credits/meanings instead, from Genius) |
| Daylist | "Users on our free experience around the world will find their daylists regularly updating" | — | **Free** | Surfaces as an ordinary playlist [measured] |
| Blend | Community KB: "Premium and free users" | — | **Free** | Ordinary playlist |
| Song Psychic | 2024 launch: "available to Spotify's free and Premium subscribers in 64 markets" | — | Free | Web URL `spotify.com/songpsychic`; status in 2026 unclear, community asks "is it still active?" [third-party] |
| Listening stats / badges (top-listener, early fan) | — | App-only route | Partial | Web route shows an "open the app" modal [measured] |

### 1.3 Social, devices, content

| Feature | Official wording | Gate | Free | Web player |
|---|---|---|---|---|
| Host a Jam | "**Note:** Premium is needed to start and host a Jam. Free users can join and add songs to a Jam hosted by a Premium user" | Server entitlement | Free can join + add songs; "You need Premium to join a Jam **remotely**" | Start → `403 FREE_USER_NOT_ALLOWED`; join with `CONTROL` (in-person) → 200; `LISTEN_AND_CONTROL` (remote) → 403 [measured] |
| Group Session | Retired; "Group Session has been replaced by Jams" | — | — | — |
| Spotify Connect (control another device) | Support page carries no Premium label; "Spotify Free now works on Bose/Sonos" (2018-) | Free tier works with ads, 6 skips/h on some hardware | Works, with ads | Device list + transfer are exposed and used on a free account [measured]; some free accounts get `402 COMMAND_FAILED` on Connect commands [measured, `Refusal402`] |
| Spotify Connect as a *player* (third-party client registers a device) | Not documented; measured by librespot maintainers | Entitlement, server-side | Refused | n/a |
| Audiobooks | "Eligible Premium plans include a monthly allocation of audiobook listening hours" — **15 h/month** in the US for Individual, Family/Duo manager; Student and members excluded | Entitlement + hour meter | None | Chapter metadata and playback URLs are served to the page; whether a free session may actually *play* chapters **[untested]** — Myspoti ships a chapters player |
| Music videos | "Watch music videos uninterrupted" (Premium benefits); beta Premium-only in US/Canada from Dec 2025 | Entitlement + Widevine licence | No | Media response carries `video_version_uri` and DRM'd manifests; the licence flow is Premium-gated **[untested]** |
| Podcast exclusives | Some Spotify-owned/exclusive shows may carry ads on Premium too ("Spotify Premium reserves the right to insert ads on exclusive podcasts") | Per-show | Ad-supported | n/a |
| Podcast ads | "Premium removes ads from the music listening experience" — podcasts keep dynamic and host-read ads on Premium | — | Ads | n/a |
| Lyrics | "Lyrics are now available for Spotify users across both our free and Premium tiers" (after the 2023–24 cap was dropped); **offline lyrics are Premium** (Feb 2026) | — | Free, online | `color-lyrics/v2` returns LINE_SYNCED with `capStatus: UNCAPPED` on a free account [measured] |
| Karaoke / "Sing" | No global karaoke product; "Sing" via Joysound is Japan-only | Region | — | No web surface |
| Merch, Concerts, Live Events | Not listed as Premium anywhere | — | Free | `npvV2TrackSupplementalSections` returns concerts + merch for a free account [measured]; `queryAlbumMerch` captured |
| K-Pop ON!, Peloton workouts, DJ-software export | Premium benefits list them as Premium extras | — | Hub free, extras gated | n/a |

### 1.4 Plan structure in 2026 (matters for "what Premium means")

- US: Individual **$12.99** from February 2026 bills (was $11.99); Duo $18.99, Family $21.99,
  Student $6.99. [official premium page + press]
- A **Premium Lite / Standard / Platinum** three-tier test exists in five markets (India,
  Indonesia, South Africa, Saudi Arabia, UAE). Platinum includes lossless, AI DJ, AI playlist,
  DJ software and 12 h of audiobooks, replacing Family for new buyers. In those markets DJ and
  AI playlist are reported **Platinum-only, not Standard**. [official ZA/ID/IN plan pages + press]
- **Basic** plans (grandfathered) drop audiobook hours but keep ad-free, offline, any-order,
  "high audio quality". [official Basic page]

---

## 2. What the web player actually permits

### 2.1 The structural reason it leaks

`open.spotify.com` is a full Spotify client that happens to have a thin retail UI. Every
entitlement check that the *apps* enforce in local UI (queue, crossfade, smart shuffle, quality,
audio settings) is either (a) absent from the web build or (b) enforced by a service the page
calls, so a driver speaking the page's own services gets whatever the page gets. The bridge in
this repo calls `PlayerAPI`, `PlaybackAPI`, `LibraryAPI`, `SocialConnectAPI`,
`ConnectDevicesAPI` through React's context tree and **patches nothing in the page**
(`base/api-spotify/README.md`). That is the "leak": not a bypass, but the absence of a client-side
gate that exists only in the mobile/desktop binaries.

Second structural reason: the web player's **quality and stream-selection knobs are internal**
(`PlayerSDK.harmony._streamer.setMediaPlaybackQuality`) and reachable even though the retail UI
removed them. Whether the *server* honours a level above the account's entitlement is a different
question, and the page answers `false` when it does not (`SpotifyPlayer.applyAudioQuality` logs
"audio quality very_high refused by the page").

### 2.2 Proven reachable on a free account (this repo, live tests)

From `base/api-spotify/README.md`, `docs/api/feature-inventory.md`, `docs/api/ADS.md`,
`docs/api/JAM.md`:

- Play **any context**, from any track/index/position; pause, resume, seek, next, previous.
- **Queue**: add, remove, clear, play-next, drag-reorder, jump-to.
- **Shuffle**, **repeat** (4 modes), **volume**; podcast playback speed.
- **Library writes**: save/remove tracks/albums/artists/shows/playlists, liked songs, pin,
  folders (create/rename/delete/move).
- **Playlist editing**: create, rename, description, **public/private**, **collaborative**,
  cover upload, add/remove/reorder tracks, follow/unfollow, delete.
- **Search** across tracks/artists/albums/playlists/shows/episodes/audiobooks/users/genres,
  suggestions, recent searches.
- **Home, browse, categories**, What's New; artist, album, playlist, profile pages; discography,
  related artists, appears-on, similar albums.
- **Track extras**: lyrics (line-synced; word-synced via `syllables` was never seen), Canvas,
  credits, colours, track/artist radio (`inspiredby-mix`), taste exclusion, "don't play this artist".
- **Podcasts and audiobooks**: show/episode/chapter pages, played state, saved episodes,
  podcast speed.
- **Social**: friend activity through the desktop `presence-view/v1/buddylist` (the web page's own
  `BuddyFeedAPI` is a stub), following, public profiles, top artists/tracks.
- **Connect**: device list, transfer, pull-here.
- **Jam**: join (in-person mode), add songs, queue-only, leave, invite link.
- **Ads**: rewritten out of the state machine (see §3.3) — the headline capability.

### 2.3 Documented but genuinely unreachable on a free account

| Thing | Evidence | Verdict |
|---|---|---|
| Hosting a Jam | `403 FREE_USER_NOT_ALLOWED` on `social-connect/v2/sessions/current_or_new` | Hard server gate; matches official "Premium is needed to start and host" |
| Private Session | Web page's `isSupported: false`; `setPrivateSession` throws | Not implemented in the web build |
| "Hide in this playlist" | `FeedbackAPI.addContextTrackBan` throws "Method not implemented"; `getCapabilities().canBan = false` | Web build limitation, not a paywall |
| Music videos (Spotify's own) | Widevine-licensed manifests; Premium beta | Needs DRM. Myspoti substitutes YouTube clips (NewPipe) — a different product, not a bypass |
| Lossless | Support table; no FLAC paths observed in captures | Not offered to the web client at all |
| Offline downloads from Spotify | No download endpoint captured; downloads go through user extensions | No web API exists |
| Listening stats / fan badges | Web route returns an "open the app" modal | App-only |

### 2.4 Gated in the app, reachable in the page — the interesting four

1. **Queue.** Mobile is "For: Premium"; the queue works on a free web session. After the
   September 2025 free-tier change this is the single most valuable thing the web player keeps
   that free mobile lost, because the rollout explicitly kept "queuing" as Premium.
2. **Crossfade.** Now Premium in both native apps; free users report the web player still
   crossfading. Myspoti's own implementation is a volume ramp on the page's media element, so it
   does not depend on Spotify's crossfade at all — it will keep working even if Spotify gates the
   page's version.
3. **Quality.** The retail web UI has no quality setting; the page's streamer accepts
   `setMediaPlaybackQuality({audio: "very_high"})`. On a free account the app offers only
   low/normal/high (24/96/160 kbit/s) and hides "very high" until `AccountPlan` reads Premium —
   so the *client* is conservative, and whether the *server* would serve 256 kbit/s to free is
   still open. **[untested — highest-value experiment in the whole map]**.
4. **Jam join.** Official docs: remote joining needs Premium. Measured: `LISTEN_AND_CONTROL`
   → 403; `CONTROL` (in-person) → 200 and the host follows. A free account plays a remote Jam by
   declaring in-person mode and naming its own Connect device.

### 2.5 Untested, worth a deliberate test (in value order)

1. **Free → `very_high`.** Set the level, then read `player.audioInfo()` bitrate over a minute of
   a track and compare to `high`. If the server serves ~256 kbit/s to free, the app's quality
   picker is under-selling by one step; if the page returns `false`, the current gate is right.
2. **Smart shuffle via `context_enhancement`.** Toggle `RECOMMENDATION` through
   `centralisedStatePlayerOptions` on a free playlist and check `modes` for empty `reasons`.
   If allowed, replace the client-side reimplementation with Spotify's own mix.
3. **Audiobook playback on free.** Play a chapter on a free session; watch for a
   `restriction`/403 and for any hour-meter field in `queryBookChapters`/`getEpisodeOrChapter`.
   Today the app shows chapters with no idea whether playback is preview-only.
4. **Podcast offline on free.** Spotify officially allows podcast downloads on Free. Find the
   endpoint (`storage-resolve` is in the session inventory, unused) — if episodes can be saved
   from the web session, podcast downloads need no extension at all.
5. **Music video licence on free.** `track-playback/v1/media` returns `video_version_uri` for any
   account; request the Widevine licence and see whether a free account is refused. If it is not,
   Spotify's "music videos are Premium" is a UI gate only — but this crosses the DRM line in §4
   and should not be built even if it works.
6. **Crossfade inside the page.** Read `centralisedStatePlayerOptions`/player options for a
   crossfade value on a free session; if the page still applies it, the app can drop its ramp.
7. **`requestPromoCode`** (in the 179 ops, never called) — free-account upgrade offers, useful for
   an honest "here's what Premium would cost you" surface.
8. **SongDNA / AI playlist ops.** Not in the captured bundle; a 2026 rebuild might include them.
9. **Lyrics `capStatus`.** Only `UNCAPPED` seen. A market sweep would settle whether any free
   account still sees a capped lyric preview.
10. **Home "Made for you" shelves on free**: which of Blend/Daylist/DJ cards are present, and
    whether tapping DJ on a free account produces a 403 (would confirm the DJ gate at the data layer).

---

## 3. Free-tier limits and ad surfaces, 2026

### 3.1 The September 2025 change (the one that matters)

- **15 Sept 2025**: Pick & Play, Search & Play, Share & Play worldwide. Free mobile can start any
  track, from search or a shared link. [official newsroom]
- The trade: **"on-demand time"** — minutes consumed by on-demand starts and by skips — with a
  **daily allocation Spotify refuses to quantify**, after which **6 skips/hour** returns.
  "Queuing remains a Premium feature" (MBW, quoting Spotify). [third-party, consistent across
  TechCrunch, The Verge, MBW, Android Authority]
- Free mobile still cannot turn **Smart Shuffle** off; Premium can. [official shuffle page]

### 3.2 What the web player sidesteps

- The daily on-demand meter is described for the **mobile** experience. Nothing in Spotify's docs
  applies it to the web player, and the fork's free-account sessions play any context, in any
  order, with no observed allotment. This is the core asymmetries the app exploits: **the web
  client never learned the mobile paywall**.
- Skip limits are likewise documented only for mobile. The web player's brake is **rate limiting**
  on audio licences.
- Ads: free web sessions still receive ad states (see below) — so the ad paywall *does* reach the
  web player; the skip/queue/order paywall largely does not.

### 3.3 The ad surface, measured

From `docs/api/ADS.md` (free account, desktop Chrome, Oct 2026):

- Ad config: `GET spclient/ads/v2/config` carries a `stream` slot with
  `stream_time_elapsed_ms: 870000` (**14.5 min**), `linear: true`.
- Audio ads arrive **in `PUT track-playback/v1/devices/{dev}/state` replies**, one track ahead
  (~3–4 min of warning), as `content_type: "AD"`, `spotify:ad:…`, ~27 s, plain MP3 from
  `adstudio-assets.scdn.co` — **not Widevine**.
- Ad state restrictions: `canSkipNext/Previous/Seek = false`, `canPause = true`,
  `disallow_seeking_reasons: ["ad_disallow"]`.
- Other surfaces: leaderboard banner iframe, home/carousel managers, survey, vto — all invisible to
  the user because the page is hidden behind a native UI.
- Observed cadence: one break per ~15–19 min of listening; the page's own ad-manager latch
  (`ads.off`) does **not** stop them — the server inserts regardless.

The three strategies the engine now uses (all measured): rewrite the state reply so `advance`
follows `skip_next`; when Spotify retries the ad via `skip_next`, play the shown "next" song 1 s
early; keep the ad host refused. Result: no ad heard or shown over a >90-minute session, no reload.

### 3.4 Rate limits and refusals

- **No published rate limits** for consumer endpoints. The Web API's documented limits are for
  developer apps (and the Web Playback SDK requires Premium).
- Observed: **audio licence 429s** after fast skipping. A tester's log: **183 refusals in 8
  minutes**, after which the page skipped through unplayable songs on its own. Myspoti now stops
  sending skips while `licenseLimited()` is true (`SongPlayer.next`).
- Observed: `402 COMMAND_FAILED` on Connect commands for **some free accounts**, correlated with
  ad breaks and transfers (`Refusal402`). This is the closest thing to per-account enforcement the
  fork has seen: not a ban, a command-level refusal that looks like an anti-automation state.
- Web API 429s with `Retry-After` up to ~24 h are widely reported for third-party clients; the
  consumer web player is not documented to do this, but the licence limiter behaves similarly.

---

## 4. The ethical and ToS line

### 4.1 What Spotify actually forbids

Spotify **User Guidelines** (incorporated by the Terms of Use, US Terms updated 4 Sept 2026),
prohibited "for any reason whatsoever":

- **§9** circumventing any technology used by Spotify or its licensors;
- **§10** "circumventing or blocking advertisements or creating or distributing tools designed to
  block advertisements";
- **§1** reverse-engineering, decompiling, modifying or creating derivative works;
- **§2** copying, ripping, recording, redistributing;
- **§13** providing your password to anyone (why OAuth on Spotify's own page matters).

Violations "may result in… termination or suspension of your account". The 2019 ToS change made
that explicit and immediate. [official + The Verge 2019-02-07]

### 4.2 What Spotify actually enforces

- **Modified native clients**: actively killed. `Spotify Mod` was disabled in November 2024
  (playlists and streaming stopped working for its users); modded-APK users in 2025–26 report
  accounts being "tagged" and builds dying after a short life; Spotify retired app versions from
  2021 on **20 April 2026**, which broke older mods. [third-party, consistent across 9to5Google,
  Medianama, drmare, techbloat]
- **Browser extensions / userscripts that mute web ads**: no public evidence of account bans.
  Spotify's own ad config and the page's ad managers continue to work; the fork's measurement
  shows the server keeps inserting ads whether or not the client plays them.
- **Account-level bans for ad blocking**: documented in policy, rare in practice for web-player
  users; the risk concentrates on *distributing* a client that does it, which is exactly what
  publishing an APK is.
- **Credential handling**: Spotify's own OAuth page is used here; no password ever touches the app.
  That keeps the app on the right side of §13 and out of the "modded app" category that gets
  detected.

### 4.3 The three buckets

**Defensible**
- A client for your own account, speaking the page's own services, patching nothing.
- Reading catalogue data the free web player fetches anyway.
- Disabling the page's ad *managers* and refusing banner/leaderboard requests (saves data; the
  user never sees them because the page is hidden).
- Reimplementing a Premium UI feature client-side from free data (smart shuffle from
  playlist-extender, sleep timer, EQ, crossfade ramp) — this is not circumvention, it is a
  different feature with the same name.
- Substituting an unrelated source (YouTube for music videos, a user's own extension for
  downloads/lyrics). The app ships no source of its own.

**Genuine risk (state it plainly)**
- Blocking audio ads is §10, full stop. It is also the app's headline feature. The repo's README
  already says this; the report should not soften it.
- Rewriting `track-playback` replies (§9) is tampering with Spotify's state machine, and it is the
  most detectable thing the app does. If Spotify ever decides to fingerprint the state machine,
  this is the surface it would see.
- Distributing the APK is "creating or distributing tools designed to block advertisements" (§10)
  in a way that a personal script is not. Jurisdiction-dependent, but the policy text covers it.
- Account-level consequences land on the user, not the developer.

**Never build**
- DRM stripping or Widevine key extraction for music videos / video podcasts.
- Credential handling: no password forms, no token harvesting, no account sharing.
- Redistribution of paid content: no bundled download source, no catalogue mirroring; the
  extension system exists precisely so the app ships nothing.
- Anything that reports an ad as played when it was not, or fakes play counts (§8).

---

## 5. Premium features users most want, ranked by willingness to pay or switch

Ranking blends: Spotify's own ordering on the Premium benefits page (a product team's revealed
priority), the free-tier change history (what Spotify deemed safe to give away last), and demand
evidence. Vote counts are Spotify Community idea "Votes" where I could read them; the board's
top general ideas run 26,490 (playlist followers), 15,207 (customise start screen), 15,145 (mark
AI songs) — a useful ceiling for what "a lot of votes" means.

| Rank | Feature | Why it ranks here | Evidence |
|---|---|---|---|
| 1 | **Ad-free** | The only benefit that touches every minute of listening; free ARPU is ~1/15 of Premium ARPU, so removing ads is what the price actually buys | Official benefits list leads with it; ad breaks every ~15–19 min measured; Reddit consensus aggregates name "no ads" first among features people "can't go back from" |
| 2 | **Offline downloads** | The most-cited reason to keep paying, and the one Spotify made a dedicated marketing page for with a Free-vs-Premium table | Official page: "on the subway, on a plane, or deep in the wilderness"; 10,000 tracks / 5 devices; Reddit aggregates put offline second but call it the decisive one for commuters |
| 3 | **Any order / unlimited skips** | Became *more* valuable after Sept 2025: free mobile got on-demand but Spotify kept **queueing** and the skip allotment Premium, so the gap is sharper and better understood | Official "Play songs in any order"; MBW: "queuing remains a Premium feature"; 6 skips/h returns after the daily budget |
| 4 | **Lossless** | Eight years of anticipation and an entire "HiFi" folklore; but willingness to pay *extra* is low — Spotify folded it into Premium without raising prices, and Apple bundles it free | Official 10 Sep 2025 launch, no price change (The Verge); CrowdFeatures "Hi-Fi lossless tier" 2,976 upvotes; audiophile demands persist |
| 5 | **Crossfade / transitions** | Newly gated in 2026 and immediately contested; small population, loud | Support page now "For: Premium"; community idea "Bring back Crossfade for Spotify Free users" (Jun 2026) + moderator confirmation (Nov 2026) |
| 6 | **Audiobooks (15 h/mo)** | A bundle driver for Duo/Family rather than a standalone purchase; 15 h is enough to finish ~2 books | Official: 15 h/month US, Individual/Family/Duo manager only, Student excluded; Audiobooks+ add-on at $11.99 for +15 h |
| 7 | **AI DJ** | Differentiation, not utility: people ask for *control* over it, not to buy it | Support "DJ — For: Premium"; in Platinum-test markets it is reported Platinum-only; CrowdFeatures "AI DJ customization" 1,936 |
| 8 | **Music videos** | Real curiosity value, thin catalogue, and it competes with YouTube which everyone already has | Premium beta US/Canada Dec 2025; "Videos for You" Jun 2026; free users excluded |
| 9 | **Jam hosting** | Social, occasional, and free users can already join — so the marginal value is "be the host" | Official: Premium to host, free to join; remote join Premium |
| 10 | **SongDNA / Mix / AI playlist** | Novelty features that ship as Premium proof-points; nobody I found reports switching for them | Premium benefits page; Platinum tier marketing |
| 11 | **Song Psychic** | Free already; a 2024 marketing stunt whose long-term availability is now in doubt | 2024 launch in 64 markets for free + Premium; 2026 community asking if it still exists |

**The shape of the answer.** The top three (ads, offline, control) are the only ones with a
measurable price attached, and they are also the three Spotify protects most carefully. Everything
below rank 4 is bundle decoration: Spotify itself prices lossless at €0 extra and gives Daylist,
Blend and Song Psychic away, which is the clearest possible statement about standalone willingness
to pay.

---

## 6. What this means for Myspoti

Three of the top four wants are already covered by construction — ads (blocked at the state
machine), offline (user extensions), control (the web player keeps queue/skip/order). The gaps
worth thinking about are:

1. **Quality is under-sold by one step, possibly.** If experiment §2.5(1) shows free can get 256
   kbit/s, the picker is leaving value on the table. If not, the current gate is honest and the
   setting should say so in one line ("the web player gives free accounts 128 kbit/s").
2. **Audiobooks are a blind spot.** The app browses and plays chapters on a free account with no
   knowledge of whether that is allowed, preview-only, or silently metered. One test settles it,
   and the answer changes what the audiobook player should say when playback stops.
3. **Podcast offline may need no extension.** Spotify officially gives free accounts podcast
   downloads; if the web session can reach them, that is a free-tier win nobody else in this
   ecosystem has.
4. **Jam hosting is the one wall that cannot be climbed**, and the app should keep saying so in one
   sentence rather than offering a disabled button.
5. **AI DJ is the one Premium feature with no substitute.** Smart shuffle, crossfade and Mix were
   all reimplemented client-side from free data; a talking DJ is a different problem (TTS +
   sequencing), and it is the only place where "Premium does something this app cannot".

---

## 7. Sources

Official
- https://support.spotify.com/us/article/your-premium-benefits/
- https://support.spotify.com/us/article/audio-quality/
- https://support.spotify.com/us/article/play-queue/
- https://support.spotify.com/us/article/jam/
- https://support.spotify.com/us/article/tracks-transitions/ (Crossfade "For: Premium")
- https://support.spotify.com/us/article/shuffle-play/
- https://support.spotify.com/us/article/lyrics/
- https://support.spotify.com/us/article/audiobooks-premium-plans/
- https://support.spotify.com/us/article/spotify-basic/
- https://support.spotify.com/us/article/lossless-audio-quality/
- https://www.spotify.com/us/premium/features/offline-downloads/ (Free vs Premium table)
- https://www.spotify.com/us/legal/user-guidelines/ (§1, §2, §9, §10, §13)
- https://newsroom.spotify.com/2025-09-10/lossless-listening-arrives-on-spotify-premium-with-a-richer-more-detailed-listening-experience/
- https://newsroom.spotify.com/2025-09-15/free-experience-updates-features-tips/
- https://newsroom.spotify.com/2026-02-04/lyric-translations-offline-previews/
- https://newsroom.spotify.com/2023-09-26/spotify-jam-personalized-collaborative-listening-session-free-premium-users/
- https://newsroom.spotify.com/2025-12-09/music-videos-beta-premium-us-canada/
- https://newsroom.spotify.com/2026-10-22/spotify-q3-2026-earnings/
- https://www.spotify.com/za-en/platinum/ (Platinum tier contents)

Measured in this repo
- `base/api-spotify/README.md` (free-account live-test coverage), `docs/api/feature-inventory.md`,
  `docs/api/ADS.md`, `docs/api/JAM.md`, `docs/api/EXTRAS.md`, `docs/api/SESSION.md`,
  `base/api-spotify/src/main/kotlin/app/myspoti/spotify/AccountPlan.kt`,
  `base/app/src/main/java/com/music/spotui/data/preferences/QualityPref.kt`,
  `base/app/src/main/java/com/music/spotui/di/SongPlayer.kt` (licence limiter),
  `base/api-spotify/src/main/resources/bridge/player-bridge.js` (`setAudioQuality`).

Third-party
- TechCrunch 2025-09-15; The Verge 2025-09-15; Music Business Worldwide 2025-09-15 (on-demand time,
  queuing Premium); The Verge 2025-09-10 (lossless, no price change); Billboard (Premium Platinum);
  CNBC/Variety (Feb 2026 US price rise); The Verge 2019-02-07 (ad-block ban in ToS);
  9to5Google 2024-11-27 (Spotify Mod disabled); community.spotify.com threads: 7563628 (crossfade
  free, web player still works), 7478439 (bring back crossfade), 7505848 (shuffle-free playlists),
  7562124 (Song Psychic status); Big Iron 2026-07-24 (librespot Connect entitlement);
  audioutils.com 2026-11-15 (no lossless on web); whatredditthinks (Premium-worth-it aggregate).
