# Contributing to Spotless

Thanks for helping. Bug reports (with a diagnostic report from Settings), fixes and translations are all welcome.

## Build and test

Requirements: JDK 21 and the Android SDK (compileSdk 37). The Android project is in `base/`.

```bash
cd base
./gradlew assembleDebug
./gradlew unitTests
```

[AGENTS.md](AGENTS.md) has the project layout and the rules that matter most (Immersive only, theme colours,
package ids and signing).

Put your SDK path in `base/local.properties` (`sdk.dir=...`). The live API tests (`:host-cdp:test`) need a desktop Chrome signed in to the Web Player; see the README.

## Changes

- Keep a change focused, and write it like the code around it. Texts in the repository (code, comments, strings in `values/`, docs) are in English; translations go in the matching `values-xx/` folder.
- Add or update a unit test when you fix a bug or change a rule.
- New design work goes into the Immersive look only; leave the Classic screens as they are.
- Add a line under the next version in `CHANGELOG.md` for anything a user would notice.
- Open a pull request against `main`; the template asks for a before and after.
- Commit messages are one plain sentence in English that says what changes for the user (or what was wrong), not a list of files.

## Security

Report security problems privately; see [SECURITY.md](SECURITY.md).

## Rules

- **Extensions API:** an extension call that is accepted today must never become an error. New fields and calls are fine; removing, renaming or tightening an existing one is not.
- **Spotify:** Spotless talks to Spotify the way its Web Player does. No contribution may bypass, weaken or work around Spotify's protections (DRM, licences, attestation, rate limits), and none may add a Spotify audio download or decryption.
- **License:** Spotless, like Myspoti, is GPL-3.0. Your contribution is released under the same license. If you reuse this code in another project, keep the notices, credit Myspoti (https://github.com/kota-zo/myspoti) and publish your complete source under GPL-3.0; closing the source or changing the license is a violation.
