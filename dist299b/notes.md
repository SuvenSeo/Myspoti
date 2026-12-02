Myspoti 2.9.9 — speed only.

Installs over 2.9.8: same signing key, same app id (`app.myspoti.stable`), your data kept. Nothing looks or moves differently; every change here is about what the app stops doing.

## What it stops doing

- **Recording the whole Immersive page for its glass.** The glass re-recorded the page offscreen at full rate for three seconds after every page arrived and for fifteen seconds after every touch, and every movement of a finger restarted that clock. It now settles in 0.6 s, counts as in use for 4 s, and only a finger going down restarts it. Scrolling in the default look is the thing this fixes.
- **Building the WebView during the first frame.** The hidden player page — Chromium's start-up, the relays — was created in the same frame as the app's first draw. It now waits 120 ms, so the first screen comes up sooner.
- **Holding every image it ever decoded.** Nothing told Glide to release memory when the system was short of it; now anything low-memory trim does.
- **Compiling a date formatter inside every row** of Recently Played, Messages and What's New.

## Also in this build (from 2.9.8)

- The player no longer posts its whole state on every tick, and list thumbnails no longer crossfade one by one.

## Installing

`Myspoti-2.9.9-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.9.9-source.zip` is the complete corresponding source (GPL-3.0).

```
7024f707f59a0a854f8810cfe2f70fd56cb43adaf3cad96154ba534546713ccb  Myspoti-2.9.9-ARMv8.apk
195149f0873153589fd831d0551b0e59f6bdf1984c7c2cb3761efae6964ff9d1  Myspoti-2.9.9-ARMv7.apk
2128683ef18e3b50ac62529d88ff6e74669bcc133979809c6a7bfdca659c3eaf  Myspoti-2.9.9-universal.apk
```
