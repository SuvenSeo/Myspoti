# Everything: the complete inventory

Every name in the research in one place: the apps, what Spotify paywalls, all 68 asks, all 73
mechanics, all 36 ideas, and the selection. Detail and sources live in
[the field](2026-12-the-field.md), [the feature space](2026-12-feature-space.md) and the six
reports under [raw/](raw/).

## 1. The apps

| App | Platform | Audio source | Standout | Licence | Stars | Portable? |
|---|---|---|---|---|---|---|
| Quackify (was SpotiDuck) | Android | Spotify WebView | Native UI over Pathfinder, server artwork colours | GPL-3.0 | 238 | yes |
| Spotiboost | Android | Spotify WebView (GeckoView) | Injected mobile UI, three environment warnings | MIT | 2 | yes |
| Spotifeur | Android | Bundled Spotify engine + YT Music + local | Multi-source playlists, review-before-commit converter, cross-source verification | GPL-3.0 | 117 | partly |
| Outify | Android | librespot | Jam start/end/invite, Material 3 | GPL-3.0 | 230 | no |
| Spotube | Android/desktop/iOS | YouTube, Piped, JioSaavn via plugins | Plugin metadata, MusicBrainz/ListenBrainz | AGPL-3.0 | 51.1k | partly |
| Spicetify | Desktop | Spotify's own (patched) | Marketplace of themes, custom apps, extensions | MIT | large | yes (model) |
| ReVanced | Android | Patched official client | Patches, now cosmetic only | GPL-3.0 | large | no |
| xManager | Android | Redistributed APKs | APK catalogue, upgrade and downgrade | — | 12.1k | no |
| SpotX | Desktop | Patched client JS | Ad block, hide podcasts, extension layer | MIT | 23.6k | partly |
| EeveeSpotify | iOS | Patched client | Fake Premium, lyric-provider cascade | none | DMCA'd | no |
| Metrolist | Android/iOS/desktop | YouTube Music | Import from 30+ clients, Canvas from 3 services, content filters, Listen Together | GPL-3.0 | 15.6k | yes |
| SimpMusic | Android/desktop | YouTube Music | AutoEq, lyric authoring, monthly recap, AI taste reading | GPL-3.0 | 14.2k | partly |
| InnerTune | Android | YouTube Music | Material 3, the fork ancestor | GPL-3.0 | 6.2k | partly |
| OuterTune | Android | YouTube Music + local | Local and streaming in one player | GPL-3.0 | 5.5k | partly |
| ViMusic | Android | YouTube Music | Minimal client, dead | GPL-3.0 | 9.5k | partly |
| RiMusic | Android | YouTube Music | Lyric editing and translation, archived | GPL-3.0 | 3.9k | partly |
| Namida | Android/desktop | Local + YouTube | USB DAC, AutoEq PEQ, Audio Path, beat-matched crossfade | source-available | 7.0k | partly |
| Nuclear | Desktop | Plugin-provided | Plugin store with a documented SDK, MCP server | AGPL-3.0 | 19.1k | yes |
| Pear Desktop | Desktop | YouTube Music | Mature plugin ecosystem | MIT | 34.2k | yes |

Adjacent by lesson rather than by feature: **spotDL** (27.0k, MIT) for matching logic;
**SpotiFlyer** (11.3k, dead) and **Soundbound** (500k installs, 2.6 stars) for the downloader
shape; **Harmony**, **ViTune**, **Beatbump** and **BlackHole** for how one-backend projects die.

## 2. What Premium is, line by line

