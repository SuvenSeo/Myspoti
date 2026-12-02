Myspoti 2.9.8 — the player and the page, built from measurements.

Installs over 2.9.7: same signing key, same app id (`app.myspoti.stable`), your data kept.

This one is different from 2.9.4–2.9.6: instead of me reading your screenshots and guessing, a real iOS 26 Now Playing capture and six album/playlist captures were measured pixel by pixel, and both surfaces were rebuilt to those numbers.

## The player (Settings → Display → Player style → Full bleed)

- The sleeve is **sharp to the very top edge and both side edges** — no card, no corner radius, no shadow, no inset — and stops being sharp rather than ending: its foot dissolves over ~185 pt into a blurred, darkened copy of itself, which is the page the controls sit on.
- Title 20 sp semibold and artist 20 sp at 58 % white, 33 pt from the left, with the star and the ⋯ in that same row on the right.
- Scrubber: a 7 pt capsule with 11 pt times at 35 % white beneath it.
- Transport: three bare glyphs, centres 107 pt apart, the play glyph 1.77× the height of the skips, nothing behind it.
- A 10 pt volume line between two small speakers, three bare glyphs at the foot, and the output device named under them.
- No handle over the artwork and no chevron, as the real screen has none: pull down to close.

## The collection page (Settings → Display → Apple Music style pages)

- **An album's sleeve is a crisp inset card** — 69 % of the page's width, 6 pt corners, a soft shadow. **A playlist's bleeds** at 93 % and melts into the tint. The two are different treatments on purpose; that is what the captures show.
- Top chrome: one 44 pt back circle, and a capsule holding share and the page's menu.
- The Play capsule is 159 × 58 with 29 pt corners and is filled with **the page's opposite** — black on a pale page, white on a dark one — between a 58 pt shuffle and a 58 pt add.
- Rows at 56 pt pitch, no dividers; albums numbered, playlists thumbnailed; ⋯ at the end of every row.

## Motion

- The player now **grows out of the mini player**: from the capsule's artwork to the window on a 500 ms spring while the capsule fades, and back on close.
- Lyrics and the queue **rise as a sheet** over the player and take it back 6 %, instead of crossfading.

## Installing

`Myspoti-2.9.8-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.9.8-source.zip` is the complete corresponding source (GPL-3.0).

```
266b90ccbebf3e0369b440bdbb6d36140ad0df25d4888bce4d073ef4627ea325  Myspoti-2.9.8-ARMv8.apk
978df7f1fee779d05c2ee9bb9df41d0efaf4c229bf5e3c3e2aebc602a42b7af5  Myspoti-2.9.8-ARMv7.apk
86edbb8035ad0809dfa2c8ecb612b5e147a53b8a5736397cbe83438af72bfac0  Myspoti-2.9.8-universal.apk
```
