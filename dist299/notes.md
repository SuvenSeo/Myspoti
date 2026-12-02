Myspoti 2.9.9 — the cover you tap grows into the page.

Installs over 2.9.8: same signing key, same app id (`app.myspoti.stable`), your data kept.

## What moves now

- **Tap an album, a playlist, Liked Songs or an artist** anywhere in the Immersive look — Home shelves, the shortcut tiles, Library rows, the grid, followed artists — and that cover grows into the page's header on a spring: about half way there in 190 ms, the header's full width by 420 ms, settled by 480 ms. The page's own content fades in under it, so the page never slides in over the artwork you just touched.
- Back out and it shrinks the same way.
- With "Remove animations" on in the system settings, the page simply opens, as before.

## Under the hood

The repo now has a screenshot harness: `tools/screenshots.sh` draws eight Immersive screens on the build machine with no device and no network, and `tools/screenshot-metrics.py` measures a render — where the artwork starts and stops, whether it reaches the screen's edges, where the play control sits, what colour it is. Every screen in this release was checked that way before it shipped, which is how 2.9.8's player and page were put right.

## Installing

`Myspoti-2.9.9-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.9.9-source.zip` is the complete corresponding source (GPL-3.0).

```
915d168c5b6c4fe2dca7bbbff6d6c2213166119d297876e5f317351485389797  Myspoti-2.9.9-ARMv8.apk
ee773074a015fa11c2e7123654f32eeb0b87fa6180785454a3c42ce21d762c02  Myspoti-2.9.9-ARMv7.apk
9bfe1e4698c4b9b31c553defa110342b6354184a562373fb9878c7f0482d976d  Myspoti-2.9.9-universal.apk
```
