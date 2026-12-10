Warning: truncated output (original token count: 28640)
Total output lines: 818

# Changelog

Each release on GitHub shows its section below. The app shows it too when it offers the update. Every detail: [docs/CHANGELOG-full.md](docs/CHANGELOG-full.md).

## 12.0.4

- **Home Glass:** The selected category uses fully rounded ends. Short labels like All have a slightly wider pill, without making the bar taller.
- **Cal Sans:** Bundles the full official font, with separate optical sizes for small labels and larger headings. Select it in Settings → Display → App font. The default font stays the same.

## 12.0.3

- **Home Glass:** Optional artwork-tinted glass for the Immersive Home screen. To try it, turn on Immersive Edition and then Home Glass in Settings → Display. Off by default.
- **Volume:** Loudness normalization for FLAC, downloads, and local music is now off after updating. To opt back in, open Settings → Playback → Equalizer → Same level for every song. Spotify playback and your EQ settings are unchanged.

## 12.0.2

- **MySpoti branding:** New green and black icon and MySpoti name. Existing installations can update in place.
- **Immersive lyrics:** The active line follows playback more closely, including after seeks or timing corrections. Lyrics matching now avoids using synced timings from a different recording when it can distinguish the versions.

## 12.0.1

- **Lossless FLAC:** A normal replay no longer skips a source that just worked. Temporary lookup failures are not remembered as proof a recording is absent. Spotify remains the fallback when the preferred lossless source cannot play.
- **Manual source switching:** The picker distinguishes a timeout, an unavailable source, a confirmed no-match and a result that does not offer FLAC. An in-progress lookup does not take over after you change tracks or sources.
- **Extension update:** After updating Sonnet, open **Settings → Playback → Sources → Lossless FLAC → Update** if offered. This updates the extension in place using the usual approval prompt.

## 12.0.0

- **Immersive Edition:** Turn on **Settings → Display → Immersive Edition** for artwork-led Home, Continue Listening when a session is available, album covers that move from Home into the album page, focused listening lyrics, and a queue laid out like a setlist. The existing look stays the default.
- **Tab motion:** **Settings → Display → Spring tab transitions** adds an optional directional page slide while keeping the bottom tab pill's motion. System Reduce Motion still takes precedence.
- **Lyrics:** Word by word now tries the next timing result when an earlier one only has lines or does not match. Real word durations fill across the letters; start-only sources light each word on cue. Line-only sources still highlight the whole line.
- **Full Bleed:** Near-black cover artwork now fades into matching dark frost instead of a charcoal band. Colorful covers keep the existing treatment.
- **Home and startup:** Same-name albums and playlists no longer collapse if their IDs differ. Optional Library warming waits until Home is usable and runs only under suitable power and network conditions. Added separate measurements for the first frame and usable Home.

## 11.1.0

- **Optional Immersive glass:** Turn on **Immersive glass refresh** in Settings → Display to match the floating mini-player and navigation on Home, Search, and Library, with lighter Home album shelves. In portrait Full Bleed, the sharp artwork extends farther down and fades closer to the song title. Off by default. Classic is unchanged.
- **Home:** Isolate playback badge updates so other cards don't have to recompose, and warm album and playlist shortcuts by their actual IDs even when two titles look the same.
- **Performance verification:** Add repeatable launch and Home-scroll measurement tools, with a separate physical-device protocol for weak connections and screen-off battery.

## 11.0.0

- **Playback recovery:** FLAC-first retries keep each stream's cached bytes separate. Spotify fallback waits for the play command to go out before timing it. Pause can cancel a pending start, and a skip or pause cancels stale next-track work.
- **Queue:** Less work for long queues when playback state changes. Save queue changes without encoding the whole queue on the UI thread. Immersive queue actions now work without swipes, and Clear Queue asks first.
- **Immersive player:** Vertical swipes no longer adjust seek or volume. Playback and panel controls are easier to use with accessibility tools. Lyrics respect reduced motion, and Full Bleed keeps the open panel across layout changes without replacing the frosted artwork.
- **Sound quality:** In Immersive, see what the source reports, what the decoder could verify, and the playback device separately.
- **Speed and network:** Reuse artwork lookups, request covers at the displayed size, cancel stale searches and limit background playlist and audio prefetch. Preserve the existing no-data mode.
- **Background audio:** Keep foreground playback and CPU protections, but request a high-performance Wi-Fi lock only where it can help active Wi-Fi playback.

## 10.5.1

- **Full Bleed:** The sharp cover fades into a frosted background made from the same artwork, so the controls pick up the album's colours instead of sitting on a flat tint.
- **Lyrics and Queue:** The cover and song details collapse into a compact header within the player. Playback controls stay visible and usable while either panel is open.
- **FLAC first:** The setting previously called Strict FLAC tries enabled FLAC sources first, then falls back to Spotify if no usable FLAC is available. Spotify is asked for the highest supported quality for the account when data settings allow it. Mid-track fallback retains the playhead and local queue.

## 10.5.0

- **Full bleed:** The queue slides up from the player and slides back down when dismissed. The Apple-style cover and controls are unchanged.
- **Strict FLAC:** Turn it on under Settings → Playback to stream through a FLAC extension without silently switching to Spotify. If a suitable stream is unavailable, playback stops with a message instead.
- **Playback:** Improved recovery from short interruptions and kept loudness gain steady during a track. When fallback is allowed, it keeps your place.
- **Queue:** Keeps local queue order, manual additions and repeated tracks when restoring. Spotify playback retries no longer turn on shuffle.
- **Performance:** Faster sorting, searching and shuffle-off on large lists; less artwork-cache work during startup and track changes; less redraw work around the player controls.

## 10.4.1

• 🖼️ **Full bleed now shows the player the debug build showed.** The Immersive Full bleed player keeps the Apple cover at the top, full width, about 60% of the page, sharp down to about 78% of its height and fading only in its last 22% into the solid colour sampled from the bottom of the cover, exactly as in the debug screenshot Suven approved, and the words and the controls under it are now the ones from that debug build: the title on one line that scrolls, the star and more in grey circles, the big transport with the 88 dp play button, the volume bar and the lyrics, capsule and queue row at the foot. The small transport and the four circles at the foot that the release showed were never in the debug build, so they are gone. The frosted glass below the cover is gone too: the approved debug shot shows a flat solid below the cover, no blurred texture, so the fade ends at full solid again. Classic is untouched in this release, exactly as it was in 10.4.0. Original is untouched too and stays the default, and a stored Player background of Cover can no longer turn Original into the cover crop variant, since the Settings row that set it is gone.

## 10.4.0

• 🖼️ **The Apple cover now lives under Full bleed.** Picking Settings → Display → Player style → **Full bleed** draws the new Apple Music style player: the sleeve as a full width crop across the top of the page, about 60% of the page, fading into frosted glass below it. The glass is the cover artwork blurred across the whole page with a dark tint over it, so the title, the scrubber, the transport and the buttons sit on soft blurred colour, not on flat paint, and the tint darkens gently toward the bottom so white text stays clear. The cover stays sharp down to about 78% of its height and fades only in its last 22%, just above the title, so there is no visible line at its foot. Paused, the cover stays the same size as playing, with no shrink and no rectangle, and the play and pause change, the panels and the collapse all move smoothly.
• **Original is the old player again, and stays the default.** Player style → **Original** draws the player exactly as it was in 10.3.2, with its card, its mesh background, its pause step back and its dismiss strip. Nothing about the default player changes unless Full bleed is picked.
• **Glass is gone.** Player style is Original and Full bleed only. A phone that had Glass picked falls back to Original.
• ⚙️ **Settings → Display is simpler.** The Player background and Cover colours rows are removed. Player style, Playlist colours in the player, Apple Music style pages and Capsule in the player stay where they were.

## 10.3.2

- 🖼️ **Cover is the reference layout now, not a photo with controls on it.** The artwork is a full-width crop across the top of the player — about 55 % of the page, square-cornered, no card, no shadow — and its foot dissolves into the sleeve's own colours, so the title, the scrubber, the transport and the buttons sit on a clean wash rather than on the picture. That is how Apple Music and Laya draw it: the sleeve fades out as it comes down to the player.
- Both player arrangements follow the same rule (the Original player and the Apple/full-bleed one), and the podcast players drop their card too.

## 10.3.1

- 🩹 **Cover works in every player style now.** 10.3.0 hid the sleeve card only in the Apple/full-bleed arrangement, so on the **Original** player — the default — nothing looked different: the card stayed, the artwork doubled behind it, and the setting read as broken. The card is now left out (its room kept, so the words and the transport do not move) in the Original player and in both podcast players, and the light appearance's white wash no longer erases the sleeve.
- The Cover ground is drawn where a player already draws the sleeve as its page, and skipped where the card is the page.

