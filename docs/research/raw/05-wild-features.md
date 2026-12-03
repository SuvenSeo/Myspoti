# 05 — The wild, buildable feature space

Ideas that no mainstream Spotify client has shipped, checked against what Myspoti's
architecture actually allows: a hidden Spotify Web Player driven over CDP, 179 GraphQL
operations plus spclient REST, a Connect/dealer session, a sandboxed JS extension runtime,
Media3 for anything local, ONNX Runtime already on the device, and the analysis and DSP code
that AutoMix and the music-video sync already contain.

Everything below assumes the hard limits: playback is Spotify's own stream inside the Web
Player, Spotify audio tops out at AAC 256 kbps (free accounts in practice land near 128), no
DRM circumvention, no modified Spotify client, no password handling.

---

## 0. How to read this

- **Cost** — engineering weeks for one strong Android dev who already knows this codebase:
  **S** ≤ 2, **M** 3–5, **L** 6–12, **XL** > 12 (or months of device QA).
- **Score** — "holy shit" 1–10: how much a real user would tell a friend about it, not how
  clever it is. 10 is "I filmed it and sent it to three people". A technically dazzling
  feature nobody demos scores 5.
- **Spotify-side** — the specific thing that breaks when Spotify ships a new web-player build,
  changes a persisted-query hash, closes a spclient route, or tightens a free-tier limit. Every
  idea names it. "Nothing" means the feature survives Spotify changing everything.
- **Feasibility bar** — an idea is only in here if I can point at the exact API, file, or
  model that does the work. Where a claim is an inference rather than a measurement, it is
  labelled **spike** with the one-day experiment that settles it.

---

## 1. The levers this architecture actually gives you

Worth stating once, because most of the ideas are combinations of these six and almost nobody
realises the fourth and fifth exist.

