# Sonnet 7.1.1

Fixes the two things 7.1.0 got wrong on the way to the new look, and adds the harness that renders
the screens on a build machine.

**Buttons and rows are visible with AMOLED on.** The full-black setting made every raised surface
pure black too, so a card, a row or a chip had no plate on the black page — only its text. The page
is still pure black; a surface is the darkest grey that still reads as one.

**The new glass chips read as buttons.** A whisper of white under the glass, so the off state is a
button on a black page and on a bright cover alike.

**A layout check suite.** Twenty-four tests draw the player in all three styles at three window
shapes, plus Home, Search, Library, Settings, the queue, the lyrics panel, a playlist page and an
artist page at two sizes, and fail on a control that collapses, lands off screen or goes missing.
7.0.0's broken player fails five of them, which is the point. The same harness saves pictures of
the screens — they ship in this thread.

Everything in 7.1.0 is here too: the Glass player, bouncy motion with its switch, the thicker seek
bar, lossless first, and the glass chips.

---

## Butter

Home no longer stutters. Three things were drawing the whole page every frame — the recording the
glass samples, a second recording for Haze that nothing on Android 12 and later reads, and the wash
behind the feed, which was then drawn under a page that already draws it. A scroll costs one page
render instead of three, with the same pixels on the glass.

Each plate (floating header, facets bar, tab bar, shortcut tiles, every card) used to re-run its
colour matrix, blur and lens on every frame. Glass over the fixed wash keeps its recorded layer until
it has moved about 6 dp — half a card's blur, the window the blur already averages over — and the
bars' glass now follows the page at the page's own rate instead of the 5 Hz ticker that made the blur
jump under a 120 Hz scroll.

The welcome glow, the TV shimmer and seek bar, the playing bars and the player's mesh paint instead of
recomposing (or allocate) per frame. Lyrics, the inbox, downloads, search, artist, album, library,
local files and podcast pages follow one value instead of the whole screen. The player's tint and the
sheets' accent are read where they are painted, so a song change no longer recomposes the whole
player.

## Battery

Five per-session timers now wait for the event that matters: SponsorBlock checks only while an
episode plays, a download queue waiting for Wi-Fi wakes on the network change (36,000 checks an hour
for 50 songs became none), mDNS search stops while the app is off screen, a paused cast device is
polled every 30 s, and the playlist prefetch waits for the app to be in front. The media notification
is only rebuilt when what it shows changed, the Android 16 lyric live-update wakes at the next line
instead of once a second, and the extensions' playback watch sleeps when nothing listens.

## Apple Music parity

Radio is a tab now, with your stations, popular stations and a station from any artist in your
history. The artwork wash reaches artist pages, as iOS 27 does. Hold previous or next to wind the
song. The scrubber has tabular clocks, a countdown while you drag and ticks at either end. The
output button shows what you are listening on. One Translate & Pronounce sheet replaces the scattered
lyric switches. The queue names its source and links back to it. Search remembers the words you typed.
Apple's own type ramp is in place, large text grows to 200 % without clipping, and a new **Solid
surfaces** display setting turns the glass into the app's own opaque material for anyone who needs
the contrast.

## Install

- `V5-Sonnet-7.1.1-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `V5-Sonnet-7.1.1-ARMv7.apk` — older or entry-level 32-bit phones.
- `V5-Sonnet-7.1.1-universal.apk` — both ABIs in one, larger.
- `V5-Sonnet-7.1.1-TV.apk` — Android TV and Google TV.

Updates in place over 7.1.0: same id `app.myspoti.stable`, same signing key.
