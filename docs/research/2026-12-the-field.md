# The field, December 2026

What every app in this space is doing, what Spotify's paywall actually is, and what listeners
keep asking for. The companion document, [the feature space](2026-12-feature-space.md), turns
this into things we could build.

Evidence was gathered on 3 December 2026: GitHub's API for stars, licences and push dates;
Spotify's own help and newsroom pages; GitHub's DMCA archive; the Spotify Community Ideas board;
962 top Reddit posts from 2023–2026 across nine subreddits; 200 top-reacted issues in the four
biggest FOSS music clients; and this repository's own captures under `docs/api`. Figures are as
of that date. Sources are at the end.

## 1. Two products now share this architecture

`github.com/kota-zo/myspoti` redirects to **`kota-zo/Orpheon`** (created 14 October 2026,
2,433 stars). Its 1.0.0 README opens "Formerly Myspoti", and the shipped public app is no longer
a Spotify client: it is an extension-based player with no account, describing songs through
Deezer, iTunes and MusicBrainz, playing your own files and Live Radio, and taking sound and
downloads only from extensions the user installs. Its "Not included" list says outright: no DRM
circumvention, no audio or download source of its own, no hosted content, **no ad blocking**.
The Discord the README links to is named "MySpoti (discontinued)".

This checkout is still the Spotify line (2.10.2), with sign-in, the Web Player engine and ad
removal. The split matters for every recommendation below, because the two lines disagree about
the product's premise, and the rename has already fragmented the ecosystem: 14 repositories
carry the `myspoti-extension` topic, **zero** carry `orpheon-extension`.

## 2. The legal cone

Spotify does not enforce one rule. It enforces four, in order of how often they actually fire:

1. **Shipping or patching Spotify's binaries** → DMCA as a derivative work. EeveeSpotify
   (14 August 2025) was processed against the **entire fork network, 520 repositories**.
2. **Key derivation or DRM reimplementation** → §1201, named files. `spotify-dl-cli`
   (May 2026), `unplayplay` and ArchiveTune's pipeline (November 2026).
3. **Redistributing modded APKs** → whole repo. `spotify-premium-apk`, July 2026.
4. **Trademark, name and logo** → a cease-and-desist that names it first. Spotube's letter of
   30 April 2025 led with the registered logo and product name on its website, then "abuse of
   their developer platform and APIs".

Two supporting facts. The ReVanced premium patch was DMCA'd in September 2025 and ReVanced
complied rather than counter-notice; by December 2025 users reported **server-side soft-bans**
that survive reinstalling, and the RVX maintainer closed the thread with "Spotify support has
been dropped". And the native route closed by engineering as well as law: librespot's README now
says Spotify changed its key-delivery mechanism, so accounts created after its cutoff "can no
longer obtain the audio decryption keys" (`audio key error 0 1`, no known workaround).

**Consequence for us.** No Spotify web-player wrapper appears in any of the eight notices since
2025. Everything in the notices is a derivative of Spotify's own binary, key path or trademark.
The web-player architecture is the only one left that has never been named — which is exactly
why the extension system, not the Spotify engine, is the thing worth investing in.

## 3. The field, compared

Star counts and push dates read from the GitHub API on 3 December 2026.

