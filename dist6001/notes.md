# Sonnet 6.0.1

The sleeve arrives with the song, not after it.

The artwork lookup used to go catalogue by catalogue, each request waiting for the one before it —
Apple's search, then Spotify for the ISRC, then Deezer by ISRC, then Deezer by name, then the Cover
Art Archive. Five round trips in a row is nothing on Wi-Fi and ten seconds behind a sleeve on a
train. They are asked together now and read in preference order, so the same cover comes back after
one wave of requests: an answer that already arrived costs nothing to await, the ISRC has 2.5 s
before the lookups that need it carry on without it, and the whole lookup stops at 6 s, leaving the
cover the app already drew instead of a sleeve that pops in late. At most three lookups run at once,
so a screenful of sleeves can never starve the screen's own requests on a slow connection.

The rule for which cover wins has not changed: Apple's master only when the file really is 1000 px
or more, else Deezer's, else the archive's — a wrong cover is still worse than a soft one.

Everything in 6.0.0 is here too, coming from 5.2.3: **Lossless FLAC** as the app's own source in
Settings → Playback → Sources, one tap to install it and first place in the playing order; Mornye
removed from every surface and all eleven languages; an extension's source named by the host it
really came from.

## Install

- `Sonnet-6.0.1-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `Sonnet-6.0.1-ARMv7.apk` — older or entry-level 32-bit phones.
- `Sonnet-6.0.1-universal.apk` — both ABIs in one, larger.
- `Sonnet-6.0.1-TV.apk` — Android TV and Google TV.

Updates in place over 5.2.3 and over 6.0.0: same id `app.myspoti.stable`, same signing key.
