Myspoti 2.9.2 — the player, in two styles, on bigger artwork.

Installs over 2.9.1: same signing key, same app id (`app.myspoti.stable`), your data kept. Or let the app offer it: it checks on launch, every six hours while open, and Settings → About has a manual check.

## The player

- **Player style** in Settings → Display, in both looks. **Original** is the player as it was before 2.9 and it is the default again — if you never touched this setting, that is what you get after updating. **Full bleed** gives the whole screen to the cover, with the words and the controls over its foot. The pick applies straight away.
- **The two styles are the same player.** In Full bleed the title, the artist (the show, for an episode) and the transport are the Original's sizes and weights: 22 sp bold title, a 20 sp medium second line, and the Original's own transport row, called rather than copied. They measure the same collapsed into the header too, so an open lyrics or queue panel lines up in both.

## The artwork

- **The full-screen sleeve is no longer an upscale.** The player now asks the catalogues once per song for the largest square cover that exists — Deezer and Apple by ISRC first, then a strict title + artist + album match, the Cover Art Archive last, the answer cached per track on the phone. Spotify's own images stop at 640 px, which a 1080 px screen stretched over a full page cannot hide.
- The cover the app already has is drawn on the first frame, and the bigger one takes its place when it arrives; the sleeve is decoded at 1600 px so it is actually used. A lookup that is not sure finds nothing and nothing changes: a wrong cover is worse than a soft one.
- Episodes get the big size separately, since a podcast episode has no ISRC to look anything up by.

## Also in this build

- **App font** (Settings → Display): the typeface of the whole app — Manrope, Inter, Cal Sans, Google Sans Flex, or the phone's own font. Nothing picked keeps each look's own (Manrope in Classic, Inter in Immersive). This one is separate from the player and worth testing on its own.

## Installing

`Myspoti-2.9.2-<arch>.apk` for your phone (ARMv8 for a Galaxy S21 FE, the universal one if unsure), or update in-app. `Myspoti-2.9.2-source.zip` is the complete corresponding source (GPL-3.0).

```
23dda1fe1339547405ff4c12dab49d21b317122ae0cd0528c66852efa2d7cd9b  Myspoti-2.9.2-ARMv8.apk
1735ae3451bb2e97e14938cf34d970de67829647833d3fc7e74593e66b6266e8  Myspoti-2.9.2-ARMv7.apk
3d0d999a4078f74003efcca775f8a9e08c5f694592d9ba231be983d34e54cad9  Myspoti-2.9.2-universal.apk
```