| App | Platform | Audio source | Standout | Licence | Stars / activity | Portable? |
|---|---|---|---|---|---|---|
| Quackify (was SpotiDuck) | Android | Spotify WebView | Native UI over Pathfinder, server artwork colours, per-flavour builds | GPL-3.0 | 238, active | **yes** |
| Spotiboost | Android | Spotify WebView (GeckoView) | Injected mobile UI, three named environment warnings | MIT | 2, new | **yes** |
| Spotifeur | Android | Bundled Spotify engine + YT Music + local | Multi-source playlists, playlist converter, cross-source verification | GPL-3.0 (conflicts with the bundled blob) | 117, active | **partly** |
| Outify | Android | librespot | Jam start/end/invite, Material 3 | GPL-3.0 | 230, broke on credential revocation | **no** (ideas yes) |
| Spotube | Android/desktop/iOS | YouTube, Piped, JioSaavn via plugins | Plugin metadata, MusicBrainz/ListenBrainz, synced lyrics from any source | AGPL-3.0 | 51.1k, active | **partly** |
| Spicetify | Desktop (patched client) | Spotify's own | Marketplace: themes, custom apps, extensions | MIT | large, active | **yes** (model) |
| ReVanced | Android | Patched official client | Patches, now cosmetic only | GPL-3.0 | large | **no** |
| xManager | Android | Redistributed APKs | APK catalogue | — | 12.1k, archived Apr 2026 | **no** |
| SpotX | Desktop | Patched client JS | Ad block, hide podcasts, extension layer | MIT | 23.6k, active | **partly** |
| EeveeSpotify | iOS | Patched client | Fake Premium, lyric-provider cascade | none | DMCA'd, dead | **no** |
| Metrolist | Android/iOS/desktop | YouTube Music | Import from 30+ clients, Canvas from 3 services, content filters, Listen Together | GPL-3.0 | 15.6k, active | **yes** |
| SimpMusic | Android/desktop | YouTube Music | AutoEq, lyric authoring, monthly recap, AI taste reading | GPL-3.0 | 14.2k, active | **partly** |
| InnerTune / OuterTune | Android | YouTube Music (+ local) | Material 3, the fork dynasty | GPL-3.0 | 6.2k / 5.5k | **partly** |
| ViMusic / RiMusic | Android | YouTube Music | Minimal client; lyrics editing and translation | GPL-3.0 | 9.5k / 3.9k, both dead or archived | **partly** |
| Namida | Android/desktop | Local + YouTube | Bit-perfect USB DAC, AutoEq PEQ, Audio Path screen, beat-matched crossfade | source-available | 7.0k, active | **partly** |
| Nuclear | Desktop | Plugin-provided | Plugin store with a documented SDK, MCP server | AGPL-3.0 | 19.1k, active | **yes** |
| Pear Desktop | Desktop | YouTube Music | Mature plugin ecosystem | MIT | 34.2k, active | **yes** |
| spotDL / SpotiFlyer / Soundbound | CLI / Android | YouTube by Spotify match | Download pipelines, link matching | MIT / GPL-3.0 | 27.0k / 11.3k dead / 500k installs | **partly** |

Two patterns are worth naming. **Every project that depended on one undocumented backend is
dead** — ViMusic, RiMusic, Harmony, ViTune, Beatbump, BlackHole — and the survivors (Spotube,
Nuclear, Metrolist) all arrived at multiple independent sources per capability. And **the
projects that shipped a patched binary are the ones that got letters**; the ones that shipped a
player and let users bring sources are the ones still standing.

## 4. What is portable here

Fourteen mechanics that fit a web-player client with a sandboxed extension system, ranked by
value per week of work:

1. **Migration importer** from rival apps — accept Spotube/Metrolist/SimpMusic/YT-Takeout/CSV
   exports, resolve, write Spotify playlists. Metrolist does 30+ clients and six services.
   Pure playlist-write API work, and the cheapest conversion funnel in the category.
2. **Review-before-commit converter** — uncertain matches highlighted, each replaceable or
   droppable before the playlist is created (Spotifeur). Turns a messy import into 30 seconds.
3. **Cross-source verification** of resolved audio — compare the first seconds and duration of
   a candidate against a second candidate, skip rather than play the wrong song. This is the
   number-one complaint of every YouTube-backed client.
4. **Three named environment warnings** on first launch and in diagnostics — battery saver,
   notifications off, no Widevine (Spotiboost). The best support-cost reduction in the field.
5. **Audio Path / pipeline diagnostics** — source → decoder → resampler → output, with the
   codec and bitrate actually negotiated (Namida; Spotiboost proves the failures are invisible
   without it).
6. **Server-provided artwork colours** — `fetchExtractedColors` / `getDynamicColorsByUris`
   instead of local extraction, so tints match Spotify's own (Quackify).
7. **An extension index** — name, icon, author, actions, screenshots, one-tap install, with the
   URL path kept for power users (Nuclear, Pear Desktop).
8. **AutoEq profile import** into the existing 10-band EQ, plus per-headphone presets.
9. **Canvas from Apple Music and YouTube Music** as fallbacks where Spotify has none.
10. **Content filters** — hide podcasts, hide audiobooks, explicit-only, mark AI-generated.
11. **User-authored word-by-word lyrics** with LRC export for tracks nobody synced.
12. **Scrobbling** to Last.fm and ListenBrainz from one settings pane. Table stakes here.
13. **Jam invite-link resolution without joining**, and a local listen-together path.
14. **A local control API** so the player can be driven by an agent or home automation.

## 5. What is not portable, ever

State these as constraints, not backlog.

| Idea | Why not |
|---|---|
| Bit-perfect / USB-DAC / exclusive mode / 32-bit float | Playback is Spotify's page at AAC ≤256 kbps inside a WebView; we have no PCM stream of our own to hand a DAC. |
| True lossless FLAC | Different service. Spotify's lossless (launched 10 Sep 2025) is not offered to the web client at all. |
| Parametric/convolution EQ beyond 10 bands | Needs an insert between decoder and output. |
| Vocal remover, 8D, surround, bass enhancement on Spotify audio | Same: needs the decoded samples of the stream. |
| Beat-matched crossfade of two Spotify streams | Needs beat grids and sample-accurate mixing; ours is a fade policy. |
| Arbitrary stream resolution / key bypass | librespot's path is both broken and DMCA'd. |
| Native Spotify offline downloads | Server-side Premium flag. Extension-based downloads are the only legal shape. |
| Hosting a Jam on a free account | `403 FREE_USER_NOT_ALLOWED`. Build social locally instead. |
| Private Session, "hide in this playlist" | The web build reports `isSupported: false` / `canBan: false`. |
| Sample-accurate mixing of Spotify's own stream | The ceiling of this architecture, and the reason Family A in the companion document captures *our own output* instead. |

