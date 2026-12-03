# The feature space, December 2026

What we could build next, constrained to what this architecture can actually do. The evidence
behind each claim is in [the field](2026-12-the-field.md).

Every idea below names its mechanism, so it can be judged rather than admired. Costs are one
engineer's weeks. "Score" is the ratio of surprise × feasibility to risk, not beauty.

## 1. The five levers

Everything in this document comes from five facts about the app as it stands.

1. **We can capture our own output.** The Web Player plays under our UID, so `MediaProjection`
   with `AudioPlaybackCaptureConfiguration.addMatchingUid(ourUid)` and `AUDIO_USAGE_MEDIA` copies
   the speaker mix in real time. Not Spotify's stream, not a decoded DRM buffer — what comes out.
   That turns the page from a black box into a signal: spectrum, onsets, tempo, phase. It is the
   foundation of eight of the ten Tier 1 ideas and the one spike to run first.
2. **The extension catalogue is a platform.** `lyrics.provide`, `audio.source`,
   `download.source`, `home.sections`, `search.provide`, `menu.items`, `player.buttons`,
   `trackinfo.provide`, `webview.page`, `status`, plus settings with `section` and `role`. Each is
   a place someone else can add a capability without our release schedule.
3. **The page already ships better metadata than the apps show.** Word-level `syllables` in
   `color-lyrics/v2`, server-extracted artwork colours in `getDynamicColorsByUris` and
   `fetchExtractedColors`, Canvas, credits through `queryTrackCreditsGroupedModal`, radio through
   `inspiredby-mix/v2`, friend activity through `presence-view/v1/buddylist`, full discography.
4. **We own bytes.** Extension downloads, local files and the media cache are ours to decode,
   analyse, mix and re-encode — the only place where real DSP is legal and possible.
5. **We own the surfaces.** Media session, lock screen, widget, Android Auto, TV, Wear, Cast,
   Quick Settings. Android 16's `Notification.ProgressStyle` is the only custom lock-screen
   layout the platform allows, and it can carry word-timed lyrics.

## 2. Tier 1 — the ten to build

### 1. Karaoke Forge — strip the vocal from anything

*The chorus hits, the room sings, and the lead vocal drops out — on a track with no karaoke
version anywhere.*

Three tiers of ambition in one feature. **Presentation first:** oversized word-timed lyrics,
ghost next line, per-line progress — we already receive the timings; this is craft, not data.
**Instant fader:** capture → mid/side suppression (`out = L − k·C`, `C = (L+R)/2`, delay-compensated
k = 0.6–1.0, spectral gate so the bass survives) at ~40 ms, no model, every device. **Forge:**
while the song plays, cache the captured 3–4 minutes and run htdemucs through ONNX in the
background (~2× real time), giving real vocal/backing separation, a backing-vocal fader, and a
guide melody.

*Cost:* M for presentation + fader, L for Forge. *Risk:* storing derivatives of Spotify audio is
ToS-adjacent even on-device — opt-in per track, user-deletable, never exportable, never playable
outside a Spotify session. htdemucs wants ~1.5–2 GB; refuse on low-RAM devices and fall back.
Separation quality is capped by the ~128 kbps free source. *Score:* 9.

### 2. Party Screen — the TV becomes the stage, guests queue from a browser

*Nobody installs an app. Guests scan a QR, queue two songs each, and boo the third.*

The leanback app already plays through the Web Player, so it can host: a full-bleed stage with
Canvas, word-timed lyrics and the next-up strip; a tiny `ServerSocket` HTTP server on the LAN
serving one self-contained HTML page; a QR of `http://<lan-ip>:<port>/?t=<token>`; guest POSTs that
add `spotify:track:` URIs through `player.addToQueue` and reorder, with per-token rate limits and
a host kick switch. Votes aggregate locally and never touch Spotify. No Jam, works on free.