- **Ad-free music** — "Ad-free music listening — Listen to uninterrupted music. Enjoy your favorite tracks without any audio ads."
- **Offline downloads (music)** — "Download songs, albums, and playlists… A maximum of 10,000 tracks across up to 5 devices." Free plan comparison table: podcasts downloadable on Free, music downloads Premium only
- **Play in any order / unlimited skips** — "Play songs in any order — Enjoy Spotify your way on every device with unlimited skips and full control over what plays next."
- **Lossless** — "Stream in lossless audio… up to 24-bit/44.1 kHz FLAC"
- **Audio quality control** — Web player: "You can't adjust music quality on the web player."
- **Crossfade / Automix / Mix (transitions)** — "Crossfade — For: Premium"; "Automix — For: Premium"; "Mix your favorite playlists" under Premium benefits
- **Offline Backup** — Premium benefits: "If you forgot to download ahead of time, you can still listen offline with your Offline Backup"
- **Sleep timer** — Not marked Premium in support docs; not available over Spotify Connect
- **Queue (add, reorder, clear)** — Play Queue article labels Mobile and tablet "For: Premium"; the Desktop and web player section carries no Premium label
- **Smart Shuffle** — "For listeners on free (mobile): Smart Shuffle is always active on mobile… For listeners with Premium: you can turn on Smart Shuffle"
- **"Enhanced" / Enhance** — Superseded by Smart Shuffle in 2023
- **AI DJ** — "DJ — For: Premium"
- **AI Playlist / "Prompted playlist"** — Listed under Premium benefits; newsroom calls AI Playlist "Premium-only"
- **SongDNA** — Premium benefits: "Find out who's behind your favorite tracks… songwriters, producers, and inspiration"
- **Daylist** — "Users on our free experience around the world will find their daylists regularly updating"
- **Blend** — Community KB: "Premium and free users"
- **Song Psychic** — 2024 launch: "available to Spotify's free and Premium subscribers in 64 markets"
- **Listening stats / badges (top-listener, early fan)** — the web route answers with an "open the app" modal; the native app keeps them to itself
- **Host a Jam** — "Note: Premium is needed to start and host a Jam. Free users can join and add songs to a Jam hosted by a Premium user"
- **Group Session** — Retired; "Group Session has been replaced by Jams"
- **Spotify Connect (control another device)** — Support page carries no Premium label; "Spotify Free now works on Bose/Sonos" (2018-)
- **Spotify Connect as a *player* (third-party client registers a device)** — Not documented; measured by librespot maintainers
- **Audiobooks** — "Eligible Premium plans include a monthly allocation of audiobook listening hours" — 15 h/month in the US for Individual, Family/Duo manager; Student and members excluded
- **Music videos** — "Watch music videos uninterrupted" (Premium benefits); beta Premium-only in US/Canada from Dec 2025
- **Podcast exclusives** — Some Spotify-owned/exclusive shows may carry ads on Premium too ("Spotify Premium reserves the right to insert ads on exclusive podcasts")
- **Podcast ads** — "Premium removes ads from the music listening experience" — podcasts keep dynamic and host-read ads on Premium
- **Lyrics** — "Lyrics are now available for Spotify users across both our free and Premium tiers" (after the 2023–24 cap was dropped); lyrics saved for offline singing are reported Premium-only
- **Karaoke / "Sing"** — No global karaoke product; "Sing" via Joysound is Japan-only
- **Merch, Concerts, Live Events** — Not listed as Premium anywhere
- **K-Pop ON!, Peloton workouts, DJ-software export** — Premium benefits list them as Premium extras

What the free web player still permits: play any context from any position; pause, resume,
seek, next, previous; a full editable queue (add, remove, reorder, play-next, jump-to); shuffle,
smart shuffle, four repeat modes, volume, podcast speed; library writes including folders, pins
and collaborative playlists; playlist create, edit, visibility, cover and reorder; search across
nine entity types; home, browse, categories, What's New; artist, album, playlist and profile
pages; discography, related artists, similar albums; track and artist radio; line-synced lyrics
with colours; Canvas; credits; friend activity; Connect device list and transfer; joining a Jam.

## 3. What listeners ask for: 68 wants in 13 themes

**Library and collection management**

1. See who follows my playlist, and who liked it
2. Organise Liked Songs by genre (or any axis)
3. Custom sort for Liked Songs, and sort by anything
4. Tags and metadata I control
5. Bring back the heart
6. Multiple accounts in one app
7. Pin more than four things
8. Remove things from Recently Played / reset the taste profile
9. Make Liked Songs shareable
10. Show me everything I've downloaded
11. Playlist covers and folder images

**Discovery, radio, and control of the algorithm**

12. Shuffle that doesn't feel broken
13. Block an artist, not just "don't play this"
14. An AI filter for the catalogue
15. More than one recommendation engine
16. Radio that's a real radio
17. Kill the shuffle-locked-album experience

**Personalisation, AI, and the trust problem**

18. Label and hide AI-generated tracks
19. Stop adding surfaces to the player
20. Reset / retrain the taste profile
21. Ask my stats questions
22. Stems: play the vocals, mute the drums

**Statistics**

23. More than one day a year of stats
24. Stats that survive catalogue churn
25. Streaks, pinned favourites, profile widgets
26. Wrapped you can keep

**Social**

27. A friend feed that isn't a broadcast studio
28. Playlist-as-social-object
29. Real-time "what my friends are listening to", done right
30. Party mode with a shared queue that free accounts can host
31. Playlist transfer between services

**Offline, ownership, and local files**