## 6. The paywall map

Spotify's own words, from its Listen offline help page: *"On the free version, you can only
download podcasts... You need to go online at least once every 30 days."* And from Jam's page:
*"Premium is needed to start and host a Jam. Free users can join."* Those two sentences generate
most of the demand in section 7.

The free tier changed on 15 September 2025: free mobile got Pick & Play, Search & Play and
Share & Play against a hidden daily on-demand allowance, after which 6 skips/hour returns — and
Spotify **kept queueing as Premium**. The web player has no such meter. That asymmetry is the
product.

What the page permits on a free account, proven in this repo's captures: any context from any
track or position; pause/resume/seek/next/previous; a full queue with add, remove, reorder,
play-next and jump-to; shuffle, smart shuffle, four repeat modes, volume, podcast speed; library
writes including folders, pins and collaborative playlists; playlist creation, editing,
visibility, cover upload and reorder; search across nine entity types; home, browse, categories,
What's New; artist, album, playlist, profile pages; discography, related artists, similar
albums; track radio and artist radio; lyrics with line sync and colours; Canvas; credits;
friend activity through the desktop endpoint; Connect device list and transfer; joining a Jam.

Four things are gated in the native apps but reachable in the page, and they are the interesting
ones:

| Feature | Gate in the apps | What the page does |
|---|---|---|
| **Queue** | Premium on free mobile since Sep 2025 | Works fully, editable, reorderable |
| **Crossfade** | Moved behind Premium in 2026; support page now says "For: Premium" | Users report the web player still crossfades; ours is our own volume ramp anyway |
| **Quality** | App offers low/normal/high on free and hides "very high" | The page's streamer accepts `setMediaPlaybackQuality({audio: "very_high"})`; whether the server honours it for free is **untested** |
| **Jam join** | Docs say remote join needs Premium | Declaring in-person `CONTROL` mode returns 200 and the host follows |

Ten experiments worth running, in value order — each settles a question we currently guess at:
free → `very_high` bitrate measured over a minute; smart shuffle via `context_enhancement`;
audiobook playback on free (preview-only? metered?); podcast downloads on free (the
`storage-resolve` operation is in the inventory and unused); music-video licence on free (do not
build, but know); crossfade inside the page; `requestPromoCode` for an honest upgrade surface;
SongDNA ops; lyrics `capStatus` across markets; which Home shelves appear on free.

What free accounts get from us today that they cannot get from Spotify: no ad breaks, a real
queue, crossfade, the quality knobs, downloads through extensions, and Jam joining.

## 7. What listeners ask for

Ranked by (how many people visibly ask) × (how far Spotify is from shipping it) × (whether we can
close it). Vote counts are Spotify Community Ideas as displayed on 3 December 2026.

| # | Want | Loudest evidence |
|---|---|---|
| 1 | Offline downloads on a free account | Spotify's own help page; the whole alt-client ecosystem exists for this |
| 2 | Filter or label AI-generated music | 15,145 votes on one idea; 2,110-upvote Reddit thread; Apple shipped AI tags in 2026 |
| 3 | See who follows or likes a playlist | **26,490 votes — the most-voted idea on the board**, still open |
| 4 | Shuffle that doesn't repeat the same 40 songs | Four threads at 840 / 830 / 653 / 595 upvotes, four years running |
| 5 | Real library organisation: genre, tags, custom sort, filters | 5,478 votes on genre organisation, plus 5,568 on resetting the taste profile |
| 6 | Scrobbling that just works, to Last.fm *and* alternatives | r/lastfm threads at 1,951 and 1,867; Spotify forced a Last.fm re-auth in 2026 |
| 7 | Deeper stats than Wrapped | stats.fm's existence; "Wrapped cut a whole month" 755 upvotes |
| 8 | Lyrics for the songs Spotify doesn't have | 562-upvote thread; Apple shipped offline lyrics |
| 9 | Control over the algorithm's input | 15,145 + 2,110 + 1,624 votes; "exclude from taste profile" shipped late 2025 as a partial answer |
| 10 | Multiple speakers at once | 8,528 votes, unanswered for years |
| 11 | Hide podcasts from a music app | 8,644 + 5,053 votes |
| 12 | Cross-device handoff that continues the queue | 911 upvotes wishing Apple had Spotify's behaviour; 5,152 on a default Connect device |
| 13 | A player that doesn't bloat, nag or re-layout | 2,856 / 1,695 / 1,106 / 682 upvotes |
| 14 | Lossless without Premium | 1,655 / 1,597 / 1,942 / 951 upvotes around the launch |
| 15 | Reset the taste profile | 5,568 votes |