| Lever | What it gives | Where it lives |
|---|---|---|
| **The web player as a data source** | 179 persisted queries, spclient REST (`color-lyrics`, `canvas`, `track-playback`, `playlistextender`, `concert*`), the dealer WebSocket push stream (play history, library changes, cluster state), Connect commands to any of your devices | `docs/api/*.md`, `base/api-spotify` |
| **The web player as an audio source you can *hear*** | WebView audio is played under Myspoti's own UID, so `AudioPlaybackCapture` can copy our own mix in real time — no decoding of Spotify's stream, just the speaker feed | `android.media.AudioPlaybackCaptureConfiguration`, needs `RECORD_AUDIO` + a `MediaProjection` consent (**spike**: 20 lines, one day, confirm the WebView renderer's audio is attributed to our UID) |
| **Real DSP on anything local** | ExoPlayer with a processor chain already wired: `SegueSink`, `LoudnessProcessor` (BS.1770-4), `EqualizerProcessor` (10-band), `SpatialProcessor` (mid/side width), and Media3 `PlaybackParameters` (Sonic) for pitch-preserving speed | `base/app/.../di/LocalPlayer.kt:98-111` |
| **Analysis that already runs on-device** | Beat/downbeat ONNX model (Beat This! small0), spectral flux onsets, chroma/key (Krumhansl–Kessler), bars, phrases, voice-band heuristics, structural novelty, ~10 KB a song | `base/automix`, `docs/automix/README.md` |
| **Cross-source audio alignment** | `AudioAlign` locates a 6 s song window inside another recording by spectral-flux cross-correlation + a monotone DP path, already used to sync official music videos | `base/app/.../video/AudioAlign.kt` |
| **Extensions as a shipping surface** | Any of these can often ship as an extension instead of core: `audio-source`, `download-source`, `lyrics`, `trackinfo`, `home`, `search`, `menu`, `player` buttons, a locked WebView page, sign-in, `playback` events, and `spotify.raw` (gql/service/request) | `docs/extensions/API.md` |

And three useful absences, because they shape the design space:

- **No audio-features API.** Spotify retired `/v1/audio-features` for new apps in late 2024, so
  every "taste / mood / energy" feature has to be computed locally or come from a third party.
  That is a moat, not a problem — it is why the ideas below store their own embeddings.
- **No microphone permission yet.** `RECORD_AUDIO` is not in the manifest. Shazam-style
  catching, karaoke scoring, room sensing and the capture-based DSP all add it, and each needs
  a real permission story (one screen, one reason, revocable).
- **Jam is refused on free accounts** (`FREE_USER_NOT_ALLOWED`), and `LISTEN_AND_CONTROL`
  answers 403 on free. Any "listen together" idea has to be built without Jam.

---

## 2. External building blocks (with links)

| Block | What it gives | Notes / limits |
|---|---|---|
| [LRCLIB](https://lrclib.net/docs) | Free lyrics, no key: `/api/get`, `/api/search`, `/api/get/{id}`, `/api/publish`; plain, LRC-synced, and a **YAML [Lyricsfile](https://lrclib.net/lyricsfile) with word-level timings** | Rate-limited per client; send a User-Agent; DB dumps downloadable. The word-level format is the missing piece for karaoke on non-Spotify lyrics |
| [Genius API](https://docs.genius.com/) | Song search, referents/annotations (the "why this line" text genius.com already shows) | No lyrics text served by the API; annotations are per-fragment, so map them onto word timings |
| [Musixmatch](https://developer.musixmatch.com/) | Richsync (word-level) — the same provider Spotify's `color-lyrics` already returns | Commercial tier; not needed since Spotify's own lyrics are word-timed already |
| KuGou KRC / NetEase YRC | Word-timed lyric formats used by many OSS lyric tools | Unofficial endpoints; already partially used by Myspoti's built-in lyric sources |
| [AcousticBrainz](https://acousticbrainz.org/download) | Per-recording low/high-level features for millions of MBIDs | **Ended** ([Feb 2022](https://blog.metabrainz.org/2022/02/16/acousticbrainz-making-a-hard-decision-to-end-the-project/)); dumps and the Essentia extractor remain |
| [Essentia](https://essentia.upf.edu/) | Reference C++/Python feature extractors (mood, danceability, key) | Not an Android library; useful as the *definitions* to reimplement and as a desktop bench |
| [CLAP (LAION)](https://github.com/LAION-AI/CLAP) | Joint text–audio embedding; "sounds like *dusty 70s soul with a live drummer*" → vector | ~ tens of MB int8; export to ONNX, run on the ONNX Runtime you already ship |
| [MERT](https://github.com/yizhilll/MERT), [MuQ] | Music-specific embeddings, stronger than CLAP for genre/timbre | MERT-v1-95M is the practical size; 330M is too slow for phone-side batch work |
| [MusicBrainz](https://musicbrainz.org/doc/MusicBrainz_API) + [AcoustID](https://acoustid.org/webservice) + [Chromaprint](https://github.com/acoustid/chromaprint) | File → fingerprint → MBID → full release/pressing/tag graph | 1 req/s, User-Agent required; `fpcalc-android` exists |
| [ListenBrainz](https://listenbrainz.readthedocs.io/) | Scrobble submit, popularity, similar users, fresh releases, LB Radio | Needs a user token; free |
| [Last.fm API](https://www.last.fm/api) | Similar tracks/artists, tags, scrobble | Key required; still the widest tag corpus |
| [Odesli / Songlink](https://odesli.co/) | ISRC → cross-service links (Bandcamp, Apple, YouTube, Tidal, Deezer) | Free tier rate-limited; check the sunset notice before depending on it |
| [setlist.fm API](https://api.setlist.fm/docs/1.0/index.html) | Real setlists per artist/city, with dates | Key required |
| [Open-Meteo](https://open-meteo.com/) | Weather, no key | For the journal / mood ideas |
| [songrec](https://github.com/marin-m/songrec) (lib crate) | Shazam's algorithm, open Rust implementation, GPL-3.0 — licence-compatible with Myspoti | JNI wrapper or a small Rust service; mic capture only |
| [demucs-onnx](https://pypi.org/project/demucs-onnx/) / [htdemucs ONNX](https://huggingface.co/StemSplitio/htdemucs-ft-vocals-onnx) | Stem separation exported to ONNX Runtime | A 2026 Android port reports ~2× real time on a mid-range phone at 3.9 s chunks, under 2 GB — fast enough for a background "forge" pass, not for live playback |
| [whisper.cpp Android](https://github.com/ggml-org/whisper.cpp/tree/master/examples/whisper.android) | On-device speech-to-text (`tiny`/`base`/`small` quantised) | Podcast transcripts, clip captions, voice commands |
| [ML Kit GenAI](https://developers.google.com/ml-kit/genai) (Gemini Nano via AICore) | On-device summarise/rewrite/proofread, no network | Beta; flagship Pixels/Galaxies with AICore, English-first. Always keep a template fallback |
| [MediaProjection audio capture](https://developer.android.com/media/platform/av-capture), [`AudioPlaybackCaptureConfiguration`](https://developer.android.com/reference/android/media/AudioPlaybackCaptureConfiguration) | Copy the app's own media output in real time | `RECORD_AUDIO` + user consent per session; Android 14+ needs a `mediaProjection` foreground service declared and started first |
| [HapticGenerator](https://developer.android.com/reference/android/media/audiofx/HapticGenerator) | Audio → haptics post-processor on a session you own | Device-dependent (Pixel and some OEMs); for Spotify audio you need the capture route, since you don't own the WebView's session |
| [ProgressStyle / Live Updates](https://developer.android.com/about/versions/16/features/progress-centric-notifications) | Segmented, live-updating notification on lock screen (Android 16 / API 36) | The only sanctioned "live activity" surface; no custom views |
| [Nearby Connections](https://developers.google.com/nearby/connections/overview) | Offline P2P discovery + connections over BT/Wi-Fi | Perfect for LAN rooms; star topology, tiny messages |
| [Cast Connect](https://developers.google.com/cast/docs/android_tv_receiver) + [Compose for TV](https://developer.android.com/jetpack/androidx/releases/tv) | Android TV app that a Cast sender can drive, and a modern TV UI | Myspoti already ships a leanback UI (`ui/tv/TvApp.kt`) |
| [Wear OS media](https://developer.android.com/media/implement/surfaces/wear-os) | Media3 + Compose for Wear media controls, standalone playback | Watch as a controller *and* a standalone downloads player |
| [MediaSessionManager](https://developer.android.com/reference/android/media/session/MediaSessionManager) | Read and control **other** apps' media sessions (needs a notification-listener grant) | The basis for "one journal for everything you played" |
| [WLED realtime UDP](https://github.com/Aircoookie/WLED/wiki/UDP-Realtime-Control) / [Hue local API](https://developers.meethue.com/) | Beat-synced room lighting with no cloud round-trip | LAN only; pairing once |
| [yt-dlp for Android](https://github.com/yausername/youtubedl-android) | Audio from video sites inside an extension | Third-party extension territory, not core; legal exposure stays with the user's source |
| Android `Spatializer` / spatial audio | Head-tracked output Android 13+ | Only for audio sessions you own (i.e. local/captured) |

---

## 3. The ideas

Seven families. Each idea: pitch, the moment it wins, mechanism, cost, risk, what breaks if
Spotify changes, score.

### Family A — Hear what you are actually playing

The single biggest unlock in this list: Myspoti can copy **its own** output. Not Spotify's
stream files, not a decoded DRM buffer — the speaker mix, the same way a screen recorder sees
pixels. That turns the Web Player from a black box into a signal you can measure, react to,
and (carefully) process. Everything in this family depends on one spike; do it first, because
six other ideas ride on it.

---

**1. Pulse — the actual sound, as a visual and as a feeling**
*A real-time spectrum analyser, beat detector and haptic engine driven by the music that is
genuinely playing, not a fake one driven by a timer.*

- **Moment:** a friend's car, phone propped on the dash, the whole lower edge of the screen
  breathing with the kick drum; on a Pixel, the phone buzzes on the 808s in your hand.
- **Mechanism:** `MediaProjection` consent → `AudioPlaybackCaptureConfiguration`
  with `addMatchingUid(ownUid)` (so we capture *only* ourselves, never other apps) and
  `AUDIO_USAGE_MEDIA` → `AudioRecord` 44.1 kHz stereo → 2048-point FFT, 10 ms hop on a
  dedicated thread → band energies, spectral flux, and the existing `automix` beat detector on
  a rolling 8 s window. Render in Compose (60 fps canvas), on a Glance widget (throttled), and
  on the `VibratorManager` as amplitude envelopes. Battery: a 44.1 kHz FFT pass is roughly
  3–6 %/h on mid-range silicon; allow a lower-rate mode.
- **Cost:** M (2 weeks for the visual + haptics once the capture spike lands).
- **Risk:** the consent dialog is per-session (Android 14+), which is fatal for "always on" —
  mitigate by making Pulse a *mode* you enter ("Show mode"), not a background default. Apps
  lose capture when the `mediaProjection` token is revoked; handle `onStop`. Some OEM ROMs
  restrict background FFT threads.
- **Spotify-side:** nothing. No stream touched, no request, works during a reload, works if
  every persisted-query hash rotates. This is the most Spotify-proof idea in the document.
- **Score:** 9.

---

**2. Karaoke Forge — the instrumental you were never given**
*Strip the vocal from anything playing, with word-timed lyrics on top, then upgrade to real
stems while you sing.*

- **Moment:** the chorus hits, the room sings, and the lead vocal drops out — including on a
  track that has no karaoke version anywhere.
- **Mechanism:** two tiers. **Tier 1 (instant):** capture → mid/side vocal suppression (subtract
  a band-limited, phase-aligned centre channel: `out = L − k·C`, `C = (L+R)/2`, with a
  delay-compensated k=0.6–1.0 and a spectral gate so the bass is not eaten) → ~40 ms latency,
  no model, works on every device. **Tier 2 (Forge):** while the song plays (or during an
  opt-in "prepare" pass), cache the captured 3–4 minutes, run htdemucs via ONNX Runtime in the
  background at ~2× real time, keep the stems in the user's own cache, and let the next play
  give real vocal/backing separation, a backing-vocal fader, and a "guide melody" channel.
  Word timings come from the `color-lyrics/v2` payload Myspoti already receives
  (`syllables` when `SYLLABLE_SYNCED`, otherwise line timings + LRCLIB Lyricsfile).
- **Cost:** L (tier 1 is S; tier 2 is the model plumbing, memory ceiling and a forge queue).
- **Risk:** **the legal and platform risk is the real one.** Storing a derivative of Spotify's
  audio on the device is ToS-adjacent even if it never leaves the phone. Ship it opt-in,
  per-track, user-deletable, never exportable, never playable without the song "owned" in the
  session, and say so in plain words. Memory: htdemucs wants ~1.5–2 GB; refuse on low-RAM
  devices and fall back to tier 1. Separation quality is capped by ~128 kbps AAC source.
- **Spotify-side:** only the lyrics payload (which already exists and is fetched anyway). If
  Spotify ever ships `SYLLABLE_SYNCED` broadly, this gets *better*.
- **Score:** 9.

---

**3. Mixing Desk — the EQ that finally applies to Spotify**
*Route the web player's own output through a real processor chain: night mode, one-earbud
mono, a club curve, per-song loudness matching, a hard limiter.*

- **Moment:** 1 a.m., headphones, the loud trailer-style master of a 2019 album blasting your
  ears; one switch and every song sits at the same comfortable level, without touching Spotify's
  volume.
- **Mechanism:** capture → own `AudioProcessor` chain (reuse `LoudnessProcessor` and
  `EqualizerProcessor` verbatim; they already take float PCM) → `AudioTrack` out on our own
  session (which also makes `HapticGenerator` and `DynamicsProcessing` legal). Add 150–300 ms
  of latency, which is invisible for audio-only playback but must be compensated when a
  notification or a video is on screen.
- **Cost:** XL. This is the riskiest headline in the document; it is a second audio path with
  its own lifecycle (pause, seek, ad transitions, Connect hand-off, Bluetooth codec changes,
  audio focus, ducking).
- **Risk:** battery, thermal throttling, glitches at every Spotify state change, and a hard
  conflict with Cast/Connect (once you route audio, the stream is local-only). Do it as an
  opt-in "Studio output" mode with a prominent "not available while casting" state.
- **Spotify-side:** nothing changes in the API; but every internal change to how the WebView
  outputs audio (MediaSession, sink changes) is a regression risk for this route.
- **Score:** 8 — enormous for the 5 % who care, invisible to everyone else.

---

**4. Beat Lock — tempo, phase and "the one", live**
*A metronome and pulse display that locks onto whatever is playing, including Spotify songs,
in under four seconds.*

- **Moment:** a drummer practising to a Spotify track, flash on the downbeat; a dancer learning
  where the one is; a DJ cueing by eye.
- **Mechanism:** capture → onset envelope (the `Features` onset code) → Beat This! small0
  (already ONNX, already in `base/automix`) on a sliding window → tempo + beat phase with a
  PLL that keeps phase across the window boundary → render a bar/beat indicator, optional click
  track synthesised at the detected tempo (offset-calibrated by a 3-tap latency test).
- **Cost:** M.
- **Risk:** tempo ambiguity (half/double) is a known failure of pure onset autocorrelation; the
  repo notes Beat This! is what fixes it, so this depends on the model's latency on a rolling
  window (~200–400 ms per 15 s chunk, fine). Wrong tempo looks broken, so show confidence.
- **Spotify-side:** nothing.
- **Score:** 8 (musicians will lose their minds; everyone else shrugs).

---

**5. Room Light — your lights are the visualiser**
*Hue, WLED and Govee lamps on the LAN pulse with the song, on the beat, with zero cloud.*

- **Moment:** house party, the room changes colour on the drop, nobody installed anything.
- **Mechanism:** Pulse's band/onset pipeline → a palette derived per track from
  `getDynamicColorsByUris` (Myspoti already has the track's real Spotify palette) → LAN
  transports: WLED JSON/UDP realtime, Hue CLIP v2 over the local bridge (pairing = press the
  link button once), Govee LAN. Beat-synced mode uses detected onsets; ambient mode uses RMS.
  Render at 25–40 Hz over UDP; a single packet per frame.
- **Cost:** M (3 weeks; most of it is pairing UX and per-brand quirks).
- **Risk:** local-network permission on Android 16+ needs the `NEARBY_WIFI_DEVICES`/multicast
  story; self-signed certs for Hue; WLED and Govee are UDP (no delivery guarantee, fine).
  Latency compensation per transport (Hue is ~50–100 ms, WLED ~10 ms) or it looks drunk.
- **Spotify-side:** only the colours query (which is already used).
- **Score:** 9. It is the most screenshot-able feature here, and no music app does it.

---

### Family B — Rooms full of people

Jam is refused on free accounts, so "listen together" has to be built from scratch. Each phone
plays its *own* stream, in sync — which also dodges the licensing question of one stream going
to many ears, and works offline-of-Spotify.

---

**6. Mesh — the same song on eight phones, in sync, with no account drama**
*Walk into a room, everyone opens Myspoti, one person taps "Mesh", and every phone plays the
same second.*

- **Moment:** a road trip, a hostel kitchen, a workshop; one phone becomes the remote, the rest
  become speakers spread around the room. No Jam, no Premium, no login handshake.
- **Mechanism:** `Nearby Connections` star (host = advertiser, guests = discoverers; control
  messages only, a few hundred bytes/s) or a plain `NsdManager` service + TCP. Host picks the
  context and a start time `T` in host-clock; peers estimate offset with a 5-packet
  NTP-style exchange (±2 ms on LAN) and call `player.play(context, index, positionMs=…)` to
  land on `T`. **The capture closes the loop:** each phone measures the actual audio onset
  against `T` and issues a single seek nudge of the measured error; steady-state drift is then
  re-measured every 30 s and corrected only if > 25 ms.
- **Cost:** L (6–8 weeks; the sync math is easy, the device QA is not).
- **Risk:** Spotify's own start latency varies 40–300 ms per device and per network, which is
  why the acoustic loop is mandatory rather than nice; seeks cost a licence fetch and the
  free-tier 429 window matters; different codecs/Bluetooth devices add fixed output latency
  (detect and correct with `AudioTrack.getTimestamp`). Honest accuracy target: ±25 ms — good
  enough to feel tight, not a Snapcast replacement.
- **Spotify-side:** `player.play` + Connect state polling, both already used; simultaneous
  streams per *account* are limited, so each guest must be on their own account (state that
  plainly in the UI).
- **Score:** 9.

---

**7. Party Screen — the TV becomes the stage, the guests queue from a web page**
*Android TV shows cover, lyrics and canvas; a QR on screen opens a page in any phone's browser
where guests queue songs and vote to skip.*

- **Moment:** a birthday. Nobody installs an app. Guests scan, queue two songs each, a small
  "booed" counter appears when a song gets three down-votes, the host's phone is nowhere in
  sight.
- **Mechanism:** the leanback app (`ui/tv/TvApp.kt`) already plays through the Web Player, so it
  can host: (a) a full-bleed stage composable with Canvas video (`canvas` query already
  implemented), word-timed lyrics over it, and the next-up strip; (b) a tiny HTTP server
  (`ServerSocket`, no internet) serving a self-contained HTML page; a QR encodes
  `http://<lan-ip>:<port>/?t=<token>`; (c) guest POSTs add `spotify:track:` URIs to a queue
  through `player.addToQueue`/queue reorder, with per-token rate limiting and a host-side
  moderation switch. Votes are aggregated locally, never written to Spotify.
- **Cost:** M (4 weeks; the HTML page is 200 lines, the fun is in the queue arbitration UX).
- **Risk:** LAN-only (no internet needed, which is a feature); the TV's audio must be the only
  speaker, otherwise phones and TV drift apart (force "TV is the output" and show it). Abuse:
  a QR in a café photo. Use a session token, 6-digit join code, and a host kick button.
- **Spotify-side:** `addToQueue`/reorder and the queue model — already in `docs/api`. Nothing
  exotic.
- **Score:** 10. This is the "nobody else has this" demo, and it costs a mid-size
  feature.

---

**8. Pass the Aux — a physical ritual for a phone**
*Each person gets three songs, a card with their name, and a hand-off animation when they give
the phone to the next person.*

- **Moment:** the aux cable in the car, and the phone physically moves between hands; the app
  makes that a moment instead of an awkward silence.
- **Mechanism:** purely local: a "turn" model over a queue, a three-song quota, a personality
  card generated from each person's picks (`userTopContent`-free, purely from the songs added:
  era, tempo, key via the automix analyser on previews), a 2 s handoff animation, optional
  name entry with an emoji avatar.
- **Cost:** S.
- **Risk:** none technical; the risk is it feels like a gimmick without the animation being
  genuinely good.
- **Spotify-side:** nothing.
- **Score:** 7.

---

**9. Stem Table — four phones, one song, one band**
*Drop a downloaded track on a table, split it into drums, bass, vocals and everything else, and
play each stem on a different phone at the same instant.*

- **Moment:** four friends, one phone per stem, a bass line coming out of the left cup, vocals
  from the middle of the table, and it sounds like a band is in the room.
- **Mechanism:** Forge (idea 2) on a downloaded or local file → four WAVs → Mesh transport
  (idea 6) with per-stem start times; each phone plays its own stem, aligned by the same clock
  sync + onset loop. Optional per-phone gain and mute so the "band" can rehearse parts.
- **Cost:** XL (19 weeks): stem plumbing, sync under 5 ms drift target, plus the UI that makes
  four phones make sense.
- **Risk:** sub-10 ms drift is where audible phasing starts; you need the acoustic loop plus
  fixed output-latency calibration per device. Battery. It is a demo more than a product.
- **Spotify-side:** nothing (local files only — stems can't come from Spotify audio legally).
- **Score:** 10 as a video, 6 as a shipped feature.

---

### Family C — Know yourself

---

**10. Music DNA — your taste, computed on the phone, for you to look at**
*An embedding of everything you love, drawn as a map, with a "sounds like this" search that
works on songs Spotify will never recommend.*

- **Moment:** "I want more of *that*": tap any track, get eight neighbours from your own library
  and eight from outside it, with the axes explained ("warmer, more 70s, less quantised").
- **Mechanism:** 30 s preview clips (`feedBaselineLookup` → `previews.audioPreviews.items[].url`
  on `p.scdn.co`, and the `trackPreview` operation, shape **spike**) → CLAP audio embedding
  (ONNX, int8) → 512-d vectors, UMAP/PCA to 2-D in the app, cached per track. Neighbour search
  is brute-force cosine over a few thousand vectors (fast enough). "Outside Spotify": take the
  nearest vectors, map to MusicBrainz tags/labels via MBIDs (AcoustID on downloaded files,
  ISRC→MBID lookup for the rest) and to ListenBrainz's popularity graph; surface Bandcamp /
  YouTube links via Odesli for the winners. Fallback when previews are missing: the existing
  AutoMix feature vector (key, tempo, bands, novelty) — weaker but free.
- **Cost:** L.
- **Risk:** previews are usually chorus-only, so ballads embed badly; the taste map is
  seductive and easy to over-trust. Be honest in the copy: "this is what the audio sounds like,
  not what you are".
- **Spotify-side:** preview URLs (feed payload) and ISRC lookups; if previews disappear the
  fallback keeps the feature alive with degraded quality.
- **Score:** 9.

---

**11. Taste Autopsy — why this song works on you**
*Tap "why do I like this?" and get four sentences that combine the credits, the key, the
production, the Genius annotations and your own listening history.*

- **Moment:** 2 a.m., a song you have played 41 times, and the app says something true about
  the bass player, the key change in the bridge, and the fact that you always play it after
  midnight in November.
- **Mechanism:** assemble a fact block from `queryTrackCreditsGroupedModal` (personnel),
  `getTrack` (key/tempo? no — key/tempo come from AutoMix analysis of the local copy or the
  preview), Genius referents mapped onto lyric lines, and local `ListenHistory` stats (time of
  day, skip rate, repeat behaviour). Then either ML Kit GenAI (Gemini Nano) summarises the
  block on-device, or a hand-written template engine does it in 12 languages. The second path
  must exist, because Nano is flagship-only.
- **Cost:** M.
- **Risk:** hallucination is fatal here; feed the model only verified facts and forbid new
  nouns. Genius annotations are user-written and uneven.
- **Spotify-side:** credits and track metadata queries — stable, already used.
- **Score:** 8.

---

**12. Time Machine — replay any hour of your listening life**
*"What was I playing this night last year?" — one tap, the exact sequence, in order, at the
same times.*

- **Moment:** a year ago tonight you were on a night train; the app rebuilds that hour as a
  playlist with the timestamps in the subtitle.
- **Mechanism:** two sources: the local `ListenHistory` table, and the dealer's
  `hm://herodotus/uri/spotify:list:play-history:v1/...` pushes, which arrive one per played
  track (documented in `SESSION.md` §4) — a server-side play history stream. Store (uri, ts,
  context, device). Query by date, render a timeline with gaps, and play as an ordered context
  via `player.play`.
- **Cost:** S.
- **Risk:** the dealer only pushes *new* entries; history before install needs a capture of a
  "fetch play history" spclient route (**spike**). Also: it is a privacy artifact — encrypt the
  DB, offer "forget this day".
- **Spotify-side:** the dealer push URI and its protobuf field layout (already captured); a
  rename would degrade to local-only history.
- **Score:** 8.

---

**13. Sonic Journal — the diary your ears write**
*Every session logged with weather, place, and what the room sounded like; scroll it like a
photo album.*

- **Moment:** a rain-soaked Tuesday in a strange city, and the entry has the playlist, the
  drizzle icon, and "you played the same three songs you played the night you moved".
- **Mechanism:** per-session records (start/end, tracks, skips, average energy from the
  analyser), plus `Open-Meteo` for weather at that hour, coarse location only if granted, and —
  if the user opts into mic access — a 30 s ambient classification (YAMNet TFLite: rain,
  crowd, traffic, café, silence) at session start. Written as Markdown into app storage so it
  is portable and greppable.
- **Cost:** M.
- **Risk:** "why is this app listening to my room" is a legitimate question; make it an
  explicit per-mode toggle with a visible mic indicator and never store raw audio.
- **Spotify-side:** nothing.
- **Score:** 8.

---

**14. Sleevenotes — liner notes for playlists that never had any**
*Your playlist gets a written biography and a generated cover, both derived from what is
actually in it.*

- **Moment:** you made a 34-song playlist over six months and the app writes the paragraph you
  would have written if you were a music journalist in 1974.
- **Mechanism:** the AutoMix feature set per track (key, tempo, energy, era from release dates,
  language from lyrics metadata) + credits aggregation (most frequent producer, session player)
  → a structured "album" document → Gemini Nano rewrite or template. Cover: deterministic
  generative art (Compose Canvas → PNG) seeded by the playlist's embedding; no image model
  needed, no network, no licensing question.
- **Cost:** S.
- **Risk:** if the writing is bad it is worse than nothing. Keep it short, factual, dry.
- **Spotify-side:** playlist contents + credits; both existing.
- **Score:** 7.

---

**15. Doppelgänger — borrow a stranger's week**
*Find a ListenBrainz user whose taste overlaps yours above 85 %, and play their last seven days
as a radio.*

- **Moment:** "someone in Osaka with your exact taste spent last week discovering things you
  have never heard" — and it is not an algorithm's idea of you.
- **Mechanism:** scrobble your plays to ListenBrainz (token, `submit-listens`) or compute a
  local profile; match against `similar-users` / popularity endpoints; take their recent
  listens, resolve each to Spotify via ISRC/MBID search, drop ones you have played, play the
  rest.
- **Cost:** M.
- **Risk:** the endpoint set changes; matching user → your taste needs a real similarity signal,
  so this only works after you have enough listens. Privacy: your scrobbles become public on LB
  (opt-in, explain it).
- **Spotify-side:** search-by-ISRC/MBID + play; nothing new.
- **Score:** 7.

---

**16. Anti-Algorithm — a Home row that is provably not Spotify's**
*A shelf generated on the phone from your own embeddings, with a one-line reason under each
card.*

- **Moment:** the home screen's recommendations have gone stale and samey; this row keeps
  finding things and explains itself.
- **Mechanism:** candidate pool = new releases of followed artists (`queryWhatsNewFeed`), the
  "more like this" queries (`internalLinkRecommenderTrack`, `similarAlbumsBasedOnThisTrack`),
  and genre searches from the local embedding's nearest tag clusters; rank locally by embedding
  distance + novelty penalty + skip-history; render through the existing `home.sections`
  extension hook or as a native row.
- **Cost:** M.
- **Risk:** the candidate pool still comes from Spotify's catalogue endpoints, so "outside the
  algorithm" is a claim about *ranking*, not sourcing. Word it that way.
- **Spotify-side:** home/new-release queries (stable, but hash-rotating).
- **Score:** 7.

---

### Family D — Summon it

---

**17. Catch — Shazam, but it hands you the song**
*Point the phone at any speaker; it identifies the track in ~3 s and puts it in your queue or
your liked songs.*

- **Moment:** a bar, a TV ad, a friend's car — and the song is in your library before the chorus
  ends.
- **Mechanism:** `RECORD_AUDIO` → 5 s `AudioRecord` capture → the Shazam algorithm from
  `songrec` (Rust, GPL-3.0, so licence-compatible) via JNI or a bundled binary → title/artist
  → Spotify search → "Play now / Add to queue / Like". Fallback when offline: fingerprint
  against your own downloaded library with Chromaprint + AcoustID.
- **Cost:** M (3 weeks; JNI + packaging + the permission story).
- **Risk:** Shazam's endpoint is unofficial and can change or throttle; build the "own library"
  fallback so it degrades instead of dying. Legal: recognition only, no audio retained.
- **Spotify-side:** search by text; trivial.
- **Score:** 9. Everyone has wanted this in a Spotify client for a decade.

---

**18. Scan — the sleeve is the link**
*Point the camera at a Spotify Code on a poster, a sticker, a record sleeve, or read the barcode
off a CD and play the right thing.*

- **Moment:** a festival poster on a wall, a record shop, a friend's shelf; the camera does the
  typing.
- **Mechanism:** `CameraX` + `ML Kit Barcode` for EAN/UPC; for Spotify Codes (the
  Spotify-only symbology with the logo bar), a small custom decoder — the format is reverse
  engineered in public (`spotify-codes` writeups, `barcoder.ai` documentation) and needs a
  perspective transform + the 23-bit decode + the `spotify:…` resolution. For CD barcodes, the
  EAN maps to a MusicBrainz release (`release/?query=barcode:`), which gives the tracklist.
- **Cost:** M.
- **Risk:** the Spotify Code decoder is the risky part — it must handle rotation, blur and
  glossy vinyl; **spike** with 20 real-world photos before committing. Scanning CD barcodes and
  showing "your pressing vs. the streaming master" is the cheap, reliable half.
- **Spotify-side:** opening `spotify:` URIs and searching by barcode result; stable.
- **Score:** 8.

---

**19. Earworm — hum it and find it**
*Sing four seconds into the phone; get the song.*

- **Moment:** you cannot remember the words, only the melody, and it has been in your head since
  Tuesday.
- **Mechanism:** mic → monophonic melody extraction (YIN/CREPE-lite, or the chroma code already
  in `automix`) → a note-interval sequence → candidate generation from (a) your own library,
  (b) Spotify search using the top artists you listen to in that key/tempo band, then rank by
  normalised DTW distance on the melody contour.
- **Cost:** L.
- **Risk:** **accuracy is the whole product**, and humming is a noisy input; a wrong answer is
  worse than no answer. Treat it as a toy with "here are five candidates" and no false
  confidence. Better as an extension than core.
- **Spotify-side:** nothing new.
- **Score:** 7 (9 if the accuracy is real).

---

**20. Everything You Played — one journal across every app**
*Myspoti logs what YouTube, the podcast app and the radio played too, and pauses itself when a
video starts.*

- **Moment:** "what was playing when I fell asleep?" — and the answer includes the video you
  fell asleep to, not just Spotify.
- **Mechanism:** `NotificationListenerService` grant → `MediaSessionManager.getActiveSessions`
  → observe other apps' `MediaMetadata` (title/artist/album/position) → a unified timeline.
  Plus a polite rule: when another session becomes playing while Myspoti is playing, pause
  Myspoti after 1.5 s unless the user says otherwise.
- **Cost:** M.
- **Risk:** a notification-listener grant is a big ask and Play policy-visible; the data is
  sensitive, so keep it local and show exactly what is stored. Some apps do not publish metadata.
- **Spotify-side:** nothing.
- **Score:** 8.

---

**21. Voice DJ — no cloud, no wake-word fee**
*"Skip to the chorus", "quieter", "play something like this but slower" — offline.*

- **Moment:** driving, hands wet, phone in a cradle.
- **Mechanism:** on-device `SpeechRecognizer.createOnDeviceSpeechRecognizer` (Android 13+),
  or whisper.cpp `tiny` for a fully offline path; a small intent grammar mapped onto existing
  commands (`seek` to the chorus start from lyric timings, `volume`, `setSpeed` for local
  audio, `play context`); TTS replies.
- **Cost:** L (mostly edge cases and languages).
- **Risk:** on-device ASR needs a downloaded language pack and varies by OEM; a wrong
  interpretation that skips a song is infuriating, so confirm destructive intents by ear
  ("skipping" spoken aloud).
- **Spotify-side:** `player.*` commands, already exposed.
- **Score:** 7.

---

### Family E — Craft, on audio you actually own

These all run on downloads, extension streams and local files — where Myspoti has samples and
can do what no Spotify client can.

---

**22. Practice Room — learn the part**
*Slow it down without changing pitch, loop two bars, drop the bass, count you in.*

- **Moment:** a bassist learning a line at 60 % speed with the bass stem muted and a click on
  the beat.
- **Mechanism:** Media3 `PlaybackParameters` for 0.5–1.25× with pitch preserved — through the
  AudioTrack-params path AutoMix already enables (`setEnableAudioTrackPlaybackParams`), so a
  speed change does not drain and re-open the Sonic stage; per-stem mute/solo from Forge; A/B
  loop from the beat grid and bar map the analyser already builds; 2-bar count-in synthesised;
  metronome from the detected tempo.
- **Cost:** M (given AutoMix's grid and Forge's stems).
- **Risk:** where the AudioTrack playback-params path is unavailable, a speed change restarts the
  Sonic stage and the seam is audible (the issue `automix/README` documents) — detect it and
  offer stepped speeds instead of a live slider.
- **Spotify-side:** nothing (local only).
- **Score:** 9 for musicians, 5 for everyone else — but that niche is underserved and loud.

---

**23. Chord Sheet — chords nobody transcribed**
*Chords over the lyrics, detected from the audio, with a capo suggestion.*

- **Moment:** a campfire, a song with no chord chart online, and the phone shows D–A–Bm–G
  scrolling with the words.
- **Mechanism:** chroma (already computed for key detection) → beat-synchronous averaging →
  chord templates (major/minor/7/sus/dim) with Viterbi smoothing over the bar grid → align to
  lyric lines by time → optional transposition and capo recommendation. Works best on
  downloads; on Spotify audio, live chroma from the capture has 2–4 s of lag, which is fine for
  "what key is this in" and poor for "play along now".
- **Cost:** M.
- **Risk:** accuracy on dense jazz/polytonal material is poor; mark low confidence rather than
  showing a wrong chart. Chord vocabulary beyond triads gets noisy.
- **Spotify-side:** nothing.
- **Score:** 8.

---

**24. Turntable — the record player your downloads deserve**
*Wow, flutter, surface noise, RIAA colour, 33/45 switch, and a finger you can drag on the
platter to scratch.*

- **Moment:** a lo-fi playlist that actually sounds like a record, and a scratch that responds
  to your thumb.
- **Mechanism:** all in the processor chain: variable-rate resampling modulated by a slow LFO
  (wow) and noise (flutter), a crackle generator driven by the track's silence detector, a
  tilt EQ matching RIAA playback, pitch 0.9–1.1×. Scratch = a UI gesture that seeks backwards
  in 40–80 ms grains with a reverse buffer and a brake curve.
- **Cost:** M (the scratch gesture is L on its own).
- **Risk:** the crackle must duck under vocals or it is kitsch; scratching over a streamed track
  costs a seek every grain and will hit licence 429s — local audio only.
- **Spotify-side:** nothing (local only).
- **Score:** 8, mostly for the video.

---

**25. Cassette — a mixtape with rules**
*A 45-minute "side" built offline from your downloads, with a J-card, a side flip, and no
skipping.*

- **Moment:** a flight; the app hands you Side A, and at 22:30 it stops, tells you to flip, and
  Side B continues in the same key.
- **Mechanism:** offline curation from local embeddings/stems: pick a coherent key/tempo arc,
  order by energy, cap at the side length; render the J-card as a printable/exportable PNG with
  the tracklist handwritten-style; "flip" resets the queue; skipping is disabled with a wink
  (long-press to "fast-forward", which degrades quality like tape). Mixtape *sharing* is a
  200-byte recipe (URIs + ordering + settings) encoded in one QR — no files, no accounts, no
  copyright problem.
- **Cost:** M.
- **Risk:** the ritual must be charming, not annoying; make every rule escapable after one
  deliberate gesture.
- **Spotify-side:** nothing (works from downloads; URIs resolve on the receiver's side).
- **Score:** 9 — this is the most "I want to send this to a friend" feature in the list.

---

**26. Blind Codec Test — can you actually hear it?**
*A double-blind A/B/X between 128 kbps, 256 kbps and a local FLAC of the same track, volume
matched, scored over ten rounds.*

- **Moment:** an argument in a group chat, settled by your own ears with a leaderboard.
- **Mechanism:** the same song from two sources (Spotify stream in the WebView vs. a downloaded
  FLAC through ExoPlayer), level-matched with the existing `LoudnessProcessor`, randomized
  order, seamless switching at a phrase boundary (both players prepared, crossfade 20 ms), X
  mode, score + confidence interval.
- **Cost:** M.
- **Risk:** both pipelines must be live at once — already proven by the music-video feature,
  which runs a video ExoPlayer alongside Spotify's audio — but the Spotify side is not
  seek-synchronised, so switch on short repeated segments rather than chasing a common clock. Users will
  find the 128 kbps case indistinguishable and be annoyed; that is the fun.
- **Spotify-side:** nothing but the stream itself.
- **Score:** 8. Nobody in the Spotify ecosystem ships this, and it is deeply shareable.

---

**27. Hearing Profile — an EQ built from your own ears**
*A two-minute threshold test per ear gives a personal compensation curve, and a "your ears by
decade" chart.*

- **Moment:** "so that is why every mix sounds dull on my left side".
- **Mechanism:** `AudioTrack` sine sweeps / 1/3-octave tones at calibrated digital levels → user
  taps when they hear it (2AFC staircase) → threshold curve → map the deficit onto the 10-band
  `EqualizerProcessor` gains, capped at ±6 dB, plus an optional "compensation off/on" A/B.
- **Cost:** S (the test) + M (the calibration UX and the honest copy).
- **Risk:** **do not call it a hearing test.** It is not calibrated to dB SPL, headphones vary
  wildly, and there are medical-claim and store-policy issues. Frame it as "a tone balance
  preference, measured", never a diagnosis.
- **Spotify-side:** nothing.
- **Score:** 8 — and the chart is a shareable artifact.

---

**28. Cross-source AutoMix — mix that includes Spotify songs**
*A real crossfade from a Spotify track into a beat-matched local track, key-checked, on the
downbeat.*

- **Moment:** your playlist alternates streamed songs and downloads; tonight the seams vanish.
- **Mechanism:** AutoMix already beat-matches two local decks and already plans harmonic
  transitions. The missing piece is the Spotify side: detect the live tempo/phase from the
  capture (Beat Lock), then plan a *fade-only* transition (you cannot time-stretch Spotify) into
  a local track whose grid the analyser knows, choosing the local track whose tempo is within
  ±4 % and whose key is adjacent on the Camelot wheel. Fade the Spotify side by ramping Connect
  volume (65535 steps) over 2–6 s while the local deck fades in on a downbeat. For a local →
  Spotify transition, do the reverse and start Spotify at a pre-planned bar.
- **Cost:** L.
- **Risk:** Connect volume commands are ~50–150 ms and not sample-accurate, so only 2 s+ fades;
  Spotify-side start latency is unpredictable, which is why only the *exit* from Spotify is
  beat-locked. Vocals over vocals in a fade is the classic DJ sin — use the voice-band heuristic
  the planner already computes.
- **Spotify-side:** volume commands and `player.play` timing; both existing, neither stable
  under future changes but each failure is graceful.
- **Score:** 8.

---

### Family F — The surfaces people actually touch

---

**29. Live Update lyrics — the lock screen sings**
*The current line and the next one, in a tappable Android 16 Live Update, updating in place.*

- **Moment:** phone face-up on a table, the chorus scrolls on the lock screen without unlocking.
- **Mechanism:** `Notification.ProgressStyle` with the track as title, the current lyric line
  as subtext, next line as a segment description, and the album art as the tracker icon;
  update at line boundaries only (cheap), throttle to 1 Hz. Fallback to a normal
  `MediaStyle` notification below API 36.
- **Cost:** S.
- **Risk:** Live Updates are system-promoted and rate-limited; abuse gets the app demoted.
  Users may find lyric text on a lock screen a privacy problem — off by default.
- **Spotify-side:** the lyrics payload (already fetched).
- **Score:** 8. Very "the future is here" for a screenshot.

---

**30. Vinyl — a widget that is actually a record**
*A widget whose platter turns at the true playback rate, whose groove ring shows progress, and
which you can drag to seek; a live wallpaper does the full animation.*

- **Moment:** the home screen, the artwork spinning, and a thumb drags the platter back five
  seconds.
- **Mechanism:** honest split. **Widget (Glance):** state updates at 30–60 s (widget update
  budget) — show a rotated artwork frame stepped per update, the groove as a progress arc, and a
  drag-to-seek control via `ActionCallback`. **Live wallpaper (`WallpaperService`):** true
  60 fps rotation, needle arm, sleeve flip; battery is fine because it only runs while playing
  and can be a low-res surface. Rotation speed uses `positionMs` deltas, not wall clock, so it
  stalls when paused, exactly like a record.
- **Cost:** S (widget) + M (wallpaper).
- **Risk:** widget animation is the classic trap — RemoteViews cannot animate continuously, so
  do not promise what the platform will not do; ship the wallpaper for the "wow".
- **Spotify-side:** playback position polling (already done by the bridge).
- **Score:** 8 (wallpaper), 6 (widget).

---

**31. Wake Alarm — your own music, at 6:00, fading up**
*An exact alarm that starts a Spotify context on the speaker in the next room and ramps volume
from silence over 90 s.*

- **Moment:** waking up to a song you chose at a volume that grows instead of a klaxon.
- **Mechanism:** `AlarmManager` alarm-clock alarm (the user grants the exact-alarm permission
  once) → task starts → Connect transfer to the target device → `PUT connect-state/v1/connect/volume` ramp 0 → target over
  90 s in 40 steps → play context at a chosen offset.
- **Cost:** S.
- **Risk:** Connect transfer when the target is asleep fails silently — verify with a retry and
  a local fallback (play on the phone). Free accounts: one active device, so the alarm will steal
  the stream from whatever was playing.
- **Spotify-side:** Connect commands and volume; if Spotify changes the ramp granularity,
  degrade to 5 s steps.
- **Score:** 7.

---

**32. Watch — the beat on your wrist**
*Wear OS companion: queue, lyrics line, and haptics that follow the beat.*

- **Moment:** phone in the pocket, wrist buzzes on the one, one tap to like.
- **Mechanism:** `MessageClient` for state and commands; Compose for Wear for a 3-page pager
  (now playing / queue / lyrics); haptics driven either by beat data streamed from the phone
  (packet every 4 beats, ~20 bytes) or by the watch's own local playback for downloads
  (Media3 standalone, so the watch works without the phone).
- **Cost:** L.
- **Risk:** a second module, a second release track, and Wear's app-review quirks; haptics at
  120 BPM need device-appropriate primitives (`VibratorManager` composition) or they feel
  mushy.
- **Spotify-side:** nothing new.
- **Score:** 8.

---

**33. Ambient screen — the TV that is not a menu**
*When idle, the TV shows cover, lyrics, canvas and what your friends are playing, like a
record sleeve on the wall.*

- **Moment:** the TV in the living room between films, quietly turning a record.
- **Mechanism:** the leanback app's idle mode: full-bleed `canvas` video or generated art
  (palette from `getDynamicColorsByUris`), word-timed lyrics fading in, friend activity from
  `presence-view/v1/buddylist` (already implemented), and the time. Burn-in protection by
  drifting content.
- **Cost:** S (given the TV UI exists).
- **Risk:** OLED burn-in; `canvas` video is only available for a subset of tracks.
- **Spotify-side:** friend activity endpoint (`presence-view`, unofficial but already relied on).
- **Score:** 7.

---

### Family G — Broadcast and artifacts

---

**34. Podcast Clipper — a 30-second moment, with words burned in**
*Mark in/out while listening; the app renders a vertical clip with captions and a waveform.*

- **Moment:** a line in a podcast that made you laugh out loud, sent to a group chat in 20
  seconds.
- **Mechanism:** for downloaded episodes: Whisper.cpp transcript (word timings) or the
  Spotify `timesynced-text` payload when the episode has one (preview window only, so partial);
  `Media3 Transformer` renders the audio + a generated waveform/caption video; share as MP4 or
  a caption image.
- **Cost:** L.
- **Risk:** clipping third-party podcasts is a copyright activity; keep it audio-only, short,
  attributed, and user-initiated rather than a "clip feed".
- **Spotify-side:** nothing.
- **Score:** 7.

---

**35. On-Device Radio with a Host**
*A personal station that plays your library and talks between songs — TTS, actually funny, with
facts from your own data.*

- **Moment:** "That was the 41st time you have played this song, which is 39 more times than
  anyone who is not you."
- **Mechanism:** TTS (`TextToSpeech`, offline voices) reads 8–15 s links written from templates
  over local facts (streaks, first-play dates, weather, time of day, upcoming concerts); duck the
  music, insert between tracks via the local player's queue; optional "caller" mode where a
  friend's recorded drop (sent as a voice memo, stored locally) plays.
- **Cost:** M.
- **Risk:** TTS quality is the whole product; a bad joke is fatal. Ship with three "host
  personalities" and a mute.
- **Spotify-side:** nothing.
- **Score:** 8. It is *The Bear* radio for your own library.

---

**36. Month, as a Poster**
*A print-quality A3 poster of your month, generated locally: the artists as a swarm, the
albums as a grid, the times of day as a gradient.*

- **Moment:** framed on the wall.
- **Mechanism:** stats from local history + `userTopContent`; deterministic generative layout
  in Compose/Canvas → PDF/SVG at 300 dpi; palette from the top album's extracted colours.
- **Cost:** S.
- **Risk:** it is only as good as the typography; do not ship it without a designer's pass.
- **Spotify-side:** top content query (already used).
- **Score:** 6.

---

## 4. The twelve I would actually build

Ranked by the ratio of (surprise × feasibility) to (risk), not by beauty.

| # | Idea | Mechanism in one line | Cost |
|---|---|---|---|
| 1 | **Karaoke Forge** | capture own mix → instant mid/side vocal cut → background htdemucs ONNX stems → word-timed lyrics on top | L |
| 2 | **Party Screen** | TV renders cover/canvas/lyrics; tiny LAN HTTP page + QR lets guests queue and vote | M |
| 3 | **Pulse + Room Light** | own-audio capture → FFT/onset → Compose visuals, haptics, WLED/Hue over LAN | M |
| 4 | **Mesh** | Nearby Connections star + NTP-offset over LAN + a seek nudge per device, closed by acoustic onset measurement | L |
| 5 | **Music DNA** | 30 s previews → CLAP embedding → 2-D taste map + neighbours, MB/ListenBrainz outside Spotify | L |
| 6 | **Catch** | mic → `songrec` (GPL) Shazam fingerprint → Spotify search → play/queue/like | M |
| 7 | **Cassette** | offline curated sides from downloads + J-card + QR "recipe" sharing | M |
| 8 | **Live Update lyrics** | Android 16 `Notification.ProgressStyle` fed by word timings | S |
| 9 | **Practice Room** | Forge stems + pitch-preserved speed + AutoMix bar grid + per-stem mute | M |
| 10 | **Cross-source AutoMix** | live tempo from capture + local deck beat-matched + Spotify volume ramp | L |
| 11 | **Taste Autopsy** | credits + key/tempo + Genius annotations + your history → 4 sentences (Nano or template) | M |
| 12 | **Hearing Profile** | threshold staircase test → capped EQ compensation, framed as preference | S |

Runner-ups worth keeping warm: **Time Machine** (S, uses the dealer play-history push),
**Blind Codec Test** (M, wildly shareable), **Everything You Played** (M, the notification
listener one), **Scan** (M, pending the Spotify Code decoder spike), **On-Device Radio** (M).

---

## 5. What has to be true (spikes before any of this is promised)

Each is one day of work and each one can kill or rescue a family of ideas.

1. **Own-audio capture works for the WebView.** `RECORD_AUDIO` + `MediaProjection` consent +
   `AudioPlaybackCaptureConfiguration.addMatchingUid(ourUid)` → do we hear the Web Player's
   output? The WebView media runs in a sandboxed renderer process inside our UID, so it should
   be attributable to us, but this is an inference until measured. If it fails, families A and
   parts of B/E die and the report loses four ideas. **Do this first.**
2. **`trackPreview` response shape.** The operation exists with a known hash but no captured
   shape; `feedBaselineLookup` already shows `previews.audioPreviews[].url`, which may be
   enough. 10 minutes with the CDP host.
3. **Concert endpoints.** `ArtistConcerts`, `concertFeed`, `concert`, `concertLocationsByLatLon`
   and `inferredUserLocation` have hashes but no documented responses — a concert radar is
   blocked on one capture session. (Not in the top twelve for that reason; it is a capture
   task, not an engineering task.)
4. **Deezer/iTunes/Apple artwork at 3000 px.** The 300-px Spotify cover is the ceiling in the
   app today; the `ab67616d` size code table in `EXTRAS.md` tops out at 640. Third-party
   lookups by ISRC give 1000–3000 px, which matters for the poster and the TV idle screen.
5. **htdemucs memory and speed on a 6 GB phone.** The published Android port (~2× real time,
   under 2 GB) is a laptop-adjacent report; measure on a mid-range device before scheduling a
   forge queue.
6. **`SYLLABLE_SYNCED` lyrics.** Spotify's payload has the field; every capture so far is
   `LINE_SYNCED`. If word timings never arrive, LRCLIB's Lyricsfile YAML is the fallback and the
   karaoke UI has to interpolate within lines.

---

## 6. What this architecture genuinely cannot do

Written down so the next ideation pass does not re-litigate them.

- **Sample-accurate mixing of two Spotify streams.** You cannot beat-match Spotify-to-Spotify;
  you can only fade, cut on a detected downbeat, or hand off to a local deck you own.
- **True crossfade on a Spotify stream without the capture route.** Web player volume is
  Connect-volume (65535 steps, ~50–150 ms), not a sample ramp.
- **Spotify audio at better than AAC 256 (≈128 on free).** Every capture-based idea inherits
  that ceiling; separation, chords and codec tests all live below it.
- **A real Jam on a free account.** `FREE_USER_NOT_ALLOWED` for hosting, 403 for
  `LISTEN_AND_CONTROL`. Build social locally (family B), not on Spotify's sessions.
- **Custom lock-screen views.** Android only permits Live Updates / `ProgressStyle`; no bespoke
  layout, no animation beyond the system's.
- **A public "Now Playing" (ambient) recognition API.** That is a Pixel system feature, not an
  SDK; Shazam-style recognition is `songrec`/ACRCloud or nothing.
- **Reading other apps' playback without a notification-listener grant.** There is no
  "audio session registry" API.
- **Any server-side taste model.** Spotify retired audio features for new apps; everything
  taste-shaped is computed on the phone or on a third party's data.
- **Spotify playback inside Wear/Auto/TV without the same Web Player trick.** Every surface is
  another WebView driving the same account; that is why they share one session rather than
  running in parallel.

---

## 7. Cross-cutting risks worth one document of their own

- **Capture and derivative audio.** Ideas 1–5, 9, 22–24 and 28 all sit on the same
  `AudioPlaybackCapture` foundation. Analysis-only (FFT, tempo, onsets, chroma) is benign;
  *storing* captured audio (Forge stems, cached mixes) is where the ToS and copyright questions
  start. Design rule: transient analysis by default, persisted derivatives only for tracks the
  user has downloaded through their own sources, always user-deletable, never exportable.
- **Legal.** Karaoke stems, podcast clips, Stem Table and Turntable all create derivative works
  locally. In a GPL-3.0 app distributed on GitHub, the exposure is the user's device and the
  user's own copies — but the copy must say so, and no feature should ever upload or share
  audio.
- **Battery.** Pulse, Room Light and Beat Lock all want a permanent 44.1 kHz path. Budget
  3–6 %/h, gate on charge state, and make "Show mode" an explicit mode rather than a default.
- **Permission fatigue.** `RECORD_AUDIO`, `MediaProjection` (per session), notification
  listener, location, nearby devices — four of the six families want one. Ship them as
  independent, individually explained opt-ins; a single "grant everything" prompt would be both
  hostile and, on Play, risky.