## 10.3.0

- 🖼️ **Cover is the full-bleed page now, the way Laya draws it.** Picking Settings → Display → Player background → **Cover** leaves the sleeve card out entirely: the artwork itself runs to every edge of the screen, sharp, and the words, the scrubber and the transport sit on its lower third over a gradient that goes to near-black under them. Nothing about the player's own layout, controls, order or sizes changes — the same credits row, the same scrubber, the same transport, the same foot buttons, in the same places; only the ground under them is the sleeve instead of a field of its colours.
- The ground's scrim is a four-stop gradient for Cover (0.16 at the top, 0.26 at 42%, 0.62 at 70%, 0.88 at the foot) rather than a uniform wash, so the artwork stays readable over its top half and the type over it stays legible at the bottom.
- Mesh, Artwork and Both are untouched, and Mesh is still the default.

## 10.2.0

- 🖼️ **A fourth player background: Cover.** Settings → Display → Player background gains **Cover** — the artwork sharp and edge to edge across the page, the way a full-bleed player shows it, with a heavier scrim than the soft ground carries so white words never land on a white sleeve. It crossfades between tracks like the other grounds and decodes at 1024 px, so a 10000 px master is never pulled in whole to be a background.
- The three earlier grounds are unchanged and Mesh is still the default, so nothing about the player changes unless Cover is picked.

## 10.1.0

