# Best-in-class music-app UX: mechanics Myspoti does not have

Research note, 3 December 2026. Scope: the mechanics that make music apps feel distinctive, studied
from vendor docs, changelogs, support pages, store listings, press and reviews. No browser UI was
available in this environment, so everything here is second-hand from text and images; anything I
could not confirm from a primary source is marked **[reported]** and should be verified against the
live app before it is specced.

## How to read portability

Every mechanic ends with the levers Myspoti actually has:

- **(a) Spotify web-player data** — something the free web player's GraphQL ops or service calls
  already return (or plausibly return; worth an endpoint check before committing).
- **(b) local files / extension-supplied downloads** — audio we hold bytes for, so we own the decode
  path and can analyse it.
- **(c) JS extension** — a sandboxed extension can supply content (sources, shelves, annotations) or
  call an external API.
- **(d) on-device analysis** — audio DSP or ML over bytes we have, on the phone.

Section G lists Android platform surfaces (motion, haptics, widgets, tiles, media session). Their
limiting factor is the platform API, not Spotify, so they carry no tags.

Two constraints shape most of the ratings. First, playback is Spotify's own player inside a hidden
WebView, so we can schedule, seek, and cross-cut, but we cannot mix two Spotify streams sample-
accurately. Second, Spotify's public Audio Features API is closed to new app registrations since
late 2024, so BPM, key, and "energy" are not something to assume from Spotify — if a mechanic needs
them, it needs (b)+(d) or an extension.

## A. Discovery and recommendation surfaces