*Cost:* M. *Risk:* LAN-only by design (that is the feature); force "TV is the output" or phones
drift against the TV; session token, six-digit join code, host moderation. *Score:* 10.

### 3. Pulse — the actual sound, as a visual and as a feeling

*The lower edge of the screen breathes with the kick drum, and on a Pixel the phone buzzes on the
808s in your hand.*

Capture → 2048-point FFT at a 10 ms hop on a dedicated thread → band energies and spectral flux,
with the existing `automix` beat detector on a rolling 8 s window → Compose at 60 fps, a throttled
Glance widget, and `VibratorManager` amplitude envelopes. Use the track's real Spotify palette
from `getDynamicColorsByUris` so the visual belongs to the song. Ship **Room Light** as an
extension: WLED (UDP), Hue CLIP v2 (local bridge), Govee LAN, at 25–40 Hz, beat-synced, with
per-transport latency compensation.

*Cost:* M (2 weeks), plus 3 for Room Light. *Risk:* `RECORD_AUDIO` and a per-session
`MediaProjection` consent — make Pulse a mode ("Show mode"), never a background default. Budget
3–6 %/h and gate on charge state. Nothing Spotify-side. *Score:* 9.

### 4. Mesh — eight phones, one song, in sync, no account drama

*A road trip, a hostel kitchen, a workshop; one phone becomes the remote, the rest become
speakers spread around the room.*

`Nearby Connections` star for control, or `NsdManager` + TCP. The host picks the context and a
start time `T` on the host clock; peers estimate offset with a five-packet NTP-style exchange
(±2 ms on LAN) and call `player.play(context, index, positionMs)` to land on `T`. The capture
closes the loop: each phone measures its actual audio onset against `T` and issues one seek nudge,
then re-measures every 30 s and corrects only above 25 ms. Each guest on their own account —
state that plainly, because one account cannot hold two sessions.

*Cost:* L (6–8 weeks; the sync math is easy, device QA is not). *Risk:* Spotify start latency
varies 40–300 ms per device and network, so the acoustic loop is mandatory; seeks cost a licence
fetch and the free-tier 429 window matters; Bluetooth adds fixed output latency
(`AudioTrack.getTimestamp` corrects it). Honest target: ±25 ms. *Score:* 9.

### 5. Music DNA — your taste, computed on the phone

*"Why do I like this?" answered with evidence instead of a vibe.*

Thirty-second previews (`feedBaselineLookup` / `trackPreview` already carry `previews`) → CLAP
embedding on-device → a 2-D taste map, nearest neighbours, and a "you are here" that is genuinely
yours. Pair it with **Taste Autopsy**: credits, key and tempo from the analyser, Genius annotations
and your own play history, rendered as four sentences. Where Spotify has nothing, MusicBrainz and
ListenBrainz supply "more like this outside Spotify".

*Cost:* L. *Risk:* Spotify retired audio features for new apps, so every taste claim is computed
locally — which is also the honest story. Embedding quality on 30 s previews is the unknown;
measure before designing the map. *Score:* 8.

### 6. Library control — tags, sort, and an honest filter

*Liked Songs by genre, my own tags, and no podcasts in my music app.*