- 🎨 **The player's background is yours to choose.** Settings → Display, under Player style, three controls — the app's own field stays the default, so nothing changes until you pick something.
  - **Player background:** **Mesh** (the four-colour field the app has always drawn), **Artwork** (the cover itself, decoded at 96 px and drawn across the page — soft by construction, so the ground keeps the sleeve's own light instead of four averages of it, and no GPU blur is needed on any Android version), or **Artwork + mesh** (the field laid over that ground).
  - **Cover colours:** **Swatches** (the four most telling colours of the cover, as before) or **Layout** (the same four read as the cover's corners, so each blob starts in the part of the picture its colour actually comes from and the field keeps the composition of the artwork).
  - **Playlist colours in the player:** mixes a quarter of the colours of the page you played from into the field, so a playlist has an identity in the player rather than only the sleeve of whatever is playing. Off by default, read once per context from the page cache and kept for four.
- The artwork ground crossfades with the track, carries the same scrim the mesh does (text contrast is unchanged), and the mesh keeps its eight-second settle — continuous drift is the most expensive thing you can leave running on a screen that stays open for an hour.

## 10.0.0

The version where the app stops doing work nobody can see. No screen was restyled: every change below
removes a computation, an allocation, a wake-up or a write that happened for nothing.

**Frames**
- 🔁 **Two swipe gestures stopped recomposing their row at pointer rate.** The swipe-to-remove strip and the queue row's own strip read their animated offset in composition, so a finger on a row re-ran that row at 120–240 Hz and inserted the strip's whole subtree on the first pixel of travel. Both read a derived boolean now, and the row's ground is painted in a draw pass, so a drag over a row invalidates drawing only.
- 🎨 **Brushes and masks are built once, not every frame:** the pulse visualiser's fourteen gradients (and fourteen colour copies) per frame, the lyrics fade mask, and a two-element list allocated on every draw of the artist's play button.
- 🕰️ **The player's clocks stopped formatting strings fifteen times a second.** The timeline derived a formatted pair on every tick for a pair that changes once a second; it derives two numbers now, and formats on the second. The speed note and the output glyph stopped reading an animated tint and an animated volume in the scrubber's own scope, where they recomposed the bar and both clocks on every frame of a fade or a drag.
- 🥁 **The DJ disc's pulse no longer animates 1 → 1 forever.** With the DJ silent it was an infinite transition between two identical values, holding the frame clock at every vsync for as long as the player was open.

**Lists**
- 🔎 **Search results, artist rows and playlist rows follow only their own answer.** Each row derived "is this the playing song" from the player state in composition, so one track change recomposed every visible row; in the playlist, the hidden-song check re-ran for every row on every hide. All per row and derived now.
- 📄 **The artist page's release filter is remembered** instead of re-lowercasing every release type up to twice per element on every chip tap.

**Memory**
- 🖼️ **The year deck's cover cache is bounded.** It was a process-wide map of 1000 px Bitmaps (4 MB each) that kept every cover of every deck ever opened — tens of megabytes after a few minutes of browsing. It holds twelve now, which is a deck's pages and a neighbour, so nothing re-fetches within a deck.
- 📚 **The library index no longer copies itself once per changed row.** Marking play counts and download marks rebuilt the whole map for each row it touched — a gigabyte of map churn on the first launch after a week of listening at ten thousand rows. One copy, only if anything changed.

**Battery**
- 🔇 **Show mode's analyser stands down when nobody is looking.** With the phone in a pocket and beat haptics off, nothing reads the pulse, so the FFTs (a hundred a second) and the tempo fit are paused; the recorder keeps filling the ring, so the first frame back is live.
- 🧩 **Writes left the frame thread:** the sleeve-lookup cache built its whole JSON document on the caller's thread (a screen's `LaunchedEffect`), messages, phone playlists and downloaded-list bookkeeping fsynced on the main thread from a tap, and each of them now writes on one background thread in the order the taps happened.

**Files**
- 🗂️ `docs/audit-2026-12-08.md` is the audit these came from: 28 findings at their call sites, the ranked backlog, and the measurement script.

## 9.0.2

- 🧊 **A sheet over the player stopped re-running the glass on every frame.** The material a sheet is made of re-recorded the whole page behind it — colour matrix, blur and the AGSL lens over a full screen — on every draw, because its redraw window was zero. Dragging a finger through a sheet's rows invalidates the draw on every frame of the scroll, so scrolling one over the player paid for a full-screen effect chain per scroll frame, on top of its own rows: reported as "very very laggy" on the song menu. Every glass sampled from the page now keeps its recorded layer until the page itself changes or the surface moves 6 dp (the window bars already had), which is invisible under a blur.
- ⏸️ **The page stops animating for the glass while a sheet covers it.** The player's playing bars and seek bar redrew it fifteen times a second, and each of those frames asked every glass on screen to run its effects again. A modal sheet now holds the page: its clocks stop, its recording stops reporting movement, and what is under the scrim is a still frame nobody is watching. Scrolling a sheet over a playing song costs what the same sheet costs over a silent one.

## 9.0.1

The audit release: everything between a finger and a frame, read and fixed. Nothing was restyled.

- 🖼️ **Covers stop paying master prices.** A song whose bigger artwork a catalogue had published drew its *master* URL (up to 10000 px, 1–3 MB) on every surface a list draws — the 72 dp row, the queue line, the 160 px widget, the lock screen — where Glide only ever decoded it back down. Lists now ask the same CDNs for their 640 px copy (Spotify's own ceiling, so nothing is lost against the worst case): a thumbnail is tens of kilobytes instead of megabytes, and the disk cache holds thousands of covers instead of a hundred masters. The player still opens on the master.
- 📜 **The queue is a lazy list.** It was one list item holding every row, so a 100-song "next up" built a hundred rows, a hundred image requests and two gesture detectors each in the frame the sheet opened. Rows are composed as they arrive now; drag-to-reorder, the accent drop line, the edge auto-scroll and swipe-to-remove behave as before.
- 🎚️ **The seek bar answers the finger.** A detent tick every 2% of the track while dragging, a click on release — it was the one direct manipulation in the app with no haptics. Its thickness also stops overshooting: it grew ~16% past the mark under the finger, so the bar was widest where you were trying to aim.
- 📱 **The tab bar answers on touch:** a press shrink and a tick the moment a tab is taken, rather than only once the destination had committed and the pill moved.
- 🧊 **Sheets arrive with a tick**, and a confirm when they are dismissed by a swipe; the modal was the one surface that appeared in silence.
- 👆 **Swipe-to-change-track says when it has armed**, with a tick at the threshold: the capsule never moves under the finger, so the tick is the gesture.
- ⏱️ **Springs where tweens were.** The artwork-into-lyrics travel is a 0.32 s spring rather than a 420 ms tween (the credits, the cover and the lyric list re-measured on every frame of it), player panels crossfade on one 220 ms spec, and "Remove animations" now cuts a page change instead of fading the new page up from the page colour — a visible dip on every navigation for the people who asked for less motion.
- 🏠 **Home draws the feed it already has.** A warm launch paints the cached feed on the first frame and refreshes behind it, instead of showing the skeleton for the length of an IO hop and a JSON decode.
- 🎞️ **The skeleton sweeps as one**, one clock per screen instead of one per placeholder box — about sixty independent animations on Home, each with its own frame callback and phase.
- 🖌️ **A cover's colour can no longer land on the wrong song.** Palette extraction answers only for the cover it was asked about and is cancelled when the song changes, so skipping quickly no longer paints the previous song's tint; it also reads on the application context, so a colour read while a screen closes still reaches the cache for the next one.
- 🎨 **Pause steps back once, softly:** one overshoot of about 2% settling by 380 ms, instead of two wobbles over 570 ms — and it honours "Remove animations", as its own note always claimed.
- ⚡ **Two recomposition leaks closed:** a swipe strip no longer recomposes its row at pointer rate, and a download's progress tick no longer invalidates every other row in flight.
- 📄 **`docs/audit-2026-12-08.md`** — the audit this came from: 28 findings at their call sites, a ranked backlog with effort, the comparison against Spotify and Apple Music as they are this month, and the five-scenario script that turns the next one into numbers instead of estimates.

## 9.0.0

Nine new things, all built on what the app already had on the phone — no account, no cloud, nothing sent anywhere.

- 🔎 **Ask your library.** A page where you ask a question about your own music and it answers offline: "songs by Radiohead", "the one that goes *I'm a creep, I'm a weirdo*", "from 2003 and longer than 6 minutes", "not played in a year", "most played" — and/or combined. It builds an index from your library, play counts, last-played, durations and the lyrics already cached on the phone, matches lyric lines fuzzily (a half-remembered line finds the song, and numbers in it must match exactly), and answers a 5,000-song lyric query in about 150 ms.
- 🩺 **Playlist doctor.** A check-up of your playlists: songs saved twice, the same playlist twice, lists that are the same in another order, songs Spotify no longer plays, empty playlists, playlists untouched for a year, and phone files that are gone — each with one action. Plus **back up every playlist to one JSON file** (or M3U each) and restore from a backup.
- 🎙️ **A DJ between songs.** As a song enters its last seconds it says one line over the music, ducked and picked back up where it was: "here is X, from the album you played straight through last March", "this one has been in your library since 2019 and you have never played it", "three in a row from the same record". Every line comes from data on the phone; Android's own offline voice speaks it. Off / Introductions / Introductions and history.
- 🎉 **Party, properly.** The LAN room now has **votes** (one per guest per song, the queue ordered by votes, ties by who added first), **author chips** on every row, a **six-digit join code and a QR**, a lock, "votes decide" and skip. Nothing is added to your Spotify account.
- ⬇️ **Smart downloads.** Rules instead of a tap: auto-download Liked Songs, your top N of the last 30 days, anything added this week; download only on Wi-Fi, only while charging, only inside a nightly window; and a storage ceiling that evicts least-recently-played first. A status card says what is queued, what failed and why, and what the ceiling dropped.
- 🔒 **The current lyric line on the lock screen** and in the media controls (with the artist kept in the metadata for every client that shows both), and a **4×2 home-screen widget**: artwork, title, transport and the next two songs.
- 🎤 **Karaoke scoring.** With a karaoke track, the mic opens only while the stage is up and the song is playing, and each line is scored for **rhythm** and **pitch** — consistency with the take's own key, said plainly, because the app has no record notes — with a live verdict under the line, a running score, and a shareable end card. Nothing is recorded to disk.
- 🎧 **Sound you can tune to your ears.** **Crossfeed** for headphones (700 Hz head shadow, 270 µs interaural delay, a strength slider), **AutoEq CSV import** (frequency/gain, frequency/gain/Q, and AutoEq's published CSV) alongside the profiles already there, and the **measured loudness** with the gain applied now visible in Stats for nerds.
- 🔁 **Handoff.** Continue what plays on your other phone or the desktop: the phone publishes a resume point over the LAN (track, position, queue, context), the other device pairs with a six-digit code and takes over at the same position, one owner at a time, exactly as Spotify Connect behaves. The desktop client speaks the same protocol.

Everything in 8.1.0 is here too.

## 8.1.0

- 🔤 **The real Inter, weighted like SF Pro.** The Inter bundled in the APK was a 424-glyph subset
  with only `calt`/`locl` — the tabular figures the player's clocks ask for did not exist in it, so
  the clock reflowed on every digit change. It is the full Latin variable cut now (474 glyphs,
  165 KB), keeping `tnum`, `pnum`, `case`, `zero` and the character variants, and its weights are
  remapped onto SF Pro's measured strokes (Inter 390 draws the same stem as SF Regular, 570 as
  Semibold, 685 as Bold) with the optical-size cuts and Apple's tracking table unchanged. Inter is
  the closest open face to SF Pro there is — 0.887 glyph overlap, against 0.81 for Roboto — and
  SF Pro itself cannot be shipped: Apple's licence forbids embedding it in any non-Apple product.
- ☀️ **Light mode's contrast, measured and fixed.** Every screen was rendered in light and each text
  node's ink sampled against the pixels behind it. Fifteen defects were under 4.5:1 and are fixed:
  the hero card's title over its scrim (1.05:1), the profile initial on the accent (2.95), the accent
  used as text on a row or a label (2.92–3.15), white labels on the accent (3.15), the download
  badges' glyphs on white (~1.0), the toggle chips' glyphs and plate, the karaoke's unsung lines and
  second singer, and the Apple play pill on a white wash (1.0). The accent gets an `AccentInk` that
  is deepened in light until it clears 4.5:1 on every plate, and a `OnAccentLabel` that is black in
  light and white in dark; dark resolves to the values it had, and the six dark screenshots are
  byte-identical to before.
- 🎚️ **A seek bar you can see and catch.** 8/12 dp instead of 6/10, the played track at full white
  rather than 92 % of it, the rest of the track at 30 %, corners a half-circle of the bar's height.

## 8.0.0

- ☀️ **A light appearance, dark still the default.** Settings → Display → Appearance: Dark (as it
  always was), Light, or follow the phone. In light the page is near-white, a card is white, the
  ink is near-black, separators are black hairlines and the glass is a white plate — the same
  material, lit the other way. Dark resolves to exactly the values it had, so nothing about the
  look you know changes unless you ask for light. The lyrics and queue panels' ink follows it too.
- 📳 **Real haptics, everywhere a finger lands.** One vocabulary of seventeen events — selection
  ticks on the tab bar and its pill, a press and release on every card and button, a longer buzz on
  a long press, an on/off click for switches and chips, detents when a sheet snaps, a tick per
  percent while scrubbing, a threshold click on a swipe, a thud when a dragged row lands, success
  and error for likes and downloads, and the transport's own light and medium impacts — each with
  the best the phone can do: a composed multi-step effect on Android 11+, a predefined effect on 10,
  a view constant below that. Off / Light / Full in Settings → Display in both looks, silent when
  the system's haptic feedback is off, and nothing fires twice for one gesture.
- 🔍 **Buttons and rows are visible on the AMOLED setting again.** The full-black setting had made
  every raised surface pure black too, so a card, a row or a chip had no plate on the black page.
  The page stays pure black; a surface is the darkest grey that still reads as one.
- 🖋️ **Black on the accent, not white.** The filled button drew white on the accent — 1.92:1 on the
  green accent, under the 4.5:1 body text needs. It draws the accent's own ink now (6.16–10.94:1 on
  every accent), as the explicit badge and the play pill already did.
- 🧪 **A layout check suite that renders the screens.** Twenty-four tests draw the player in all
  three styles at three window shapes, plus Home, Search, Library, Settings, the queue, the lyrics
  panel, a playlist page and an artist page at two sizes, and fail on a control that collapses to
  zero height, lands off the window or goes missing. 7.0.0's broken player fails five of them.
- 📚 Three studies in the repo: this one's predecessors — `docs/research/ui-next-2026-12.md` (28
  ranked items across the surfaces we had never compared) and
  `docs/research/visual-system-2026-12.md` (24 places where the look stops looking like one app).

## 7.1.0

- 🪟 **A Liquid Glass player.** Settings → Display → Player style now has a third choice: the sleeve
  as the whole page, its foot faded, and the words and every control on one plate of the app's
  glass floating over it. The plate is a real glass — the sleeve is recorded for it, so the artwork
  bends, blurs and catches the light through the sheet as the bars do on the pages — with its rim
  and shadow keeping it a thing on the picture rather than a hole in it. In the Classic look, which
  has no glass material, the choice draws the sleeve-as-page player it is built on.