32. Download on a free account
33. My own storage, my own folder
34. Let other apps play my downloads
35. Storage that doesn't explode
36. Local files that actually work
37. Offline lyrics
38. Cross-device offline sync

**Lyrics**

39. Lyrics for the song I'm actually listening to
40. Word-level sync as the default
41. Meanings, annotations, and translations without leaving the player

**Statistics-adjacent: scrobbling**

42. Scrobbling that doesn't break
43. Last.fm *and* the open alternatives
44. My listening history, exportable

**Audio quality and DSP**

45. Lossless without paying for it
46. Equaliser presets per device
47. Crossfade everywhere, and gapless that's actually gapless
48. Concert-level loudness control

**Podcasts and audiobooks**

49. Hide podcasts from a music app
50. Podcast controls that match podcast listening
51. Audiobook <-> text sync

**UX, accessibility, and trust**

52. A light mode
53. Let me choose what the app opens to
54. Two-factor authentication
55. Accessibility that doesn't regress
56. Comfortable tap targets and no accidental navigation
57. Widgets and lock screen
58. Big-screen and remote navigation
59. App size and battery

**Cross-device**

60. Play on several speakers at once
61. Pick the output device by default
62. Handoff that continues the queue
63. Car integration that isn't abandoned
64. Native HomePod / console / platform builds

**Would never be allowed (piracy-adjacent)**

65. A Premium-unlocked Spotify
66. Download the Spotify catalogue
67. Play YouTube as a fallback when Spotify lacks a track
68. Skip non-music segments (SponsorBlock-style)

## 4. Mechanics from other music apps: 73

**Discovery and recommendation surfaces**

- Daylist — the playlist that changes with the hour
- Sonic-similarity browsing: "more like this exact sound"
- The mood × tempo grid
- Flow: one button, infinite, tunable
- Radio that continues from a whole album
- Conversational queue editing
- Hum, sing, or whistle to find it
- Auto-Shazam: always-on discovery you forget about
- Skill-derived charts: the "Sing" chart
- Samples: the vertical discovery feed
- Genre map / artist network browsing
- Negative feedback that names itself

**Now playing, lyrics and karaoke**

- The vocal fader (Sing)
- Beat-by-beat lyric choreography
- Time-synced expert commentary
- Classical work/composer/recording hierarchy
- Digital booklets and liner notes
- Credits as a first-class screen
- Timestamped comments on the timeline
- Lyrics translation and romanisation in place
- Video-synced performance and the "now playing" canvas
- Motion artwork

**Memory, recap and habit loops**

- Stories-style highlight reel + all-time dashboard
- The monthly recap playlist
- Streaks with a forgiving definition
- "On this day" and anniversaries
- Album of the Day / a daily card, seeded and explainable
- Scrobbling as passive identity
- Weekly stats beats yearly
- Milestones as cards, not badges
- Time capsule
- Concert radar
- Circadian auto-mix

**Social and community**

- Friends' now-playing in a home-screen widget
- Blend with a taste-match percentage
- Ratings, reviews and lists as a social object
- The completed-album ledger
- Direct artist support
- Reviews attached to a moment
- The "what I'm listening to" share card, honestly
- Public listening rooms / listen-along

**Library and power-user mechanics**

- Multiple named queues, each with its own state
- Smart playlists from rules and tags
- Per-network and per-output transcode policy
- Instant Mix from anywhere
- Library hygiene: duplicate and near-duplicate detection
- Folder browsing alongside the database
- Multi-source library merge with provenance badges
- Offline intent expressed as a ring
- Resume across devices and inputs

**Audiophile and transition craft**

- Per-output EQ presets and AutoEQ by headphone model
- Distortion/headroom warning on the EQ
- The audio-chain readout
- Whole-album-quality toggles with a badge
- Harmonic-mixing-aware queue
- Stems and live re-arrangement
- Smart transitions between tracks

**Android surface craft — where a client stops being a skin**

- Shared-element hero morph into the player.
- Gesture vocabulary with three tiers.
- Haptic grammar.
- Live-progress ring on the play button.
- Quick Settings tile + media session extras.
- Wear OS tile and complication.
- Dynamic home-screen shortcuts.
- A widget that is a surface, not a shortcut.
- Assistant and App Actions.
- Lock-screen / notification lyrics line.
- Typography and motion as a system.

**Experimental, AI, and creation**

- Natural-language playlist generation
- Weekly spoken preview of recommended podcasts
- Annotated text at the point of curiosity
- Creation-adjacent surfaces
- Generative ambience as a layer

