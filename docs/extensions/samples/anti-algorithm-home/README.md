# Anti-algorithm Home row (sample)

One Home section, built only from songs you saved yourself and left alone: liked at least two
weeks ago, absent from your recent plays. A button asks for the next row. Nothing is ranked by
popularity, nothing is stored off the phone, and the extension has no network access at all.

It is the reference for `home.sections`: what a block is, how a script reads the library, and how
a tap comes back. Small enough to read in one sitting (`main.js` is the whole extension).

## What it asks for, and why

| Action | Why |
|---|---|
| `home.sections` | the row at the end of Home |
| `library.read` | your Liked Songs and your recent plays, to choose it |
| `storage` | which row you are on, kept on this phone |

No `network`, no `spotify.raw`: the app's own account reads the library, the script only sees it.

## Install it

1. `myspoti-ext check docs/extensions/samples/anti-algorithm-home` — the manifest and the script.
2. `myspoti-ext pack docs/extensions/samples/anti-algorithm-home` — writes `app.myspoti.samples.antialgorithm-1.0.0.zip`.
3. In Myspoti: Extensions → **Install from a file**, pick the zip, read the prompt and tick it.

Or put the folder in a repository index (see `docs/extensions/GUIDE.md`) and install it from the store.

## How it works

- `myspoti.spotify.library.likedTracks(0, 50)` gives a page of `SavedTrack { track, addedAt }`.
- `myspoti.spotify.search.recent()` gives your recent plays as cards; their uris are filtered out.
- The row's offset is `(day * 7 + row * 3) % pool.length`: stable for a day, new on "Another row".
- `myspoti.ui.refresh('home')` after the tap asks the app to ask again.

## What it deliberately does not do

- It does not shuffle all of Liked Songs (that is a playlist, not a row).
- It reads only the first 50 liked songs: a bigger pool means `offset` paging, which would make
  the row slower for a first Home paint. A store version could cache the page in `storage`.
- It does not queue: a `tracks` block plays the song you tap, which is what a Home row does.
