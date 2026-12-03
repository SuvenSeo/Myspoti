# 01 — Spotify clients, forks and mods: the whole field, and what it means for Myspoti

Research cut-off: **2026-12-03**. Star counts and push dates were read from the GitHub REST API on
that date and will drift. Everything else is quoted from the linked source.

Scope: unofficial Spotify clients, modified Spotify apps, and the adjacent players that compete for
the same user (YouTube-Music-backed clients with Spotify import, self-hosted-library clients,
downloader pipelines). Dead and archived projects are included where they teach something.

---

## 0. First, a correction to the premise: the biggest project in this space *is* us

`kota-zo/Orpheon` (2,433 stars, GPL-3.0, pushed 2026-11-17) describes itself in its own README as:

> *"Formerly Myspoti. The community chose the new name; version 1.0.0 is the first under it."*
> — https://github.com/kota-zo/Orpheon

So the "newer 2025–2026 entrant" that any search for this space returns at the top is Myspoti after
the rename. That has two consequences for this report.

**It is not a competitor, and I have not scored it as one.** Everything below is other people's work.

**But the 1.0.0 messaging is a strategic fact worth knowing.** The 1.0.0 README no longer describes
signing into a Spotify account. It says the app *"needs no account: it plays the files on your phone,
Live Radio, and what the extensions you install bring"*, that metadata comes from *"public catalogs
(Deezer, iTunes, MusicBrainz)"*, that first launch *"offers YouTube Music or no account at all"*, and
that the extension store *"refuses extensions that circumvent a protection, block ads or distribute
content without the rights."* The 2.x changelog, by contrast, is full of Spotify-account features
(*"a free account that imposes Spotify's shuffle keeps it"*, *"the Spotify mirror pauses"*).

I found no explicit statement that Spotify sign-in was removed, so I will not claim it was. What is
unambiguous is the direction of travel: the public face of this project moved off Spotify accounts and
onto BYO-source extensions, while the local `suvenseo/myspoti` checkout still carries the Spotify
web-player build. **The rest of this document is written for that build.** If the plan is to ship
Spotify-account sign-in publicly, section 3 is the part to read first, because three separate
projects have now been hit for exactly that, and one of them was Myspoti's closest sibling in
architecture.

---

## 1. The two legal theories Spotify actually uses (evidence, not vibes)

This is the most useful artifact in the whole research: Spotify's own filings. They are public in
GitHub's DMCA repository, and they show precisely what Spotify claims, against whom, and with what
counsel.

### Theory A — "your app is a derivative work of our APK"

Spotify's notice of **2025-08-14** against `whoeevee/EeveeSpotify`:

> *"The files identified below were derived from unauthorized copies of the Spotify Copyrights and/or
> the files identified below are derivative works based on the Spotify Copyrights."*

GitHub processed it **against the entire fork network — 520 repositories**. GitHub also added that it
*"did not find sufficient information to determine a valid anti-circumvention claim, but … determined
that this takedown notice contains other valid copyright claim(s)"*, and processed it under its rule
against *"software for bypassing checks for product licensing keys."*
— https://github.com/github/dmca/blob/master/2025/08/2025-08-14-spotify.md
(API confirms the block: `GET /repos/whoeevee/EeveeSpotify` → `451`, `"reason":"dmca"`.)

The same language, from Perkins Coie LLP as counsel, in **2026-03-17** against a ReVanced Xposed module:

> *"The code in the reported files copies code that controls how Spotify limits access to Spotify's paid
> premium features, and then modifies it to allow general access to content on Spotify in cases where
> the content should be restricted."*

Same notice, notably careful: *"Spotify does not contend that the accused files are designed to
circumvent Spotify's technological measures under 17 U.S.C. 1201(a)(2). Spotify instead contends that
the files … are made via unauthorized copying of Spotify's Copyrights and/or are unauthorized
derivative works."*
— https://github.com/github/dmca/blob/master/2026/03/2026-03-17-spotify.md

That is the crucial detail: **Spotify prefers a plain copyright theory over anti-circumvention when it
can get one**, because a copyright claim is harder to argue around than "we reverse-engineered a
protocol".

### Theory B — §1201, when the project touches the key path

**2026-05-28**, against `cycyrild/spotify-dl-cli`:

> *"Spotify-DL-CLI states that it allows 'Direct capture of native AES decryption key.' The AES
> decryption key is equivalent to a license key to access the encrypted content on Spotify. …
> violates 17 U.S.C. § 1201(a)(2)."*
> — https://github.com/github/dmca/blob/master/2026/05/2026-05-28-spotify.md

And **2026-11-12**, two notices in one day: one striking two files in
`4nx3b/ArchiveTune` named `SpotifyPlayPlayPipeline.kt` and `SpotifyPlayPlayLeaves.kt`, the other
striking the whole of `cycyrild/another-unplayplay` plus forks.
— https://github.com/github/dmca/blob/master/2026/11/2026-11-12-spotify.md
— https://github.com/github/dmca/blob/master/2026/11/2026-11-12-spotify-2.md

"PlayPlay" is the name of Spotify's current key-derivation path. The librespot ecosystem reimplemented
it (`devgianlu/go-librespot`, commit `0dd19a1 feat: add playplay support`, 2025-11-04), and there is a
PyPI package literally called `unplayplay` — *"Playplay-based AES key generator for Spotify."*
Spotify is now machine-gunning the reimplementations, one file at a time when it has to.

Also on record: **2026-07-09** against `gamelsz/spotify-premium-apk` (whole repo, "Spotify Modded APK"),
i.e. Spotify does not only chase source, it chases redistributed APKs.
— https://github.com/github/dmca/blob/master/2026/07/2026-07-09-spotify.md

### What this means for a web-player client

Myspoti's architecture sits outside both theories as long as three invariants hold:

