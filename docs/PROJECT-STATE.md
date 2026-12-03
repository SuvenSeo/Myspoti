# Handoff: state of the fork, for a fresh machine

Written 2 December 2026, at the 2.9.2 release; updated 3 December 2026 after 3.0.0 landed on
`main`. This file exists so a new thread can pick up the work without re-deriving it. Update it,
or delete it once it is stale.

## What this repository is

`SuvenSeo/Myspoti` — a GPL-3.0 fork of Myspoti 2.4.0 (a working Spotify client for
Android that plays Spotify's web player through a CDP-driven hidden page). The
upstream repo was renamed to Orpheon and had its history rewritten; 2.4.0 survives
only in forks, and this fork is pinned at upstream commit `95a24e7`.

Two builds exist in the ecosystem and they are different products:

- **Myspoti 2.4/2.5+ (this fork)** — has Spotify playback (`:api-spotify`,
  `:host-cdp`).
- **Orpheon 1.0+** — the same app with the Spotify engine deleted, replaced by an
  empty `NeutralApi`. Do not copy features from it without checking they still make
  sense here.

## Build and release

The machine needs an Android SDK the image does not carry. On a fresh cloud machine:

```
mkdir -p /workspace/android-sdk/cmdline-tools
curl -sSL -o /tmp/cmdline.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q /tmp/cmdline.zip -d /workspace/android-sdk/cmdline-tools
mv /workspace/android-sdk/cmdline-tools/cmdline-tools /workspace/android-sdk/cmdline-tools/latest
export ANDROID_HOME=/workspace/android-sdk
$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses
$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platforms;android-37.0" "build-tools;37.0.0" "platform-tools"
printf 'sdk.dir=/workspace/android-sdk\n' > base/local.properties   # gitignored
```

The platform is `android-37.0`, not `android-37`: `compileSdk = 37` is served only by
the minor-versioned package.

```
cd base
ANDROID_HOME=/workspace/android-sdk ./gradlew :app:assembleDebug        # debug, app id app.myspoti.stable.dev
ANDROID_HOME=/workspace/android-sdk ./gradlew :app:testDebugUnitTest    # 667 tests, must stay green
ANDROID_HOME=/workspace/android-sdk ./gradlew :app:assembleRelease :app:collectApks \
    -PappVersionName=X.Y.Z -PappVersionCode=N
```

Release APKs land in `base/app/build/release-apks/` (named by `:app:collectApks`).
Publish with `gh release create vX.Y.Z --repo SuvenSeo/Myspoti --notes-file dist<NNN>/notes.md
base/app/build/release-apks/*.apk <source zip>`, where the source zip is
`git archive --format=zip --prefix=Myspoti-X.Y.Z/ HEAD`.

**Cut releases locally, not from a tag.** The tag job in `.github/workflows/android.yml`
signs with the `MYSPOTI_STABLE_KEYSTORE_*` secrets, and those secrets are not set: every
`v*` tag push fails at "Signing key" after the tests. It is harmless (it uploads nothing),
but it means a pushed tag does not publish anything by itself. It also means the CI
versionCode (`1000 + run number`) must never be used for a release: it is far below the
`29xx` this fork ships, and Android refuses an update that lowers the versionCode.
`2.9.1` was 2902, so `2.9.2` is 2903.

**3.0.0 is a new app beside 2.x, not an update.** Its release id is `app.myspoti.v3`, labelled
"Myspoti 3", signed with a key generated on 3 December 2026 (`base/keystore/myspoti-release.jks`,
alias `myspoti`, `CN=Myspoti, O=Suven, C=LK`, certificate SHA-256
`fecd5941109e227c1b68d5dace18c4cec7622e814159c45bbc6da3766bceb036`). `versionCode` 3000, above
every 29xx. Its artifacts are `V3-Myspoti-3.0.0-ARMv8.apk`, `-ARMv7`, `-universal`, `-TV`, and
`collectApks` names them that way on purpose: the 2.x updater reads any asset whose name starts
with `myspoti-`, so a release named `Myspoti-3.0.0-...` would have been offered to 2.x installs
and failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. 3.0.0's own updater reads both its prefix
and the 2.x names (`UpdateChecker.STABLE_PREFIX` / `BETA_PREFIX`). Nothing carries over between
the two apps: export from 2.x, import into 3.0.0.

**This key is the project's only signing key now** and it exists on one machine and in that
machine's `~/.capy/work` copy. Back it up outside the checkout before the machine is replaced: a
release signed with a third key cannot install over either app.


**The signing key is the one thing that must never be lost.**
`base/keystore/myspoti-release.jks` + `keystore.properties` (alias `myspoti`,
`CN=Myspoti, O=Suven, C=LK`). It is gitignored and does not travel with a checkout. On this
cloud machine it was copied in by the previous thread's Capy (machine
`machine_01M8TZ2SCZ6TSYKKN0T2SKJP5V`, path `/workspace/Myspoti/base/keystore/`), which is
ephemeral: **if it is lost when the machine is replaced, the next release cannot install
over the owner's app.** Verify it before trusting it, by comparing its certificate with the
signature of the newest published APK:

