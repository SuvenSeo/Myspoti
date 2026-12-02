Myspoti 2.9.3 — Apple Music style pages.

Installs over 2.9.2: same signing key, same app id (`app.myspoti.stable`), your data kept. Or let the app offer it: it checks on launch, every six hours while open, and Settings → About has a manual check.

**Settings → Display → Apple Music style pages** (Immersive look, off by default). Turn it on, open an album, a playlist, a mix or Liked Songs.

## What it changes

- **The page keeps the sleeve's colour.** It used to fade the ground to black under the artwork; now the colour the cover gives a page runs all the way down it, which is what makes the art look like part of the page instead of a picture above a list. The text stays white: no tinted words, nothing that only reads on dark covers.
- **The Play button is a white pill** with black text, sitting between a round shuffle (left) and a round save (right), the way the reference does it. Pause, shuffle-on and saved all still show their state on the same controls.
- **The description folds to two lines with a MORE**, which opens the rest.
- **The sleeve, title, owner line and numbered tracklist are unchanged** — those already matched the reference.

Turned off, every page is exactly the page 2.9.2 had: the toggle only adds the new drawing.

## Not in this build

The player. Full bleed still draws the sleeve edge to edge with the Original's type and transport, which is what 2.9.2 shipped. Whether it becomes Apple's inset rounded sleeve (a card on a blurred wash) or stays edge-to-edge is the question I asked, and it changes the whole drawing, so it gets its own release once that's answered.

## Installing

`Myspoti-2.9.3-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.9.3-source.zip` is the complete corresponding source (GPL-3.0).

```
8f3c3a283747d9db65c0e1103998c2ba6d85f02433b8581f39487d0994f9b9be  Myspoti-2.9.3-ARMv8.apk
df674c62e71ec7dd94f67f0de8bf221ea5d1e3ecb132a50e8dc9c127e95e0010  Myspoti-2.9.3-ARMv7.apk
289eab44be96feb36bb9d1ed6ee0e4ca619a3beb50075166a2838dd799e3888c  Myspoti-2.9.3-universal.apk
```