1. **Never ship or link Spotify's binaries.** No `liborbit-jni-spotify.so`, no extracted APK assets, no
   `offline.bnk`-style patched caches (that is EeveeSpotify's method).
2. **Never implement, wrap or document key derivation.** No playplay, no AES key capture, no
   librespot-style decryption. This is the line the 2026 notices are drawn on.
3. **Do not modify the app under test.** Driving the stock web player over CDP in a WebView is the one
   thing in this ecosystem nobody has been sent a notice for. `Spotiboost` (below) is the same
   architecture and has had no enforcement action.

Caveat worth stating plainly: **absence of enforcement is not clearance.** Spotify's C&D to Spotube
cited *"abuse of their developer platform and APIs"* alongside the trademark complaint (section 3.1),
so "we only used the web player the user signed into" has never been tested against them in public.

---

## 2. Web-player wrappers — the direct architectural rivals

These are the only projects doing what Myspoti does: host `open.spotify.com` and drive it.

### 2.1 SpotiDuck → Quackify (Android, GPL-3.0)

`23fpsz/SpotiDuck-Releases` (238 stars on the Quackify repo, pushed 2026-11-30) is the honest ancestor:

> *"a high-performance, web-wrapped Spotify client for Android featuring built-in ad-blocking, media
> controls, and widgets … By wrapping the Spotify Web Player in a highly optimized Android WebView,
> SpotiDuck combines the full feature set of Spotify's web browser experience with native Android
> integrations—such as background service control, built-in ad-blocking, lock screen media sessions,
> widgets, and Android Auto."*
> — https://github.com/23fpsz/SpotiDuck-Releases

Its own README is a useful catalogue of exactly the failure modes a WebView client hits, and each one
has a Myspoti answer already or is worth checking:

- *"Free accounts may experience playback loading errors on mobile WebViews."*
- *"Third-Party Logins: Google or Facebook sign-ins may occasionally block authentications inside
  embedded browsers"* → `disallowed_useragent`.
- *"Android battery optimization often aggressively terminates background WebViews."*
- *"Custom ROMs or devices lacking proper security certifications may fail to start media streams"*
  (Widevine).
- *"Aggressive Filters … can block essential server endpoints."*

It also credits `deviato/Spotifuck` as the original.

**Quackify** is the successor and the more interesting one, because it changed strategy: still
webview-based for auth and playback, but the *UI and catalog* are native, straight off the Pathfinder
GraphQL API:

> *"a native Android music client built with Jetpack Compose and Material 3 … without needing a
> WebView."*
> — https://raw.githubusercontent.com/23fpsz/Quackify/main/README.md

Its module names give the architecture away: `krespot-api`, `krespot-connect`, `krespot-core`,
`krespot-library`, `krespot-model`. Recent commits use `pathfinder fetchExtractedColors` and
`getDynamicColorsByUris` to pull **Spotify's own server-extracted artwork colours** and pass
`color-lyrics` background/text colours into the lyrics view
(commit `165dc96`, 2026-11-27). It also has a `feat(login)` fix for *"a dropped webview eval or a
rate-limited /me"*, confirming the token is minted in a hidden WebView, exactly as Myspoti does.

**Worth stealing:** the *server-side* artwork colour endpoint. Myspoti extracts colours locally from
artwork; Spotify already returns the palette it uses, which is why Spotify's own UI tints consistently
in cases where local extraction picks a muddy average. Low risk, small win, fits the existing
"artwork-tinted backgrounds" feature.

**Worth stealing (2):** Quackify ships three build flavours — `standard`, `spotify` and `apple` —
*"cloned island variants"*, meaning different player chrome per taste. Myspoti has two looks; a third
"look" is a cheap differentiator that does not touch the audio path at all.

### 2.2 Spotiboost (Android, MIT, GeckoView)

`Ufoex/Spotiboost` (2 stars, created 2026-11-13) is the most technically instructive thing in this
whole document, and it is three weeks old.

> *"Spotiboost is an Android client for the Spotify web player (`open.spotify.com`). It loads the site
> inside GeckoView (Firefox's engine) and injects an extension that adapts the interface to a phone."*

And then, the sentence that matters:

> *"In Android's WebView the Spotify web player never gets to request the audio. In GeckoView it does,
> with three tweaks (DRM permission, autoplay, and Service Workers disabled, which broke the covers)."*
> — https://github.com/Ufoex/Spotiboost

So the same enabling rights exist in Chromium's WebView; this is a documentation of the constraints,
not a different engine. Features: bottom bar / expanded player / queue / devices / **full-screen
lyrics** in the injected UI, foreground service with lock-screen controls, English + Spanish, and it
warns when battery saver or missing notifications will cut audio. It also does its own update check
against GitHub Releases, like Myspoti.

**Worth stealing:** the *warning taxonomy*. Battery saver on, notifications disabled, and "custom ROM
without Widevine" are the three things that will generate most of Myspoti's support load forever.
Spotiboost surfaces them as explicit, named warnings instead of letting the user file "music stops".
Myspoti should have the same three checks on first launch and in a diagnostic page.

### 2.3 SpotiCap (Android, Capacitor)

A marketing-heavy wrapper: *"an innocent browser wrapper for Spotify"*, desktop user-agent spoofing,
CSS injection mapped onto Spotify's `sc-*` class names, **no forced shuffle**, ad blocking, lock-screen
media receiver, Capacitor shell. Distributed *"via the official Telegram channel"* as an unsigned APK.
— https://spoticap.com/

Its own FAQ concedes the ceiling: no offline downloads, no 320 kbps, Android 7+ with WebView 90+.

Two things to note. First, it is selling "no forced shuffle" as the headline — which tells you that
**free-tier forced shuffle is the single most-resented Spotify web-player behaviour** and that a client
which legally overrides it (as Myspoti's "Myspoti shuffle" does, by pre-shuffling the list and turning
Spotify's shuffle off) has a real hook. Second, its *"stable CSS DOM mapping … tags Spotify elements
with immutable 'sc-*' classes"* is a maintenance trap dressed as a feature: those hashes change on
Spotify's build, which is why Myspoti's approach — read data over the API, don't scrape the DOM — is
structurally better. Do not copy CSS-selector scraping.

### 2.4 Spotifeur (Android, GPL-3.0) — the one that took the other road

`jean-voila/Spotifeur` (117 stars, pushed 2026-11-28). Full-featured: Spotify + YouTube Music + local
files, multi-service playlists, playlist conversion *"in every direction"* between Spotify and
YouTube Music, CSV import/export, offline downloads, per-network quality, EQ, synced lyrics with LRCLIB
fallback, dynamic colour, and a diagnostic report.

How it gets audio, verbatim from its FAQ:

> *"Spotifeur does not use the installed app. Spotify's audio engine, taken unchanged from the official
> APK, is packaged inside Spotifeur."*
> *"Exactly 9.2.4.2135 (build 148912737), ARM64. The build checks the SHA-256 of the extracted files and
> stops if they differ."*
> — https://github.com/jean-voila/Spotifeur/blob/main/docs/FAQ.md

That is Theory A with a bow on it: a GPL-3.0 repository redistributing Spotify's proprietary ARM64
engine, plus a `protocol/` folder documenting `liborbit-jni-spotify.so` offsets, `login5`, client-token
attestation and `07-audio-delivery.md` (*"Audio identifiers, HLS manifests, storage-resolve, CDN,
protection schemes"*). It is also, note, a **licence contradiction**: you cannot relicense a
proprietary engine blob under GPL-3.0, which is the same GPL §7 problem the ReVanced/Morphe split was
fought over (section 4.1).

The genuinely valuable finding, though, is what it says about the free tier:

> *"On the tested Free account, Spotify playback stopped after about ten seconds once introductory
> offline access ended. On such an account, Skibidisong mode (on by default, Settings → Playback) plays
> each Spotify track from its YouTube Music recording, chosen by comparing the start of both
> recordings, and downloads keep that recording."*

So on a native path, a free account is now cut off after ~10 seconds. There is no free-account native
player left. **Myspoti's premise — free account, full playback, because it is the web player — is the
only working premise left in this space.** That is worth knowing explicitly, because it is the answer
to "why does this app need a WebView at all".

**Worth stealing:** *Skibidisong itself*, i.e. the **verification heuristic**. Spotifeur does not just
match title/artist; it *"checks by comparing the start of both recordings"* before trusting a YouTube
match. Myspoti's download-source extensions currently trust whatever the extension returns. A
cross-check on the first few seconds of a resolved source against the Spotify preview (or against a
second source) would cut the "downloaded the wrong song / live version / cover" class of bug that
every YT-backed client has. This is portable and does not need Spotify's audio: compare duration plus
a fingerprint of the extension's file against a second extension's file.

**Worth stealing (2):** the playlist **converter** with *"uncertain matches highlighted, each track
replaceable by another search result"*, plus CSV export. Myspoti has import-by-link; the
review-before-commit step for fuzzy matches is what makes import usable rather than a mess.

### 2.5 Outify (Android, GPL-3.0) and librespot

`iTomKo/Outify` (230 stars, pushed 2026-11-18) — *"Third party open source Android Spotify client with
Material 3 using librespot Rust"*, Premium-only, and its banner today reads:

> *"Starting from September 1st 2026 old Spotify credentials will be revoked. Users on version < 1.8.0
> will no longer be able to stream audio."*

The reason is in librespot's own README (7,416 stars, MIT, pushed 2026-11-07):

> *"Spotify has changed its audio DRM/key delivery mechanism. Accounts created after an apparent cutoff
> date can no longer obtain the audio decryption keys required by librespot. This affects all librespot
> versions, and playback will fail with `audio key error 0 1`. No workaround is currently known. … This
> is a Spotify-side restriction."*
> — https://github.com/librespot-org/librespot

Read that next to the `playplay` DMCA notices and the picture is complete: Spotify hardened key delivery
(breaking every librespot fork for new accounts), and then DMCA'd the projects that reimplemented the
new key path. **The entire "own Spotify connection" branch of this ecosystem is being closed by
engineering first and lawyers second.** Any feature idea in this report that depends on holding a
Spotify session token for audio is therefore already dead, independently of legality.

Outify's roadmap is still useful as a feature-parity checklist from a much smaller team: raw PCM
streaming, queue, radio, full playlist writes, **Jam start/end/invite (but not join)**, media
notification, keep-alive lifecycle, offline still unchecked. Its `feat: spotify jam shortlink
resolution` commit (2026-11-18) is notable — Jam invite links are resolvable without joining, which is
how Myspoti's Jam-by-link/QR flow gets its target.

---

## 3. Spotify metadata + somebody else's audio

### 3.1 Spotube (51,108 stars, AGPL-3.0) — the cautionary tale, and the closest strategic precedent

Spotube is the single most-starred thing in this space and it **got a cease-and-desist**. From the
maintainer's own write-up:

> *"There was also a big elephant on a tree. And the elephant finally fell from the tree on April 30,
> 2025. When we got a cease and desist letter from that Green Music Corp (u know who). So we had to
> remove anything related to that corp's product. And the main complain was actually the use of their
> trademarked and registered logo and product name in our website … Other ones were the abuse of their
> developer platform and APIs. So, we had to make some changes. And legally we are now not allowed to do
> anything regarding that product."*
> — https://dev.to/team-spotube/why-we-migrated-to-compose-multiplatform-33i8

Three lessons, in descending order of importance:

1. **The trademark/name complaint came first in the letter.** Naming your app after theirs, using their
   logo, and ranking on "Spotify" in search is the cheapest possible way to get a letter. (See also the
   `kota-zo/Orpheon` rename, and note that `SpotiCap`, `SpotiDuck`, `Spotifeur`, `SpotiFlyer`, `SpotiFLAC`
   and `Outify` all live inside that blast radius.)
2. **"Spotify metadata, someone else's audio" was named as API abuse.** Not piracy of audio — *API abuse*.
   That is a claim Myspoti is exposed to for any surface it reads that Spotify considers
   developer-platform behaviour rather than user-agent behaviour.
3. **The response was architectural, not legal:** strip the dependency, move to plugins, and let users
   install the sources. Spotube 5.0 (2025-09-08) replaced its Spotify client with `hetu_script` metadata
   plugins and shipped MusicBrainz + ListenBrainz plugins instead
   (https://github.com/KRTirtho/spotube/blob/HEAD/CHANGELOG.md, v5.0.0; news summary at
   https://alternativeto.net/news/2025/9/spotube-5-0-adds-plugin-powered-metadata-playback-and-performance-upgrades-and-much-more/).
   By 2026 that has paid off: Spotube v6 (2026-11-11) shipped a redesign, Android Auto, and an
   **AGPL-3.0 relicense**.

Spotube's plugin system is the closest analogue to Myspoti's extensions, and its documented pain is a
direct warning:

> *"The original plan was to use JavaScript based plugins but that was extremely buggy … So we went with
> `hetu_script` … It's just not a good scripting language for plugin developers. It doesn't have any
> LSP/autocomplete plugin, the syntax highlighting breaks every now and then."*
> — KRTirtho, https://github.com/team-spotube/spotube/issues/2702

And the community's top open request is still *"make audio sources plugin-based like the metadata ones"*
(issue #2791, 2025-09-16, still open) — i.e. Spotube shipped metadata plugins in 2025 and had not yet
generalised audio. **Myspoti already has audio-source, download-source and lyrics-source extensions in
one system**, which is ahead of the 51k-star project on the exact axis its users complain about. That is
the strongest single positioning claim available.

### 3.2 SpotiFlyer (11,337 stars, GPL-3.0, last push 2024-10-06) → Soundbound

A Kotlin Multiplatform **downloader**, not a player: paste a Spotify/YT Music/Gaana/JioSaavn/SoundCloud
link, get files. Explicitly discontinued by its author:

> *"We will from now on publish PLUGINS for Soundbound, which users can install explicitly on their own
> responsibility (disclaimer)."*
> — https://github.com/Shabinder/SpotiFlyer/issues/3013

The successor, **Soundbound**, is on the Play Store at *"500K+ downloads"*, *"Contains ads • In-app
purchases"*, and **2.6 stars over 3.11K reviews**
(https://play.google.com/store/apps/details?id=in.shabinder.soundbound). That rating is the most
eloquent argument in this document for *not* being a downloader: the downloader niche has huge demand,
terrible retention, ad-supported monetisation and a 2.6-star ceiling, because every source breaks
weekly. The download-source-as-extension model keeps that instability outside the app, which is what
Myspoti already does — and is why Myspoti's ratings do not have to absorb it.

### 3.3 BlackHole (deleted; mirrors exist)

The original `Sangwan5688/BlackHole` Flutter player is gone, and F-Droid dropped it:

> *"The actual GitHub repository was taken down by its author … Said author requested the app be removed"*
> — https://www.reddit.com/r/foss/comments/1ci4pee/in_the_search_of_blackhole/

with mirrors taken *"from the web archive after it was removed from github for unknown reasons"*
(https://github.com/sbot50/BlackHole-mirror) and an F-Droid forum thread of users unable to update
(https://forum.f-droid.org/t/what-happened-to-blackhole-a-music-app/18863). The public reason is
unknown, so I will not invent one. The lesson that does not depend on the reason: **a single-maintainer
project that becomes the front door for other people's audio can vanish in a day, and its users have no
migration path.** Myspoti's in-app updater plus four APK architectures is the mitigation; an exportable
library/playlist file would be the rest of it.

### 3.4 SpotiFLAC / spotDL — the "get lossless" pipeline

`spotbye/SpotiFLAC` (mobile + desktop, ~v7.x) resolves Spotify metadata and downloads **true FLAC from
Tidal/Qobuz/Amazon**, *"no account required"* on the source side
(https://pypi.org/project/SpotiFLAC/). `spotDL/spotify-downloader` (27,048 stars, MIT) does the same
against YouTube with metadata and lyrics.

Relevant to Myspoti only as an **extension-ecosystem signal**: high-bitrate lossless resolution is a
separate product with its own supply chain and its own legal exposure (it hits Tidal/Qobuz, not
Spotify). It belongs in a community download-source extension, never in the app. Do not build it in.

### 3.5 Nuclear (19,057 stars, AGPL-3.0, desktop) — the plugin architecture to study

Nuclear rebuilt *"every functionality … to be driven by plugins"*: streaming sources, metadata,
playlists, dashboard content, installable from a built-in plugin store via
`@nuclearplayer/plugin-sdk` — plus a Spotify **metadata-only** plugin and an **MCP server so an AI agent
can drive the player**.
— https://github.com/nukeop/nuclear

Two portable ideas:

- **A plugin store, not just a URL bar.** Myspoti installs extensions from GitHub/GitLab/Codeberg by URL,
  which is safe but invisible. A curated index (name, icon, source, what it can do) converts the
  extension system from a power-user feature into a discovery surface. Nuclear proves it works.
- **MCP / local control API.** Nuclear exposes the player to an agent over MCP. For Myspoti the
  equivalent that matters is a documented local API for automation (tasker/Home Assistant/"play X"),
  which is also how you get integration blog posts for free.
- Also note Nuclear's *"Spotify search issues #1799: something has changed on the API side"* — the
  Spotify-metadata-only route is not stable either.

---

## 4. The modded / patch ecosystems

### 4.1 ReVanced patches — the DMCA that changed the economics

Timeline, all sourced:

- ReVanced's Spotify "Unlock Premium" patch was the flagship of the ecosystem.
- **September 2025:** Spotify sends GitHub a DMCA notice against the patch. ReVanced **complies** while
  disputing it, and says: *"If we counter notice, they could drag all this to court … So we comply, do
  legal counsel, and reinstate if possible."* ReVanced's own framing of the dispute: *"the core question
  … appears to be whether ReVanced's attestation bypass … is a violation of the DMCA's anti-circumvention
  provision."* — https://torrentfreak.com/revanced-complies-with-spotify-takedown-but-explores-options-to-fight-back/
- **December 2025:** users report **server-side flagging / soft-ban** after patching. From issue #1312:
  *"After patching Spotify (even with minimal patches like just changing the App Name), the app becomes
  unusable … Crucially, this triggers a server-side soft-ban on the account: even after uninstalling the
  patched app and reinstalling the original/stock Spotify, the account remains in a 'paralyzed' state …
  New accounts work for ~24-48 hours before encountering the same total blocking behavior."*
  — https://github.com/anddea/revanced-patches/issues/1312
- **February 2026:** the RVX maintainer closes it with *"Spotify support has been dropped."*
- What survives in community patch lists is cosmetic only: *"Custom theme … Hide Create button …
  Change lyrics provider … Sanitize sharing links"* (https://vanced.com.co/revanced-patches/).

**The mechanism to internalise:** Spotify did not need to win a lawsuit. Detection of a modified client
on the server, plus revocation, made the patched client worthless within two release cycles, and the
users blamed the patcher. Any feature that depends on *looking like* the official app inside Spotify's
own session has a shelf life measured in weeks.

### 4.2 xManager → HYDRV Manager (12,084 stars, archived 2026-04-06)

xManager was the distribution layer for modded Spotify APKs (download different modded versions,
upgrade/downgrade, clean cache). Last release **5.9, 2025-08-15**; repo archived **2026-04-06**.

Per a June 2026 write-up of the team's announcement:

> *"L'équipe xManager annonce l'arrêt du développement direct de ses versions modifiées de Spotify pour
> Android … The team explains it now wants to focus on HYDRV Manager, a more general platform able to
> manage several applications and several repositories … The team mentions a modified version of Spotify
> maintained separately by Nibrut … Spotify would be able to identify certain accounts or certain modified
> versions and then make them incompatible in later updates."*
> — https://kyoshiro.fr/posts/xmanager-arrete-mods-spotify-hydrv-manager

So even the catalogue-of-mods project concluded that hosting the mods was the liability, and became a
generic repository client where *"the trust given to each source becomes much more important"*. That is
structurally the same move Spotube made (strip the dependency, ship a plugin system), and the same shape
as Myspoti's extension system. Three independent projects converged on it in eighteen months.

### 4.3 Spotify's own enforcement against modded-app users

- **November 2024:** *"Spotify has made API-level changes, which ensure the service will only work on the
  genuine app"*; mod users saw *"This playlist is empty"* and lost library access days before Wrapped.
  — https://indianexpress.com/article/technology/tech-news-technology/spotify-disables-modded-apps-to-curb-piracy-9692573/
- **2025–2026:** account bans reported in the mod community, including a pinned warning that a specific
  third-party *extension* (Echo, a Spotify audio extension used from a YouTube-Music client) *"CAN cause
  your account to be banned"* — https://www.reddit.com/r/SpotifyLatestModAPK/comments/1t66pw5/account_ban_info_avoidfix/
- The xManager-era workaround community still exchanges *"We are waiting on a patch"* messages
  (https://www.reddit.com/r/xManagerApp/comments/1j818ge/).

**This is the differentiation to state loudly:** a patched-client user risks their *account*; a
web-player client user risks nothing they were not already doing in a browser. That is a marketing line
Myspoti can print with evidence behind it.

### 4.4 SpotX (23,620 stars, MIT, desktop) — the good-citizen patcher

SpotX modifies the *desktop* client to block ads and hides podcasts from Home, plus update-blocking and
analytics-off. It is MIT-licensed, actively maintained (pushed 2026-11-28), and its disclaimer is
carefully worded (*"provided as an evaluation version — use it at your own risk"*). It has survived
years of Spotify releases because it patches the **JavaScript/vendor bundle**, i.e. the same layer as the
web player, not the native key path. That is the same reason Myspoti's approach has survived.

**Worth stealing:** *"Hiding podcasts, episodes, and audiobooks from the homepage"* as a first-class
content-type preference, and *"Some native experimental features have been changed"*. Myspoti already
has podcasts/audiobooks as a separate player; a "hide podcasts and audiobooks everywhere" switch (home,
search results, browse) is a one-day feature with an outsized relief value for music-only users —
SpotX ships it because users demanded it.

### 4.5 iOS tweaks: EeveeSpotify, Spotilife, Spotify++, SpotiFree

- **EeveeSpotify** (`whoeevee`, 1.2k stars pre-takedown): patches `offline.bnk` with a `premiumblank.bnk`
  template so Spotify believes the account is Premium; **DMCA'd 2025-08-14, 520 repos.** Its README still
  documents the honest ceiling: *"Please refrain from opening issues about the following features, as they
  are server-sided and will NEVER work: Jam (hosting … requires Premium), Native playlist downloading,
  Very High audio quality."* Forks persist as `EeveeSpotifyReborn`.
- **Spotilife** — the predecessor; *"stopped working on new Spotify versions"* per EeveeSpotify's history.
- **Spotify++ / TweakBox / SpotiFree** — the sideloaded-store era. `artemgordinskiy/Spotifree` is an
  unrelated and *discontinued* macOS app that *"automatically mutes ads"*, i.e. a volume fader, no
  circumvention at all. Worth citing because it is often confused with the iOS tweak, and because "mute
  the ad" is a different legal posture from "unlock Premium".

The common thread: every iOS approach patches the client's own premium detection, which is precisely
Theory A, and iOS distribution (TestFlight revocation, cert revocation) adds a second failure mode.

### 4.6 Telegram-distributed mods

The scene now distributes via Telegram channels and short-lived repo dumps (xManager's `@xManagerUpdates`,
`@SpotifyModSupport`, the HYDRV catalogue, and the `r/SpotifyLatestModAPK` community). Properties:

- No signing continuity, no provenance, and Play Protect warnings are routine.
- The French write-up makes the risk explicit: *"Installer un APK modifié implique de confier son compte
  Spotify à une application qui n'a pas été publiée par l'éditeur officiel … une source, un dépôt ou un
  fichier peut être remplacé ou compromis."*
- Supply-chain compromise is not hypothetical for this class of app.

Myspoti's GitHub-Releases + Obtainium + signed-build posture is the counter-position, and it is worth
saying so explicitly in the README ("this is why there is no Telegram").

---

## 5. The YouTube-Music clients — where the *features* actually live

These cannot give you Spotify audio, and most cannot give you Spotify library either. They are the best
source of mechanism ideas, because they are 2–5 years ahead on player UX and they compete for the same
"free music on Android" user.

### 5.1 Metrolist (15,630 stars, GPL-3.0, pushed 2026-12-03) — the current leader

Android + iOS + desktop, Material 3 Expressive, InnerTube backend (`InnerTubeX`), lyrics via `Lyprio`,
real-time sync backend `metroserver`. Feature list, verbatim and abbreviated:

> *"YouTube Music playback with or without signing in … Discord Rich Presence and scrobbling through
> Last.fm and ListenBrainz … Casting to Google Cast, F-Cast and SONOS devices, and over DLNA … **Backup
> and playlist imports from 30+ clients and 6 services** … Music recognition through Shazam … Lyrics with
> translation and romanization … **Canvas from Apple Music, Spotify and YouTube Music** … Player,
> thumbnail, miniplayer and background styles … Custom fonts and app icons"*
> — https://github.com/MetrolistGroup/Metrolist

Also: *"Content filters for AI-generated content, explicit-only playback and SFW-only playback"* and
*"Listen Together for shared playback online"* (with SimpMusic compatibility).

It also prints the warning every one of these projects should print and most do not:

> *"The use of Metrolist to access YouTube Music may violate YouTube's Terms of Service. You use
> Metrolist at your own risk … We have received no reports of bans or restrictions for using Metrolist,
> but that does not guarantee your account's safety."*

**Worth stealing (high value):** *"Backup and playlist imports from 30+ clients and 6 services."*
Myspoti imports from a Spotify link. A **migration importer** — take an export from Spotube, Metrolist,
SimpMusic, YouTube Music Takeout, Apple Music CSV, or a plain CSV, and build the matching Spotify
playlist — is the single cheapest growth feature in this document, because it is the exact moment a user
of a rival app can be converted without losing their library. It also pairs with the review-before-commit
converter idea from Spotifeur (§2.4).

**Worth stealing (2):** *"Canvas from Apple Music, Spotify and YouTube Music"*. Myspoti has Canvas from
Spotify. Apple Music's animated artwork and YT Music's video loops cover songs Spotify has no Canvas for;
both are publicly fetchable. Cheap coverage win for the immersive player.

**Worth stealing (3):** content filters. *"AI-generated content"*, *"explicit-only"*, *"SFW-only"*. This is
new in 2026 and it is the kind of toggle parents and playlist-curators ask for. It also fits Myspoti's
existing per-shelf home customisation.

**Worth stealing (4):** Last.fm + ListenBrainz scrobbling with a single settings pane. Myspoti has stats
and a recap but no external scrobble target; scrobbling is table stakes for the exact user who sideloads.

### 5.2 SimpMusic (14,173 stars, GPL-3.0, pushed 2026-12-02) — the feature maximalist

Android + desktop, Compose Multiplatform. A partial list of things Myspoti does not have: *"Recognize
the song playing near you"*, *"Add your own synced lyrics, line by line or word by word"*, *"Read YouTube
comments in Now Playing"*, *"Three Now Playing styles … a redesigned Apple Music player with Apple
Music-style lyrics"*, *"Ten-band equalizer with … AutoEq headphone profiles"*, *"Pick the speaker,
headphones or Cast device SimpMusic plays on, without moving other apps' audio"*, *"SimpMusic Wrapped …
plus monthly recap playlists"*, *"shareable listening receipt"*, *"Send your sign-ins from Android to
Desktop by scanning a QR code"*, *"Listen Together: shared rooms that play in sync with friends,
compatible with Metrolist"*, *"AI song suggestions and an AI reading of your music taste"*.
— https://github.com/maxrave-dev/SimpMusic

Also this, which is the cleanest statement of the shared technical premise in the field:

> *"SimpMusic uses YouTube Music's public-facing endpoints — the same endpoints the official mobile and
> web clients use to fetch catalog metadata, stream URLs, and search results. Instead of rendering
> Google's official UI on [screen]…"*
> — https://www.simpmusic.org/blogs/open-source-youtube-music-client

**Worth stealing:** *"Ten-band equalizer with … AutoEq headphone profiles"* and *"Pick the speaker …
without moving other apps' audio"*. Myspoti has a 10-band EQ and no AutoEq import; AutoEq is a
JSON-per-headphone database of PEQ filters, and importing a profile is a settings-screen feature, not an
audio-engine change. Similarly, per-app audio routing that does not steal the session from other apps
is a real complaint driver on Android 14+.

**Worth stealing (2):** *"Add your own synced lyrics, line by line or word by word, to songs that have
none"* — a lyrics **editor**. Myspoti has word-by-word lyrics already; letting users author a missing
one (and export it as LRC) turns a lyrics gap into a contribution, and it is the kind of feature that
gets its own Reddit threads. Keep it local, export to LRC.

### 5.3 InnerTune (6,158) / OuterTune (5,473) / InterTune — the dynasty

`z-huang/InnerTune` (GPL-3.0, last push 2025-11-13) is the ancestor of most of the Android YT-Music
clients: Material 3, YouTube Music via InnerTube, local file support added by OuterTune, which then
forked into InterTune and others. OuterTune describes itself as *"A Material 3 Music Player for Android
with local file & YouTube Music support. Forked from InnerTune"* (F-Droid:
https://f-droid.org/en/packages/com.dd3boh.outertune/).

Structural lesson, not a feature: this family is a **fork chain** (InnerTune → OuterTune → InterTune;
ViMusic → RiMusic → ViTune), and each fork exists because the parent stopped merging. It is the
maintenance model of this whole niche. Myspoti's protection is upstream ownership plus a distributed
extension system, so contributions have somewhere to go that is not a competing APK.

### 5.4 ViMusic (9,465) / RiMusic (3,901) / ViTune

- **ViMusic** archived 2026-03-15, last functional commit 2023: *"THIS APP IS DEAD. Use a fork of it"*
  (issue #1492). 730 open issues at archive time.
- **RiMusic** — *"It began as an extension of ViMusic, then acquired its own identity"*, then its README
  became *"This project, is closed."* Repo archived, 704 open issues. Features it had that are worth
  noting: *"Fetch, display, edit, translate synchronized, or not, songs lyrics"*, *"Audio control:
  volume app, device, playback speed, pitch, normalization, skip silence"*, *"Import/Export online,
  RiMusic playlists, can share with friend all RiMusic playlists"*.
- **ViTune** died of *"playback stopping in between the music"* (r/fossdroid), i.e. a backend
  breakage nobody could fix fast enough.

The pattern across all three: **the project dies when the backend breaks and the maintainer is one
person.** That is the risk of depending on an undocumented endpoint with no local capability to fall
back on — and it is the argument for Myspoti's extension model having multiple audio sources rather
than one.

### 5.5 Echo Music (2,941, GPL-3.0, pushed 2026-12-01)

A YT-Music client (APKMirror shows 107,786 downloads for the GitHub build). Notable engineering:
*"Added PoToken extraction, stream client, and Lyrics v2"* and, per DeepWiki, a custom Media3/ExoPlayer
engine. Its relevance to us is indirect and cautionary: the *Spotify* Echo extension (a community
add-on that plays Spotify audio through a YT-Music client) is the one the ban reports name. Echo itself
is a legitimate YT-Music client; the *pattern* — "one app, plus a community extension that adds Spotify
playback" — is precisely the legal shape to avoid.

### 5.6 Harmony Music (3,090, GPL-3.0) — dead, but its licence is a template

README opens with *"❗This repository is no longer maintained."* Its licence adds a condition on top of
GPL-3.0:

> *"Copied/Modified version of this software can not be used for 'non-free' and profit purposes. You can
> not publish copied/modified version of this app on closed source app repository like PlayStore/AppStore."*

That is exactly the anti-rebranding clause the repo's own `AGENTS.md` in this project warns about (the
GPL-3.0 no-relicensing problem). Worth citing when explaining *why* Myspoti's GPL-3.0 matters: the
licence is the only thing that stops a closed-source "Spotify Premium Free" fork shipping your work.

Other features: *"Import song, Playlist, Album, Artist via sharing from Ytube/Ytube Music"*, *"Piped
playlist integration"*, *"Flexibility to switch between Bottom & Side Nav bar"*, *"Android Auto support"*.

### 5.7 Musify (4,501, GPL-3.0, pushed 2026-12-03)

*"Unlock the full potential of music: Stream effortlessly with one app!"* — Dart/Flutter, YouTube via
Piped-style sources, Spotify playlist import, offline. F-Droid's anti-feature flag is blunt:
*"This app promotes or depends entirely on a non-free network service. Depends on Youtube for music."*

The takeaway is about **F-Droid**: any app whose core depends on a third-party streaming service gets
the "non-free network service" anti-feature, which is how the FOSS-hardline audience filters you. Worth
knowing before chasing an F-Droid listing for a Spotify client — you will get that flag, and the
hardliners will read it.

### 5.8 Namida (6,990, pushed 2026-11-20)

Local-first player with YouTube support, Flutter, taglib indexer. Sound features that are genuinely
ahead of everything else, and mostly *not* portable because they need a real file pipeline: *"Bit-perfect
Playback, USB DAC Direct Access, Exclusive Mode (desktop) & 32-bit float audio"*, *"Parametric Equalizer
with AutoEQ import"*, *"Sound Effects like Bass Enhancer, Reverb, Virtual Surround, 8D Audio & Vocal
Remover"*, *"Smart Crossfade with Beat Matching"*, *"Per-track Speed, Pitch, Volume & Equalizer"*,
*"Audio Path, see every step from the file to your device"*.

Portable subset: **"Audio Path"** as a diagnostics screen (show the actual pipeline: source → decoder →
resampler → output device) is perfect for a web-player client that people constantly misdiagnose. And
*per-track* playback adjustments are cheap to store alongside the existing stats.

### 5.9 Pear Desktop / formerly `th-ch/youtube-music` (34,178, MIT)

The desktop Electron-ish wrapper with a **plugin ecosystem** that is the most mature in this space:
ad-blocker, downloader, SponsorBlock, Discord RPC, etc. Repo now resolves to `pear-devs/pear-desktop`.
Its model — *first-party app, community plugins, plugin API documented* — is the reference implementation
of what Myspoti's extension docs should look like. Also **Beatbump** (1,126, AGPL-3.0, archived): a
privacy-respecting YT-Music *web frontend*, dead because *"Music doesn't play"*. Frontend-only proxies
of a streaming service do not survive.

### 5.10 Aonsoku (987, MIT) and Symphony (1,725, AGPL-3.0) — the self-hosted corner

Aonsoku is a *"modern desktop client for Navidrome/Subsonic servers built with React and Electron"*, now
with podcasts and cast support; Symphony is *"a lightweight, elegant music player … for your offline
music experience"* (local only, Android 9+). Neither touches Spotify. Their relevance is **the user they
represent**: someone with a music library who wants a beautiful player. That user is a plausible Myspoti
user too — which is why "local files + extension sources" (the Orpheon 1.0.0 direction) and "Spotify
account" are not mutually exclusive audiences, and why the player *looks* (Immersive, collection pages)
matter as much as the catalog.

---

## 6. (a) Mechanics genuinely worth stealing — all fit the web-player architecture

Ranked by value/effort. "Portable" here means: no Spotify binaries, no key path, no modified client.

1. **Migration importer from rival apps.** Metrolist's *"backup and playlist imports from 30+ clients and
   6 services"*. Accept Spotube/Metrolist/SimpMusic/YT-Takeout/CSV exports → resolve → create Spotify
   playlists. Cheapest conversion funnel in the category, and it is pure playlist-write API work
   Myspoti already has. *(§5.1)*
2. **Review-before-commit playlist converter.** Spotifeur's *"uncertain matches highlighted, each track
   replaceable by another search result or left out before the new playlist is created"* plus CSV
   export. Turns a messy import into a 30-second confirmation. *(§2.4)*
3. **Cross-source verification of resolved audio** ("Skibidisong" heuristic): compare the first seconds /
   duration of a candidate source against a second candidate before committing, and skip rather than
   play the wrong song. Fixes the #1 complaint of every YT-backed client. *(§2.4)*
4. **Three named environment warnings** (battery saver, notifications off, no Widevine) surfaced on first
   launch and in a diagnostics page, before the user files "music stops randomly". *(§2.2)*
5. **Audio Path / pipeline diagnostics.** Show source → decoder → resampler → output, plus codec and
   bitrate actually negotiated. Namida proves users want it; Spotiboost proves the failure modes are
   invisible without it. *(§5.8, §2.2)*
6. **Server-provided artwork colours.** Use Spotify's `fetchExtractedColors` /
   `getDynamicColorsByUris` instead of local extraction so tints match Spotify's own design. *(§2.1)*
7. **Experimental extension index** ("store"): name, icon, author, capabilities, one-tap install. Keeps
   the URL-install path for power users, adds a discovery surface for everyone else. Nuclear and Pear
   Desktop both prove the model. *(§3.5, §5.9)*
8. **AutoEq profile import** for the existing 10-band EQ, plus per-headphone presets. Pure settings
   work. *(§5.2)*
9. **Canvas from Apple Music + YouTube Music** as additional sources when Spotify has no Canvas.
   *"Canvas from Apple Music, Spotify and YouTube Music"*. *(§5.1)*
10. **Content filters**: hide podcasts/audiobooks everywhere (SpotX, user-demanded), hide
    explicit-only / SFW-only / AI-generated (Metrolist). *(§4.4, §5.1)*
11. **User-authored word-by-word lyrics** with LRC export for tracks with no synced lyrics. Turns a gap
    into a contribution. *(§5.2)*
12. **Scrobbling to Last.fm + ListenBrainz** from one settings pane. Table stakes for this audience.
    *(§5.1)*
13. **Two small multiplayer wins**: Jam invite-link/QR resolution *without joining* (Outify's
    `spotify jam shortlink resolution`), and "Listen Together"-style shared rooms if Spotify's Jam stays
    restricted on free accounts. *(§2.5, §5.1)*
14. **An MCP/local control API** so the player can be driven by an agent or home automation. Nuclear
    ships it; it costs one documented socket and buys a category of integration posts. *(§3.5)*

## 7. (b) Not directly portable — only possible with a different audio source

State these as constraints, not backlog items.

| Idea | Why it cannot be ported | Who does it |
|---|---|---|
| Bit-perfect / USB-DAC / exclusive-mode / 32-bit float output | Playback is Spotify's web player at AAC ≤256 kbps inside a WebView; there is no PCM stream of our own to hand to a DAC. | Namida |
| True lossless FLAC | Requires Tidal/Qobuz/Amazon as the audio source, i.e. a different service entirely. | SpotiFLAC |
| Parametric EQ beyond 10 bands / convolution / 64-band | Needs an insert between decoder and output. Myspoti's 10-band + limiter over the mirror is the ceiling; "real" DSP means a different audio path. | Namida, Symfonium |
| Vocal remover, 8D, virtual surround, reverb, bass enhancer | Same: needs the decoded samples. | Namida |
| Beat-matched smart crossfade | Requires per-track beat grids computed from decoded audio *and* sample-accurate mixing. Myspoti's crossfade is a fade policy, not a mix. | Namida |
| Arbitrary stream resolution (any quality, any client, Token bypass) | Depends on InnerTube / API internals, and for Spotify on the key path (librespot, playplay) which is now both broken and DMCA'd. | All YT clients, Outify |
| Song recognition (Shazam-style mic capture) | Technically possible but it is a separate ML pipeline; Metrolist pulls it from a Shazam API wrapper. Not audio-source dependent — listed here only because every YT client has it and it looks like parity. | Metrolist, SimpMusic |
| Offline *Spotify-native* downloads | Server-side Premium flag. No client trick makes it work (EeveeSpotify says so explicitly). Myspoti's extension-based download is the only legal shape. | — |

## 8. (c) Patterns that got projects in trouble — the avoid list

**Legal, in order of how often it actually happened:**

1. **Patched-client premium unlock → C&D and DMCA.** ReVanced's Unlock Premium patch, Sep 2025; complied
   with, never reinstated. (TorrentFreak, revanced.app/announcements/15.)
2. **Shipping Spotify's binaries → DMCA as "derivative work", whole fork network.** EeveeSpotify,
   2025-08-14, **520 repos** removed. The lesson generalises to any APK extraction — including
   Spotifeur's `liborbit-jni-spotify.so` and its `protocol/` notes on `login5`/client-token attestation.
3. **Key derivation / DRM reimplementation → §1201, named files.** `spotify-dl-cli` (May 2026),
   `unplayplay` + `ArchiveTune`'s `SpotifyPlayPlayPipeline.kt` (Nov 2026), and librespot's own README
   declaring the path dead for new accounts.
4. **Redistributing modded APKs → whole repo.** `gamelsz/spotify-premium-apk`, Jul 2026.
5. **Trademark, name and logo → C&D that names it first.** Spotube, 2025-04-30: *"the main complain was
   actually the use of their trademarked and registered logo and product name in our website."* No
   DMCA needed; a letter was enough to force a rewrite.
6. **"API abuse" as a named grievance.** Same letter: *"Other ones were the abuse of their developer
   platform and APIs."* This is the one claim that could reach a web-player client, and the reason not
   to use any credentialed developer-platform endpoint for anything a normal user-agent would not.
7. **Platform ToS, acknowledged up front, is survivable.** Metrolist prints the YouTube ToS warning;
   it is fine. Silence is what looks like bad faith in a takedown review.
8. **Distribution channel determines blast radius.** Telegram/unsigned APKs (SpotiCap, xManager-era mods)
   have no provenance and get the Play Protect warning; GitHub Releases + signed builds + in-app updater
   (Myspoti) is the defensive posture.

**Engineering (what actually killed the projects):**

9. **Depending on one undocumented backend with one maintainer.** ViMusic, RiMusic, Harmony, ViTune,
   Beatbump, BlackHole — all dead, all for this. Multiple independent audio sources per capability is
   the structural fix, and it is what Spotube/xManager/Nuclear each arrived at.
10. **Shipping a UI that scrapes Spotify's DOM classes.** SpotiCap's "immutable `sc-*` classes" is a
    rewrite waiting for the next Spotify build. Read data; don't parse layout.
11. **Damaging the user's *account* rather than the app.** The ReVanced soft-ban (Dec 2025) and the Echo
    extension bans are the reputational worst case: the user cannot fix it by uninstalling.
12. **A plugin runtime nobody can write plugins in.** Spotube's `hetu_script` detour cost a year
    (no LSP, broken syntax highlighting). If the extension API is the moat, its developer experience is
    a first-class product, with docs, a CLI (`myspoti-cli`), and examples.
13. **A one-person release cadence against a moving target.** InnerTune → OuterTune → InterTune is a
    fossil record of merges stopping.

---

## 9. Comparison table

Star counts and push dates read from the GitHub API on 2026-12-03. "Portable" is judged against a
web-player client with a sandboxed extension system: **yes** = mechanism fits as-is, **partly** = idea
fits but needs rework, **no** = needs a different audio path.

| App | Platform | Audio source | Standout features | License | Stars / activity | Portable? | Why |
|---|---|---|---|---|---|---|---|
| SpotiDuck | Android | Spotify WebView | Ad-block, widgets, Android Auto via web wrapper; credits Spotifuck | (no licence file in releases repo) | 238 (Quackify) / active 2026-11-30 | **yes** | Same architecture as us; its failure-mode list is our QA checklist |
| Quackify | Android | WebView token + Pathfinder for UI | Native UI over Pathfinder; server artwork colours; 3 player flavours | GPL-3.0 (README) | 238, active daily | **yes** | Artwork-colour endpoint and multi-flavour builds are directly usable |
| Spotiboost | Android | Spotify WebView (GeckoView) | Injected mobile UI, lock-screen controls, battery/notification warnings | MIT | 2, new (2026-11-13) | **yes** | The three named warnings are the best support-cost reduction in the field |
| SpotiCap | Android | Spotify WebView (Capacitor) | "No forced shuffle", CSS theming, desktop UA spoof | (site claims OSS) | Telegram-distributed, unverifiable | **partly** | The no-shuffle user need is real; the CSS-scraping implementation is a trap |
| Spotifeur | Android | Spotify's own ARM64 engine bundled + YT Music + local | Multi-source playlists, playlist converter, per-network quality, Skibidisong verification, protocol docs | GPL-3.0 (conflicts with bundled blob) | 117, active | **partly** | Steal the converter + cross-source verification; do **not** copy the bundled engine or `login5` notes |
| Outify | Android | librespot (Premium only) | librespot on Android, Jam start/end/invite, Material 3 | GPL-3.0 | 230, active; broke on Sep-2026 credential revocation | **no** (feature ideas **yes**) | Requires Premium and dies with librespot's DRM change; Jam shortlink resolution is portable |
| librespot | Cross-platform lib | Spotify native protocol (Premium) | Connect receiver, the reference for the whole native path | MIT | 7,416, active | **no** | README: new accounts cannot get audio keys, `audio key error 0 1`, no workaround |
| Spotube | Android/desktop/iOS | YouTube, Piped, JioSaavn (plugins) | Plugin metadata (hetu_script), MusicBrainz/ListenBrainz, time-synced lyrics regardless of plugin | AGPL-3.0 | 51,108, very active (v6, 2026-11) | **partly** | The C&D response is the strategic template; its plugin DX pain is our warning |
| SpotiFlyer | Android/desktop | YT Music / JioSaavn / SoundCloud downloads | Paste-a-Spotify-link downloader | GPL-3.0 | 11,337, dead (2024-10) | **no** | Downloader-only; successor Soundbound rates 2.6★ on 500K+ installs |
| Soundbound | Android/desktop | User-installed source plugins | Plugin catalogue for downloads/streaming | Closed-ish, Play Store | 500K+ installs, 2.6★ | **partly** | Proves commercial demand for BYO-source; ad+IAP monetisation is the wrong lane for us |
| BlackHole | Android/iOS | YT / JioSaavn | Playlist import from Spotify, Flutter UI | GPL-3.0 | Repo deleted by author; mirrors only | **no** | Dead; teaches the single-maintainer risk and the value of an export path |
| SpotiFLAC | Android + desktop | Tidal/Qobuz/Amazon by Spotify match | True FLAC resolution, no source account | open source (varies by fork) | ~v7.x active | **no** | Different supply chain and different legal exposure; belongs in a community extension |
| spotDL | CLI | YouTube by Spotify match | Metadata + lyrics tagging at scale | MIT | 27,048, active | **partly** | Its matching/verification logic is worth reading for import & download extension design |
| Nuclear | Windows/macOS/Linux | Plugin-provided sources | Plugin store + SDK, MCP server, themes | AGPL-3.0 | 19,057, very active | **yes** | The plugin-store pattern and MCP control API are directly transferable |
| ReVanced (Spotify) | Android | Patched official client | Premium unlock (removed), cosmetics only now | GPL-3.0 | ecosystem-wide | **no** | Premium patch DMCA'd Sep 2025; server-side soft-bans; only cosmetic patches survive |
| xManager | Android | Redistributed modded APKs | APK catalogue, upgrade/downgrade | GPL-3.0 | 12,084, archived 2026-04-06 | **no** | Pivoted to HYDRV because hosting mods was the liability |
| SpotX | Windows/macOS/Linux | Patched desktop client (JS layer) | Ad block, hide podcasts/audiobooks, update block | MIT | 23,620, active | **partly** | Survives because it patches the same layer we drive; "hide podcasts" is a real feature gap |
| EeveeSpotify | iOS | Patched official client (`offline.bnk`) | Fake Premium, custom lyrics providers (Genius/LRCLIB/Musixmatch) | none (proprietary tweak) | DMCA'd 2025-08-14, 520 repos | **no** | Theory A in its purest form; lyrics-provider cascade idea is fine |
| Spotilife / Spotify++ / SpotiFree | iOS/macOS | Patched client / ad mute | Sideloaded premium unlock; Spotifree only muted ads | none / discontinued | dead / discontinued | **no** | Client patching; unrelated macOS ad-muter often confused with the tweak |
| Metrolist | Android/iOS/desktop | YouTube Music (InnerTube) | Import from 30+ clients, Canvas from 3 services, content filters, Cast/SONOS/DLNA, Listen Together | GPL-3.0 | 15,630, very active | **yes** | Import/migration and content filters are the two biggest wins available to us |
| SimpMusic | Android/desktop | YouTube Music | AutoEq profiles, lyrics authoring, comments in player, Wrapped + monthly recap, AI taste reading | GPL-3.0 | 14,173, very active | **partly** | AutoEq + lyrics editor port; on-device AI and comments do not |
| InnerTune | Android | YouTube Music | Material 3, InnerTube, the ancestor of the family | GPL-3.0 | 6,158, last push 2025-11 | **no** | Its importance is historical (the fork dynasty) |
| OuterTune | Android | YouTube Music + local files | Local + streaming in one player, download support | GPL-3.0 | 5,473, active | **partly** | The local-files-plus-streaming unification matches our direction |
| ViMusic | Android | YouTube Music | The original minimal YT-Music client | GPL-3.0 | 9,465, archived 2026-03-15 | **no** | Dead; "THIS APP IS DEAD. Use a fork" |
| RiMusic | Android | YouTube Music | Lyrics edit/translate, per-app vs device volume, playlist sharing | GPL-3.0 | 3,901, **closed/archived** | **partly** | The lyrics-edit feature idea survives the project |
| Echo Music | Android | YouTube Music | PoToken + custom ExoPlayer engine, 79 languages | GPL-3.0 | 2,941, active | **no** | Its *extension* is the one named in Spotify account-ban reports — avoid that shape |
| Harmony Music | Android/desktop | YouTube / YT Music / Piped | Import by sharing, Piped playlists, Android Auto, side/bottom nav switch | GPL-3.0 + no-profit/no-Play-Store clause | 3,090, unmaintained | **partly** | Its licence clause is the argument for our own GPL-3.0 stance |
| Musify | Android | YouTube (Piped-style) | Stream + download one app, Spotify playlist import | GPL-3.0 | 4,501, active | **partly** | F-Droid flags it "non-free network service" — know that before chasing F-Droid |
| Namida | Android/desktop | Local + YouTube | Bit-perfect/USB DAC, AutoEq PEQ, per-track DSP, Audio Path screen, beat-matched crossfade | NOASSERTION (source-available) | 6,990, active | **partly** | Audio Path and per-track settings port; the DSP does not |
| Pear Desktop (ex `th-ch/youtube-music`) | Desktop | YouTube Music | Mature plugin ecosystem, ad block, downloader, SponsorBlock | MIT | 34,178, very active | **yes** | The reference model for a documented, living plugin API |
| Beatbump | Web | YouTube Music proxy | Privacy frontend for YT Music | AGPL-3.0 | 1,126, archived | **no** | "Music doesn't play" — frontend proxies of a streaming service don't survive |
| Aonsoku | Desktop | Navidrome/Subsonic | Polished desktop client, podcasts, casting | MIT | 987, active | **no** | Different catalog entirely; useful only as a design reference for collection pages |
| Symphony | Android | Local files | Lightweight, elegant offline player | AGPL-3.0 | 1,725, active | **no** | Local-only; design reference |
| Orpheon (`kota-zo`) | Android/TV/Wear | Extension sources + local + radio | **This is Myspoti renamed at v1.0.0** — not a competitor, excluded from scoring | GPL-3.0 | 2,433, active 2026-11-17 | n/a | Listed so the next researcher does not mistake it for a rival |

---

## 10. Sources

Primary (read directly):

- `kota-zo/Orpheon` README + CHANGELOG — https://github.com/kota-zo/Orpheon
- GitHub DMCA archive, Spotify notices: 2025-08-14, 2026-03-17, 2026-05-28, 2026-07-09,
  2026-09-14, 2026-11-12 (×2) — https://github.com/github/dmca/tree/master/2025/08 and `/2026`
- Spotube: repo, CHANGELOG v5.0.0, issues #2702 / #2791, DEV.to migration write-up
  (https://dev.to/team-spotube/why-we-migrated-to-compose-multiplatform-33i8),
  AlternativeTo v5.0 summary
- TorrentFreak, "ReVanced Complies With Spotify Takedown" —
  https://torrentfreak.com/revanced-complies-with-spotify-takedown-but-explores-options-to-fight-back/
- `anddea/revanced-patches` issue #1312 (soft-ban) + maintainer comment
- librespot README (DRM/key-delivery warning) — https://github.com/librespot-org/librespot
- Outify README (credential revocation notice) — https://github.com/iTomKo/Outify
- Spotifeur README + `docs/FAQ.md` + `protocol/` index — https://github.com/jean-voila/Spotifeur
- Quackify README + commit log — https://github.com/23fpsz/Quackify
- SpotiDuck releases README — https://github.com/23fpsz/SpotiDuck-Releases
- Spotiboost README — https://github.com/Ufoex/Spotiboost
- SpotiCap feature page — https://spoticap.com/
- Metrolist README — https://github.com/MetrolistGroup/Metrolist
- SimpMusic README + "open-source YouTube Music client" blog — https://github.com/maxrave-dev/SimpMusic
- InnerTune / OuterTune / ViMusic / RiMusic / Harmony / Musify / Namida / Echo Music READMEs
- Nuclear README — https://github.com/nukeop/nuclear
- SpotX README — https://github.com/SpotX-Official/SpotX
- xManager repo (archived) — https://github.com/Team-xManager/xManager
- EeveeSpotify README (via forks; upstream blocked with HTTP 451)
- SpotiFlyer issue #3010 / #3013; Soundbound Play Store listing; spotiFLAC PyPI listing
- Indian Express, "Spotify disables modded apps", 2024-11-27
- kyoshiro.fr, "xManager arrête ses mods Spotify", 2026-06-14
- Spotify for Developers, "Introducing some changes to our Web API", 2024-11-27
- F-Droid listings and forum threads (BlackHole, OuterTune, Musify); r/fossdroid, r/xManagerApp,
  r/SpotifyLatestModAPK threads as cited inline

Numbers: GitHub REST API `/repos/{owner}/{repo}` read 2026-12-03 (stars, `archived`, license,
`pushed_at`, open issues).