Three themes have the widest gap between demand and what exists:

**Ownership.** Offline, local files, export. Free accounts cannot download at all; Premium caps
at 10,000 tracks on five devices and demands a connection every 30 days. The biggest 👍 clusters
in the FOSS ecosystem are "give me my files back" (InnerTune #1167, Metrolist #119, ViMusic #83).
We already have the pieces — extension downloads, local files, media cache, encryption at rest —
and are missing the finish: external folder access, storage accounting, local/stream merging,
offline lyrics, export.

**Library control.** Tags, sorting, genre, the taste profile. This is the largest democratic
signal in the research, and all of it is client-side for us, because we render our own library
from the page's data. A real local index — tags, BPM and era, play counts, custom sort, "reset"
via ignore lists — converts the loudest vote block into shipped features at low risk.

**Trust.** AI labelling, a quiet UI, honest scrobbling. The most-upvoted *negative* demand of
2026 is anti-AI and anti-surface. A 15,145-vote idea, a 2,110-upvote thread, and stats.fm's board
drowning in "remove the AI tab" requests are one phenomenon: people no longer trust the app to be
a music player. Our intersection is narrow and credible — an AI-suspect badge and filter, a
quiet mode, no upsell surface, scrobbling that doesn't break every six months.

## 8. What we should not build

- **Anything that unlocks Premium.** xManager, ReVanced and EeveeSpotify exist to bypass
  entitlements; Spotify blacklists patched clients within days. We sign into the user's real
  account with real entitlements. This is the line that keeps the project alive.
- **Downloading Spotify's catalogue.** The extension system fetches from the user's own
  configured sources; that must stay explicit and visible.
- **Scraping the page's DOM.** SpotiCap parses immutable `sc-*` classes and is a rewrite waiting
  for the next build. Read data; never parse layout.
- **One backend, one maintainer.** The fossil record — InnerTune → OuterTune → InterTune — is
  what a single undocumented dependency looks like after two years.
- **Damaging the user's account.** The ReVanced soft-ban and the Echo extension bans are the
  reputational worst case: the user cannot fix it by uninstalling.
- **Multi-room audio through Spotify.** One Connect session per account. Say no publicly rather
  than half-ship it.
- **A plugin runtime nobody can write plugins in.** Spotube's `hetu_script` detour cost a year.
  If the extension API is the moat, its developer experience is the product: docs, a CLI,
  examples, and a store that shows what an extension does before it installs.

## 9. Sources

Primary, read directly on 3 December 2026:

- `kota-zo/Orpheon` README and CHANGELOG — https://github.com/kota-zo/Orpheon
- GitHub DMCA archive, Spotify notices: 2025-08-14, 2026-03-17, 2026-05-28, 2026-07-09,
  2026-09-14, 2026-11-12 — https://github.com/github/dmca
- Spotify help, "Listen offline" — https://support.spotify.com/uk/article/listen-offline/
- Spotify help, "Start or join a Jam" — https://support.spotify.com/us/article/jam/
- Spotify newsroom, lossless launch, 10 September 2025 — https://newsroom.spotify.com
- TorrentFreak, "ReVanced complies with Spotify takedown"; `anddea/revanced-patches` #1312
  (soft-ban reports); librespot README (key-delivery warning)
- Spotube, DEV.to migration write-up and the cease-and-desist account — https://dev.to/team-spotube
- Spotifeur README and FAQ; Quackify README; Spotiboost README; SpotiDuck releases;
  Outify README (credential revocation)
- Metrolist, SimpMusic, InnerTune, OuterTune, ViMusic, RiMusic, Harmony, Musify, Namida, Nuclear,
  SpotX, Pear Desktop, spotDL READMEs and issue trackers
- Spotify Community Ideas board, all-time Popular, 3 December 2026 —
  https://community.spotify.com/forum/en/categories/ideas
- Reddit, 962 top posts 2023–2026 across r/spotify, r/truespotify, r/AppleMusic, r/YoutubeMusic,
  r/Deezer, r/lastfm, r/androidapps, r/fossdroid, r/sideloaded (scores as archived)
- stats.fm feedback board — https://feedback.stats.fm/
- This repository's own captures: `docs/api/*.md`, `docs/extensions/*.md`, `docs/automix/*.md`
