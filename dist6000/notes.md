# Sonnet 6.0.0

Lossless, ready to tap. Settings → Playback → Sources offers **Lossless FLAC** — a source extension
that plays and downloads your songs as 24-bit/192 kHz, 24-bit/96 kHz or 16-bit/44.1 kHz CD FLAC from
NetEase, Monochrome, Tidal, Qobuz, Deezer, JioSaavn, QQ Music and YouTube Music, with no account
needed for the keyless ones. One tap installs it from this repository, through the same prompt,
permissions and checks as every extension, and it is moved to the front of the source order so the
next song plays from it.

Nothing of it is inside the APK: the package, its nine source files and the script that rebuilds
them live in this repository under `extensions/lossless-flac/`, and the row fetches the package over
the network. What the app does is check it — a direct stream is probed for `fLaC` in its first bytes before the
stats sheet calls it lossless, a DASH manifest for a FLAC representation, a Tidal preview is
refused — and pass the file to the player it already has. Spotify keeps counting the play through
the app's own muted mirror, so the artists and your Wrapped see it.

**The source asks for named hosts, not the internet.** Its manifest lists the 26 hosts it contacts
instead of `*`, it no longer carries a borrowed Tidal client id and secret (Tidal sign-in takes your
own, and every keyless source works without), its nine source files are published and its `main.js`
is byte-for-byte their build, so the package can be rebuilt and diffed. Installing it offers to
turn the old Mornye integration off. It is a maintained copy of
`solidsnakeater/lossless-flac-myspoti` (GPL-3.0, credited in `extensions/lossless-flac/NOTICE.md`).

**Mornye is out.** Its one-tap row, its Settings-search row and its name in the setup step are gone,
with every string behind them in all eleven languages; the Sources block and the "no download
source" line say Extensions instead. An already-installed Mornye stays an ordinary extension and
uninstalls the way any other does.

**An extension's source names the host it really came from.** Installing from the store built the
"Installed from" line as `https://github.com/<owner>/<name>` for every host, so a GitLab or
Codeberg extension showed an address that 404s, and the row above it said GitHub. Both come from
the origin now.

## Install

- `Sonnet-6.0.0-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `Sonnet-6.0.0-ARMv7.apk` — older or entry-level 32-bit phones.
- `Sonnet-6.0.0-universal.apk` — both ABIs in one, larger.
- `Sonnet-6.0.0-TV.apk` — Android TV and Google TV.

Updates in place over 5.2.3: same id `app.myspoti.stable`, same signing key.