```
keytool -list -v -keystore base/keystore/myspoti-release.jks \
  -storepass "$(grep storePassword base/keystore/keystore.properties | cut -d= -f2)" | grep SHA256
$ANDROID_HOME/build-tools/37.0.0/apksigner verify --print-certs Myspoti-<newest>.apk
```

Both read `b934b20ce8147214e0652117414b18d4dbfb3c55d54490459071502adba0511d`. A backup of
the original lives at `C:\Users\suven\Documents\Myspoti-keystore-backup` on the owner's
laptop. Never sign a stable release with the debug key, and never paste the passwords into
a tracked file or a message.

The release asset names must keep the shape `Myspoti-<version>-ARMv8.apk`,
`-ARMv7.apk`, `-universal.apk`: the in-app updater's matcher accepts them (and the
older upstream naming), and it reads `/releases/latest`, so a release must not be a
draft or a prerelease.

## In-app updates

Implemented and wired to `SuvenSeo/Myspoti` (`UPDATE_REPO` in
`base/app/build.gradle.kts`). `UpdateChecker` polls on foreground (throttled to
1/hour, 6-hourly while open), `UpdatePrompt` in `App.kt` shows the dialog,
`AppUpdater` downloads and hands the APK to the system installer. Requires the
repository to stay public — a private repo's releases cannot be fetched without a
token, and no token may be embedded.

## What shipped

- **3.0.0** — the release from [the plan](roadmap/3.0.0.md), ten streams in one: the local
  library index (tags, sort by year and plays, the AI-suspect badge with a correction, hide
  podcasts/audiobooks/explicit, Recently Played reset, pins past four); import with a
  review-before-commit step and export in the CSV the importer reads back; play history with
  skip accounting, a durable Last.fm and ListenBrainz queue, and Time Machine; recap 2.0
  (monthly, all-time, stories reel as image or MP4, streaks with a freeze, Month as a Poster);
  the karaoke stage and a vocal fader on audio you own; sound capture behind a default-off Show
  mode with a five-second self-test, Pulse and beat haptics; Party Screen (LAN HTTP on private
  addresses, six-digit join, guests queueing, TV stage with QR and ambient idle); Live Update
  lyrics, vinyl widget, Quick Settings tile, dynamic shortcuts, 48 dp fixes; credits, server
  artwork colours as the one provider, AutoEq onto the ten bands with headroom, extension trust
  tiers and `myspoti-ext gate`, SECURITY.md, the anti-algorithm Home extension; offline
  accounting, LRU pruning, sha256 repair and offline lyrics, with the files as the source of
  truth so a missing index no longer deletes every download. **1,719 tests, 0 failures.**
  Unverified on hardware — see "Known open work".
- **2.5.0** — year deck, offline trust (free-space guard, offline mode, VPN-safe
  detection, download notification), loudness normalization (BS.1770-4), Maximum
  quality, radio ICY now-playing and dead-URL recovery, card-level menus, queue page
  reorder/clear, library fixes, extension `init` + TypeScript types + store
  screenshots, accessibility sweep.
