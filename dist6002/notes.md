# Sonnet 6.0.2

The player answers "where is this sound coming from?" without being asked.

The source line under the title — the one that opens the quality sheet on a tap and Stats for nerds
on a long press — used to go blank for Spotify until the page had reported its stream: the first
seconds of a song, an ad, a slow start. It now says **Spotify** from the first frame and adds the
codec and bitrate the moment the page answers, so the line is never the one thing missing when you
look for it.

When the sound is genuinely lossless — an extension streaming Hi-Res or CD FLAC, an extension that
announced a FLAC stream, a FLAC download — the line is drawn in the app's accent in both looks. The
answer comes from the audio that is actually playing (the player's own sample format first, else the
source's announced quality), never from a setting, so a lossy stream cannot dress itself up.

Everything in 6.0.1 is here too: Lossless FLAC as the app's own source in Settings → Playback →
Sources, Mornye gone, an extension's source named by its real host, and the artwork lookup collapsed
into one wave of requests.

## Install

- `Sonnet-6.0.2-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `Sonnet-6.0.2-ARMv7.apk` — older or entry-level 32-bit phones.
- `Sonnet-6.0.2-universal.apk` — both ABIs in one, larger.
- `Sonnet-6.0.2-TV.apk` — Android TV and Google TV.

Updates in place over 6.0.1: same id `app.myspoti.stable`, same signing key.
