# Reference extensions, and what a bigger one would need

A sample someone can read in one sitting, plus two ideas that would be worth having and exactly
what the API does and does not give them today. Samples are ordinary extensions: the app has no
privileged path for them.

## Shipped: anti-algorithm Home row

`docs/extensions/samples/anti-algorithm-home/` — one Home section from your own Liked Songs (saved
at least two weeks ago, not played lately), with a button for the next row.

It exercises the whole shape of a block extension and nothing else: the `home` hook, the `tap`
hook, `spotify.library.likedTracks`, `spotify.search.recent`, `storage`, and `myspoti.ui.refresh`.
Its README lists the actions it asks for. Install it with `myspoti-ext pack` and **Install from a
file**, or list it in an index.

What a Home row costs an author: no network action, no raw access, one page of the library.

## Not shipped: concert radar

*A row (or a section on an artist's page) of upcoming concerts for the artists in your library.*

**Available today**

- `spotify.raw` can call `npvV2TrackSupplementalSections`
  (`{ trackUri, enableRelatedVideos: true }`), whose answer carries
  `trackUnion.artists.items[].goods.concerts` — a count and items with
  `{uri, title, startDateIsoString, location.{name, city}}` (`docs/api/EXTRAS.md`).
- `spotify.library.likedTracks` / `playlists.mine` give the artists, `storage` keeps what was
  already shown, and a `section` of `card` blocks renders the results on Home.

**What it needs to be good**

1. **A typed call.** `raw.gql` with a hard-coded operation hash breaks whenever Spotify rebuilds
   the web player (the hashes are config, not constants — `docs/api/SESSION.md`). A
   `spotify.extras.concerts(artistUri)` call, backed by the same operation the app already reads
   for `queryNpvArtist`, would survive that.
2. **A way to open a ticket link.** A block's `open` accepts `spotify:` uris only and a page may not
   navigate; a concert card therefore cannot reach the ticket seller. An `open` field that accepts
   `https:` (opened in the browser, never in the app) would be the smallest addition.
3. **A reminder.** `notify` is immediate and there is no scheduler in the sandbox, so "the night
   before" needs the app to run an extension on a timer (`automations`-style trigger) — a new
   host feature, not a permission.

Until 1 and 2 exist, a concert radar is possible but fragile: it would re-read a `raw.gql` hash
every launch and show the venue/city as text with no way to reach the tickets.

## Not shipped: Canvas fallback

*A track's canvas (Spotify's short looping video) where the app has none, or a still of it behind
the player.*

**Available today**

- `spotify.extras.canvas(trackUri)` returns `{ uri, videoUrl, type }` (or null), and
  `docs/api/EXTRAS.md` documents the still thumbnail ids (`ab67ba69…`, 288×512).
- An `image` block can show that still at the end of Home or in song details.

**What it needs**

1. **A surface to play a video on.** Extensions describe native blocks and cannot draw; nothing in
   the block vocabulary plays video, and `webview.page` is a page you open, not a background. A
   `player.background` action with one field (`{ videoUrl }`, https on a host the manifest lists)
   would let an extension supply the loop for the now-playing screen.
2. **A decision on what "fallback" means.** The app already plays Spotify's own canvas (the
   `canvas` operation); an extension would only add *another* source of the same thing, so it
   needs a documented precedence — the app's canvas first, the extension's when the app has none.
3. **Cheap discovery.** Asking every extension for a canvas of every track on the queue would cost
   a network call per track; the block model is pull-based, so this wants the app to ask once,
   with the track, only when the now-playing screen is opened.

Shipping a Canvas fallback today would be a still image and a lie about what it is. The API work
above is the honest prerequisite.
