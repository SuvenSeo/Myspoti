# Sonnet 6.0.3

The one where the glass stops costing frames.

Home no longer stutters, and nothing on screen changes to get there. Three things were drawing the
whole page every frame: the recording the glass samples, a second recording for Haze that nothing on
Android 12 and later reads, and the wash behind the feed, which was then drawn again under a page
that already draws it. The dead copy and the double wash are gone — a scroll costs one page render
instead of three, with the same pixels.

Each glass plate — the floating header, the facets bar, the tab bar, the shortcut tiles and every
card — re-ran its colour matrix, blur and AGSL lens on every frame, because a scrolling list moves
every one of them. The glass over the fixed wash behind the feed now keeps its recorded layer until
it has moved about 6 dp, half a card's blur, the window the blur already averages over. The glass
over the bars follows the page at the page's own rate while it moves, instead of the five times a
second it used to; a blur that jumped every 200 ms under a 120 Hz scroll was stutter in the one part
of the screen you look through.

The battery side is the same kind of work. Five timers that ran for as long as the app was open now
wait for the event that matters: SponsorBlock checks only while an episode plays, a download queue
waiting for Wi-Fi wakes on the network change instead of every 5 s per song (a 50-song queue went
from 36,000 checks an hour to none), mDNS search stops while the app is off screen, a paused cast
device is polled every 30 s instead of every 5, and the playlist prefetch waits for the app to be in
front. Covers stop rebuilding their Glide request on every recomposition. The playing bars, the
welcome glow and the TV shimmer paint in the draw phase instead of recomposing their screen at the
frame rate, and lyrics, the inbox, downloads and search follow the one value that changed instead of
the whole screen.

Everything in 6.0.2 is here too: the player always says where the sound comes from, and lossless says
so in the accent.

## Install

- `Sonnet-6.0.3-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `Sonnet-6.0.3-ARMv7.apk` — older or entry-level 32-bit phones.
- `Sonnet-6.0.3-universal.apk` — both ABIs in one, larger.
- `Sonnet-6.0.3-TV.apk` — Android TV and Google TV.

Updates in place over 6.0.2: same id `app.myspoti.stable`, same signing key.
