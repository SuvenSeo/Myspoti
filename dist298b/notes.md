Myspoti 2.9.8 — back to the 2.9.7 player, with two fixes under the hood.

Installs over 2.9.9: same signing key, same app id (`app.myspoti.stable`), your data kept. The version number moved forward so the update installs; the code inside is 2.9.7's.

## What is gone

Everything from the 2.9.8 and 2.9.9 you may have installed: the rebuilt Full bleed player and its blurred page wash, the rebuilt playlist/album page, the mini-player-to-player morph (that was the odd movement when minimising), the lyrics/queue sheet, and the card-to-page cover flight. The player, the pages and the transitions are exactly the 2.9.7 ones.

## What is fixed

- **The player no longer reports itself to the app on every tick.** The page compares each new state against the last to avoid sending unchanged ones, but the comparison included the playhead, so it always differed: a state was posted, parsed and applied on the main thread every second or so, for a position the app already calculates itself. It now goes out only when something other than the playhead changes, or every 5 s so the clock cannot drift.
- **List covers no longer crossfade one by one.** Every thumbnail in every list and grid ran its own fade as it resolved — an animator per row across a fling. They appear without the fade now, which is also what makes a fast scroll stay smooth.

## Next

2.9.9 continues the performance work the audits turned up — lazy list types and keys, per-row state reads, artwork decode sizes, a Glide trim on low memory — and nothing in it moves a pixel.

## Installing

`Myspoti-2.9.8-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.9.8-source.zip` is the complete corresponding source (GPL-3.0).

```
4e839a366a3fbb5300d1250ac200fa68d0e6e47db1adc5bcb8c865baf6197a7a  Myspoti-2.9.8-ARMv8.apk
98d6309a6df8776ca7a57bbe6f760a3f5fd75419c65cf8b7f4445161aeb14e46  Myspoti-2.9.8-ARMv7.apk
503006e8948f46fffa1bb2b1af349c2617c6b4c11c495bba6575f2e7a1f15e25  Myspoti-2.9.8-universal.apk
```