- 🫧 **Bouncier motion.** Presses spring back with a little wobble instead of settling dead, a tap
  on a tab makes the selection pill overshoot and come back, and a sheet's release bounces once.
  Same springs, same durations, a touch less damping — "Remove animations" still holds everything
  still.
- ☁️ **More of the look on the material.** The lyrics panel's karaoke, romanise and translate
  chips and the queue's shuffle and repeat discs were flat translucent circles; they are the app's
  glass now, the same plate as the tab bar, with the lit state as before — one component for all of
  them instead of a copy per screen. The "Edit word timing" pill in the karaoke editor is the
  material too, and every sheet already was.
- 🎧 **Lossless leads, always.** When the app's own lossless source is installed it is asked first
  for every song, ahead of any other source, and the others only answer where it cannot — unless
  you have ordered the sources yourself in Settings → Playback → Sources, which still wins.

## 7.0.1

- 🩹 **The player's layout, back where it was.** 7.0.0 shipped with a broken player: the whole
  controls column collapsed to the bottom edge and the cover shrank to the header's thumbnail, in
  both player styles. The two hairline ticks added at the ends of the seek bar were drawn by a
  canvas that filled all the space offered to it instead of the bar's own height, so the bar took
  the player's remaining height and pushed everything else out. They now take the bar's size and
  nothing more. Found by rendering the player off-device at 411 × 891 and 891 × 411 and reading the
  layout tree, not by eye.
- 🌑 **The AMOLED setting is a full black now, not just a black background.** Cards, rows, chips,
  sheets and the glass body all go to the page's own black, so the whole Immersive look is black
  with hairlines and glass edges — every pixel an OLED panel can switch off. Settings → Display →
  AMOLED Theme, in both looks; the detail line says what it does now.

## 7.0.0

The release where the app stopped spending frames it did not need, and picked up the behaviours it was missing next to Apple Music. Nothing was restyled: every screen you know is the screen you know, drawn once instead of three times.

**Butter**