- **2.9.0** — Immersive becomes the default look (with a migration that never
  converts a deliberate choice), one glass material across sheets/player/Home,
  full-bleed player and collection headers, performance pass (WebView off
  `Application.onCreate`, library re-sort, launch I/O, glass ticker, baseline
  profile), crossfade on skip and gapless policy, the right-swipe-is-sooner queue
  rule with one undo, Messages inbox, Genius toggle, optional player buttons,
  Sources section with one-tap Mornye install.
- **2.9.1** — crash fixes only: nested scroll containers in `ImmersiveGlassSheet`
  (which made every non-song sheet throw on open), the status-bar band when two
  full-bleed pages stack, and the inbox's fake empty state. Verified on hardware.
- **2.9.2** — the player's two styles, finished. `PlayerStylePref`
  (`settings_prefs`/`player_style`, `ORIGINAL` by default) switches both looks between
  the pre-2.9 player and the full-bleed one; the full-bleed player's credits and
  transport now are the Original's own (`ImmersivePlayer.Kt: PlayerCredits` at 22 sp
  bold + 20 sp W500, `OriginalTransportRow` called from `PlayerControlsBlock`), and the
  podcast player's show line matches too. The full-screen sleeve is resolved through
  `data/art/Artwork.kt` by `ui/components/SleeveArtwork.kt` (`rememberSleeveUrl`), which
  draws the app's own cover on the first frame and swaps in the largest catalogue cover
  when the lookup returns; the sleeve decodes at 2048 px instead of 640. The app font
  picker (Manrope / Inter / Cal Sans / Google Sans Flex / system) also ships here.

## Known open work

1. **Visual verification of 3.0.0 on hardware** — the owner tests on a Galaxy S21 FE paired to
   the other thread; this thread cannot adb to it and has no emulator (no KVM). Everything in
   3.0.0 is verified by reading the code, compiling, the 1,719 tests and the signature check;
   nothing has been rendered on a phone. Ask him what he sees rather than assuming.
2. **The capture verdict** — Settings → Audio capture self-test answers works / silent /
   refused / no audio in five seconds and copies its evidence. Eight of 3.0.0's ten ideas
   (karaoke, Pulse, Room Light, Mesh, Beat Lock, cross-source AutoMix, Practice Room, Stem
   Table) ride on that answer; until it runs, Show mode stays a default-off flag. The MP4
   path in the recap reel has also never run (Robolectric has no codec, it fails closed to a
   toast), so test that on hardware first.
2. **Font picker** — bundled with licences and a swappable type scale; the switch applies
   live in both looks, but has not been checked on hardware past a build.
3. **From the crash-pattern review** (`audit/review-2.9.0.md`): `OfflineStore`'s
   read-before-write guard is armed before the read; the year deck's "Owned" card can
   report 0 downloads on a cold start; a cancelled update download can stick.
4. **Long-standing limit worth remembering**: the Spotify path plays inside a
   CDP-driven web page, so it cannot be sample-accurately mixed — crossfade there is
   a level ramp only, and streaming tops out at AAC 256 kbit/s. Lossless is only
   reachable through a download-source extension or local files. 3.0.0's vocal fader and
   AutoEq take their samples from the app's own decoded downloads and local files only,
   never from Spotify's stream.
5. **Long-standing limit worth remembering**: the Spotify path plays inside a
   CDP-driven web page, so it cannot be sample-accurately mixed — crossfade there is
   a level ramp only, and streaming tops out at AAC 256 kbit/s. Lossless is only
   reachable through a download-source extension or local files.

## How the owner works

Incremental releases, one theme per version, so he can update in-app and report what
broke. He tests on a Galaxy S21 FE over adb (`app.myspoti.stable` for releases,
`app.myspoti.stable.dev` for debug). That phone is paired to the original thread, not to
this one. Never merge work into a release that mixes an unverified visual change with a
crash fix. When a change is visual, ask him what he sees; never claim a result you could
not see.
