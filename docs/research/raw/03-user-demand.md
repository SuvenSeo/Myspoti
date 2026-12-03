# What music listeners actually ask for, and can't get

Demand research for Myspoti · captured 3 December 2026

---

## Method and what the numbers mean

Four evidence pools, all captured in one sitting so the numbers are comparable:

| Pool | What I pulled | Volume |
|---|---|---|
| Spotify Community "Ideas" board | The all-time "Popular" widget (the board's own vote-ranked list), plus targeted idea threads found by search | 18 ideas with exact vote + comment counts, ~15 more ideas verified by title/URL |
| Reddit | Top-100 posts by score, 2023-01-01 → 2026-12-03, from r/spotify, r/truespotify, r/AppleMusic, r/YoutubeMusic, r/Deezer, r/lastfm, r/androidapps, r/fossdroid, r/sideloaded (via the PullPush archive of Reddit's own API, so scores are real Reddit scores at archive time) | 962 posts, of which 294 matched demand language |
| GitHub | Top-reacted issues in the four biggest FOSS Android music clients: MetrolistGroup/Metrolist, maxrave-dev/SimpMusic, z-huang/InnerTune, OuterTune/OuterTune, vfsfitvnm/ViMusic | 200 issues with 👍 counts |
| stats.fm feedback board (Featurebase) | Current front page, which right now is dominated by one story | 21 requests with vote counts |

Two honesty notes. First, the Community board's list-widget encodes "votes" and "comments" as adjacent numbers in the DOM, so I read them as pairs and cross-checked several against their threads; the vote figures below are the ones I could read cleanly. Second, Reddit scores drift over time; treat them as of capture.

One structural fact up front, because it shapes everything: **Spotify's own limits are documented, not rumours.** From Spotify's Listen offline help page (fetched today): *"On Premium, you can download albums, playlists, and podcasts. On the free version, you can only download podcasts. You can download as many as 10,000 tracks on each of up to 5 different devices. You need to go online at least once every 30 days to keep your downloads."* And Jam's help page: *"Premium is needed to start and host a Jam. Free users can join and add songs to a Jam."* Those two sentences alone create most of the demand in this report.

---

## The ranking, at a glance

Ranked by (how many people are visibly asking) × (how far Spotify is from shipping it) × (whether Myspoti can plausibly close it inside the web-player architecture).

| # | Want | Loudest evidence |
|---|---|---|
| 1 | Offline downloads on a free account | Spotify's own help page says free = podcasts only; whole alt-client ecosystem exists for this |
| 2 | Filter out / label AI-generated music | 15,145 votes on one idea; 2,110-upvote Reddit thread; Apple shipped AI tags in 2026 |
| 3 | See who follows / likes a playlist | 26,490 votes — the single most-voted idea on the board |
| 4 | Shuffle that doesn't repeat the same 40 songs | Four threads, 840 / 830 / 653 / 595 upvotes, years of complaints |
| 5 | Real library organisation: genre, tags, custom sort, filters | 5,478 votes ("organize Liked Songs by genre") + 500-upvote "clean my playlist" thread |
| 6 | Scrobbling that just works, to Last.fm *and* alternatives | r/lastfm threads at 1,951 and 1,867; Metrolist #2217 16 👍; 550-upvote thread when Spotify forced a Last.fm re-auth in 2026 |
| 7 | Deeper listening stats than Wrapped | stats.fm's whole existence; "Wrapped cut a whole month" 755 upvotes |
| 8 | Lyrics for the songs Spotify doesn't have | "I just wanna see the lyrics man😭" 562; Apple shipped offline lyrics |
| 9 | Control over the AI DJ / recommendations input | 2,110 + 1,624 + 15,145 votes; "exclude from taste profile" shipped late 2025 as a partial answer |
| 10 | Multiple speakers at once (party mode) | 8,528 votes, unanswered for years |
| 11 | Hide podcasts from a music app | 8,644 + 5,053 votes |
| 12 | Cross-device handoff that actually continues the queue | 911-upvote Apple thread wishing for exactly Spotify's behaviour; 5,152 votes on default Connect device |
| 13 | A music player that doesn't bloat, nag, or re-layout itself | 2,856 / 1,695 / 1,106 / 682-upvote threads |
| 14 | Lossless without Premium | 1,655 / 1,597 / 1,942 / 951 upvotes around the Sept 2025 launch |
| 15 | Reset the taste profile | 5,568 votes |

The full 46 wants follow, grouped by theme.

---

## 1. Library and collection management

The most-voted block on the entire Community board lives here, and almost none of it is about *listening* — it's about *owning your own library*.

### 1. See who follows my playlist, and who liked it
> **"[All Platforms][Playlists] View all playlist followers/who likes my playlists"** — 26,490 votes, 2,001 comments, status "Live Idea"
> https://community.spotify.com/forum/en/categories/ideas

The single most-voted open idea on Spotify's board, by a factor of 1.7 over the next. Spotify shows a follower *count* and nothing else. **Why Spotify won't:** the data is there but exposing it is a privacy/product risk — it puts names on a social graph Spotify deliberately never built, and it would expose bot-inflated playlist follow counts that labels pay attention to. **Myspoti path:** the web player exposes playlist metadata including follower count but not the follower list; on the personal side, "who liked my playlist" is inferable only for collaborative playlists where member lists are exposed. Realistically: a *derived* view (per-track like markers on collaborative playlists, follower-count trend over time from the web-player payload) is shippable; the names list is not.

### 2. Organise Liked Songs by genre (or any axis)
> **"[All Platforms] Organize Liked Songs by genre"** — 5,478 votes, 723 comments
> https://community.spotify.com/forum/en/categories/ideas

Liked Songs is a single flat list by design. **Why Spotify won't:** genre metadata on Spotify's catalogue is notoriously unreliable outside the top 40% of tracks, and a genre browser would expose how badly. **Myspoti path:** strong. Myspoti already caches track metadata; a genre/BPM/era/artist index over the local library, built from the popularity-weighted artist genres the web player returns, is a pure client-side feature. It also fixes the "thousands of unorganised likes" problem people describe when they clean up playlists:
> **"idea of cleaning playlists old/already boring songs"** — 500 upvotes
> https://reddit.com/r/truespotify/comments/1trzwr5/idea_of_cleaning_playlists_oldalready_boring_songs/

### 3. Custom sort for Liked Songs, and sort by anything
> **"Custom Sort option for Liked Songs"** — Live Idea
> https://community.spotify.com/forum/en/discussion/5602066/custom-sort-option-for-liked-songs
> **"Browse library by Artist/Album/Song"**
> https://community.spotify.com/forum/en/discussion/5422765/browse-library-by-artist-album-song

**Why Spotify won't:** sort order is a server-side playlist property; adding client sorting to a 10,000-item list on a mobile client is work Spotify keeps declining because their answer is "use search". **Myspoti path:** already partially present (playlist editing, queue reorder). A local sort layer over the cached library — date added, release year, BPM, play count, last played — is cheap and is the thing power users actually want.

### 4. Tags and metadata I control
> **"who puts the tags on the song"** — 581 upvotes, r/lastfm
> https://reddit.com/r/lastfm *("Apple Music introduces metadata tags to disclose AI-generated content" — 1,443 upvotes, r/AppleMusic, r/AppleMusic/comments/1q6neio in the same window)*

Listeners want a personal tag layer — "gym", "dinner party", "loud", "skip in shuffle" — independent of Spotify's mood taxonomy. **Why Spotify won't:** their taxonomy is the product (Mood/Genre playlists are a monetised surface), and user tags would compete with it. **Myspoti path:** entirely client-side and genuinely differentiating. Local tags that drive smart filters, and that (see §8) can be exported to a scrobble service.

### 5. Bring back the heart
> **"Bring back the heart button!"** — 5,787 votes, 868 comments
> **"Who Else Misses The Spotify Heart Logo For Liked Songs?"** — 721 upvotes
> https://reddit.com/r/truespotify/comments/1s3sgnw/who_else_misses_the_spotify_heart_logo_for_liked/

Spotify replaced ♥ with a + in 2023 and people still haven't let go. **Why Spotify won't:** the + affordance is how they drive "save to Liked Songs → algorithmic signal"; the heart implied a stronger verb than they want. **Myspoti path:** free win. A heart glyph is a theme/skin decision, not an API one.

### 6. Multiple accounts in one app
> **"Add multiple accounts feature to PC app"** — Live Idea, Apr 2026
> https://community.spotify.com/forum/en/discussion/7404611/add-multiple-accounts-feature-to-pc-app
> **"Allow a user to manage multiple premium accounts"** — Live Idea, Dec 2025
> https://community.spotify.com/t5/Live-Ideas/Allow-a-user-to-manage-multiple-premium-accounts/idi-p/7275957

Household members on separate accounts, one device. **Why Spotify won't:** account switching weakens the per-account ad targeting that the free tier is monetised on, and Duo/Family are the paid answer. **Myspoti path:** a second WebView session profile with its own cookie jar is technically feasible (Myspoti already drives the official web player); the cost is memory and a session-switch UX. Worth a spike, not a commitment.

### 7. Pin more than four things
> **"i pay $5 a month and i cannot pin more than 4 albums?"** — 767 upvotes
> https://reddit.com/r/truespotify/comments/1koloet/why/

**Why Spotify won't:** pin count is a constraining design decision in the home shelf layout, tuned A/B. **Myspoti path:** Myspoti renders its own home from web-player shelves; pin count is Myspoti's own choice. Trivial.

### 8. Remove things from Recently Played / reset the taste profile
> **"Removing items from Recently Played history"** — 5,276 votes, 514 comments
> **"[Profile] Reset Taste Profile / History"** — 5,568 votes, 433 comments

People want to un-teach the algorithm after a breakup, a kids' party, or a shared account. **Why Spotify won't:** deliberate. Taste history is the recommendation engine's training set, and "reset" would hurt the metrics that justify the product. **Myspoti path:** "reset" is impossible server-side, but a *client-side* equivalent is not: an ignore list for tracks/artists plus a local-only mode is the honest 80%. See §11.

### 9. Make Liked Songs shareable
> **"Make 'Liked Songs' playlist shareable"** — 5,235 votes, 327 comments

**Why Spotify won't:** Liked Songs is a database table, not a playlist object; making it shareable would require a duplicate-and-sync model, and it exposes a person's entire taste in one link. **Myspoti path:** "Export Liked Songs as a playlist" or a read-only snapshot — Spotify's own API path (playlist create + add) is available through the web player.

### 10. Show me everything I've downloaded
> **"[Your Library] Show ALL song downloaded for Offline use"** — Live Idea, "at least 180 votes" per the thread's own status banner
> https://community.spotify.com/forum/en/discussion/4876450/your-library-show-all-song-downloaded-for-offline-use

**Why Spotify won't:** low priority; offline state is device-local and the Library tab is a curated surface. **Myspoti path:** with download-source extensions this is a first-class local library. Ship a Downloads view with storage breakdown, sort, and "not in any playlist" filter — see §6.

### 11. Playlist covers and folder images
> **"Ability to Change the Playlist Folder Image"** — 5,138 votes, 359 comments

**Why Spotify won't:** folders were a desktop-only feature for years and only recently arrived on mobile, and folder-level actions such as shuffle-all remain unreliable — the feature is maintained, not invested in. **Myspoti path:** if Myspoti renders folders, folder art is a local asset. Cheap differentiator for the 5,000 people who voted.

---

## 2. Discovery, radio, and control of the algorithm

### 12. Shuffle that doesn't feel broken
> **"Who's bright idea was it to lock shuffle behind premium"** — 840 upvotes
> **"I already got the same 'shuffle' two days in a row"** — 830 upvotes
> **"Should shuffle mode be 100% random"** — 653 upvotes
> **"I think the spotify shuffle mode is just really bad"** — 595 upvotes
> **"Am I being crazy or shuffle is extremely broken?"** — 408 upvotes
> **"Spotify finally updates Shuffle to include fewer repeats"** — 508 upvotes (2025-11)

Four distinct years of complaint, one recurring mechanism: Spotify's shuffle weights toward tracks it thinks you'll finish. **Why Spotify won't:** the weight is a retention optimisation; true random demonstrably increases skips. **Myspoti path:** Myspoti has shuffle and smart shuffle. A third mode — *true uniform random with a novelty decay* — is a client-side ordering decision, and "shuffle this 900-song playlist without repeating what I heard last week" is exactly the complaint above.

### 13. Block an artist, not just "don't play this"
> **"Synced queue on all devices and a 'block this artist' feature 😭"** — 911 upvotes
> https://reddit.com/r/AppleMusic/comments/1r4i8mq/synced_queue_on_all_devices_and_a_block_this/

Asked from the Apple side, about Spotify's model. Spotify partially answered in Oct 2025 with "exclude from your taste profile":
> **"Spotify now lets you exclude specific songs from your algorithm"** — 608 upvotes
> **"TIL: Spotify finally added a feature to ignore certain playlists from influencing your Discover Weekly"** — 287 upvotes

**Why Spotify won't go further:** a hard block shrinks the playable catalogue and collides with label relationships — you can hide an artist from *you*, not from the platform. **Myspoti path:** a client-side hard block is trivial and strict: filter tracks/artists out of every list Myspoti renders, and skip them when the web player queues them.

### 14. An AI filter for the catalogue
Covered in depth at §3 (15,145 votes). Ranked separately because the discovery-side ask ("don't recommend me this") and the labelling-side ask ("tell me what this is") are different products.

### 15. More than one recommendation engine
> **"10+ year Spotify user needs an alternative"** — 568 upvotes, 198 comments
> **"Spotify NEEDS something like this"** (a thread about Apple's automix and animated covers) — 604 upvotes
> https://reddit.com/r/truespotify/comments/1nujmaf/spotify_needs_something_like_this/

People are tired of one algorithm and want to choose the brain. **Why Spotify won't:** the recommendation model *is* the moat; exposing alternatives invites comparison and invites the licensing questions that come with third-party models. **Myspoti path:** this is where the extension system earns its keep — a Home-shelf extension that generates "because you played X" rows from local play history, Last.fm neighbours, or ListenBrainz recommendations. Myspoti already lets extensions supply Home shelves; the missing piece is a documented recommendation-source API.

### 16. Radio that's a real radio
> **"Autoplay: start radio when playlist ends"** — 12 👍 (ViMusic #288)
> https://github.com/vfsfitvnm/ViMusic/issues/288
> **"Radio with ONLY songs we have played/liked"** — ListenBrainz feature-request tag
> https://community.metabrainz.org/tag/feature-request/288

**Why Spotify won't:** radio is a monetised ad surface on free accounts and a Discovery surface on Premium; a user-tunable radio dilutes both. **Myspoti path:** Myspoti already has Live Radio via Radio Browser and full browse APIs. A "radio from my own library, tuned by tag/BPM" mode is a local playlist generator.

### 17. Kill the shuffle-locked-album experience
> **"Why does Spotify hate albums?"** — 270 upvotes
> https://reddit.com/r/spotify/comments/1glxh5a/why_does_spotify_hate_albums/

Album-first listening is treated as a legacy behaviour. **Why Spotify won't:** playlists are stickier than albums and cheaper to personalise. **Myspoti path:** album-centric UI is a design choice Myspoti already leans into (Apple-Music-style collection pages). Worth stating in the positioning copy.

---

## 3. Personalisation, AI, and the trust problem

This is the loudest *new* demand of the last 18 months, and it is negative demand: people want AI **out** of their music, or at least labelled.

### 18. Label and hide AI-generated tracks
> **"Mark / Disable AI Generated Songs"** — 15,145 votes, 2,292 comments, "Live Idea"
> **"Spotify really needs an AI filter already."** — 2,110 upvotes, 157 comments
> https://reddit.com/r/truespotify/comments/1qa2wv9/spotify_really_needs_an_ai_filter_already/
> **"Petition: Disable AI Generated Songs"** — 1,624 upvotes
> **"Found a song i loved. turns out it's AI."** — 752 upvotes
> **"Spotify Deleted 75 Million AI-Generated Tracks – and It's Not Done Yet"** — 634 upvotes

Apple shipped disclosure tags in March 2026 ("Apple Music introduces metadata tags to disclose AI-generated content", 1,443 upvotes), which raised the temperature further. **Why Spotify won't:** they can't reliably detect it (no authoritative field), they're being sued and praised in the same week for how much AI music they host, and a filter would require admitting the volume. **Myspoti path:** a heuristic + community-list filter is very buildable: artist-level signals (upload velocity, distributor fingerprint, Spotify's own "artist appears in AI-playlist" patterns), plus an extension-supplied blocklist. A visible "AI-suspect" badge and a hard hide toggle is probably the single most-demanded non-Spotify feature of 2026.

### 19. Stop adding surfaces to the player
> **"Why does Spotify need this? Like bro, I'm trying to listen to music, not watch porn on your App"** — 682 upvotes, Jul 2025
> https://reddit.com/r/truespotify/comments/1lgj2k3/why_does_spotify_need_this_like_bro_im_trying_to/
> **"PLEASE FOR THE LOVE OF GOD SPOTIFY make your user interface updates actually improve the user experience"** — 250 upvotes
> https://reddit.com/r/spotify/comments/1knaamq/please_for_the_love_of_god_spotify_make_your/
> **"Does anybody actually care?"** — 1,106 upvotes (an image post; the title is the whole message)
> https://reddit.com/r/truespotify/comments/1n7xcvh/does_anybody_actually_care/

The inverse of a feature request, and equally actionable: a large, angry constituency for *not* adding surfaces. **Why Spotify ships anyway:** engagement metrics for new features, and each new surface is a fresh A/B opportunity. **Myspoti path:** product discipline as positioning. Myspoti's home is already shelf-driven; a "quiet mode" that hides AI DJ, Wrapped prompts, and upsell banners is a real feature.

### 20. Reset / retrain the taste profile
> See §1 #8 — 5,568 votes.

### 21. Ask my stats questions
> **"AI Insights"** — 142 votes on stats.fm's board
> https://feedback.stats.fm/p/ai-insights

Genuine demand exists — but note that stats.fm shipped an AI Insights tab and the board immediately filled with removal requests (§7). The lesson is that people want *queryability*, not a chat tab shoved in the navigation.

### 22. Stems: play the vocals, mute the drums
> **"I built a prototype where you can access the individual tracks of a song on Spotify (vocals, drums…)"** — 596 upvotes
> **"Spotify is working on the ability to mix songs"** — 1,305 upvotes, 96 comments
> https://reddit.com/r/truespotify/comments/1mruehw/spotify_is_working_on_the_ability_to_mix_songs/

**Why Spotify won't (yet):** source separation at scale costs compute, and rights holders haven't licensed derivative mixes. **Myspoti path:** not inside the web-player architecture — no sample-accurate DSP access. This belongs in the "not for us" column, and it's worth saying so publicly so people stop asking.

---

## 4. Statistics

### 23. More than one day a year of stats
> **"me today seeing all the 'full year wrappeds' cutting out a whole one twelfth from the said 'full year'"** — 755 upvotes
> **"Spotify wrapped is out. Share your wrap here!"** — 603 upvotes, 988 comments
> **"Wrapped is out!"** — 561 upvotes

Wrapped is a marketing event with a fixed window; stats.fm exists entirely because people want it continuously. **Why Spotify won't:** they ship Wrapped for virality, not for analysis, and detailed history would let people prove things about payouts, catalogue churn, and their own ad exposure. **Myspoti path:** Myspoti already ships listening stats and a year recap. The gap to close is *granularity*: per-track/per-month history retained locally, exportable, with no 12-month truncation.

### 24. Stats that survive catalogue churn
> **"Ongoing catalog improvements affecting stats"** — 174 votes, the most-voted item on stats.fm's board today
> https://feedback.stats.fm/p/ongoing-catalog-improvements-affecting-stats

When Spotify replaces a track ID (remasters, label moves), third-party stats break. **Why Spotify won't:** no stable cross-release identifier exists and it's not their problem. **Myspoti path:** local history keyed by ISRC/title+artist fingerprint rather than Spotify ID. That's a schema decision worth making once, early.

### 25. Streaks, pinned favourites, profile widgets
> feedback.stats.fm roadmap items ("Daily streak", "Favorite track/artist/album — have a pinned track, album and artist on your profile")
> https://feedback.stats.fm/roadmap

**Why Spotify won't:** profile personalisation is a social-graph surface they've been shrinking, not growing. **Myspoti path:** local widgets and a shareable card, both already in Myspoti's wheelhouse (Spotify Code share, home-screen widget).

### 26. Wrapped you can keep
> **"Save and revisit Spotify Wrapped Artist Messages"** — idea, low votes
> **"Allow users to download Wrapped as a full, interactive/live microsite"** — idea, low votes

**Myspoti path:** export the recap as an image/PDF archive, stored with the year. Cheap, and it fits the "own your data" argument that runs through this whole report.

---

## 5. Social

### 27. A friend feed that isn't a broadcast studio
> **"nObOdY CaReS"** — 2,856 upvotes, 343 comments, flaired "Rant" (r/truespotify, Dec 2025, during Spotify's Wrapped-2026 social push)
> https://reddit.com/r/truespotify/comments/1pdwc5e/nobody_cares/
> **"New Spotify feature is doxxing"** — 1,104 upvotes
> https://reddit.com/r/truespotify/comments/1n5yod7/new_spotify_feature_is_doxxing/
> **"Am I the first victim of an ex trying to contact me via Spotify DMs"** — 1,434 upvotes
> https://reddit.com/r/truespotify/comments/1n9d77r/am_i_the_first_victim_of_an_ex_trying_to_contact/

The pattern is consistent across all three: people want to *see what friends are playing* and nothing more. The two negative threads are about finding each other on the app, which is exactly the surface Spotify keeps expanding. **Why Spotify won't:** engagement targets push toward messaging, stories, and profiles. **Myspoti path:** Myspoti already has a friends activity feed (a read-only view of what's playing). Keep it read-only — no DMs, no profiles, no "find friends". That's a positioning gift, and it should be stated in the app.

### 28. Playlist-as-social-object
> **"Make 'Liked Songs' playlist shareable"** — 5,235 votes (§1)
> **"Playlist sharing"** — 15 👍 (ViMusic #523)
> https://github.com/vfsfitvnm/ViMusic/issues/523

**Why Spotify won't:** sharing already exists for playlists; the asks are about *which* collections can be shared. **Myspoti path:** share a rendered playlist card / QR, and keep the collaborative-playlist editing Myspoti already ships.

### 29. Real-time "what my friends are listening to", done right
> Airbuds: 4.3★, 57.2K reviews on Google Play, and a whole cottage industry of Discord/desktop integrations
> https://play.google.com/store/apps/details?id=com.capp.poplive
> **"[Feature Request]: Airbuds Compatibility"** — pear-desktop issue #3310
> https://github.com/pear-devs/pear-desktop/issues/3310

Airbuds is one of the most-installed music-adjacent apps of 2025–26 precisely because Spotify's own friend activity is desktop-only and thin. **Why Spotify won't:** they've been actively *removing* ambient social surfaces for privacy reasons. **Myspoti path:** Myspoti already has a friends activity feed. A home-screen widget showing what friends are playing (and a "listening now" row) is a small extension of something that exists.

### 30. Party mode with a shared queue that free accounts can host
> **"Spotify Party mode"** — Live Idea, May 2025
> https://community.spotify.com/t5/Live-Ideas/Spotify-Party-mode/idi-p/6960164

Jam requires Premium to host (verified in Spotify's help text). **Myspoti path:** the queue and collaborative-playlist machinery already exists; a local "host a queue on my phone, everyone adds via QR" mode works without Spotify's Jam at all. This is the clearest case of *Spotify's paywall creating a Myspoti feature*.

### 31. Playlist transfer between services
> **"My friend has YouTube Music and I have Apple Music… so I made TuneTransit"** — 346 upvotes
> **"The transfer is simple"** — 768 upvotes, r/AppleMusic

People move between services and want their playlists to follow. **Why Spotify won't:** deliberately impossible. **Myspoti path:** import/export as CSV/M3U plus a matched import from a Spotify playlist URL; matching by ISRC against the web-player search is already possible.

---

## 6. Offline, ownership, and local files

The gap widest in *policy* terms, because Spotify's answers here are business decisions, not engineering limits.

### 32. Download on a free account
> Spotify's own help page: *"On the free version, you can only download podcasts."*
> https://support.spotify.com/uk/article/listen-offline/
> **"Download / Pre cache option"** — 55 reactions / 38 👍 (ViMusic #83), the second-most-wanted thing in that repo
> https://github.com/vfsfitvnm/ViMusic/issues/83

This is Myspoti's existing wedge and the reason the project has users at all. **Why Spotify won't:** downloads are the single strongest reason to pay; free-tier offline would collapse conversion. **Myspoti path:** already shipped via download-source extensions. The demand lives in the *unshipped* details — #33 through #37.

### 33. My own storage, my own folder
> **"MicroSD download location"** — 19 reactions / 4 👍 (Metrolist #264, closed)
> https://github.com/MetrolistGroup/Metrolist/issues/264
> **"Change download location"** — 14 reactions / 10 👍 (InnerTune #1220)
> https://github.com/z-huang/InnerTune/issues/1220
> **"Save Downloads to Local Storage instead of Cache"** — 14 reactions / 13 👍 (SimpMusic #186)

**Why Spotify won't:** they don't want files you can find; on Android they use app-private storage for exactly this reason. **Myspoti path:** this is where every alt client has bled users. A downloads directory that survives app uninstall, respects SAF/SD-card selection, and comes with a documented on-disk format is a competitive moat. Note the strategic tension: Myspoti encrypts at rest for legal cover — so the answer is *export*, not "here are raw files" (see #36).

### 34. Let other apps play my downloads
> **"Improvement: bring back ability to access downloaded music from the outside"** — 28 reactions / 16 👍 (InnerTune #1167, closed)
> https://github.com/z-huang/InnerTune/issues/1167
> **"Access to offline downloaded musics in external audio player"** — 17 reactions / 17 👍 (Metrolist #119)
> https://github.com/MetrolistGroup/Metrolist/issues/119

Two of the most 👍'd requests in two separate clients are the same ask: don't lock the files in the app. **Why Spotify won't:** DRM. **Myspoti path:** the legal line matters here. Downloads sourced from user-installed extensions that fetch *from the user's own sources* can plausibly be exported; anything fetched from Spotify's streams must not be. Worth writing down as a product rule now, because it's the first thing power users will demand and the first thing that gets a client banned.

### 35. Storage that doesn't explode
> **"Why is my Spotify taking up so much storage on my phone/ how do I lessen it?"** — 635 upvotes
> https://reddit.com/r/truespotify/comments/1o4vf4f/why_is_my_spotify_taking_up_so_much_storage_on_my/

**Why Spotify won't:** cache is tuned for smooth playback, not for your disk. **Myspoti path:** Myspoti has a media cache and prefetch. Ship a storage panel: cache size, per-playlist download size, "clear cache but keep downloads", auto-evict least-recently-played. Boring, and consistently appreciated.

### 36. Local files that actually work
> **"Add support for songs already on device/local songs"** — 17 👍 (ViMusic #57)
> **"Local files not playing properly within a playlist"** — current community thread, Nov 2026
> https://community.spotify.com/forum/en/discussion/7563416/local-files-not-playing-properly-within-a-playlist
> **"Android: Cannot Add Local Files To Queue"**
> https://community.spotify.com/forum/en/discussion/5897091/android-cannot-add-local-files-to-queue

Spotify's local-file support on Android has been broken in the same ways for years. **Why Spotify won't fix it:** local files don't generate royalties. **Myspoti path:** Myspoti ships local files. The gap is *merging* them with the streamed library — local file shadows the stream for the same track, plays in the same queue, scrobbles the same. That is the feature nobody else has.

### 37. Offline lyrics
> **"[Your Library] Lyrics in offline mode"** — Live Idea
> https://community.spotify.com/forum/en/discussion/5539890/your-library-lyrics-in-offline-mode
> **"iOS 26.2 brings offline lyrics to Apple Music!"** — 1,518 upvotes, 120 comments

**Why Spotify won't:** lyrics are licensed per-territory and per-track; caching them is a licensing negotiation, not a feature. **Myspoti path:** Myspoti's lyric sources are extensions, so *they* can cache. Store fetched lyrics alongside downloaded tracks, and fall back to the local copy when offline. Direct, high-visibility win.

### 38. Cross-device offline sync
> **"Synced queue on all devices"** — 911 upvotes (§12)

**Why Spotify won't:** downloads are per-device by design (10,000 × 5 devices cap exists precisely to bound this). **Myspoti path:** a local export/import (user moves their own download library) is the only legal version. Cheap, niche, useful for phone→tablet.

---

## 7. Lyrics

### 39. Lyrics for the song I'm actually listening to
> **"I just wanna see the lyrics man😭"** — 562 upvotes, r/YoutubeMusic
> **"Is YouTube Music making lyrics a premium exclusive feature?"** — 357 upvotes
> **"Real-time lyrics on YouTube music app"** — 270 upvotes
> **"Why would you hide the lyrics there"** — 226 upvotes

Musixmatch licensing means huge swathes of catalogue have no lyrics, and Spotify's answer is silence. **Why Spotify won't:** licensing cost/coverage; they show "Lyrics aren't available for this song" and move on. **Myspoti path:** multiple lyric sources via extensions is already shipped — the residual gap is *fallback quality*: when the primary source misses, silently chain to the next, and cache the result. Also worth shipping: a "no lyrics found — report/submit" path into the extension ecosystem.

### 40. Word-level sync as the default
> **"Is this new? Word to word lyric synchronization"** — 27 upvotes
> **"Enhance Lyrics View with Smoother Animations and Custom Fonts"** — 13 reactions / 8 👍 (Metrolist #1052)

Myspoti already ships word-by-word. **Myspoti path:** this is a *marketing* asset more than an engineering one — almost no competitor has karaoke-grade sync on Android. Put it in the store listing.

### 41. Meanings, annotations, and translations without leaving the player
> Genius integration exists in Myspoti (song meanings, line annotations). The demand signal is Asian-market lyric translation: Myspoti already ships translation and romanization.

**Why Spotify won't:** Genius-powered "Behind the Lyrics" was retired years ago and Spotify now runs its own licensed lyric provider; translations are licensed per-market, so coverage is patchy. **Myspoti path:** already there; extend to per-line translation caching offline.

---

## 8. Statistics-adjacent: scrobbling

Split out because it is the most *persistent* ecosystem demand and the least risky thing to build.

### 42. Scrobbling that doesn't break
> **"Important: changes to Spotify scrobbling - you'll need to reconnect the application!"** — 550 upvotes, r/lastfm
> **"Last.fm with Spotify changes in a nutshell"** — 1,046 upvotes
> **"How likely is this BTS drama…"** — 664 upvotes (on scrobble integrity)
> **"They've done it! Botted scrobbles are no longer being accounted for…"** — 914 upvotes

Every Spotify-scrobbling change produces a several-hundred-upvote thread. **Why Spotify won't:** scrobbling is a third-party crutch that competes with their own stats product, so they treat the integration as a courtesy. **Myspoti path:** native scrobbling with a real queue — offline buffer, retry, edit-before-send, "scrobble at 50% or 4 min". Myspoti is *the player*, so it can time scrobbles correctly, which no web-player scraper can.

### 43. Last.fm *and* the open alternatives
> **"Integrate libre.fm and ListenBrainz alongside last.fm for music tracking"** — 19 reactions / 16 👍 (Metrolist #2217)
> https://github.com/MetrolistGroup/Metrolist/issues/2217
> ListenBrainz feature-request tag: "Radio with ONLY songs we have played/liked", "Include genre and album's date/year in scrobble payload"
> https://community.metabrainz.org/tag/feature-request/288

**Why Spotify won't:** no incentive; they'd rather own the data. **Myspoti path:** one scrobble-dispatch layer, N sinks: Last.fm, Libre.fm, ListenBrainz, Maloja, a local CSV, a webhook. This is the kind of thing extension authors will build once the hook exists — a documented `onScrobble` extension event is the whole feature.

### 44. My listening history, exportable
> **"How many of y'all remember adding CDs and MP3s to your iTunes, then manually fixing the artwork…"** — 776 upvotes (nostalgia for ownership of metadata)
> **"Just hit a million scrobbles. Only took 19 years."** — 542 upvotes

**Why Spotify won't:** the 30-day online requirement for downloads exists *"so Spotify can collect play data to compensate artists"* (their words) — history export cuts against that. **Myspoti path:** export JSON/CSV of everything Myspoti played, with track metadata. Trivial, and it feeds #24.

---

## 9. Audio quality and DSP

### 45. Lossless without paying for it
> **"It's official: LOSSLESS IS HERE!"** — 1,655 upvotes, 571 comments
> **"Lossless arrives on Spotify Premium… many years later"** — 1,597 upvotes
> **"Spotify considers charging $6 extra for Lossless Audio, something Apple Music includes for free"** — 1,942 upvotes
> **"So basically listening to lossless on Android is pointless?"** — 983 upvotes
> **"I'm John, engineering manager at Spotify. I helped develop the Lossless feature. AMA!"** — 1,212 upvotes

Lossless launched 10 Sept 2025, up to 24-bit/44.1 kHz FLAC, Premium only. **Why Spotify won't give it to free:** it's the newest, cleanest upsell lever they have. **Myspoti path:** hard-limited — the web player serves what the account is entitled to, and free accounts top out at AAC 256. Be honest about that in the roadmap; the *honest* adjacent feature is better DSP (below).

### 46. Equaliser presets per device
> **"[All Platforms][Other] Multiple equalizer presets for different devices"** — Live Idea
> https://community.spotify.com/forum/en/discussion/5171012/all-platforms-other-multiple-equalizer-presets-for-different-devices
> *"I would really love it if you added the ability to add custom Spotify presets. I use different custom equalizers for different speakers/headphones and it always gets frustrating having to change it every time."*
> **"Different Equalizers for Different Audio Devices"** — Live Idea
> https://community.spotify.com/t5/Live-Ideas/Different-Equalizers-for-Different-Audio-Devices/idi-p/7395528

**Why Spotify won't:** their EQ is a single global toggle that has barely changed in years — presets and per-device profiles have never appeared. **Myspoti path:** Myspoti has a 10-band EQ. Auto-switching the profile by output route (Bluetooth device name / wired / speaker) is a small Settings feature with an outsized perceived quality jump.

### 47. Crossfade everywhere, and gapless that's actually gapless
> **"iOS 17 adds crossfade to Apple Music"** — 1,173 upvotes

**Why Spotify won't:** timing-accurate crossfade needs control of the audio pipeline, which their mobile architecture makes awkward — which is why mobile crossfade arrived years after desktop. **Myspoti path:** crossfade and gapless policy already ship; the gap is *quality* at the seam. Worth measuring and publishing latency numbers.

### 48. Concert-level loudness control
> Myspoti ships BS.1770-4 loudness normalisation. The recurring Reddit theme underneath is "lossless on Android is pointless" (983) — Bluetooth codec and loudness dominate perceived quality far more than bitrate.

**Myspoti path:** already ahead. Add a per-output profile: normalisation target, "night mode" dynamic compression for headphones, and a documented explanation of why 256 AAC over LDAC is fine. Educational content is a feature here.

---

## 10. Podcasts and audiobooks

### 49. Hide podcasts from a music app
> **"[All Platforms][Podcasts] Option to disable or hide podcasts entirely"** — 8,644 votes, 1,731 comments
> **"[Mobile][Other] Remove or manage 'Your top podcasts' from mobile home screen"** — 5,053 votes, 495 comments

The second-biggest non-playlist cluster on the board, and it's pure subtraction. **Why Spotify won't:** podcast inventory is a strategic hedge against music royalties; removing it from Home would hurt their own numbers. **Myspoti path:** a library-type toggle (music / podcasts / audiobooks / all) that filters every surface. Myspoti already separates podcast and audiobook players, so this is UI gating, not plumbing.

### 50. Podcast controls that match podcast listening
> **"Podcast seek controls on phone and Android Auto: skip forward/backward by seconds instead of changing episodes"** — open (Metrolist #4514)
> https://github.com/MetrolistGroup/Metrolist/issues/4514
> **"bookmarks for podcasts"** — idea
> https://community.spotify.com/forum/en/categories/ideas

**Myspoti path:** Myspoti has ±15s, speed, mark-played, chapters. Remaining: bookmarks with timestamps, per-show speed memory, and "resume exactly where I stopped on another device".

### 51. Audiobook <-> text sync
> Spotify shipped **Page Match** (Feb 2026) to sync a physical book with its audiobook
> https://newsroom.spotify.com/2026-02-05/page-match-how-to/
> and users still report cross-device audiobook progress problems
> https://community.spotify.com/forum/en/discussion/7277939/audiobook-sync

**Why Spotify won't go further:** audiobook entitlements are a separate marketplace (15 hours/month model); deep sync isn't monetisable yet. **Myspoti path:** reliable cross-device position sync via a local export and per-chapter progress UI. Modest but real.

---

## 11. UX, accessibility, and trust

### 52. A light mode
> **"[All Platforms] Light Mode option"** — 6,686 votes, 812 comments
> Verified: as of Nov 2026 there is still no native light mode anywhere in Spotify
> https://deus-soft.com/blog/spotify-light-mode/

**Why Spotify won't:** brand identity is black; and dark UI increases session length. **Myspoti path:** Myspoti already ships two player looks and an app font picker. A real light theme is a colour-token exercise.

### 53. Let me choose what the app opens to
> **"[All Platforms] Customize Start Screen"** — 15,207 votes, 1,749 comments

The #2 idea on the board. **Why Spotify won't:** home is the ad and algorithm surface; letting you open to Library removes the impression inventory. **Myspoti path:** trivially shippable and it is a direct proxy for "I don't want your home page". Myspoti's home is its own — a start-screen preference is a ten-line setting.

### 54. Two-factor authentication
> **"[All Platforms][Other] 2-Factor Authentication"** — 9,003 votes, 934 comments

**Why Spotify won't:** friction on login, and account takeover isn't costing them enough. **Myspoti path:** cannot add 2FA to Spotify's OAuth — but can add a local app lock (biometric/PIN) protecting the signed-in session on a shared phone. That satisfies the *actual* worry (someone opening my app) even though it isn't the literal ask. Say so plainly.

### 55. Accessibility that doesn't regress
> **"Accessibility: Major issue, can't navigate playlist view with…"** — community, Feb 2025
> https://community.spotify.com/t5/Desktop-Windows/Accessibility-Major-issue-can-t-navigate-playlist-view-with/td-p/6702404
> AppleVis: **"Spotify no longer reads descriptions of playlists?"**, **"Current accessibility issues on Spotify For iOS"**
> https://applevis.com/forum/ios-ipados/current-accessibility-issues-spotify-ios

VoiceOver/TalkBack users report playlists without readable names or descriptions. **Why Spotify won't:** accessibility work loses to redesign work in prioritisation. **Myspoti path:** Compose gives good semantics for free but they erode silently. A CI accessibility check (TalkBack pass on the core 10 screens) is the real deliverable.

### 56. Comfortable tap targets and no accidental navigation
> **"This part of the UI is MADDENING"** — 765 upvotes, r/AppleMusic (the same complaint shape appears for Spotify in the threads above)
> https://reddit.com/r/AppleMusic/comments/1r3us2e/this_part_of_the_ui_is_maddening/
> **"Genuinely so tired of the greed from every streaming service in existence"** — 1,517 upvotes, 496 comments
> https://reddit.com/r/AppleMusic/comments/1vn3bbw/genuinely_so_tired_of_the_greed_from_every/
> **"why would anybody need three different buttons to edit a playlist"** — 589 upvotes
> https://reddit.com/r/truespotify/comments/1kov1nx/why_would_anybody_need_three_different_buttons_to/

**Why Spotify won't:** every surface is A/B tested for engagement, and the winning variant is rarely the calm one. **Myspoti path:** already a differentiator — the original player look is calm, and playlist editing is one flow. Keep the "no upsell" promise visible.

### 57. Widgets and lock screen
> **"Widgets"** — 37 👍 (ViMusic #234)
> **"Music widget"** — 26 reactions / 17 👍 (Metrolist #649)
> **"Adding a like button to the notification miniplayer"** — 9 👍 (OuterTune #196)

**Myspoti path:** already ships a widget, lock screen, and notification. The residual asks are granular: configurable widget sizes, a "like in notification" action, and a Now Playing that matches the in-app theme.

### 58. Big-screen and remote navigation
> **"Better Android TV support (navigation with a remote)"** — 12 reactions / 11 👍 (Metrolist #572)
> **"Support fcast"** — 12 👍 (Metrolist #1160)
> **"[Partnership] Spotify for Nintendo Switch"** — 10,896 votes
> **"[LightOS] Support Lightphone 2"** — 4,940 votes

**Why Spotify won't:** console and e-ink partnerships need commercial deals. **Myspoti path:** Myspoti already ships Android TV (leanback) — the gap is *remote usability* (D-pad path to any track within 4 presses) and Chromecast/fcast polish. Console is out of scope; the 10,896 votes there are simply unservable, which is worth saying.

### 59. App size and battery
> **"Why is my Spotify taking up so much storage on my phone/ how do I lessen it?"** — 635 upvotes
> https://reddit.com/r/truespotify/comments/1o4vf4f/why_is_my_spotify_taking_up_so_much_storage_on_my/

**Myspoti path:** preload the WebView once, measure cold-start, publish the number. A lighter APK than Spotify's is a legitimate talking point for a GPL client — and the storage complaint above is the same one Myspoti's download cache will generate if it isn't instrumented from day one.

---

## 12. Cross-device

### 60. Play on several speakers at once
> **"[Connect] Multiple Speakers / Devices simultaneously"** — 8,528 votes, 1,103 comments

Whole-house audio without buying into Sonos. **Why Spotify won't:** their multi-room story is deliberately licensed (Sonos, Google, Amazon) — free multi-room destroys those partnerships. **Myspoti path:** not inside the web player (one Spotify Connect session per account). The honest workaround: independent playback per device via each device's own session, coordinated by Myspoti — technically possible because each device has its own WebView, and Spotify allows multiple active sessions on different accounts only. Realistically: it's a "two devices, one account, take turns" problem. Say no publicly rather than half-ship it.

### 61. Pick the output device by default
> **"[Desktop] Select default sound device for Spotify Connect"** — 5,152 votes, 654 comments

**Why Spotify won't:** Connect device selection is ephemeral by design. **Myspoti path:** remember last-used Connect target and offer a one-tap "resume on TV" from the player.

### 62. Handoff that continues the queue
> **"The one Continuity feature Apple still refuses to add to Music in 2026"** — 1,662 upvotes
> **"Synced queue on all devices and a 'block this artist' feature"** — 911 upvotes

People describe Spotify's behaviour as the thing Apple lacks — *"With Spotify I can play music on my Xbox or PlayStation and control it through the Spotify app on my phone"* (822 upvotes). **Why Spotify won't:** they already ship it, roughly. **Myspoti path:** make it *reliable* — a persistent "continue on…" affordance and a queue that survives app death. This is a quality-of-implementation advantage, not a new capability.

### 63. Car integration that isn't abandoned
> **"Car Thing DISCONTINUED with no refund option. Absolute scumbags."** — r/spotify, Dec 2024
> **"Soon to be a year since the discontinuation and I'm still happily using the original firmware"** — r/CarThing
> https://www.reddit.com/r/CarThing/comments/1noqp7n/soon_to_be_a_year_since_the_discontinuation_and/

Spotify bricked hardware people paid for. **Why Spotify won't:** hardware was a failed experiment; they shut it down. **Myspoti path:** Android Auto is already shipped. The durable lesson is the *trust* argument for an open client — "your hardware keeps working because the client is open" — which belongs in positioning, not the roadmap.

### 64. Native HomePod / console / platform builds
> **"[iOS] Implement Native HomePod Support"** — 6,845 votes, 1,897 comments
> **"[Partnership] Spotify for Nintendo Switch"** — 10,896 votes

Not addressable by an Android client. Included because it shows how much of Spotify's top-voted demand is *commercial partnership*, i.e. permanently unservable — which sharpens where Myspoti should not compete.

---

## 13. Would never be allowed (piracy-adjacent)

Included because this is where the largest silent demand sits, and Myspoti needs an explicit policy line rather than drift.

### 65. A Premium-unlocked Spotify
> xManager / ReVanced / EeveeSpotify exist entirely to bypass account entitlements; Spotify actively blacklists patched clients within days
> https://github.com/TheWinner02/ReVancedXposed_Spotify

**Never.** Myspoti signs into the user's own real account with real entitlements. Any "unlock Premium" path ends the project.

### 66. Download the Spotify catalogue
> Community and Reddit both carry steady demand for "download anything, anywhere". Spotify's entire licensing model forbids it; the 2025 library-leak story (768 upvotes) shows how totemic it is.

**Never** for Spotify's streams. Myspoti's existing answer — download-source extensions that fetch from *the user's own configured sources* — is the right line, and it must stay explicit that Myspoti does not fetch Spotify audio.

### 67. Play YouTube as a fallback when Spotify lacks a track
This is the Spotube/ViMusic/Metrolist model, and it's why those apps have millions of users: an enormous amount of music simply isn't on Spotify.
> **"My friend cancelled his subscription today because of the unavailability of a lot of his favourite songs"** — 778 upvotes
> **"YouTube Integration"** — 37 reactions / 7 👍 (InnerTune #1409)

**Why Spotify won't:** they can't — they don't have the rights. **Myspoti path:** the grey-but-user-controlled version already exists in the extension system (audio-source extensions). The product decision is *labelling*: a "local/alternate source" badge so nothing looks like it came from Spotify. Keep the extension ecosystem's sandbox and the "user-supplied sources" framing.

### 68. Skip non-music segments (SponsorBlock-style)
> **"Sponsorblock: Skip option sponsorship/advertisement/intro part of songs"** — 27 reactions / 10 👍 (Metrolist #601)
> **"Integrate SponsorBlock to Skip Non-Music Segments"** — 17 reactions / 10 👍 (OuterTune #680)

**Why Spotify won't:** they *sell* those segments (podcast ads). **Myspoti path:** Myspoti already removes Spotify's ad breaks on free accounts, which is its core value. Extending that to podcast ad segments is a boundary decision, not a technical one — recommend: no, and keep the line at Spotify's own ad breaks.

---

## The three loudest themes with the widest gaps

Vote totals alone would point only at library management. Weighting by *can Myspoti close it* gives a different and more actionable three.

**1. Ownership: offline, local files, and export (§6, §8).** Loudest because it's structural: free accounts cannot download at all (Spotify's own help page), Premium caps at 10,000 tracks across 5 devices and requires going online every 30 days, and the biggest 👍 clusters in the whole FOSS ecosystem are "give me my files back" (InnerTune #1167, Metrolist #119, ViMusic #83). Spotify can't move here — offline is the paywall. Myspoti already has the pieces (extension-supplied downloads, local files, media cache, encrypted at rest) and is missing the *finish*: external folder access, storage accounting, local-file/stream merging, offline lyrics, and export. This is where the product is strongest and the story is cleanest.

**2. Library control: tags, sorting, genre, and the taste profile (§1, §3).** The single biggest democratic signal in this research — 26,490 votes on playlist followers, 15,207 on start screen, 15,145 on AI labelling, 5,478 on genre organisation, 5,568 on resetting taste. Spotify's refusal is consistent: their taxonomy and their algorithm are the product. Every one of these is a *client-side* feature for Myspoti, because Myspoti renders its own library from web-player data. Building a real local index — tags, BPM/era, play counts, custom sort, "reset" via ignore lists — converts the loudest vote block into shipped features at low risk.

**3. Trust: AI labelling, no-nag UI, and scrobbling integrity (§3, §10, §8).** The 2026 pattern is that the most upvoted *negative* demand is anti-AI and anti-surface. A 15,145-vote idea, a 2,110-upvote thread, an Apple feature that made headlines, and stats.fm's board drowning in "remove the AI tab" requests are one phenomenon: people no longer trust the app to be a music player. Myspoti's intersection is narrow and credible: an AI-suspect badge and filter, a quiet mode, no upsell surface, and scrobbling that reaches the service of the user's choice without breaking every six months. Cheap to build, hard for Spotify to copy, and it maps exactly onto the GPL/open-client identity.

Where *not* to build: true multi-room audio (needs Spotify-side sessions), lossless on free (needs entitlement), stems (needs sample-accurate DSP), and anything that unlocks Premium. Those four account for roughly 25,000 votes that Myspoti cannot serve, and saying so publicly is worth more than a vague roadmap.

---

## Appendix: sources

- Spotify Community Ideas board, all-time Popular, captured 2026-12-03 — https://community.spotify.com/forum/en/categories/ideas
  (vote counts as displayed: playlist followers 26,490; start screen 15,207; AI songs 15,145; Switch 10,896; 2FA 9,003; hide podcasts 8,644; multiple speakers 8,528; HomePod 6,845; light mode 6,686; heart 5,787; reset taste 5,568; genre 5,478; recently played 5,276; Liked Songs shareable 5,235; default Connect device 5,152; folder image 5,138; top podcasts 5,053; Lightphone 4,940)
- Spotify help, "Listen offline" — https://support.spotify.com/uk/article/listen-offline/
- Spotify help, "Start or join a Jam" — https://support.spotify.com/us/article/jam/
- Spotify newsroom, lossless launch 2025-09-10 — https://newsroom.spotify.com/2025-09-10/lossless-listening-arrives-on-spotify-premium-with-a-richer-more-detailed-listening-experience/
- Spotify newsroom, Page Match 2026-02-05 — https://newsroom.spotify.com/2026-02-05/page-match-how-to/
- Reddit, 962 top posts 2023–2026 across r/spotify, r/truespotify, r/AppleMusic, r/YoutubeMusic, r/Deezer, r/lastfm, r/androidapps, r/fossdroid, r/sideloaded (scores as archived)
- GitHub issue reactions: MetrolistGroup/Metrolist, maxrave-dev/SimpMusic, z-huang/InnerTune, OuterTune/OuterTune, vfsfitvnm/ViMusic
- stats.fm feedback board — https://feedback.stats.fm/
- ListenBrainz feature-request tag — https://community.metabrainz.org/tag/feature-request/288
- AppleVis accessibility threads — https://applevis.com/forum/ios-ipados/current-accessibility-issues-spotify-ios
