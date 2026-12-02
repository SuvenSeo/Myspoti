Myspoti 2.10.0 — more of what the app stops doing.

Installs over 2.9.9: same signing key, same app id (`app.myspoti.stable`), your data kept. Nothing looks or moves differently.

## The page you are on

- **A skip or a pause no longer redraws the whole page.** The album, playlist and Liked Songs pages read the player's state at their root, so every track change recomposed the entire page and every row on it. They now follow only "is this the list that is playing", and each row follows only its own song.
- **A download's progress no longer repaints every row.** Each row read the download store and the hidden-song list directly; a row now recomposes only when its own entry changes. Measured: an unrelated write that used to recompose all eight visible rows now recomposes none, and hiding one song recomposes only that row.

## Lists

- **The lazy lists are told what each row is** (a song, an artist, a header, a show…), which they use to reuse rows instead of rebuilding a subtree at every kind change — search results, Home's feeds, the queue and the activity page had none.
- **Keys no longer include the row's position** where the row has an id, so adding a result no longer renames every key below it.
- **A press costs one composition instead of two**, app-wide.

## Playback and the background

- **The app stops reading the player page while nobody is watching.** A 2 s read ran forever, screen off included, with nothing playing; it now sleeps until the page reports a change or you come back to the app. Playing audio is never throttled.
- **The Connect device list is read every 30 s instead of every 6**, and **the web token is no longer re-asked every 10 s** where fresh is not needed — API calls stop queueing behind a page round trip.
- **The widget gets its cover from the cache** instead of downloading it per song, and **listen history is written off the main thread**.

## Installing

`Myspoti-2.10.0-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.10.0-source.zip` is the complete corresponding source (GPL-3.0).

```
4246f4021edbb8c2ec7340ed1254d3a793f1a49877f1f413585dd71d279892f4  Myspoti-2.10.0-ARMv8.apk
2ac691c247c791131cfe6df509f9bc6957918c3744c1155bfb84e9f8a29f9719  Myspoti-2.10.0-ARMv7.apk
790fb1f34d9bebc0927fe8704ed50088935b9b12b5f9213e78372cdad59e893e  Myspoti-2.10.0-universal.apk
```