## 5. The wild ideas: 36 in seven families

**Family A — Hear what you are actually playing**

1. Pulse — the actual sound, as a visual and as a feeling
2. Karaoke Forge — the instrumental you were never given
3. Mixing Desk — the EQ that finally applies to Spotify
4. Beat Lock — tempo, phase and "the one", live
5. Room Light — your lights are the visualiser

**Family B — Rooms full of people**

6. Mesh — the same song on eight phones, in sync, with no account drama
7. Party Screen — the TV becomes the stage, the guests queue from a web page
8. Pass the Aux — a physical ritual for a phone
9. Stem Table — four phones, one song, one band

**Family C — Know yourself**

10. Music DNA — your taste, computed on the phone, for you to look at
11. Taste Autopsy — why this song works on you
12. Time Machine — replay any hour of your listening life
13. Sonic Journal — the diary your ears write
14. Sleevenotes — liner notes for playlists that never had any
15. Doppelgänger — borrow a stranger's week
16. Anti-Algorithm — a Home row that is provably not Spotify's

**Family D — Summon it**

17. Catch — Shazam, but it hands you the song
18. Scan — the sleeve is the link
19. Earworm — hum it and find it
20. Everything You Played — one journal across every app
21. Voice DJ — no cloud, no wake-word fee

**Family E — Craft, on audio you actually own**

22. Practice Room — learn the part
23. Chord Sheet — chords nobody transcribed
24. Turntable — the record player your downloads deserve
25. Cassette — a mixtape with rules
26. Blind Codec Test — can you actually hear it?
27. Hearing Profile — an EQ built from your own ears
28. Cross-source AutoMix — mix that includes Spotify songs

**Family F — The surfaces people actually touch**

29. Live Update lyrics — the lock screen sings
30. Vinyl — a widget that is actually a record
31. Wake Alarm — your own music, at 6:00, fading up
32. Watch — the beat on your wrist
33. Ambient screen — the TV that is not a menu

**Family G — Broadcast and artifacts**

34. Podcast Clipper — a 30-second moment, with words burned in
35. On-Device Radio with a Host
36. Month, as a Poster

## 6. The selection

The twelve to build, ranked by surprise × feasibility over risk:

| # | Idea | Mechanism | Cost |
|---|---|---|---|
| 1 | Karaoke Forge | capture own mix, mid/side vocal cut, htdemucs stems, word-timed lyrics | L |
| 2 | Party Screen | TV stage, LAN page and QR, guests queue and vote | M |
| 3 | Pulse + Room Light | capture, FFT and onsets, Compose visuals, haptics, WLED/Hue | M |
| 4 | Mesh | Nearby Connections star, NTP offset, acoustic onset nudge | L |
| 5 | Music DNA | 30 s previews, CLAP embedding, taste map, MusicBrainz neighbours | L |
| 6 | Catch | mic, songrec fingerprint, Spotify search, play or queue | M |
| 7 | Cassette | offline sides from downloads, J-card, QR recipe | M |
| 8 | Live Update lyrics | Android 16 ProgressStyle fed by word timings | S |
| 9 | Practice Room | stems, pitch-preserved speed, bar grid, per-stem mute | M |
| 10 | Cross-source AutoMix | live tempo from capture, local deck beat-matched, Spotify ramp | L |
| 11 | Taste Autopsy | credits, key and tempo, Genius, history, four sentences | M |
| 12 | Hearing Profile | threshold staircase, capped EQ compensation | S |

The twelve mechanics, by value per week:

Migration importer · review-before-commit converter · cross-source verification · three named
environment warnings · Audio Path diagnostics · server artwork colours · extension index ·
AutoEq import · Canvas fallbacks · content filters · user-authored lyrics · scrobbling.

Sequence, one theme per release: **2.11** library control, importer, scrobbling, recap rework.
**2.12** sound-reactive: Pulse, karaoke, credits, Live Text lyrics. **3.0** Party Screen and Mesh.

## 7. Ecosystem moves

- Pick the front door and finish the rename: one repo, one package id, one README, one Discord.
- Submit to the Obtainium catalogue; then F-Droid with a reproducible build and no bundled updater, then IzzyOnDroid.
- Make the extension store a platform: trust tiers, automated gates, a versioned contract, security disclosure.
- Keep ARMv7 and the universal APK; nearly 29 % of the fork's downloads are 32-bit.
- Fund with Ko-fi, GitHub Sponsors and a bounty board; never with ads, telemetry or paid unlocks.
- Publish a signing-key fingerprint page and monitor for fakes rather than chasing Telegram.