- 🧈 **Home scrolls without the stutter.** Three things were drawing the whole page every frame: the recording the glass samples, a second recording for Haze that nothing on Android 12 and later reads, and the wash behind the feed, which was then drawn again under a page that already draws it. A scroll now costs one page render instead of three, with the same pixels.
- 🪟 **The glass keeps up with the scroll.** Each plate — floating header, facets bar, tab bar, shortcut tiles, every card — re-ran its colour matrix, blur and AGSL lens on every frame. Glass over the fixed wash behind the feed now keeps its recorded layer until it has moved about 6 dp (half a card's blur, the window the blur already averages over); the bars' glass follows the page at the page's own rate instead of the 5 Hz ticker, so the blur no longer jumps every 200 ms under a 120 Hz scroll.
- 🎞️ **Things that painted by recomposing now just paint:** the welcome glow (60 fps of whole-screen recomposition for a light that only needed a redraw), the TV shimmer and seek bar, the playing bars (which now sit in their own layer instead of re-recording the page 120 times a second), and the player's mesh, which allocates nothing per frame during the eight-second drift after a song change.
- 🖼️ **Covers stop rebuilding their request**, and the app stops reading the root composition for a song change: the playing song is followed as a flow, so skipping no longer recomposes the whole app.
- 📜 **Screens follow one value instead of the whole screen:** lyrics (a line change redrew every visible line), the inbox (marking one read re-sorted and re-grouped all of them), downloads, search, artist, album/playlist, library, local files and podcast pages; the player's tint and the sheets' accent are read where they are painted, not at the top; and the lists that had no keys have them.
- ⚡ **Far fewer wakes with nothing playing.** SponsorBlock's 3 s check runs only while an episode plays; a download queue waiting for Wi-Fi wakes on the network change instead of every 5 s per song (36,000 checks an hour for 50 songs became none); mDNS device search stops while the app is off screen; a paused cast device is polled every 30 s; the playlist prefetch waits for the app to be in front; the media notification is only rebuilt when what it shows changed; the Android 16 lyric live-update wakes at the next line rather than once a second; and the extensions' playback watch sleeps when no extension is listening.
- 🧠 **The data path stopped touching the main thread:** the credits cache, the sleeve-lookup cache and the artwork palette no longer parse JSON or read the disk there, the library index no longer rewrites itself when a re-read changed nothing, downloads no longer re-parse the index per song, per-row lookups stopped allocating, and the artist and Canvas caches are bounded.
- 🏗️ **The baseline profile is honest now.** It carried 53 wildcard rules for classes R8 renames, and none of them ever reached the APK; it lists what R8 keeps, at method level, and says how that was measured.

**Apple Music parity**

- 📻 **Radio is a tab.** A page of your stations, popular stations, stations from the artists in your history and a "Start radio" action, built from the radio module the app already had. The bar now carries Home, Library and Radio in the pill with Search in its circle; when the labels do not fit (a 320 dp phone at a large text size) it keeps the glyphs, each still named for TalkBack, rather than shrinking the type or cutting a word.
- 🎨 **The artwork wash reaches artist pages**, as Apple did in iOS 27: the photo dissolves into a wash of its own colours under the name and the buttons, and the page is back to its background before the first shelf. Album and playlist pages are unchanged to the pixel.
- 🎚️ **Hold previous or next to rewind and fast-forward.** After 400 ms the song winds at ten times, with a haptic tick a second, and lands where you let go; a tap is still a tap.
- ⏱️ **The scrubber gained its details:** tabular figures so the clocks stop jittering, both clocks following the thumb while you drag, a hairline tick at either end of the track, and the sleeve now casts a shadow and presses in like a card.
- 🔈 **The output button shows the output** — headphones, speaker, Bluetooth, cast — and reads muted when the volume is at zero.
- 🎤 **One Translate & Pronounce sheet**, with show translation, show romanisation and hide-the-original beside the target language, writing the same settings the old switches wrote.
- 🧭 **The queue names its source and links back to it**, and its now-playing row is a real row: tap plays it from there, long press opens the menu.
- 🔍 **Search remembers the words you typed**, not only the things you opened, and a search that finds nothing says why and offers one action.
- 🔤 **Apple's type ramp**, exactly, in one table: large title 34/41, subhead 15/20, and Apple's own tracking per size. Page titles grow two points; nothing else in size.
- ♿ **Large text to 200 %:** the action buttons, the search field, the home shortcut tiles and the album page's play pill grow instead of clipping.
- 🧱 **Solid surfaces**, the app's answer to Reduce Transparency: a Display switch that turns every glass surface into the app's own opaque raised material, with a contrast floor, applied live in the Immersive look.
- 🗂️ **Sheets float**: inset 8 dp from the edges with all four corners rounded, as iOS 26 draws them, and the navigation bar's inset is consumed once so nothing is double-padded.
- 🗣️ TalkBack names lyric lines and queue rows properly instead of reading them as unnamed buttons.

## 6.0.2

- 🏷️ **The player always says where the sound comes from.** The source line under the title used to vanish for Spotify while the page had not yet reported its stream — the first seconds of a song, an ad, a slow start — so the one place that answers "is this Spotify or the extension?" went blank right when you looked. It says **Spotify** from the first frame now, and adds the codec and bitrate as soon as the page answers ("Spotify · AAC · 160 kbit/s").
- 🟢 **Lossless shows at a glance.** When what plays is FLAC — an extension's Hi-Res or CD stream, an extension that announced one, a FLAC download — the line is drawn in the app's accent in both looks instead of the muted grey; lossy sources and Spotify stay quiet. Read from the audio actually playing (the player's own format, else the source's announced quality), not from a setting, so it cannot claim lossless for a song that is not.
- 🌐 The line still opens the quality sheet on a tap and Stats for nerds on a long press, and follows "Show the source in the player" in Settings → Display.

## 6.0.1

- ⚡ **A sleeve is found in one wave of requests, not five in a row.** The artwork lookup asked Apple, then Spotify for the ISRC, then Deezer by ISRC, then Deezer by name, then the Cover Art Archive — each one waiting for the one before it, so on a slow connection the player's sleeve could sit there for ten seconds behind five round trips. The catalogues are asked together now and read in preference order (an answer that already arrived costs nothing to await), the ISRC has 2.5 s before the lookups that need it carry on without it, a whole lookup gives up after 6 s and leaves the cover the app already drew, and at most three lookups run at once so a screenful of sleeves cannot starve the screen's own requests. Same cover chosen, same size ru…8640 tokens truncated…d heart is right after a restart and after a like made in the official app; the audio source line no longer pushes the title up; shuffle and repeat always in reach in the Immersive player, with a landscape layout; clickable links in descriptions; song count next to a playlist's duration; artist releases in full date order; Spotify local files in playlists; and the bugs reported on Discord.
- 🌍 Translations of everything new.

## 2.1.0

The first stable release since 2.0.1, with everything from the 2.0.2 betas (their notes are below) and more.

- ✨ **New Immersive look** (optional, Apple-Music-like): Liquid Glass bars that fold away when you scroll, animated player and lyrics, glass sheets, and its own pages for albums, folders, local playlists, extensions and podcast episodes. Switch in Settings, Display; Classic stays the default. Each look keeps its own **accent colour** and shows only its own settings.
- 🧩 **Extensions**: audio and download sources are extensions now, ordered as you like with Spotify among them, found on GitHub, GitLab and Codeberg. Safer: public hosts only, new permissions need your OK, a crash no longer takes the app down.
- 📱 **Spotify Connect with extension sources**: when an extension plays a Spotify song, the phone stays a Connect device. The official Spotify apps and your other devices see it and control it, and the song counts on Spotify through a real muted play at low quality. Turn it off in Settings if you prefer to save data and battery.
- 📊 **Plays count on Spotify**, Recents included. **Listening stats** and **friend activity**.
- 👥 **Collaborative playlists**: leave one, or manage it as the owner.
- 🚫 **Fewer "Spotify refused to play this"** (402) and no songs skipping on their own; better ad blocking (more ad hosts, ads found by their metadata, reloads that stay silent).
- 🔀 **Shuffle in Immersive** goes through shuffle, smart shuffle and off, as in Classic.
- 🔎 **A song played from search** goes on with related songs, no longer with your Liked Songs.
- 📻 **Radios**: the playing-from header and the song title open the right page and album.
- 👋 **New onboarding**: how Myspoti works, then what extensions are and where to find them (shown once after the update too).
- 👆 **Easier taps**: wider back and profile buttons, and the glass bars no longer let taps through to the page.
- 🎧 **Headphones and car**: 15 s skips for podcasts, Android Auto that keeps playing, background playback that keeps running.
- ⚡ **Faster and lighter**: pages and Liked Songs kept on the phone, cached lyrics and searches, a smaller image cache, smoother lists and animations, Remove animations honoured everywhere.
- 🌍 **More languages**: Chinese, Russian, Polish, Turkish, Indonesian, and Spanish for Argentina and Mexico.

## 2.0.2-beta.8

- 🎚️ **Source order** (Settings, Playback and Downloads): put your audio and download sources in the order you want; each song is asked from top to bottom. Spotify has its own place too, first if you like. Each source shows only what matters, details on a tap. Installing a second source no longer clashes with the first.
- 🔄 **Updates**: a Check now button in Settings, About, and the app looks more often (at most once an hour, again 10 min after a failed check).
- 💎 **Liquid Glass** on the top bar of every tab, with a rounded bottom; the blur follows tab changes live. Fixes going back from a playlist that stayed on the playlist.
- ↕️ **Immersive queue**: a dropped song goes straight to its place, without jumping back first.
- 🎙️ **Podcasts**: the headphone next and previous buttons skip 15 s forward and back (Settings, Playback).
- 📖 **Genius** song meanings in the Immersive look.
- 🔒 **Safer extensions**: network calls limited to public hosts, an update that asks for more needs your OK, Spotify writes granted one by one, an extension crash no longer takes the app down.
- 🌍 More texts translated.

## 2.0.2-beta.7

- 💎 **Real Liquid Glass** (Immersive): lens refraction, specular rim and a live blur of what scrolls behind, now also on phones with system window blurs off (Android 13+; live blur on Android 12). Softer springs and press feedback across the look.
- ⏭️ **Songs skipping on their own**: when Spotify drops several songs in a row, the app stops and tells you instead of chaining through your queue. Diagnostic reports now say why every song changed.
- ↕️ **Immersive queue**: dragged songs stay where you drop them, move between "Next in queue" and "Next from", and the list scrolls at the edges.
- 🖼️ **Sharp covers in Immersive** after opening the lyrics.
- 🎨 **Accent colour** now applies to the Immersive look; no more click sound in its full-screen player; lyrics follow the song after a skip.
- ⏮️ **Previous** goes back a song instead of restarting it when tapped right after a skip.
- 🔁 **Reopening the app** brings back the song from an extension or a download, its queue and position.
- ✖️ **Clear button** in search fields.

## 2.0.2-beta.6

- 🔔 **Update popup fixed**: it shows as soon as the app knows about the update, a stray tap no longer closes it, and after "Later" the update stays in Settings, About.
- 🗂️ **Settings in tabs** (classic look): Playback, Downloads, Appearance, Extensions, About. About shows your version and the update when there is one.
- 🧩 **Extensions**: Refresh really refreshes now (no stale cache, real errors, update check of installed extensions). Extensions are also found and installed from **GitLab** and **Codeberg** (topic `myspoti-extension`). Uninstall an extension right from the list (trash icon), which now also clears its sign-in and cache.
- 🚗 **Android Auto**: playback started from the car no longer stops after a few seconds, and the car's buttons keep working.
- 🔀 **Real crossfade** for songs played from extensions, downloads and device files (Settings, Playback). Spotify streams keep their fade out and in.
- 🖼️ **Sharp covers everywhere**: notification, lock screen, Android Auto, share card. Fixes a crash at playback start (#77).
- ✨ **Immersive look**: drag songs to reorder the queue, and the "playing from" source line is no longer cut off.

## 2.0.2-beta.5

- ✨ **New Immersive look** (optional, Apple-Music-like): glass tab bar and mini player that fold away when you scroll, animated player and lyrics, grouped Settings, glass sheets (Spotify Connect, queue, quality…). Offered at the first open after the update; switch any time in Settings, Display. Classic stays the default.
- 🎤 **Lyrics** (Immersive): the new line loses its blur the moment it becomes current.
- 🖼️ **Sharp covers** in the player: the large image instead of a stretched thumbnail.
- 🎧 **Background playback**: the player keeps running when you switch apps or turn the screen off.
- 🚫 **"Spotify refused to play this" (402)**: commands sent like the browser's, a Chromium network retry after a refusal, and no more ghost copy of this phone among your devices. Still refused? Please send a diagnostic report from this version: it now opens with a short summary of the cause.
- ⏭️ **No more songs skipping on their own** when Spotify limits audio licences: the app waits instead of asking again.
- 🧹 **Lighter diagnostic reports**: a third shorter, without the repeated lines.

## 2.0.2-beta.4

- 🧩 **Download sources are extensions now**: the app no longer carries any download source. Install a download-source extension (Settings, Extensions) and downloads work as before: checked, encrypted, kept in Myspoti. Without one, downloads say so.
- 🔌 **For extension authors**: the `download-source` hook, `playback` events (start, progress, pause, resume, seek, skip, end) and `spotify.raw.request` (docs/extensions/API.md).
- 📊 **Plays now count on Spotify**: once the device is registered, the play reports (melody) leave from the app itself.
- 👥 **Collaborative playlists, owner side**: remove someone as a collaborator or from the playlist, or stop the collab (with a warning). Invitation links stay valid until they expire.
- 💾 **No save button** on your own playlists.
- ➕ **Add a playlist or album to another playlist**, with the choice of what to do about duplicates.
- 🗂️ **Library filter chips**: playlists, artists, albums, songs.
- 🌍 **Chinese, Russian and Polish**.
- 📈 **Listening stats**: top artists and tracks (4 weeks, 6 months, year), minutes per week counted on the phone, a "your #N artist" badge, and **friend activity**.
- 🎬 **Music videos**: a switch to turn them off, and **picture-in-picture** for clips.
- 🎧 **Songs played by an audio-source extension**: the player shows which extension plays and the quality it announces, the song shows at once with its large cover, lyrics, Canvas and like button, and the queue works as with Spotify (Play next, Add to queue, the song's radio after the last song). A song no extension has plays on Spotify instead of being skipped, and the next one goes back to the extension.
- ⚡ **Faster starts with extensions**: the next song is prepared during the current one, and a source that is slow or down is left sooner.
- 🩺 **Extensions say whether their source answers**: one that does not is shown inactive and skipped until it answers again. The extensions screens are simpler.
- 📴 **Likes and additions made offline** are sent when the network is back.

## 2.0.2-beta.3

- 👋 **Leave a collaborative playlist** you joined, from the playlist's menu, like on the web player.
- ⬇️ **Downloaded playlists play from your phone**: picking a song in a fully downloaded list plays its file, online too, instead of streaming it again.
- 🩺 **"Spotify refused to play this"**: the diagnostic report now says much more about why Spotify refuses. If it happens to you, please send a report from this version.

## 2.0.2-beta.2

- 🎵 **Playback works again**: beta.1 could leave Spotify's player without a device ("Device not found"), so nothing played. The page now starts exactly like in 2.0.1: the play reports leave from the page again, and the check for protected audio runs only after a play fails.
- Everything else from beta.1 stays (Recents, refused plays, ads, Connect, repeat, sign-in, downloads, Android Auto, playlists, font).

## 2.0.2-beta.1

- 📊 **Your plays count on Spotify**: the report of what you really listened to now leaves from the app like the playback itself, so normal plays should reach your Recents and your Wrapped. Recents also no longer hides a play whose playlist or album row was not announced.
- 🎵 **"Spotify refused to play this"**: a play Spotify acknowledges but never starts now goes on to the fallbacks instead of staying at 0:00.
- 📺 **Ads**: a song left paused right after an ad break starts by itself.
- 💻 **Spotify Connect**: while another device plays, Myspoti no longer seeks or skips on it, so the computer stops jumping tracks.
- 🔁 **Repeat** keeps your choice after a new play or a reload.
- 🔒 **No sound at all?** If your WebView cannot play protected audio, the app now says so and tells you to update Android System WebView and Chrome.
- 🔑 **Sign-in**: a slow phone is no longer sent back to the login page in a loop.
- ⬇️ **Downloads**: slowed, remastered and featured versions are found.
- 🚗 **Android Auto** no longer freezes on big libraries (300 items per folder).
- ❤️ **The + button** of other songs is no longer checked because an own playlist plays.
- 🖼️ **Playlists without a cover** show the mosaic of their albums; big playlists show their controls sooner.
- 🔤 **New font, Manrope**: Cyrillic and Greek text now uses the app's font.

## 2.0.1

- 🎵 **"Spotify refused to play this"**: on the accounts where Spotify refused every play (free accounts on some phones and in some countries), a refused command is now sent again the way other web-player apps send it, and playback keeps going that way when it works. If it still refuses, please send a new diagnostic report: it now says which way was tried.

## 2.0.0

Myspoti 2.0 is a new app, rebuilt from the ground up: Spotify with no ads and with lossless downloads, on a free account.

- 🚫 **No ads, on a free account**: the ad breaks of Spotify's own player are switched off at the source. Pick any song, skip as much as you want.
- ⬇️ **Lossless downloads**: songs, albums, playlists and Liked Songs in FLAC (CD or 24-bit hi-res) or small AAC — the very recording, found by its ISRC on Tidal or Qobuz, encrypted on your phone. Downloaded playlists stay in step.
- 🚀 **A new engine**: faster screens, quicker skips, and playback that recovers by itself.
- 🎤 **Word-by-word lyrics** from several sources, with translation and **song meanings from Genius**.
- 🎬 **Official music videos**, in sync, in full screen, silent or with the clip's own sound.
- 👥 **Playlists**: create and edit them, **add songs** from a search, **collaborative playlists** with invites and who added what.
- 🔀 **Smart Shuffle**, a draggable queue, crossfade, sleep timer.
- 🎙️ **Podcasts and audiobooks**, with their own player and downloads.
- 📷 **Spotify Codes** to share, profiles, Recents, Browse, New releases, Your recap, Jam, Android Auto.
- 🌍 **7 languages**, in-app updates, and a diagnostic report to send in one tap.

This release installs as **Myspoti**, next to Myspoti Beta if you have it.

## Since 2.0.0-beta.9

- **Word-by-word lyrics from more sources** (Apple Music timing through LyricsPlus, lrc.red, Kugou), lined up with Spotify's own, words lit whole as they are sung; a setting picks word by word or line by line.
- **Song meanings from Genius**: the light bulb opens the story of the song; underlined lines open their explanation with a long press, best-liked first, translated into your language as they arrive.
- **Music videos with their own sound**: "Sound: clip" plays the clip's audio while the song keeps playing silently on Spotify (it still counts). Clips in 1080p on Wi-Fi, fewer freezes, the full-screen button in the clip's corner, the right cover after the clip, and label uploads found when Spotify itself has the video.
- **Add songs to a playlist** from a Spotify search right under its cover, with suggestions.
- **Collaborative playlists**: invite with a link, members' faces in the header, who added each song, and collaborators can add and remove songs.
- **Share as a Spotify Code**, with the link under it.
- **Queue**: a line shows where a dragged song will land, and a song moved into or out of the queue no longer gets stuck.
- **Smart Shuffle**: suggested songs are marked and can be kept with +, and they light up when they play.
- **Shared links open the page** (playlist, album, artist, show) instead of starting it.
- **Fixed**: a crash when typing or deleting in a playlist's search while music plays, a skip when a clip went full screen, the status bar over the login page, the + of a song played from your own playlist, and lyrics hard to read on some colours.
- **A crash or a freeze now shows in the next diagnostic report.**
- **A new welcome screen** and a smoother setup.
- **Smoother player, lighter on the battery**: the hidden player page was redrawn with every frame the app drew (and kept animating its own UI underneath), and the progress bar redrew the whole player 15 times a second. The page now stays out of the app's drawing and the bar redraws only itself, as often as it actually moves. Measured on the player screen: 0 late frames instead of 86 %, about a third less CPU — and a tap on a song or "next" is heard ~150 ms sooner.
- **The player recovers from a page that fails to load**: when Spotify answered an error to a reload (seen: 504), the app stayed on it, refusing every command until restarted. The page is now loaded again, sooner first, then every minute.
- **"Next" that does nothing**: when the player page answered "ok" to a skip but stayed on the song (the sound dipped, then nothing), the song after it is now asked for by name.
- **Spotify refusing playback (402)**: after a refusal, the app now also tries taking playback to this phone first, then the list on shuffle, before telling you; the diagnostic report now says which kind of account plays and whether a refused command targeted this phone or another device.
- **Smart shuffle from the player keeps the song playing**: on a long playlist the song was often not found and a random one started; the playing song now always stays first.
- **Fast taps on "next" in the player land where they should, and the screen follows**: each tap showed the same second song (held for seconds while the page went on to the fifth), and a first skip Spotify applied late could push the player one song past the target. The screen now shows the song the taps add up to, and where the skips landed is checked and corrected.
- **A song picked just before an ad plays after the ad** instead of the old queue going on (reported with a song picked in another playlist).
- **Profile playlists without a cover of their own show their mosaic** instead of a grey square.
- **"Restart the player" in Settings says it did.**
- **Shuffle no longer flips back**: a state sent by the page before it took the tap could turn the button off again, and the list and the player then disagreed.

## 2.0.0-beta.9

- **Fast skips during an ad or a reload**: the song your taps point to plays once the ad or the reload is over, and the screen shows that same song (the sound and the screen no longer drift apart); "previous" during an ad no longer restarts the ad.
- **Ad breaks are stopped at the source**: the player page's own ad managers (audio and in-stream) are switched off from the app, and again each time an ad shows up, instead of patching the web player's own files (the way SpotX does it, done here at runtime so an update of the page cannot break it). The device also no longer tells Spotify it cannot read mp3 (`file_urls_mp3`) — the registration some free accounts were refused for (`402 COMMAND_FAILED`).
- **No more silence until a restart**: an ad mute whose unmute was lost (the page never reports the end of a break) is lifted after 75 s, the mute is only trusted once it reached the media elements, and a podcast stalling is caught like a song.
- **The login page can no longer spin for ever**: the app does not wait on the address alone any more; no signed-in token 25 s after the player page came back, and the login page is shown again so it can be tried.
- **The page rebuilds itself after a renderer crash** (the reported "the app crashed", "no sound until the player is restarted") instead of leaving a dead page behind.
- **One client identity across launches**: the client token's device id is kept, so Spotify no longer sees a new client at every start.
- **Your phone tells Spotify its own name**: the device registration now carries the phone's name (the one Android knows), so the other devices' list shows it instead of a generic one, and the registration is again exactly what the real web player sends (no ad-format difference left to single it out).
- **Every install looks like its own browser**: the browser version and the system it claims are drawn once per install instead of being the same string on every phone. A single rule could have covered every Myspoti at once; it now covers one client, like a real browser would.
- **A login that goes nowhere leaves a trail**: each sign-in step reaches the log (`login step #n POST /login/v3/…`) with the status of anything Spotify refuses, instead of ending on a spinner with nothing to look at.
- **A report you can send us**: Settings → **Export a diagnostic report** writes the app's recent log (the player page, the relay, the ads, the refusals) and the device details to a file and opens the share sheet — the log needed `adb` until now, so a report of a refusal or a login that fails was impossible to hand over.
- **Covers and profile pictures that never loaded are fixed**: the profile endpoints hand out `spotify:image:…` identifiers rather than a picture's address, and the image loader was given that identifier as it was. Public playlists of a user and their profile picture now show their covers.
- **Upcoming lyrics are readable on a dark card**: they were drawn in black at 55 % of opacity, so invisible on the AMOLED card; they now follow the card's own background.
- **During an ad the screen says so** instead of leaving the previous song stuck on "buffering", and the player header keeps the playlist's own name when Spotify's label comes back empty; the artist page has its own options menu again and the separator reported missing from the profile header is back.
- **No more light band under the app**: the navigation bar was left to the system (a white strip with dark icons under an always-dark UI) — it now blends in.
- **Crossfade, for real this time**: the player had a stub that always answered "no crossfade" and the setting had been removed, so the slider testers were looking for did nothing. Settings → Playback now offers Off / 3 / 6 / 9 / 12 s: the current song fades out over its last seconds and the next one fades in — one player, one stream, so the two never overlap, and the label says so. Two independent fail-safes put the volume back, and no exit path can leave the sound down.
- **Scrolling the player no longer opens the lyrics**: any upward drag used to count as the swipe shortcut; it now takes a deliberate flick, judged on release.
- **A Connect switch no longer restarts the song**: when another device had taken playback and Myspoti takes it back, the position is remembered and restored if the page rolled back to the start.
- **The notification keeps up in the background**: the refresh loop waited for a device that had taken playback, which only a pull-back sets — so an app started in the background never refreshed it. It now runs whenever the service is up.
- **Local Files lists what other players list**: the query only took what Android's index calls music of 30 s or more, so a phone full of recordings or downloads showed "your audio files will appear here" while another player listed them (reported: 29 tracks). Everything over 20 s now counts, minus Ringtones/Notifications/Alarms/Android — 59 files listed on the test phone where 77 exist.
- **Remove a song from a playlist, and add it to another**: a playlist you can edit now offers « Remove from this playlist » in the song's own menu (with Undo), and « Add to another playlist » opens a picker of your playlists with a search field.
- **Stop all downloads**: one action cancels everything running or waiting **without deleting a single file** (« Remove all downloads » is still the separate, destructive one).
- **Updates on your terms**: a setting turns the automatic check off (it stays on by default) and « Check for updates now » is right there.
- **The mini player names your headphones**: Bluetooth icon and device name (or « Headphones » for wired) when the sound does not come from the phone.
- **Android Auto works from a cold start**: the car's tree is there at once and a browse or a play waits for the player instead of failing while it loads.
- **The player keeps its colour on AMOLED**: the tint from the cover's colour used to disappear in AMOLED mode; it is now there in both, as asked.
- **A song Spotify marks unavailable is still tried**, and if it really cannot play the app says « Not available in your region » instead of leaving a tap that does nothing.

- **Podcasts download without SpotiFLAC and play like in the stock app**: an episode now downloads with a free account — the file is the **publisher's own plain MP3** (`passthroughUrl`, resolved right before each attempt), fetched in chunks with resume, checked (type, header, size), encrypted and kept in the offline store under `episode:<id>`. Spotify exclusives (`passthrough = NONE`, Widevine-encrypted) are **refused with a clear message**, DRM is never attempted. A queue of its own, one worker, resumed at start-up.
- **Show and episode pages**: a header with the cover and its gradient, publisher/authors/narrators, rating, **Follow**, Episodes/Chapters and About tabs, newest/oldest sort, episode rows with "11 min left" and a "played" mark; the episode page has its actions (✓, download, share, ⋮, Play) and **"Mark as played / unplayed"**, written to the account's collection (so it follows you). An audiobook page is no longer empty: chapters plus authors and narrators.
- **A podcast player of its own**: −15 s / +15 s, speed 1 → 3×, a clock that toggles elapsed/remaining, sleep timer, no shuffle or repeat. Two causes of episodes stopping in the background are fixed: the autoplay guard paused episodes, and a resume the page ignored was never asked again.
- **The stock app's gestures**: tapping the active tab again scrolls **Home** and **Your Library** (list and grid) back to the top without reloading, tapping **Search** again focuses the field; tapping the **cover** in the player switches to an **immersive full screen** (controls folded into a strip), undone by another tap — the quick swipe to the lyrics still works.
- **Recents, as in the official app**: the entry leaves Your Library for the profile panel, under "Your recap". The page has a "Recents" header with back, **Music / Podcasts** pills, dated sections (Today, Yesterday, then the date) and rows **grouped by container** — "4 tracks played • EP • …", "9 tracks played • Playlist", "12 tracks added • Playlist" for Liked Songs (heart badge), an artist with their round picture, a Blend — 56 dp covers, a round chevron to **unfold** the container's tracks, a tap on the row to open it. The counts come from the page itself (groups, content type, "added" vs "played"), not a guess, and match the stock app's on the same account.

- **A bottom bar that looks like Spotify's**: the icons were declared bigger but a Material component clipped them to 24 dp, the tabs sat in the middle of the bar instead of spreading evenly, and the selected label could turn grey under a white icon. The bar now uses three equal tabs across the full width, 28 dp icons, 11 sp medium labels, Spotify's idle grey, and the selected tint on both icon and label — on top of the system gesture bar.
- **Signing in no longer lies**: Spotify's e-mail step sends the page back to open.spotify.com, and the app took that address for a session — so leaving it to read the mail ended on an anonymous player with nothing playable. The sign-in page now stays in front until a real token exists, the short grace only counts while the app is on screen, coming back re-reads the token, and an anonymous token sends you to the sign-in page instead of pretending.
- **The app presents itself like a real browser, consistently**: the user agent now carries the reduced version every desktop Chrome sends (no build number in it), the brand list follows the version the way Chromium builds it, and what is remembered per install is how far behind the WebView it sits — so the claim follows WebView updates instead of drifting.

- **Dragging a song to the edge of the queue scrolls the list**: the reorder used to work only among the visible rows; a drag near the top or bottom now scrolls the sheet (speed growing toward the edge) and the song can be moved across the whole queue.
- The log line `login=` (it only meant "the page is on a login URL") is now `session=signed-in|anonymous|login-page`, read from the token; a relayed request now carries the page's cookies and the browser's own transport headers.
- **Fewer needless reloads**: a page that misses one answer (a long render, a busy main thread) is no longer taken for a dead one — the reload waits for two silent ticks in a row, so a short hiccup does not cost a full page reload.
- **An episode stuck at its end goes on to the next one** instead of starting again from 0:00 (the stall recovery only knew songs).
- **Spotify's colours everywhere, and smoother motion**: switches, sliders, radio buttons, dialogs and spinners took the phone's wallpaper colours (or Material purple); they now use Spotify's green and greys. Covers fade in instead of popping, play/pause morphs instead of swapping, the mini player's colour cross-fades from one song to the next, the podcast player takes the cover's colour, unfolded Recents rows slide in, and the bottom bar's fade is dense enough that covers no longer show through the tab labels. The episode page's Play button now turns into Pause while it plays.

## 2.0.0-beta.8

- **SpotiFLAC**: when it is not verified (or the verification lapsed), Downloads and any download open the verification first, then the songs download; its page is full screen (Retry and Skip were hidden under the mini player); sessions follow SpotiFLAC Mobile's rules (renewed once, in their last hour, and a download refused because another one just renewed it is sent again), so many downloads at once no longer end the verification; you are told when it must be done again.
- **Automatic downloads wait for Wi-Fi**: downloaded lists keep in step only on Wi-Fi; a download you start on mobile data goes ahead with a warning.

## 2.0.0-beta.7

- **Music that keeps playing**: a frozen player page is caught and reloaded in seconds, and the song goes on where it was; no more silent songs after a skip, "previous" or an ad; play right after launch works.
- **Skips about three times faster** (~0.8 s from tap to sound instead of ~2.5 s), and much less work in the background: far fewer calls to the player page and to Spotify.
- **Ads**: an ad that gets through is silent, and ad breaks are shorter.
- **Myspoti plays on this phone again** when the Spotify app (or another device) took playback without being picked here; free accounts refused by Spotify in some countries get a fallback and a message.
- **Canvas**: the player opens straight on it, with a smooth fade when it is still loading; tap it to watch it alone. No more flashing buttons.
- **Faster artist pages and playlists**; your **liked songs by an artist** come first and open their own page; hearts are right on long lists.
- **Smart shuffle** keeps the song going, adds songs to every playlist and has its own icon.
- **New**: followers and following on profiles, episodes in playlists, unavailable songs greyed out, fast scrollbar, share as image (Instagram story), swipe up for the lyrics, foldable-friendly player.
- **Settings**: autoplay, accent colour, screen rotation.
- **New languages**: German, Spanish, Portuguese and Greek.
- **GrapheneOS**: the player loads with "secure app spawning" on.
- **GitHub Sponsors**: support Myspoti on GitHub Sponsors too, next to Ko-fi.

## 2.0.0-beta.6

- **Fewer ads abroad**: ads from other countries' ad servers are blocked, sponsored playlists and promotion shelves are hidden; ads are recognised even when they look like songs; an ad that still gets through is muted and skipped.
- **Steadier player**: play, pause and skips go one at a time (fast taps no longer jam it), and a song that did not start is asked again.
- **No more "pop" between songs**: a very short fade on every skip.
- **Smart shuffle from the player**: tap shuffle twice on a playlist or Liked Songs.
- **Remote control**: with another device playing, the notification and the slider keep up.
- **Sleep timer "end of track"** works with episodes, local files and repeat one; artist pages load the whole discography.
- **Artist discography** (Releases) shows albums and singles again.
- **Long names fit**: long playlist names and artist mixes no longer push the layout; big titles shrink to fit, cards in a row keep the same height.
- **A pause stays a pause**, even right at the end of a song.
- **Downloads are safe**: a damaged download list no longer deletes your downloaded songs.
- **Changes Spotify refuses are undone on screen** (likes, playlist visibility), with a message.
- **Search** keeps your query when you come back, and says when it is loading, empty or failed (with Try again). Artist and profile pages can be reloaded too.
- **Jam**: join with a copied link; sharing an episode works.
- **Logout** stops everything (local songs, video, notification); the data saver applies from launch.
- Player buttons are named for TalkBack.

## 2.0.0-beta.5

- **Encrypted downloads**: downloaded songs only play in Myspoti, on your phone.
- **Offline queue**: the queue of downloaded songs shows what really plays next, and can be edited.
- **Downloaded songs are no longer reported to Spotify**: no more album starting over a downloaded song.
- **In-app updates**: download and install without leaving the app.
- **Jam QR scan** no longer crashes; a banner tells when downloads need the SpotiFLAC verification.
- **Your playlists, edited in the app**: name, description, cover (from your photos), public, private or collaborative, delete.
- **Profiles**: search people, open a profile (followers, public playlists), follow; a playlist's owner opens theirs.
- **More from Spotify**: "Don't play this artist", save episodes, search suggestions, "More like this" under albums, library sorted by recents or recently added, pin and move items into folders.
- **Sort in both directions** (tap the chosen sort again), remembered for each playlist.
- **Fixes**: AMOLED black everywhere, lists no longer end under the mini player, full-screen music videos show, the Spotify account page stays under the status bar, "Saved in" confirms each change, fast skips no longer jam the player, no white screen on phones in light mode.
- **Security and reliability fixes** (Android Auto, library pages, logout, links, video lookups).

## 1.1.1

- **Data saver** (profile menu): on mobile data Myspoti uses no data at all. Only downloaded songs and Local Files play, downloads wait for Wi-Fi, and the Spotify player comes back on its own on Wi-Fi.
- **Find in a list**: search inside Liked Songs, a playlist or Local Files (title, artist or album).
- **Your Library**: moving a playlist (hold, then drag) works, in the list and in the grid; the drag stopped as soon as it started.
- **Settings** open in full, so the list scrolls without moving the sheet.

## 1.1.0

- **Downloads**: download a song (from its menu), an album, a playlist or Liked Songs, and listen without a connection, from **Downloaded** in Your Library or from the album or playlist page.
  - The audio comes from YouTube Music, as YouTube serves it (no re-encoding). Each song is checked against the original recording; when none matches, the song is marked as not downloadable instead of saving the wrong one.
  - Files stay inside Myspoti. A downloaded album or playlist stays in step: songs added to it are downloaded, songs that left it (a renewed Blend, a removed song) are deleted, unless another downloaded list or your own download keeps them.
  - Once a list is downloaded, its button becomes a bin. In Downloaded, swipe a song from right to left to remove it, or remove everything from the profile menu.
- **Folders**: Your Library shows your Spotify folders and opens them level by level. The + at the top creates a playlist, a folder (a real Spotify folder) or a playlist on this device; a folder can be renamed.
- **Sort and reorder Your Library**: sort by custom order, alphabetical or creator; hold a playlist, then drag it to move it (kept on this phone). Liked Songs, Local Files and Downloaded stay on top.
- **Local files in playlists**: the + of a song in Local Files adds it to a playlist on this device, or to one of your Spotify playlists, under **Added on this device** (Spotify can't receive phone files, so they stay on the phone).
- **The + of a song**: the first tap saves it in Liked Songs; tapping the green check then opens **Saved in** to add it to your playlists. Saved in only lists the playlists you can change, and says so when Spotify refuses a change.
- **Player**: pull it down from the top to close it, like the back button.
- **Go to song radio** in every song's menu (player, search, playlists…).
- **Music videos**: a title with an apostrophe ("J'SAVAIS") no longer gets the clip of another song; instrumental uploads are skipped.
- **Home** in the bottom bar always opens Home.
- **Search**: playlists in the results, and filters for songs, artists, albums and playlists.
- **Podcasts and audiobooks are hidden for now**; they will come back in a later version.
- **Artist pages**: the whole discography, not only the releases Spotify highlights.
- **Language**: French on a French phone, English on any other, with no more mixed languages. **App language** in the profile menu picks another one (Spotify's labels are translated, Myspoti's own texts stay in English).
- **Steadier and lighter player**: the hidden Spotify player stays on a tested version kept on the phone, so a Spotify website update can no longer break the app overnight, and it no longer loads covers, Canvas loops and fonts nobody sees (about half the memory and a quarter of the requests at startup).
- **Restart the player** in the profile menu, for when the music stops responding.
- **Battery saver**: Myspoti's own saver is independent of Android's (which already lowers the screen rate) and only follows its switch. The AMOLED theme is its own choice too, and returning to the app no longer looks up a music video for nothing.
- **Crossfade**: no background work when it is off, and the setting is kept when the player reloads.
- **About** in the profile menu: the version, the [Discord server](https://discord.gg/jXKnGVFnGS) and the source code.
- **Support Myspoti**: Myspoti is free and has no ads; you can now support it on Ko-fi from the profile menu or About. A short reminder appears a day after installing this version, then every 2 weeks; "No thanks" closes it, and nothing is locked behind a donation.
- New versions are checked every 3 hours instead of once a day.
- Your Library still opens Local Files and Downloaded without a connection, and the notification shows the cover of local and downloaded songs.

## 1.0.4

- **Local Files**: a folder in Your Library, right under Liked Songs, with the music stored on your phone. It plays in the app like the rest (player, mini player, notification, lock screen, headset buttons).
- **Spotify Connect**: the notification now follows track changes on the other device; it could stay on the previous song.
- Fewer updates from the player while it plays on another device (less CPU and battery).
- No like button on local files.
- One more Spotify ad server blocked.
- The update window shows what's new.

## 1.0.3

- **Spotify Connect**: music no longer jumps back to the phone or stops by itself.
  - Playing from Liked Songs goes to the device that is actually playing.
  - Swiping the app away no longer pauses a Connect device.
  - A Connect session closed by the system no longer pulls playback back to the phone.
- **Crossfade** (Settings, 0–12 s): the end of a track fades out and the next one fades in.
- **Background playback**: Myspoti asks once to lift battery optimization, so music and Connect keep going with the screen off. Also in Settings.
- **Android Auto** works again: Liked Songs, playlists, albums, artists, search and voice play.
- **Android 10 and 11** are supported.
- The update window matches the app's style.

## 1.0.2

- New welcome screen before signing in, and a new crash screen.
- Every screen follows the phone's language (official labels in 73 languages, English and French for Myspoti's own texts).
- New icons, new notification icon, older screens removed.

## 1.0.1

- **Spotify Connect**: the notification keeps following the other device with the screen off.
- Reopening the app no longer moves playback back to the phone.

## 1.0.0

- First release: Spotify with a free account and no ads, native interface, synced lyrics, official music videos, Spotify Connect.
