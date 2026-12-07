# Sonnet 7.1.0

A glass player, bouncier motion, and lossless leading every song.

**The Liquid Glass player.** Settings → Display → Player style has a third choice: the sleeve as the
whole page with its foot faded, and the words and every control on one plate of the app's glass over
it. The plate is a real glass — the sleeve is recorded for it, so the artwork blurs and bends
through the sheet the way the bars blur the pages — with its rim and shadow so it reads as a thing
on the picture, not a hole in it.

**Bouncier motion.** Presses spring back with a small wobble, the tab pill overshoots and settles,
a sheet's release bounces once. Same durations; "Remove animations" still holds everything still.

**Lossless leads, always.** With the app's own lossless source installed it is asked first for every
song, ahead of every other source, and the others only answer where it cannot — unless you have set
the source order yourself, which still wins.

Everything in 7.0.1 is here too: the player layout fix and the full AMOLED black.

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

- `V5-Sonnet-7.1.0-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `V5-Sonnet-7.1.0-ARMv7.apk` — older or entry-level 32-bit phones.
- `V5-Sonnet-7.1.0-universal.apk` — both ABIs in one, larger.
- `V5-Sonnet-7.1.0-TV.apk` — Android TV and Google TV.

Updates in place over 7.0.1: same id `app.myspoti.stable`, same signing key.