Three things at once, all client-side because we render our own library: a local index with tags
(era, tempo, key, mood, play count, "AI-suspect"), sorting and filtering on any of them; a
Smart Shuffle that covers the whole list rather than the first 100 loaded (#207); and content
filters that actually hold — hide podcasts and audiobooks everywhere, explicit-only, and an
AI-suspect badge with a one-tap hide. Seeded from `getTrack`, credits, and the analyser, never
from a server.

*Cost:* M. *Risk:* the local index has to survive catalogue churn — key by URI, reconcile, and
never block a screen on it. AI detection is a heuristic; say "suspect", give the reason, let the
user correct it. *Score:* 8 — the loudest demand block in the research, closed cheaply.

### 7. Recap that doesn't wait for December

*Monthly, yearly, and all-time, with a reel you can save.*

We have a year recap. Add monthly granularity, an all-time tab, a stories-style reel (one
highlight per page, exportable as video), milestones as cards rather than badges, "on this day"
and anniversaries, and a streak with a freeze so it forgives one missed day. Apple shipped exactly
this shape for Replay '26, and it turns one annual spike into weekly return.

*Cost:* M. *Risk:* all local — no Spotify dependency, but the numbers must be honest about what
they miss (offline plays, other devices). *Score:* 8.

### 8. Scrobbling that doesn't break

*Every play, to Last.fm and ListenBrainz, from one pane — and exportable.*

A first-party scrobbler with a queue that survives offline, dedupes on resume, and handles the
catalogue's ISRC/MusicBrainz ids for matching. Add CSV/JSON export of your own history, because
"give me my data back" is the same demand as ownership. Consider a `playback.events` extension
hook so third-party destinations exist without our code.

*Cost:* M. *Risk:* Last.fm's auth dance and rate limits; timestamps must come from play start,
not scrobble time. *Score:* 8.

### 9. Migration importer, with a review step

*Bring your playlists in from anywhere in 30 seconds.*

Accept Spotube, Metrolist, SimpMusic, InnerTune/OuterTune, YouTube Takeout and CSV exports;
resolve each track; highlight uncertain matches with alternatives; let every row be replaced or
dropped before the playlist is created; export the result to CSV too. Metrolist does 30+ clients
and it is pure playlist-write API work.

*Cost:* M. *Risk:* resolution quality — use the cross-source verification heuristic (compare
duration and first seconds against a second candidate) and skip rather than guess. *Score:* 8.

### 10. Catch and Earworm — find the song, then keep it

*Hold up the phone, it names the track, and it is queued before the chorus ends.*

`songrec` (GPL) on-device fingerprinting from the microphone → Spotify search → play, queue or
like. Earworm is the same pipeline fed by a hum: a short pitch-contour sketch matched against a
local candidate set. Both are offline and immune to Spotify's hash rotation.

*Cost:* M for Catch, L for Earworm. *Risk:* the fingerprint index is big; Catch is the shippable
half, and it is the parity feature every rival has. *Score:* 8, 6.

## 3. Tier 2 — medium scope, distinctive

- **Cassette** — offline curated sides built from downloads, with a J-card and a QR "recipe" so
  someone can rebuild your mixtape from their own sources (M).
- **Practice Room** — Forge stems, pitch-preserved speed, per-stem mute, and a bar grid from the
  analyser (M).
- **Chord Sheet** — on-device chord estimation from downloads, plus a capo and transposition
  view; a `trackinfo.provide` extension can supply better ones (M).
- **Mixing Desk** — route our own output through a real processor chain: night mode, mono for one
  earbud, per-song loudness matching, hard limiter. XL and risky: it is a second audio path with
  its own lifecycle, and it breaks Cast while active. Do it as an opt-in "Studio output" mode.
- **Beat Lock** — live tempo and beat phase with a click track, using Beat This! on a sliding
  window and a PLL across window boundaries (M).
- **Credits as a screen** — songwriters, producers, engineers, session players, each tappable,
  with "appears on" and "more by" (S; the operation is already documented).
- **Live Update lyrics** — word timings fed to Android 16's `Notification.ProgressStyle`, so the
  lock screen sings (S).
- **Concert radar** — upcoming shows for artists in your library, once the five concert
  operations are captured (M after a capture session).
- **Time Machine** — replay any hour of your listening life from the dealer's play-history push
  (S).
- **Doppelgänger and Anti-Algorithm** — borrow a stranger's week; and one Home row that is
  provably not Spotify's, built from your own tags and the open catalogues (M).
- **Ambient screen** — the TV that is not a menu: cover, canvas, lyrics, time, no chrome (S).
- **Offline lyrics editor** — write and export LRC for tracks nobody synced; the second-best
  answer to a missing lyric (M).

## 4. Tier 3 — research bets

Worth a spike, not a promise: cross-source AutoMix that mixes Spotify into local decks on a
detected bar grid; the blind codec test (can you actually hear 256 vs 128? wildly shareable);
a hearing profile built from a threshold staircase and folded into a capped EQ; timestamped
comments anchored to a lyric line through the comments operations; natural-language playlist
building through a `search.provide`/`home.sections` extension; generative ambience from the
analyser; and Stem Table (four phones, four stems) which is a great video and a mediocre product.

## 5. What we do not build

- Anything that unlocks Premium, or downloads Spotify's catalogue. That is the line the whole
  project stands on, and the notices in [the field](2026-12-the-field.md#2-the-legal-cone) show
  what crossing it costs.
- Anything that parses the page's DOM classes. Read data; never layout.
- True multi-room through Spotify. One Connect session per account; say no publicly.
- Sponsorskip inside podcasts. We stop Spotify's ad breaks; extending that to the ads Spotify
  sells inside shows is a different product decision, and the answer is no.
- A plugin runtime that needs a custom language. If the extension API is the moat, JavaScript,
  docs, a CLI and working samples are the moat.

## 6. Six spikes, one day each

1. **Own-audio capture from the WebView.** If the renderer's audio is not attributable to our
   UID, families 1, 3, 4 and half of 10 die. Run this before promising any of them.
2. **Free → `very_high`.** Set the level, read the negotiated bitrate for a minute, compare with
   `high`. If the server honours it, our quality picker is underselling by a step; if the page
   refuses, make the setting say so in one line.
3. **`SYLLABLE_SYNCED` in practice.** Every capture so far is `LINE_SYNCED`. If word timings are
   rare, karaoke interpolates within lines and LRCLIB's Lyricsfile is the fallback.
4. **htdemucs on a 6 GB phone.** Measure memory and real-time factor before scheduling a forge
   queue; the published Android numbers are laptop-adjacent.
5. **`trackPreview` response shape** and 3000 px artwork from Deezer/iTunes by ISRC — both are
   small unlocks for taste and for the TV idle screen.
6. **Podcast downloads on free.** `storage-resolve` exists in the inventory and is unused. If the
   web session can save episodes, podcast offline needs no extension at all.

## 7. Sequencing, one theme per release

The owner ships one theme at a time and tests each on hardware. These three fit that habit and
each stands alone if the next never happens.

**2.11 — "It knows what I have."** Library control (tags, sort, whole-list smart shuffle, honest
filters), the migration importer, scrobbling, and the recap rework. All client-side, no new
permissions, no capture spike. This release closes the loudest demand block in the research with
the least risk, and it is the one that makes the app feel like it owns your library rather than
lending you Spotify's.

**2.12 — "It reacts to the sound."** Pulse, the karaoke presentation layer and the vocal fader for
downloads, credits, Live Update lyrics. Gated behind the capture spike; if capture fails, ship
presentation and credits alone.

**3.0 — "It is a room."** Party Screen and Mesh, plus Room Light as the first flagship extension.
This is the release that no other client can answer, and the one that needs the most QA.

Everything else — Forge, Music DNA, Cassette, Practice Room — follows demand, and each is better
as an extension with a first-party reference implementation than as a core feature we must
maintain against Spotify alone.

## 8. What would change this plan

- If capture is blocked, Tier 1 shrinks to library control, recap, scrobbling, import, Catch and
  Party Screen — still three good releases, but nothing audio-reactive.
- If free accounts are honoured at 256 kbps, quality becomes a headline feature and the app
  should say so where the picker is, not in a changelog.
- If the Orpheon line drops Spotify entirely, our highest-value work is the extension store, the
  migration importer and the local-file engine — the parts of this document that do not mention
  Spotify at all.