**M1. Daylist — the playlist that changes with the hour** (Spotify).
Spotify's daylist is a single playlist whose content and title evolve several times a day from your
own listening history, with deliberately odd generated names ("windows down, thrillwave monday
evening"). It feels like the app knows what time it is and what that time usually sounds like.
Psychologically it works because it converts a passive recommendation into a *ritual with a
punchline*: you open the app partly to see what it called you today. It also has near-zero decision
cost — one tap, no browsing.
**Portability:** (a)+(d). Spotify serves daylist as an ordinary playlist, so the cheap version is to
open Spotify's daylist if the account has one. The genuinely ours version is local: bucket the
user's own listen history by hour-of-day and weekday, score tracks by play frequency in that bucket,
add a novelty term, and generate the title from the top genre tags. All history is already local;
nothing needs Spotify's recommender.

**M2. Sonic-similarity browsing: "more like this exact sound"** (Plexamp Sonic Analysis, Roon
Radio). Plex runs a neural net over a library and places every track in a sonic space, which unlocks
sonically similar tracks/albums/artists, Track Radio, Album Radio (whole albums that follow
sonically), and "Mixes For You" built from albums you have on heavy rotation. Roon's Valence does
the same from a track as it ends. The feeling is that the app hears *timbre*, not tags — the
recommendations surprise you in a way genre radio never does.
**Portability:** (b)+(d). Requires bytes, so it applies to downloaded tracks and local files:
compute an embedding per track (MERT/CLAP-style, or a cheap MFCC+mood regressor), cluster offline in
a background job, and expose "sounds like" on downloaded content only. For Spotify-only tracks
there is no audio to analyse — be honest in the UI about that boundary ("similar sound: 412 of your
downloaded tracks").

**M3. The mood × tempo grid** (Plexamp "Sonic Adventure"). A two-dimensional picker: pick a mood
(sad → happy) and a tempo (slow → fast), and get a station at that coordinate. It feels like a
mixing desk for feelings rather than a list of playlists, and it teaches the user that both axes
matter — "sad and fast" is a real, underserved quadrant.
**Portability:** (b)+(d) for the coordinate maths, (a) as a fallback using Spotify's own mood/genre
tags on playlists. A version that only offers mood (from lyrics/tags via extension) without tempo is
still worth shipping.

**M4. Flow: one button, infinite, tunable** (Deezer). Deezer's Flow is a single circular
affordance that starts an endless personalised mix; Flow Tuner (Feb 2026) adds the ability to switch
genres and subgenres on and off *from inside the player*, so the algorithm stops being a black box.
The rainbow-circle entry point is the mechanic as much as the algorithm: one tap means "music now",
and the tuner means you can fix a wrong turn without leaving playback.
**Portability:** (a). Build the mix from Spotify radio seeds plus the user's own likes; the tuner is
a local preference vector applied over whatever seed set we assemble. Strong candidate because it is
mostly interaction design.

**M5. Radio that continues from a whole album** (Plexamp Album Radio, Roon Radio after an album).
Rather than seeding from a track, the radio plays the album in full and then queues *albums* that
follow sonically. It respects the fact that album listeners want album-shaped continuation, and it
makes the end of a record feel like a hand-off rather than a stop.
**Portability:** (a) for Spotify-side "album radio" seeds if exposed, (b)+(d) for true sonic
album-following on downloads. Cheap and high value: the queue builder just needs an album-level
similarity function.

**M6. Conversational queue editing** (YouTube Music "Ask Music", Sept 2026). A built-in chat that
edits the queue in natural language — "more like this, but slower", "drop the rap", "who produced
this" — over a 300M-track catalogue including remixes, live takes and DJ sets. It reframes the queue
as a thing you can *talk to* instead of a list you tap.
**Portability:** (c)+(a). An extension can host an LLM call and map the result to Spotify search and
queue ops. The value is not the chat bubble; it is that "queue surgery" (remove all X, insert Y)
becomes one sentence. Ship it as an extension so it does not bloat core, and keep the deterministic
queue ops in core.

**M7. Hum, sing, or whistle to find it** (Deezer SongCatcher, YouTube Music hum-to-search). Hold up
the phone, hum the tune for a few seconds, get the song. YouTube's version lives behind the
magnifier with a waveform icon and needs about three seconds of audio. The mechanic's charm is that
it works on the worst possible input — a bad impression of a melody — which makes it feel like a
party trick that occasionally saves you.
**Portability:** (c). Needs a matching backend (ACRCloud, AudD, ShazamKit-style service) fronted by
an extension; on-device DSP alone will not do the indexing. Also worth pairing with plain
"identify what's playing" because the same client call serves both.

**M8. Auto-Shazam: always-on discovery you forget about** (Shazam). With Auto mode on, the phone
quietly identifies everything it hears and files it, turning ambient music (cafés, cars, other
people's kitchens) into a library. Users describe coming back to a list of songs they did not
know they wanted.
**Portability:** (c)+(d). Foreground service with an extension-supplied recogniser, plus a weekly
"here's what you overheard" shelf. Battery and privacy cost are real: make it explicit, opt-in, and
time-boxed.

**M9. Skill-derived charts: the "Sing" chart** (Apple Music). Apple publishes a Top 100 chart
ranked by how much a feature is used — the Sing chart ranks songs by karaoke engagement, next to a
Most-Read Lyrics chart. It is a small thing with a big effect: it makes *your* behaviour legible to
everyone and gives the app a reason to have charts at all.
**Portability:** (a)+(d). We already log plays locally; logging lyric-pane opens, word taps and
karaoke-mode sessions gives us "Most-read lyrics in your library" and a global one only if we ever
aggregate. Even library-scoped, "your most-sung songs" is a strong shareable.

**M10. Samples: the vertical discovery feed** (YouTube Music). A full-screen vertical stream of
short music-video segments, swipe to skip, tap to play the song. YouTube removed the dedicated
Samples *tab* on 17 Nov 2026 and simplified the bottom bar to Home/Search/Library, but kept the
vertical format inside the app. That is the interesting lesson: the feed format survives, the
navigation slot does not. It works because it borrows TikTok's decision loop (swipe = free, tap =
commit) without asking the user to learn a new one.
**Portability:** (a)+(c). Spotify has official music videos and Canvas loops; an extension could
supply short clips. Realistically this is a Home shelf ("Swipe through new releases") with a
full-screen fling, not a new tab — which is also what YouTube concluded.

**M11. Genre map / artist network browsing** (Every Noise at Once, Music-Map, Roon's genre
hierarchy). Instead of lists, a spatial map you can wander: nearby artists are similar, and moving
through the map is itself the discovery act. It gives browsing a sense of *place*.
**Portability:** (a)+(d). Spotify's related-artist graph gives an adjacency list; lay it out with a
force-directed pass computed once and cached. On-device embedding of downloaded libraries can feed
the same map for local content. Cheap to prototype, visually distinctive, and no one else in the
Spotify-client space has it.

**M12. Negative feedback that names itself** (Tidal/Deezer "don't recommend", Apple "reduce
suggestions", YouTube "don't recommend channel"). A first-class "less like this" on artists, albums
and moods, with a visible effect ("we'll play 30% less of this"). Control is the product: users who
have been burned by opaque algorithms trust a surface that shows the dial.
**Portability:** (a). Spotify exposes "don't play this artist" and "hide this song" service calls;
the client-side work is the *explanatory* UI and a local "why am I seeing this" sheet.

## B. Now playing, lyrics and karaoke

**M13. The vocal fader (Sing)** (Apple Music). A per-song slider that turns the lead vocal down while
lyrics stay perfectly timed, plus a duet mode that separates verses and backing vocals, and on Apple
TV the iPhone becomes a microphone. Millions of songs support it. The feel: the song becomes an
instrument you are allowed to touch, and the shame of singing badly is removed because you can still
hear the record.
**Portability:** (b)/(c)+(d). Apple gets stems from labels; we do not. Two honest routes: (i) for
downloaded/local audio, centre-channel cancellation (L−R) plus a mid-band cut gives a usable
instrumental for most stereo mixes, and is fully on-device; (ii) an extension can supply
"instrumental" audio sources per track the way it already supplies downloads. Pair either with the
existing word-by-word lyric engine and the mechanic lands: **big lyrics, thin vocals, word tap to
seek**. This is the single most requested-adjacent feature in the list.

**M14. Beat-by-beat lyric choreography** (Apple Music Sing). Lyrics do not just highlight a line at a
time; words land with the beat and the page reacts, with a dedicated karaoke layout (fewer chrome
elements, huge type, two-column hint of the next line). It converts reading into performing.
**Portability:** (a). Myspoti already has word-level timings. What is missing is the *presentation*:
a karaoke mode with the vocal fader, a "next line" ghost, and per-line progress. Zero new data
required — this is pure craft and it is the cheapest way to look like a different class of app.

**M15. Time-synced expert commentary** (Apple Music Classical "Listening Guide"). As a piece plays,
short expert-written notes appear at the right bar — "here the second theme returns in the horns" —
turning playback into a guided tour. It works because it converts attention into knowledge at the
exact moment the knowledge is useful.
**Portability:** (c)+(a). This is the same shape as the existing Genius line annotations but for
*instrumental* music, so it needs a content source: an extension that ships Listening-Guide-style
annotations keyed by track + timestamp, community-sourced or LLM-drafted then human-reviewed. Very
differentiated; start with a dozen canonical albums.

**M16. Classical work/composer/recording hierarchy** (Apple Music Classical, Roon). Search by
composer, work, conductor, catalogue number; a work page lists movements, then every available
recording of that work with performers, venue and label. Browsing classical music by *work* rather
than by release is the only thing that makes a classical library navigable.
**Portability:** (a)+(c). Spotify's album/track model flattens this, but track titles and credits do
carry composer and work names; an extension can supply a work/recording index for a curated set.
Scoped version: a "Composer" browse built from Spotify's composer credits where present.

**M17. Digital booklets and liner notes** (Qobuz). Albums ship with the PDF booklet the CD had —
notes, credits, photos — openable from the album page. It is a strong "this app respects music"
signal, and it is cheap: it is a document viewer with a download cache.
**Portability:** (c)+(a). Booklet URL comes from an extension/partner, or from the user's own
files for local albums. Even a "liner notes" text pane for 100 hand-curated classics changes the
app's perceived seriousness.

**M18. Credits as a first-class screen** (Tidal Credits). A full contributor list — songwriters,
producers, engineers, studio musicians, background vocalists, programmers — each tappable into
their discography. It rewards the listener who cares, and it makes the app feel like it knows what
music *is*.
**Portability:** (a). Spotify's web player has a credits surface fed by its own endpoints; wiring it
into Myspoti's now-playing and adding "tap a name → their catalogue" is mostly plumbing. High value
per unit of work. **[Check the endpoint]** before promising exact fields.

**M19. Timestamped comments on the timeline** (SoundCloud). Comments anchor to a moment in the track
and appear as you reach them, so the song becomes a place people meet. Even reading them solo makes
listening feel social.
**Portability:** (c). Needs a backend or an existing community source (e.g. a Discord/GitHub-backed
comment store an extension can talk to). Realistically a Myspoti-community feature, not a Spotify
one. Worth a prototype only if there is an appetite for hosting.

**M20. Lyrics translation and romanisation in place** (Qobuz real-time lyrics with translations;
Myspoti already has word-level translation). Keeping this and adding *sing-along mode* for non-Latin
scripts — karaoke romanisation with the original line above — is a distinctive combination nobody
else ships.
**Portability:** (a)+(c). Already half-built; the addition is layout.

**M21. Video-synced performance and the "now playing" canvas** (Spotify Canvas, Amazon Songline).
Canvas is an 8-second vertical loop that replaces the artwork in Now Playing; Songline is Amazon's
docu-performance series where a song comes with a filmed studio take and an artist-narrated
companion album. Both make the player feel filmed rather than illustrated.
**Portability:** (a)+(c). Myspoti already has Canvas and official videos. The extension-flavoured
addition is "artist commentary track" — a short clip or text that plays over the intro.

**M22. Motion artwork** (Apple Music). Album art animates for 8–35 seconds as a seamless loop on the
album page and in the player, and users can turn it off. It costs Apple a package format; it costs
us nothing to *approximate*: Ken Burns zoom plus a parallax on device tilt, driven by the extracted
palette, reads as motion artwork for 99% of albums.
**Portability:** (d) purely on-device. Cheap, high perceived polish, zero data dependency.

## C. Memory, recap and habit loops

**M23. Stories-style highlight reel + all-time dashboard** (Apple Music Replay '26, 30 Nov 2026).
Apple redesigned Replay into a full-screen story reel with artist visuals woven in, saveable as an
image or video, and added **Replay All Time** — a year-round dashboard of the whole listening
history back to the first stream. Monthly Replay continues alongside. Three timescales, one identity
narrative.
**Portability:** (a)+(d). Myspoti has a year recap; the additions are (i) monthly granularity, (ii)
an all-time tab, (iii) a shot-per-page reel with a video export. All local history. This is the
single highest-leverage habit mechanic on the list because it turns an annual event into a
weekly-return surface.

**M24. The monthly recap playlist** (Deezer "My Deezer Month"). Every month, a playlist of your
month's most-streamed tracks, saved automatically to your profile. It is a keepsake you can play,
not a statistic you read.
**Portability:** (d). Generate locally, save via Spotify playlist ops. Trivial to build, and it
gives the recap every month instead of once a year.

**M25. Streaks with a forgiving definition** (Duolingo-patterned; Stats.fm-adjacent). A visible
"days in a row with at least one full play" counter, a freeze token for the day you missed, and a
streak-heatmap. Works because losses are more motivating than gains, and a freeze token removes the
rage-quit at a broken streak.
**Portability:** (d). Pure local bookkeeping. Must be opt-in and non-punitive — a music app that
nags is worse than one with no streak.

**M26. "On this day" and anniversaries** (Apple Photos pattern, applied to music; Roon/Apple
"discover" heritage). "Three years ago today you first played this album", "one year since you last
played it". Memory is the cheapest emotional hook there is, and it needs nothing but the local play
log.
**Portability:** (d). One query over the history table plus a card in Home. Extremely cheap.

**M27. Album of the Day / a daily card, seeded and explainable** (Roon Daily Mixes, Plexamp Mixes
for You). Six fresh mixes each morning, or a single "today's record" card with a one-line reason
("you've played this artist eleven times but never this album"). The reason is the mechanic: it
converts randomness into curation.
**Portability:** (d)+(a). Pick by seeded random over unplayed-but-adjacent items; explain with the
two facts that drove the pick. Deterministic per day so it does not churn.

**M28. Scrobbling as passive identity** (Last.fm, ListenBrainz). Every play is sent to an open
profile, which produces weekly charts, compatibility percentages and a permanent history outside any
one app. ListenBrainz additionally offers Weekly Jams, Weekly Exploration and Fresh Releases built
from your listens.
**Portability:** (c). Two API integrations behind an extension flag, plus a "now scrobbling" toast.
This is a habit loop we do not own — the user returns to *their profile*, and the profile happens to
be fed by us.

**M29. Weekly stats beats yearly** (Spotify's weekly Listening Stats, 2025 [reported]; Stats.fm).
A compact weekly card: top artists, top songs, minutes, delta versus last week, shareable. Weekly
cadence creates 52 re-open moments instead of one.
**Portability:** (d). Local aggregation plus a share card. Pair it with a notification on a fixed
day ("your week, in three numbers").

**M30. Milestones as cards, not badges** (Apple Replay milestones; Stats.fm lifetime counters).
"You've now played this artist 1,000 times", "first time you finished a 3-hour playlist". Presented
as a tappable card with the exact track and timestamp, not a grey badge.
**Portability:** (d). Local counters with a one-off fired-at flag.

**M31. Time capsule** (a generalised version of Musicboard-style journaling). Seal a playlist or a
"now" snapshot for a year; the app resurfaces it on the date with the tracks you were playing then.
The pleasure is the forced time gap — the value is created by *not* looking.
**Portability:** (d). One encrypted local record plus a scheduled local notification.

**M32. Concert radar** (Roon "Concerts near me", Spotify Live Events). Upcoming shows for artists
you actually play, with venue and ticket link, surfaced when a tour is announced. Music apps
routinely miss the moment fans most want to spend money.
**Portability:** (c). Bandsintown/JamBase/Songkick-style API behind an extension, keyed by the
artists in the local heavy-rotation set. Location permission is the only friction.

**M33. Circadian auto-mix** (Endel). Sound that changes with the time of day, ambient light, weather,
heart rate and motion, generated on-device rather than streamed. Endel's patented Pacific engine is
the extreme version, but the portable kernel is: *the app should know what hour it is*.
**Portability:** (b)+(d) for actual generative audio (a lo-fi/ambient layer synthesised locally, not
Spotify); (a) for the circadian ordering of real music. Ship the ordering first: morning mixes
quieter and longer, evening mixes denser.

## D. Social and community

**M34. Friends' now-playing in a home-screen widget** (Airbuds, now Tunesimo). A widget listing
close friends and the track each is playing, with one-tap reactions and a chat thread. It turns the
home screen into a presence surface — you feel accompanied while listening alone.
**Portability:** (a)+(c). Needs a small sync service (or a shared extension-hosted relay). Myspoti
already has a friends activity feed in-app; the widget is the habit-forming form factor.

**M35. Blend with a taste-match percentage** (Spotify Blend pattern). Two people's libraries merge
into one playlist, with a match score. The score is the hook — it is a shareable number about a
relationship.
**Portability:** (a)+(d). Compute the overlap locally from both accounts' top lists; the playlist is
a Spotify playlist we create. The percentage is ours to define, so define it honestly ("shared
artists in your top 50").

**M36. Ratings, reviews and lists as a social object** (Musicboard, RateYourMusic). Half-star
ratings, written reviews, ranked lists, follows, threads. RYM's genre taxonomy and community charts
are the deepest version; Musicboard is the Letterboxd-shaped one. This is the layer streaming apps
deliberately avoid, and it is why Musicboard has a devoted user base.
**Portability:** (d) local + (c) for sharing. A local "journal" mode (rate what you played, private
by default) is ship-able without a backend; publishing needs infrastructure. Start private: auto-
prompt a rating when an album finishes, keep a local diary view.

**M37. The completed-album ledger** (Letterboxd pattern applied to discography). "You've heard 7 of
12 studio albums by this artist", with a discography grid that fills in. Completionism is a
powerful, harmless hook and it makes the artist page a place with a goal.
**Portability:** (d) over local play history plus (a) for the discography listing.

**M38. Direct artist support** (Bandcamp). 82% of a Bandcamp purchase reaches the artist on average;
the app is a shop with a player attached, and the collection is made of things you *own*. Even
without selling music, the mechanic is "here is where this artist gets paid", pinned to the artist
page.
**Portability:** (c). A link-out tile (Bandcamp/Patreon/Ko-fi) supplied by an extension or by
community-curated data. Zero platform risk, real goodwill.

**M39. Reviews attached to a moment** (Musicboard lists + SoundCloud timestamps hybrid). A review is
good; a review anchored at 2:41 ("this key change") is better, and it reuses the lyric/annotation
timeline machinery we already have.
**Portability:** (d)+(c). Local by default; publish via extension.

**M40. The "what I'm listening to" share card, honestly** (Apple Replay save-as-video; Spotify
share cards). One exportable image/video per stat with the app's typography baked in. Sharing is
retention: people re-open the app to make the artefact.
**Portability:** (d). Compose + MediaCodec. Belongs in the same code path as the recap.

**M41. Public listening rooms / listen-along** (Spotify Jam is restricted on free accounts; the
pattern is Discord/Stationhead). A room where everyone hears the same track, with a chat rail. Feels
like radio with your friends in it.
**Portability:** (a) partial — Spotify Connect and Jam semantics are what they are; a client-side
"synced room" over a tiny relay plus our own queue ops is possible but fragile. Lower priority than
the widget.

## E. Library and power-user mechanics

**M42. Multiple named queues, each with its own state** (Symfonium, Musicolet). Separate queues for
audiobooks, a workout mix and an album in progress, each remembering speed, shuffle mode and
position. Losing your place in an audiobook because you played a song is a real grievance; fixing it
is invisible until you need it.
**Portability:** (d)/(a) — pure client state, with a swap of the Spotify queue on switch. Symfonium
calls this out explicitly in its store listing, which suggests it is a differentiator users notice.

**M43. Smart playlists from rules and tags** (Symfonium smart playlists/filters/custom tags;
Poweramp smart playlists; iTunes heritage). "Downloaded, 120–135 BPM, not played in 60 days, tagged
'gym'". Power users build their own surfaces out of rules; it also gives us a way to express
automations without shipping each one.
**Portability:** (b)+(d)+(a). BPM needs analysis of local audio; the rest is metadata. Ship a rule
builder that only offers fields we can actually fill, and grey out the rest with a reason.

**M44. Per-network and per-output transcode policy** (Finamp, Symfonium). "Original on Wi-Fi,
192 kbps on cellular, never stream on metered". Audiophile-adjacent users trust an app that states
its bandwidth contract plainly.
**Portability:** (b)+(c). Applies to extension-supplied downloads; for Spotify-side playback the
quality is Spotify's, so scope this to downloads and say so.

**M45. Instant Mix from anywhere** (Jellyfin Instant Mix). Long-press any album, artist or track →
"instant mix", a queue built on the fly from what's similar. It is a one-gesture alternative to
building a queue, and it lives in the context menu so it costs no screen space.
**Portability:** (a)+(d). Reuse M2's similarity or Spotify radio seeds; the mechanic is the gesture.

**M46. Library hygiene: duplicate and near-duplicate detection** (a standing request in every local
player's community). Same song across album, single, deluxe, compilation and local rip, with a
merge view. Unglamorous, deeply valued, and it is what "respects my library" means to a collector.
**Portability:** (b)+(d). Audio fingerprinting (Chromaprint-style) on downloads/local files.

**M47. Folder browsing alongside the database** (Musicolet, Poweramp). Some users' mental model is
the filesystem. Offering both views costs one adapter and removes a whole class of complaint.
**Portability:** (b). Local files only.

**M48. Multi-source library merge with provenance badges** (Symfonium: device + server + cloud in
one library). Each row shows where it came from, and the player picks the best source. It makes the
app a *library*, not a window onto one service.
**Portability:** (b)+(c)+(a). Myspoti already merges Spotify, local files and extension downloads;
the missing bit is the visible provenance chip and a per-track source preference rule.

**M49. Offline intent expressed as a ring** (Plexamp/Symfonium cache rings; Finamp download
progress). A circular progress on the album tile that becomes a solid check when complete, plus a
global "offline is ready" summary. Download UX is mostly *confidence*: users need to know what will
work in the tunnel.
**Portability:** (b). Already have downloads; the craft is the ring and the pre-flight summary
("this playlist needs 340 MB; you have 1.2 GB").

**M50. Resume across devices and inputs** (Spotify Connect, Roon zones). Long-press the output
switcher → "continue on kitchen speaker at 0:42". Myspoti has Connect; the mechanic worth adding is
the *explanation* of handoff ("playing here, resumed from your car").
**Portability:** (a). Connect already moves the session; the work is a local history record per
output so the handoff can be narrated and reversed in one tap.

## F. Audiophile and transition craft

**M51. Per-output EQ presets and AutoEQ by headphone model** (Poweramp per-device presets;
Symfonium AutoEQ + parametric EQ up to 64 bands). Pick your headphones from a list, get a measured
correction curve; the app remembers a different curve for car, buds and desk DAC. This is the single
loudest "this app is for people who care" signal in the local-player space.
**Portability:** (d). AutoEQ curves are public data (CSV of 10-band gains), so it is a bundled table
plus presets keyed to the active output device. Cheap, and it composes with the existing 10-band EQ
(export the curve as 10-band gains).

**M52. Distortion/headroom warning on the EQ** (Poweramp "fidelity and DSP scores with limiter
overload highlight"). When a boost stack will clip, show it *before* it sounds bad: "your +8 dB at
60 Hz is clipping; lower preamp by 4 dB". It turns an EQ into an instrument with a meter.
**Portability:** (d). Compute the headroom from the filter gains and show a preamp suggestion. Pure
UX over maths we can do locally.

**M53. The audio-chain readout** (Poweramp/USB Audio Player Pro lineage; Bluetooth codec info).
A panel that states what is actually happening: codec (SBC/AAC/aptX/LDAC), sample rate, bit depth,
whether the DAC is in exclusive mode. Android exposes codec status via `BluetoothCodecStatus` and the
audio device info; showing it honestly is a trust move, and it prevents "does this app sound worse?"
arguments.
**Portability:** (d). Platform API + a small panel. Must state the honest ceiling: Spotify tops out
at 256 kbps AAC, so never fake "Hi-Res".

**M54. Whole-album-quality toggles with a badge** (Tidal Atmos/Hi-Res badges; Qobuz Hi-Res). A
per-album quality chip (Lossless / Atmos / 24-bit) with the caveat rendered at the same size as the
claim.
**Portability:** (a) for what Spotify reports, and a strong internal rule: never badge something the
chain cannot deliver.

**M55. Harmonic-mixing-aware queue** (Serato/djay Camelot wheel, "Mixed In Key"). Order or filter a
queue so keys and tempos line up (e.g. 8A → 8B → 9B), producing sets that sound intentional. DJ apps
make this a first-class grammar; no streaming client does.
**Portability:** (b)+(d). Requires key/BPM estimation on downloaded audio (Essentia/Krumhansl), then
a Camelot-wheel ordering pass. A "Harmonic" shuffle mode for downloaded libraries is a genuinely
novel feature for a client of this kind.

**M56. Stems and live re-arrangement** (Tidal DJ stem separation, Serato stems, djay). Isolate or
mute vocals/drums/bass in real time during playback. Wildly satisfying, and completely out of reach
for a WebView playing Spotify's stream.
**Portability:** (b)+(d) only, and even then: real-time stem separation (Demucs-class) is heavy on a
phone. Honest answer: ship vocal-reduction (M13) and drop stems, or do offline stem pre-computation
on downloaded tracks as an experimental extension.

**M57. Smart transitions between tracks** (Plexamp "Sweet Fades"). Trims trailing silence, matches
gain, and crossfades at the right moment so consecutive songs feel *mixed*. Users describe the effect
as "it never stops being music".
**Portability:** (b)+(d) where we own the decode path; on Spotify playback only Spotify's crossfade
applies. However, an app-side version is possible for downloads: pre-compute per-track loudness and
silence boundaries at download time, then schedule the crossfade with the player's own volume.

## G. Android surface craft — where a client stops being a skin

These are not competitor features so much as surfaces every first-party app has and most third-party
clients skip. Each is independently shippable and each is felt daily.

**M58. Shared-element hero morph into the player.** Tapping the mini player grows the artwork into
the full player with a continuous transition (Compose shared-element), rather than a slide. It is the
difference between "a screen opened" and "the music got bigger". Pair it with predictive back
collapsing to the mini bar.

**M59. Gesture vocabulary with three tiers.** Swipe up = queue, swipe down = dismiss, horizontal =
switch player look, long-press artwork = peek credits, two-finger double-tap = like. Three tiers of
commitment (glance, act, edit) with haptics at each boundary. Document it once, in the app, with a
2-second animated hint the first time a new surface appears.

**M60. Haptic grammar.** Detent ticks every 10% of a scrub, a light click when a lyric line lands,
a firmer thump when a queue item snaps into place. Haptics are the cheapest premium signal
available on Android and almost no music client tunes them.

**M61. Live-progress ring on the play button.** Progress as a ring around the play/pause control
(plus a thin line at the top of the mini bar, Airbuds/Apple-style), so the state is readable at a
glance from the corner of the eye without a seek bar. Cheap, and it makes the mini player feel
alive.

**M62. Quick Settings tile + media session extras.** A QS tile for "Shuffle Liked" / sleep timer,
custom media-session actions in the notification for Like / Lyrics / Queue, and a seek-bar preview
thumbnail. Android expects first-party apps to expose these; a client that does feels native.

**M63. Wear OS tile and complication.** Play/pause + volume + output switcher on a tile; now-playing
as a complication. Media controls already mirror to Wear, but a *tile* means one swipe from the
watch face.

**M64. Dynamic home-screen shortcuts.** Long-press the icon → Continue, Daylist, Liked, Sleep timer.
Compose can publish these dynamically so they reflect the last thing you played. Free retention.

**M65. A widget that is a surface, not a shortcut.** Three variants: compact (art + transport),
medium (art + next line of lyrics), friends (Airbuds pattern, M34). Let the user pick
per-widget, and make the medium widget scroll lyrics. The lyrics-in-widget trick is the one nobody
ships.

**M66. Assistant and App Actions.** "Hey Google, play my daylist", "skip ahead 30 seconds", plus
`mediaAction`-driven routines ("play sleep playlist at 22:30"). Most third-party clients ignore App
Actions entirely, which is why they feel like islands.

**M67. Lock-screen / notification lyrics line.** Currently the notification shows title and artist.
A one-line rolling lyric (opt-in, no album art) makes the lock screen the most personal surface on
the phone. Android allows it via a plain text line in the media notification.

**M68. Typography and motion as a system.** One variable typeface with optical sizing for large
lyric type, a serif for editorial/liner-note content, and a motion spec (150 ms glide, 220 ms
morph, spring for direct manipulation). Myspoti already has a font picker and two player looks; the
missing piece is a *motion spec* so both looks move with the same grammar.

## H. Experimental, AI, and creation

**M69. Natural-language playlist generation** (Plexamp Sonic Sage). Type "rainy Sunday jazz that isn't
too busy" and get a queue from your library. It only works because it is grounded in the user's own
collection, so the output is plausible rather than generic.
**Portability:** (c)+(a)+(d). Extension-hosted LLM call → Spotify search/queue ops or local
filtering. Keep it extension-side so the core stays deterministic.

**M70. Weekly spoken preview of recommended podcasts** (YouTube Music "Your podcast lineup", Sept
2026). A short AI-narrated guide explaining *why* you'd like this week's shows, hands-free. The
mechanic is "a recommendation you can listen to while walking".
**Portability:** (c). On-device TTS plus the existing podcast metadata; no LLM required. Cheap and
novel for a podcast surface.

**M71. Annotated text at the point of curiosity** (Genius meanings — already shipped; Amazon X-Ray
trivia). The generalisable mechanic is *the fact appears where the question arises*, at line level
rather than in a separate screen. Myspoti has Genius line annotations; the extension is anything
else that has facts — recording dates, sample sources, chart positions.
**Portability:** (a)+(c). Already mostly there; the gap is sample/production facts (WhoSampled/Genius
data via extension).

**M72. Creation-adjacent surfaces** (BandLab, Splice). Not playback, but the loop: sample browsing by
sonic descriptor, remix challenges, "SongStarter" idea seeds. For a client, the realistic slice is a
"find the sample" jump from a track to its source, which extends the discovery graph.
**Portability:** (c). Data source is the constraint, not the UI.

**M73. Generative ambience as a layer** (Endel's kernel, not its product). A synthesised ambient bed
that can sit under silence (during buffering, between tracks, or as a sleep mode) generated
on-device. It is the only way a Spotify-backed client can produce audio Spotify does not have.
**Portability:** (d). Low-risk experimental surface; needs a genuinely good generative engine to not
sound like a screensaver.

## What not to copy

- **Anything requiring volume-stem manipulation of Spotify's stream** (Sing's fader at Apple
  quality, Tidal DJ stems, Atmos). Say the ceiling out loud: 256 kbps AAC, no DSP mixing, no DRM
  circumvention.
- **Premium-gated social semantics** (Spotify Jam limits on free accounts) — build our own synced
  room or skip it.
- **Opaque AI recommendations.** Deezer's Flow Tuner exists precisely because black-box curation
  burnt users' trust. If Myspoti adds any algorithmic surface, it needs a visible dial and a
  one-line reason.
- **Feature-offload.** Every mechanic above should either be core or a first-party extension with a
  clear name; the extension system is an asset for content sources (M7, M14, M15, M32, M69), not a
  place to hide core UX.

## Ranked shortlist

Tier 1 — high confidence, high impact, small scope: **M14 karaoke presentation**, **M23 monthly +
all-time recap with reel**, **M18 credits screen**, **M13 vocal fader for downloads**, **M26
anniversaries**, **M4 Flow-style one-button mix**, **M22 motion artwork**, **M61/M65 player and
widget craft**, **M42 multiple queues**.

Tier 2 — medium scope, distinctive: **M1 local daylist**, **M25 streak with freeze**, **M2/M45 sonic
similarity + instant mix for downloads**, **M51 AutoEQ presets**, **M29 weekly card**, **M34 friends
widget**, **M32 concert radar**, **M55 harmonic queue**, **M28 scrobbling**.

Tier 3 — research bets: **M15 listening guides**, **M16 classical hierarchy**, **M7 hum-to-search**,
**M56/M57 stem and transition craft**, **M19 timestamped comments**, **M69 natural-language
playlists**, **M73 generative ambience**.

## Sources (primary where possible)

- Apple Newsroom, "Apple Music Replay '26 launches a redesigned highlight reel and a new all-time
  view" (30 Nov 2026); Apple Support pages for Sing (iPhone/iPad/Apple TV); Apple Music Album Motion
  Guidelines (8–35 s seamless loop); Apple Music Classical "Listening Guide" pages; AppleInsider
  (Mar 2025) on Classical features.
- Deezer Newsroom, "Deezer unveils major evolution of Flow" (13 Feb 2026); Deezer Support on Flow
  moods and Flow Tuner; Deezer SongCatcher feature/support pages and the Top SongCatcher playlist.
- YouTube Blog, "Press play on these new YouTube Music updates" (23 Sep 2026: Ask Music, podcast
  lineup); YouTube Blog "Taking music discovery to the next level with Samples" (Aug 2023); 9to5Google
  (17 Nov 2026) on the Samples tab removal; TechRadar/Android Authority on hum-to-search; Thurrott on
  fine-grained playback speeds.
- TIDAL Support pages for Tidal DJ (stem separation, offline variance by partner; DJ Extension add-on)
  and Dolby Atmos; tidal.com/credits; TIDAL RISING pages.
- Plex Support, "Sonic Analysis for Music"; Plex blog "Super Sonic"; Plexamp release notes/forum for DJ
  modes; PR Newswire / TechCrunch on Sonic Sage (May 2023).
- Roon "Music discovery" and "Valence" pages (Roon Radio, six Daily Mixes, concerts near me, classical
  compositions).
- Symfonium store listing and docs (multiple queues, PEQ 10–64 bands, AutoEQ, Smart Queue, Smart Flow,
  smart playlists); Poweramp product page and 2026 reviews (64-band PEQ, per-device presets, fidelity
  scoring); Musicolet site; Finamp/Jellyfin docs.
- Qobuz discover/press pages (digital booklets, liner notes, Hi-Res, real-time lyrics with
  translations); Amazon Music X-Ray reviews and Variety/MusicRow on Songline (2026).
- Spotify newsroom on daylist (2023 launch, 2024 global); Spotify artist docs on Canvas (8 s vertical
  loop); Digital Music News on weekly Listening Stats (Nov 2025, [reported]).
- Stats.fm support docs (streaming history, Plus tier); Tunesimo/Airbuds (TechCrunch, Sep 2025);
  Last.fm; ListenBrainz user pages and Summer of Code docs; SoundCloud help on timestamped comments;
  Bandcamp "For Fans" (82% average to artists); Musicboard site/FAQ and TechRadar review; Rate Your
  Music; Endel technology and support pages; Shazam Auto-Shazam coverage.
