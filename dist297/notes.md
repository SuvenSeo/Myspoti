Myspoti 2.9.7 — the first motion pass.

Installs over 2.9.6: same signing key, same app id (`app.myspoti.stable`), your data kept. Nothing visual changes at rest; this release is about how things move.

## What moves now

- **The mini player arrives and leaves.** Play something: the capsule fades in and rises 16 dp over 250 ms. Stop, or sign out: it fades and sinks, and the bar folds to exactly the right height instead of leaving a gap. Until now it popped in and out in one frame in the Immersive look (the Classic one already moved).
- **Switching tabs fades the outgoing tab** behind the incoming one over 150 ms instead of falling off the screen in a single frame. Each tab still comes back where you left it, scrolled where you left it.
- **Sheets resize.** When a sheet's content changes - a section opening, a row arriving - the glass edge travels to the new height on the look's spring instead of jumping. The selected tick in an option list fades and scales in over 150 ms rather than appearing at full size.
- **"Remove animations"** in the system settings still turns all of this off: each of the three is an instant cut under it.

## Next in the motion list

The two big ones, each its own release: the card-to-page transform (tapping artwork growing into the album page header) and the mini-player-to-player morph. Then the sheet/panel/navigation timing pass.

## Installing

`Myspoti-2.9.7-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.9.7-source.zip` is the complete corresponding source (GPL-3.0).

```
b511c8f5fd61b0b36b0082d70c3220e20ac56f5486b37b435b5ed0195dc6863a  Myspoti-2.9.7-ARMv8.apk
f244767f8b81830fb4e530e9c46c39bd63492e8638ecfe4b998160a62c7874fc  Myspoti-2.9.7-ARMv7.apk
f8c41381ef7546f145f6b5fa5451c7f1b94bc35fb175ece0c2746dde785f10a8  Myspoti-2.9.7-universal.apk
```
