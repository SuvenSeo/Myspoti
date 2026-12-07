# Sonnet 8.0.0

A light appearance, Apple-level haptics, and the fixes that came out of the three audits.

**Light mode.** Settings → Display → Appearance: Dark — the default, exactly as it looks today — Light,
or follow the phone. In light the page is near-white, cards are white, the ink is near-black, separators
are black hairlines, and the glass is a white plate: the same material, lit the other way. The lyrics
and queue panels follow it, and dark resolves to the same values to the byte.

**Haptics, properly.** Seventeen semantic events with the best the phone can do for each — composed
multi-step effects on Android 11+, predefined effects on 10, view constants below that: a selection
tick on every tab and on the pill as it folds, a press and a release on every card and button, a longer
buzz on long press, an on/off click on switches and chips, detents when a sheet snaps, one tick per
percent while scrubbing, a threshold click on a swipe, a thud when a dragged row lands, success and
error for likes and downloads, light and medium impacts on the transport. Off / Light / Full in
Settings → Display, silent when the system's haptic feedback is off, never twice for one gesture.

**The fixes.** AMOLED's raised surfaces are visible again (a surface is the darkest grey, not black);
the filled button draws black on the accent instead of white (it was 1.92:1 on the green accent);
the floating bars sit lower, on the gesture line.

**The harness.** Twenty-four layout checks render the player in three styles at three window shapes
and nine screens at two sizes, and fail on any control that collapses or leaves the window — the class
of bug 7.0.0 shipped. The same harness saves the pictures in this thread.

**The studies.** `docs/research/ui-next-2026-12.md`, `docs/research/visual-system-2026-12.md`.

## Install

- `V5-Sonnet-8.0.0-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `V5-Sonnet-8.0.0-ARMv7.apk` — older or entry-level 32-bit phones.
- `V5-Sonnet-8.0.0-universal.apk` — both ABIs in one, larger.
- `V5-Sonnet-8.0.0-TV.apk` — Android TV and Google TV.

Updates in place over 7.1.0: same id `app.myspoti.stable`, same signing key.
