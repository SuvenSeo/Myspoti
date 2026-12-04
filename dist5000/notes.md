# Sonnet 5.0.0

The app is **Sonnet**. A new name, a new app id (`app.sonnet.v5`, the stable channel `app.sonnet.v5.stable`) and a new signing key, so it installs beside Myspoti 2 and 3 rather than over them. The Kotlin packages keep their names — `com.music.spotui`, `app.myspoti.engine` — because they are the fork's provenance, and renaming them would touch 400 files and change nothing a user sees. Nothing carries over by itself: export from the old app and import into this one, which resolves the matches before anything is written.

**Liked Songs and every list take a genre filter.** The chips under a list now offer the genres its rows carry, most common first, beside the tags and the AI guess: pick several and the list keeps the rows that carry any of them, pick one again and it leaves. A row the index has no genre for yet is kept rather than dropped — the index learns genres per artist as pages are read, and a list opened before that must never empty itself under the user.

**Lyrics that were timed get their timing back.** Enhanced LRC (`A2`) carries `<mm:ss.xx>` before each word; the parser took everything after the line's own tag verbatim, so those markers rendered as literal text. They are timing now, with each word running to the next and the last to the line's end.

**NetEase is asked for its word-level payload (`yrc`).** The call requested `lv`, `kv`, `tv` and `rv` only; a word-synced `yrc` was never fetched. Where NetEase has one it is used in place of its line-synced LRC, so the sweep has per-word starts and ends for the CJK catalogue that already gives the best translations.

## Install

- `V5-Sonnet-5.0.0-ARMv8.apk` — almost every phone from the last ten years (64-bit). When in doubt, take this one.
- `V5-Sonnet-5.0.0-ARMv7.apk` — older or entry-level 32-bit phones.
- `V5-Sonnet-5.0.0-universal.apk` — both ABIs in one, larger.
- `V5-Sonnet-5.0.0-TV.apk` — Android TV and Google TV.

This is a new app id, signed with a new key: it does not update Myspoti 2 or 3, and they do not update it.
