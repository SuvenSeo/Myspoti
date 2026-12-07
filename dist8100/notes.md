# Sonnet 8.1.0

The real Inter, a light appearance you can actually read, and a seek bar you can catch.

**Inter, properly.** The font in the APK was a subset with the tabular figures missing — which the
player's clocks ask for, so they reflowed on every digit change. It is the full Latin variable cut now,
and its weights are remapped onto SF Pro's measured stroke widths (390 = SF Regular, 570 = Semibold,
685 = Bold), with the optical-size cuts and Apple's tracking already in place. SF Pro itself cannot be
shipped — Apple's licence forbids embedding it in a non-Apple product — and Inter is the closest open
face there is, 0.887 glyph overlap against 0.81 for Roboto.

**Light mode's contrast.** Every screen rendered in light, every text node's ink sampled against what
is behind it. Fifteen elements were under 4.5:1 and are fixed — the hero card's title over its scrim
was 1.05:1, the profile initial 2.95, the accent used as text 2.92–3.15, white labels on the accent
3.15, the download badges ~1.0 on white, the play pill on a white wash 1.0. The accent deepens in
light until it clears the floor on every plate. Dark is untouched: the six dark renders are
byte-identical to before.

**The seek bar.** 8/12 dp, solid white for the played track, 30 % for the rest, fully rounded.

## Install

- `V5-Sonnet-8.1.0-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `V5-Sonnet-8.1.0-ARMv7.apk` — older or entry-level 32-bit phones.
- `V5-Sonnet-8.1.0-universal.apk` — both ABIs in one, larger.
- `V5-Sonnet-8.1.0-TV.apk` — Android TV and Google TV.

Updates in place over 8.0.0: same id `app.myspoti.stable`, same signing key.
