# Handoff: state of the fork, for a fresh machine

Written 2 December 2026, at commit `d853ae5`. This file exists so a new thread can
pick up the work without re-deriving it. Delete it once it is stale.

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

```
cd base
./gradlew :app:assembleDebug          # debug, app id app.myspoti.stable.dev
./gradlew :app:testDebugUnitTest      # 658+ tests, must stay green
./gradlew :app:assembleRelease -PappVersionName=X.Y.Z -PappVersionCode=N
```

Release APKs land in `base/app/build/outputs/apk/release/`. Publish with
`gh release create vX.Y.Z --repo SuvenSeo/Myspoti --notes-file … <apks> <source zip>`
where the source zip is `git archive --format=zip --prefix=Myspoti-X.Y.Z/ HEAD`.

**The signing key is the one thing that must never be lost.**
`base/keystore/myspoti-release.jks` + `keystore.properties` (alias `myspoti`,
`CN=Myspoti, O=Suven`). It is gitignored and does not travel with a checkout; it was
copied from the original laptop by hand. Every release must be signed with it or
Android refuses to install over an existing install, and the user must uninstall.
A backup lives at `C:\Users\suven\Documents\Myspoti-keystore-backup` on that laptop.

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

## Known open work

1. **Player style toggle is half-wired.** `PlayerStylePref` exists and the full-bleed
   player is written, but the owner asked for the *original* Myspoti player as the
   default with the new style behind the setting, and for the new style's type sizes
   to match the original (title/artist/transport came out smaller and lighter).
   Check both before shipping.
2. **Artwork resolver not called yet.** `data/art/Artwork.kt` resolves the largest
   available square cover (own image → Deezer/iTunes by ISRC → strict
   title+artist+album match), but nothing calls it from the player. The complaint it
   answers: Spotify's images top out around 640px, so a full-screen sleeve is an
   upscale.
3. **Font picker** — Cal Sans, Google Sans Flex and Inter are bundled with licences
   and a swappable type scale; needs a device check that switching applies live.
4. **From the crash-pattern review** (`audit/review-2.9.0.md`): `OfflineStore`'s
   read-before-write guard is armed before the read; the year deck's "Owned" card can
   report 0 downloads on a cold start; a cancelled update download can stick.
5. **Playlist/mix pages tinted from the artwork** (Apple Music style): the whole page
   takes the cover's colour with contrast-aware text. Researched, not built.
6. **Long-standing limit worth remembering**: the Spotify path plays inside a
   CDP-driven web page, so it cannot be sample-accurately mixed — crossfade there is
   a level ramp only, and streaming tops out at AAC 256 kbit/s. Lossless is only
   reachable through a download-source extension or local files.

## How the owner works

Incremental releases, one theme per version, so he can update in-app and report what
broke. He tests on a Galaxy S21 FE over adb (`app.myspoti.stable` for releases,
`app.myspoti.stable.dev` for debug). Never merge work into a release that mixes an
unverified visual change with a crash fix.
