# Apple Music, as a product and a design system

Research written 7 December 2026, for the Immersive look. Scope: Apple Music on iPhone from iOS 26
(September 2025) through iOS 27.2 (December 2026), read as *two* things at once — a competitor's
information architecture, and Apple's own showcase app for Liquid Glass. `docs/MOTION.md` already
covers Apple's motion model, the spring numbers and the frame budget; this document does not repeat
it, and points back to it where the two meet.

Every Apple claim is cited to a HIG page, an Apple support guide, an Apple newsroom/feature list, a
WWDC session, or a named review. Where I am reading a screenshot or a widely-reported change rather
than documentation, the sentence says **INFERENCE**. Where I describe Myspoti's own code, the file
and line are named so the claim can be checked.

## The short answer

Apple Music is the most conservative app Apple ships. It has five tabs, one sheet, two entry points
to playback (mini player, Now Playing) and almost no bespoke motion. What changed in 2025–26 is not
its structure but its *ground*: Liquid Glass on the functional layer, and, from iOS 26.4, artwork-
derived colour washes behind album, playlist and (from iOS 27) artist pages, with text kept strictly
white or black ([bzamayo](https://bzamayo.com/ios-26-new-album-page-design-music)).

Myspoti has already copied most of that structure, often more literally than expected: the floating
glass tab bar with a detached Search button, the mini player that folds inline beside a pill, the
queue with "next from" and autoplay, tap-a-line lyrics with translation and romanisation, artwork
mesh gradients, AutoMix, crossfade, a sleep timer. The remaining gap is not a missing screen. It is
a set of *behavioural* details — what the folded chrome does, what a scrub means, what a sheet's
edges look like, what the second line under a title opens — plus one structural piece of coverage:
the artwork wash does not reach artist pages, and the accessibility appearance settings Apple has
put a system slider behind do not exist here as a first-class mode.

Of the 22 recommendations below, **7 are structural and 15 are polish**; thirteen of them are an S,
and the single largest change to the app's look (artist-page washes) is one Apple itself shipped only
this autumn.

---

## 0. What Myspoti already does

The ranking in section 6 is built on top of this table. Anything listed here is *not* recommended
again; the point of the exercise is the delta.

| Apple Music behaviour | Where Myspoti has it | Verdict |
|---|---|---|
| Floating glass tab bar; Search detached as its own circle; bar minimises on scroll | `shell/ImmersiveTabBar.kt:201` (`Home`, `Library`, `Search`), `shell/ImmersiveChrome.kt:58` (fold at `FOLD_DISTANCE = 32.dp`) | At parity in shape |
| Mini player as the bar's accessory, inline when minimised | `shell/ImmersiveChrome.kt:196-260` (mini placed in the inline slot), `player/ImmersiveMiniPlayer.kt:88` | Shape at parity, behaviour not (item 2) |
| Now Playing as a sheet that grows out of the mini player and drags down to dismiss | `ui/navigation/PlayerSheet.kt:37-92`, `player/ImmersivePlayerOverlay.kt`, `player/ImmersivePlayer.kt:192` (`dragToClose`) | At parity, with a narrower grab area (item 11) |
| Swipe the artwork/title sideways to change track | `player/ImmersivePlayer.kt:229` (`swipeToChangeTrack`), `player/ImmersiveMiniPlayer.kt:215` | At parity (Apple added it in iOS 26.1 — [Macworld](https://www.macworld.com/article/2918525/apple-music-finally-gets-a-swipe-gesture-to-change-tracks-and-ive-never-been-happier.html)) |
| Previous restarts the song if past ~3 s, else goes back | `di/SongPlayer.kt:2103-2110` (`getCurrentPosition() <= 3_000`) | At parity |
| Queue with now-playing row, "next from <context>", autoplay section, clear, drag-reorder | `lyrics/ImmersiveQueuePanel.kt:288-366`, `lyrics/QueueDragMath.kt` | At parity |
| Library sort, pinning, folders, drag-reorder | `screens/ImmersiveLibraryScreen.kt:174-196`, `:532`, `:704` | At parity (MacStories notes Apple caps pins at six — [MacStories](https://www.macstories.net/stories/ios-and-ipados-26-the-macstories-review/15/)) |
| Time-synced lyrics, tap a line to seek, translation, romanisation | `lyrics/ImmersiveLyricsPanel.kt:223-269`, `:1224` | Exceeds Apple (word timing, `KaraokePanel`) |
| AutoMix, crossfade, sleep timer | `automix/`, `di/CrossfadeRamp.kt`, `sheets/ImmersiveSleepTimerSheet.kt` | At parity; sleep timer exceeds Apple, which has none natively |
| Search: categories, recents, suggestions, top result | `screens/ImmersiveSearchScreen.kt:224`, `:425`, `:650`, `screens/ImmersiveSearchBrowse.kt` | Shape at parity, recents semantics differ (item 14) |
| Artwork-derived colour behind album and playlist pages | `screens/ImmersiveContextScreen.kt:187` (`ApplePagesPref`), `ImmersiveContextScreenParts.kt:442` (`ApplePageWash`) | At parity for albums/playlists only (item 1) |
| Liquid Glass with a lens, a speckular rim, a shadow, and a flat-frost fallback below Android 12 | `shell/ImmersiveGlass.kt:64-73` (`GlassPath.LENS` / `LIVE_BLUR` / `FROST`) | At parity in material |

---

## 1. Information architecture and navigation

### 1.1 Five tabs, and why the number matters

Apple Music carries Home, New, Radio, Library and Search (INFERENCE from the app itself: Apple does not document another app's tab set; the HIG only states the rules). The HIG's rule is the opposite of
specialisation: "**Use the appropriate number of tabs required**… it's generally easier to navigate
among fewer tabs", and "**Avoid overflow tabs**" ([HIG Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars)).
Music runs at the ceiling of what an iPhone tab bar holds because its five sections are genuinely
different *kinds* of object: a feed, a release schedule, live broadcast, your own library, a query.

Myspoti runs three tabs — `Home`, `Library`, `Search` (`shell/ImmersiveTabBar.kt:201`) — with Search
already detached into its own circle, which is the iOS 26 shape for a bar with an accessory. Home
absorbs New Releases (`Routes.NewReleases`), Radio (`Routes.LiveRadio`), Recap, Friends and the
category pages as ordinary destinations. That is defensible: one fewer top-level object, and the
floating pill stays the width it is. The cost is that radio — the one Apple section that is
*broadcast*, not browsing — has no home in the bar and no persistent entry, which matters more here
than on iOS because a radio session is the natural fallback when the Spotify account has nothing to
say. See item 18.

### 1.2 The tab bar as an accessory host

This is the single most precise piece of IA documentation Apple has ever written about Music, and it
is in the HIG:

> "For tab bars with an attached accessory, **like the MiniPlayer in Music**, you can choose to
> minimize the tab bar and move the accessory inline with it when a person scrolls down. A person can
> exit the minimized state by tapping a tab or scrolling to the top of the view."
> — [HIG Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars)

So the mini player is not a floating thing that happens to sit near the tab bar. It is the tab bar's
*accessory*, a system concept with its own API surface (`TabViewBottomAccessoryPlacement`). The
consequences Apple documents:

- scrolling down folds bar and accessory together, into one inline row;
- a tap on any tab, or a scroll back to the top, restores both;
- inside the inline row, Music *drops* the accessory's transport controls (WWDC25 284, "minimize the
  tab bar and move the accessory inline with it"; recorded in [MOTION.md](../MOTION.md) §4).

Myspoti implements the fold as one laid-out row (`shell/ImmersiveChrome.kt:196-262`): the tab group
scales into a 56 dp pill, and the mini capsule is measured from the pill's edge to the screen edge
(`miniWidth = lerp(width, width - inlineX - inset, p)`). It keeps everything — cover, two lines of
text, play/pause, next — squeezed into the remaining width. That is the one place where the
implementation is *more* than Apple rather than less, and it is why the folded bar feels crowded on a
small phone (item 2).

Apple also hides the bar entirely on a keyboard (Myspoti does: `WindowInsets.ime` check,
`ImmersiveChrome.kt:172`) and on the player itself (Myspoti does: `tabs.fullScreen`, `:170`).

### 1.3 The Now Playing presentation

Apple's Now Playing is a **sheet**, not a pushed page, and that choice does three jobs: it keeps the
tab context alive underneath, it gives the close gesture a physical direction (down), and it lets the
player carry its own presentation chrome. Apple's own guide to the controls is explicit about the two
entry points:

> "You can play and control music in the Music app in two different ways — the MiniPlayer and the
> Now Playing screen. … Swipe left or right across the title of a track in the MiniPlayer or the Now
> Playing screen to navigate between tracks."
> — [Apple Support: Use the music player controls on iPhone](https://support.apple.com/en-tm/guide/iphone/iph676daac9b/ios)

Two details in that page are worth stealing as *behaviour contracts*:

1. **The credits are navigation.** "Navigate to the artist, album, or playlist: Tap the artist name
   below the song title, then choose an option." Myspoti already does this: the title opens the album
   (`player/ImmersivePlayer.kt:942`), the artist line opens the artist (`:974`), and the credit line
   resolves per-artist taps (`rememberArtistCredit`).
2. **Every transport glyph has a second gesture.** "Go back to the beginning of the song. Tap again
   to play the previous song… **Touch and hold to rewind** through the current song." Myspoti has the
   tap behaviour and not the hold (item 3).

The Now Playing *surface* in iOS 26 is documented by Apple's own feature list: "When you tap album art
from a music app like Apple Music, you'll see immersive, **animated album artwork that interacts
beautifully with the glass of the playback controls**" ([All new features in iOS 26, PDF](https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf)).
That sentence is the whole design brief of the screen: artwork is the content layer and it may move;
the controls are a glass functional layer above it; the two are meant to interact optically, which is
why a full-bleed sleeve under glass circles is the Apple arrangement and a card on a wash is the
second-best reading. Myspoti has both (`AppleMusicPlayer` — card on wash; `FullBleedImmersivePlayer`
— sleeve as page), plus a third legacy arrangement.

### 1.4 Queue

Apple's queue is a flat list with five affordances, and the web guide spells them out: a **Clear**
button at the top, an **AutoPlay** toggle that appears in the header when on, **drag to reorder**,
**Play Next** (top) versus **Play Later** (end) from any item's menu, and removal per row
([Apple Support: Queue up your songs](https://support.apple.com/guide/music-web/queue-up-your-songs-apdm275ada6c/web)).
The iOS sheet adds swipes and puts the currently playing row, with its own controls, above the
heading.

Myspoti's queue matches item for item (`lyrics/ImmersiveQueuePanel.kt:288` now-playing,
`:332` "next from <context>", `:354` autoplay heading, `:311` clear, drag via `QueueDragMath`), and
goes further with autoplay rows that render differently from queued rows. The one Apple idea missing
is the *return path*: Apple's queue lives in the player, so you never leave it; ours lives both in the
player and as `Routes.Queue`, and the standalone page has no way back to the playlist that filled it.
Item 10 fixes that with the header we already print.

### 1.5 Library organisation

Apple's library is a *table*, not a feed: sort order and view mode live in the toolbar; "Pinned"
items float above the alphabetical run; playlists can live in folders. iOS 26 added **Music Pins** —
"Elevate your most-loved music to the top of your library for easy access" ([iOS 26 feature list](https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf))
— and MacStories' review adds the constraint that shaped it: "My only complaint about pins in Apple
Music is that I can't set more than six" ([MacStories](https://www.macstories.net/stories/ios-and-ipados-26-the-macstories-review/15/)).

Myspoti has all of it, with folders as real rows (`entry.isFolder`, `ImmersiveLibraryScreen.kt:488`)
and reorder that refuses to move anything above the pinned block (`:599`). Nothing to import here
except one idea from the *pin cap*: a small, bounded set of shortcuts is a design decision, not a
limitation. If our pins are unbounded, the top of the library slowly becomes another library.

### 1.6 Home

Apple's Home is a set of horizontal shelves — New Releases, Top Charts, Made for You, Recently
Played, plus editorial — each with a "See all" that opens the collection page, and the whole feed is
*ordered by freshness* rather than by recency of use. iOS 27 added a weekly **Friends** playlist
("The best of what your friends are listening to. Updated every Thursday", quoted in
[9to5Mac](https://9to5mac.com/2026/09/18/apple-music-in-ios-27-five-new-features-iphone/)) and three
extra-large Home Screen widgets (Recently Played, Recommendations, Top Charts).

Myspoti's Home uses the same shape — `SectionHeader` with an optional "See all"
(`components/ImmersiveSections.kt:78-113`), `ImmersiveShelfRow` — plus facet chips
(`screens/ImmersiveHomeChips.kt`). The lesson to take is not a shelf but a *cadence*: Apple's Home
changes because something shipped this week, not because you listened. That is closer to our
`NewReleases` page than to our Home, and it is the argument for keeping New Releases reachable in one
tap from Home rather than three.

### 1.7 Search

The HIG's searching page is short and all of it applies:

> "**Provide suggestions to make searching easier.** When you display a person's recent searches
> before they start typing or offer predictive search suggestions while they're typing, you can help
> people search faster and type less." … "**Take privacy into consideration** before displaying search
> history. … provide a way for people to clear it."
> — [HIG Searching](https://developer.apple.com/design/human-interface-guidelines/searching)

Apple Music's search screen is: a field that takes the whole bar on focus, a grid of coloured
category tiles before typing, recent *queries* with per-item removal and a clear-all, live
suggestions while typing, and results grouped with a **Top Result** card first.

Myspoti has the tiles (`screens/ImmersiveSearchBrowse.kt`, with a real duotone filter rather than a
flat blob), suggestions (`ImmersiveSearchScreen.kt:425`), the top-result card (`:650`) and recents with
removal and clear-all (`:224-234`). The one divergence is what a recent *is*: ours records opened
*items* ("Recents are the items opened from results, not the typed queries", `:127`), which is a
useful browse history but a worse completion aid. Apple keeps both, and so should we (item 14).

### 1.8 Radio, podcasts, classical

Apple keeps three products apart on purpose. Podcasts is its own app; **Apple Music Classical** is
its own app with its own queue UI for long-form works ("Use the Up Next queue to see a list of
upcoming music and add tracks…", [Apple Music Classical guide](https://support.apple.com/guide/apple-music-classical/queue-up-your-music-hdr5xvmpmmy3/web));
inside Music, Radio is a tab of live stations and shows rather than a genre list.

Myspoti's equivalents are `Routes.LiveRadio` (with `ImmersiveRadio`-style pages under `pages/`),
podcasts threaded through `podcast/` screens and a separate podcast player
(`player/ImmersivePodcastPlayer.kt`), and extensions for anything else. The structural observation
worth carrying: **Apple never mixes the player chrome between media types.** The podcast player is a
different room from the song player — different scrubber granularity, different foot row, a "playing
from" line we already draw (`ImmersivePodcastPlayer.kt:335`). Myspoti honours this too; keep it that
way when touching the shared controls.

---

## 2. Visual language

### 2.1 Typography

Apple's type system is one family, sized by role, with *dynamic optical sizing*:

> "Variable fonts support *optical sizing*… On all platforms, the system fonts support dynamic optical
> sizes, which merge discrete optical sizes (like Text and Display) and weights into a single,
> continuous design, letting the system interpolate each glyph or letterform to produce a structure
> that's precisely adapted to the point size."
> — [HIG Typography](https://developer.apple.com/design/human-interface-guidelines/typography)

and SF Pro's page names the property as a product feature: "nine weights, **variable optical sizes**
for optimal legibility, four widths, and includes a rounded variant"
([developer.apple.com/fonts](https://developer.apple.com/fonts/)). Two rules accompany it: avoid light
weights ("**In general, avoid light font weights**… avoid Ultralight, Thin, and Light"), and keep
hierarchy when text grows ("maintain the relative hierarchy and visual distinction of text elements
when people adjust text sizes").

iOS's default Dynamic Type ramp, which is what Apple Music's 34 pt bold page title and 17 pt body are
drawn from ([HIG Typography, iOS Dynamic Type sizes, Large](https://developer.apple.com/design/human-interface-guidelines/typography#Specifications)):

| Style | Size / leading | Weight |
|---|---|---|
| Large Title | 34 / 41 | Regular (Bold emphasized) |
| Title 1 | 28 / 34 | Regular (Bold) |
| Title 2 | 22 / 28 | Regular |
| Title 3 | 20 / 25 | Semibold |
| Headline | 17 / 22 | Semibold |
| Body | 17 / 22 | Regular |
| Subhead | 15 / 20 | Regular |
| Caption 1 | 12 / 16 | Regular |

Myspoti's ramp is already this table with three small deviations (`ui/immersive/ImmersiveTheme.kt:46-60`):
`largeTitle` 32/38 instead of 34/41 (about 6 % small), `body` 16/21 instead of 17/22, `subhead` 14/19 instead of 15/20 —
and the title styles are set to Bold/SemiBold where Apple's *base* styles are Regular, relying on the
"emphasized" weight only inside headers. That is a deliberate reading (a display face at title sizes),
but it is why our body copy reads tighter than the reference. Items 5 and 13.

**Tabular figures.** Apple's system timer and elapsed-time labels do not jitter because their digits
are fixed-width; SF Pro ships proportional and tabular sets for exactly this. Myspoti's clocks are
Compose `Text` in the app font with default figures, so `0:59 → 1:00` and `0:11 → 0:12` change width
at 4 Hz (`ui/components/NowPlaying.kt:226-280`, redrawn every 250 ms). Only the recap posters set
tabular figures (`ui/components/MonthPoster.kt:144`, `YearCards.kt:434`, both `fontFeatureSettings =
"tnum"`); no player or list clock does. INFERENCE that Apple Music's
durations are tabular — they read as such on every screenshot — but the jitter in ours is measurable
regardless. Inter carries a `tnum` feature; `TextStyle(fontFeatureSettings = "tnum")` is the fix.

**Lyrics type.** Apple's lyrics are the one place its type grows *and* changes role: the active line is
large and bold, and there is a dedicated accessibility preference —

> "You will see different options in Translation and Pronunciation on your Large Text settings. To
> choose how you want your lyrics to appear, go to Settings, tap Apps, then tap Music. Tap Larger Text
> and select Lyrics if you want the original script to be larger, or Pronunciation…"
> — [Apple Support: See lyrics in Apple Music](https://support.apple.com/en-us/105076)

### 2.2 Colour

Two Apple rules, and one 2026 change.

> "By default, Liquid Glass has no inherent colour, and instead takes on colours from the content
> directly behind it. You can apply colour to some Liquid Glass elements, giving them the appearance of
> coloured or stained glass."
> — [HIG Color, Liquid Glass colour](https://developer.apple.com/design/human-interface-guidelines/color#Liquid-Glass-color)

and, for content pages, the opposite: the colour comes from the artwork. iOS 26.4 gave album and
playlist pages a full-screen treatment —

> "When viewing an album or playlist in the updated Music app, you'll notice that the track list adopts
> a background colour that complements the artwork."
> — [9to5Mac on iOS 26.4](https://9to5mac.com/2026/03/25/apple-music-in-ios-26-4-has-new-design-for-albums-playlists-and-more/)

The detail that makes it work is the restraint, and Benjamin Mayo states it better than Apple's own
copy: "it doesn't try too hard; the foreground text colour is only ever white or black. The background
is colour-matched… The Liquid Glass toolbars and tab bars also neatly blend in with their colourful
surroundings" ([bzamayo](https://bzamayo.com/ios-26-new-album-page-design-music)). Apple had tried
tinted *foreground* in 2015 and it aged badly; the 2026 version tints only the ground.

Myspoti has the machinery: `rememberArtworkColors` + `MeshPalette` feeding `MeshGradientBackground`
(`ApplePageWash`, `screens/ImmersiveContextScreenParts.kt:442`), with a vertical darkening so white rows
stay legible (`:456-460`). Its risk is the same one Apple solved: `playerTintOf` lifts secondary
*glyphs* into the artwork's colour (`player/PlayerControls.kt:122`), which is closer to 2015 than 2026.
On the player that is defensible — it is one line of text over the sleeve — but on a page wash it
should be white with alpha, not colour (item 1).

### 2.3 Materials: where Liquid Glass is, and where it is not

Apple's materials page is unusually prescriptive, and three sentences bound the whole system:

> "**Don't use Liquid Glass in the content layer.** Liquid Glass works best when it provides a clear
> distinction between interactive elements and content… use standard materials for elements in the
> content layer, such as app backgrounds."
> "**Use Liquid Glass effects sparingly.** … overusing this material in multiple custom controls can
> provide a subpar user experience."
> "Scroll edge effects further enhance legibility by blurring and reducing the opacity of background
> content."
> — [HIG Materials](https://developer.apple.com/design/human-interface-guidelines/materials#Liquid-Glass)

There are two variants with different jobs: **regular** "blurs and adjusts the luminosity of background
content to maintain legibility" (most system components; any component with a lot of text), and
**clear**, "highly translucent… for components that float above media backgrounds — such as photos and
videos". For clear glass over bright content Apple prescribes "a dark dimming layer of 35% opacity".

The mapping to Music is then obvious, and it is the map our app should hold itself to:

| Music surface | Variant | Evidence |
|---|---|---|
| Tab bar, mini player | regular | HIG calls the mini player a tab-bar accessory on a Liquid Glass background |
| Playback controls over animated artwork | clear (with dimming under bright art) | "interacts beautifully with the glass of the playback controls" (iOS 26 feature list); clear variant is specified for "components that float above media backgrounds" |
| Half sheets, menus | regular, now **inset from the edges** | MacStories iOS 26 review: "like other half sheets in iOS 26 — it is now inset from the edges of the display" ([MacStories](https://www.macstories.net/stories/ios-and-ipados-26-the-macstories-review/16/)) |
| Album/playlist/artist page background | *not* glass — artwork wash, opaque | bzamayo, 9to5Mac iOS 26.4; iOS 27 extends it to artists |
| Queue list, lyrics, library | opaque, no material | INFERENCE from screenshots; consistent with "don't use Liquid Glass in the content layer" |

In iOS 26.1 Apple added Clear/Tinted, and in iOS 27 replaced both with a continuous slider — "from
ultraclear to fully tinted" — in a new Settings → Appearance section, with the note that it "only
takes effect when Reduce Transparency and Increase Contrast are both off"
([Apple Support: What's new in iOS 27](https://support.apple.com/guide/iphone/whats-new-in-ios-27-iphfed2c4091/ios),
[MacRumors](https://www.macrumors.com/how-to/ios-27-tone-down-liquid-glass-transparency/)). Users were
given a dial for the material. Myspoti has `GlassIntensity.{CLEAR, BALANCED, STRONG}`
(`data/preferences/AppearancePref.kt:94`) plus a separate on/off — close, but not the same axis, and
not wired to accessibility (item 6).

### 2.4 Spacing and layout

The HIG has no grid for iOS, only safe areas and content margins: "respecting system-defined safe
areas, margins, and guides… and specifying layout modifiers to fine-tune the placement of views"
([HIG Layout](https://developer.apple.com/design/human-interface-guidelines/layout)). Apple Music's
own numbers are therefore INFERENCE from screenshots: a 16–20 pt content inset, artwork 4–8 pt corner
radius, a 34–38 pt title, a 1 pt separator at 10–15% alpha.

Myspoti's tokens are `Gutter = 20.dp`, `RowHeight = 60.dp`, `BottomChrome = 170.dp`, cover radii of
6/10/14 dp (`ImmersiveTheme.kt:63-92`). The one number to reconsider is `BottomChrome`, a single
composite that has to fit the mini player plus the bar plus both margins; it is the reason the fold
looks cramped at 56 dp + 56 dp + gaps, and it should be derived rather than fixed (item 2).

### 2.5 Artwork treatment

Apple treats the sleeve as a physical object: it floats over the wash with a soft shadow, it carries a
small radius, and it is the element that animates. INFERENCE from the iOS 26 Now Playing and album
pages — Apple documents the *animated* artwork but not the shadow. Myspoti draws the sleeve flat on
the wash with no elevation (`player/ImmersivePlayer.kt:796-856`); a 12–24 dp ambient shadow plus a
press scale would put it in the same physical register as the glass above it (item 12).

### 2.6 Iconography

> "Because SF Symbols use equivalent weights, you can achieve precise weight matching between symbols
> and adjacent text, regardless of the size or style you choose."
> — [HIG Typography](https://developer.apple.com/design/human-interface-guidelines/typography)

and for tab bars specifically, "**Prefer filled symbols** or icons for consistency with the platform"
([HIG Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars)).

Myspoti uses Material Icons Rounded throughout the Immersive player. At 22–34 dp, Rounded's 2 dp stroke
reads heavier than SF Symbols' optical weight at the same size, which is why our transport row looks
denser than Apple's at the same spacing. Not worth a bespoke symbol set; worth a *size* pass (Apple's
play glyph in Now Playing is roughly 44–48 pt with a ~2 pt stroke, i.e. a thin glyph at a large size —
INFERENCE from screenshots).

---

## 3. Interaction and motion

`MOTION.md` owns the springs, the interruptibility rule and the frame budget. This section covers
only what that document deliberately left out: the interaction contracts around the motion.

### 3.1 Expand and collapse

- Tap the mini player → Now Playing rises from the capsule's top edge, no dimming of the page behind
  (implemented: `PlayerSheet.restPx`, `PlayerSheet.kt:52-92`; the reasoning — a dim flash on first and
  last frames — is documented in the file).
- Swipe **up** on the capsule opens the player (`ImmersiveMiniPlayer.kt:215-222`); swipe **sideways**
  changes track. Apple has both since iOS 26.1 ([Macworld](https://www.macworld.com/article/2918525/apple-music-finally-gets-a-swipe-gesture-to-change-tracks-and-ive-never-been-happier.html)).
- Drag down anywhere on Now Playing dismisses it. Myspoti attaches `dragToClose()` to the sleeve
  (`:352`), the landscape strip (`:1035`) and a dismiss strip; the credits block and the empty wash
  between them are dead zones (item 11).

### 3.2 Detents

Apple Music's Now Playing is a *single* full-height sheet — no intermediate detent — and that is the
right call for a player: a half-expanded player with a scrubbable timeline underneath is a state with
no purpose. Myspoti matches. Where Apple *does* use detents is the queue and the "..." menus, which are
short sheets that size to content; `ImmersiveGlassSheet` already distinguishes `maxHeight = null`
(content-sized) from a capped sheet (`sheets/ImmersiveGlassSheet.kt:71-90`).

### 3.3 Press states

Apple's rule for Liquid Glass controls is to *set the effect*, never alpha: "Always prefer setting the
effect property over the alpha" (WWDC25 284, via [MOTION.md](../MOTION.md) §5). The practical
translation is that a pressed Liquid Glass button deepens its lens and shadow rather than fading.
Myspoti's `immersiveClickable(pressedScale = …)` (used by `AppleFootButton`,
`player/ImmersivePlayer.kt:524`) scales but does not change the material. Adequate; a lens-intensity
tick on press would be the faithful version, at the cost of a shader uniform per press.

### 3.4 Haptics

The HIG's haptics page is mostly about *meaning*:

> "**Use system-provided haptic patterns according to their documented meanings.** People recognize
> standard haptics because the system plays them consistently on interactions with standard controls.
> … If the documented use case for a pattern doesn't make sense in your app, avoid using the pattern to
> mean something else."
> "**Avoid overusing haptics.** … Often, the best haptic experience is one that people may not be
> conscious of, but miss when it's turned off."
> — [HIG Playing haptics](https://developer.apple.com/design/human-interface-guidelines/playing-haptics)

Myspoti has the primitives (`di/Haptics.kt:22-59`: `click`, `toggle(on)`, `confirm`, `ramp`, `thud`) and
uses `click()` for every transport button, `toggle()` for like/shuffle/repeat. What is missing is
*taxonomy at the edges*: a tab change, a queue drop, a seek landing on a snapped time, and a scrub
crossing a mix zone all feel the same (item 8).

### 3.5 Scrub and seek

Apple's scrub affordances, per its own guide: drag the playhead; hold prev/next to rewind/fast-forward;
and the timeline is the widest touch target on the screen. The HIG's slider page adds two relevant
rules — "Consider giving live feedback as the value of a slider changes" and "Use tick marks to
increase clarity and accuracy" ([HIG Sliders](https://developer.apple.com/design/human-interface-guidelines/sliders))
— and one we deliberately break: "**Don't use a slider to adjust audio volume**… use a volume view",
which Apple Music itself overrides with an in-player volume slider.

Myspoti's `ThinSlider` thickens from 4 dp to 7 dp on touch (`ui/components/NowPlaying.kt:195-196`), which
is the right gesture. Two Apple behaviours it lacks: the time readout switching from *duration* to
*remaining* while dragging (Apple shows `-1:23` on the right), and any tick feedback at the ends
(item 4).

### 3.6 Context menus

> "**Prioritize relevancy**… **Aim for a small number of menu items**… **Always make context menu items
> available in the main interface, too.** … list destructive items at the end."
> — [HIG Context menus](https://developer.apple.com/design/human-interface-guidelines/context-menus)

Myspoti long-presses into a full sheet (`sheets/ImmersiveSongOptionsSheet.kt`) rather than Apple's
compact menu. That is a deliberate divergence and, for a music app, the better one — Apple's own Music
uses a tall *sheet* behind the "..." button. The HIG rule worth keeping is the last one: nothing may be
reachable only by long-press. Our song sheet is also reachable from the player's "..." and from every
row's overflow, which satisfies it.

### 3.7 Empty states and loading

Apple's tab-bar guidance generalises: "**Don't disable or hide tab bar buttons**, even when their
content is unavailable… If a section is empty, explain why its content is unavailable"
([HIG Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars)). Myspoti tends
to show a sentence (`library_podcasts_empty`, `immersive_queue_empty`) but rarely an action (item 15).
For loading, Apple uses skeletons only where the shape is known and spinners where it is not; Myspoti
has both (`components/ImmersiveSkeletons.kt`, and `CircularProgressIndicator` inside the mini player's
glyph slot, `ImmersiveMiniPlayer.kt:166`), and the choice is sensible.

---

## 4. Player specifics

### 4.1 The Now Playing layout

Apple's arrangement, bottom to top (INFERENCE from the layout and from the control list Apple
publishes): foot row (lyrics, output, queue, plus "…"), scrubber with two
clocks, volume, transport (shuffle, prev, play, next, repeat), then the credits block (title, artist
as a link, the source/quality line), then the artwork, with a grab handle at the top. Myspoti's
`AppleMusicPlayer` is this, in this order, as one `Column`
(`player/ImmersivePlayer.kt:405-512`): credits with title/artist/source/like/"…", scrubber, transport
at 34/40 dp, optional volume, foot row of glass circles, handle on the sleeve.

The differences that matter:

- **Transport hierarchy.** Apple's play/pause is the largest and the only glyph without a container;
  skip glyphs are smaller and bare. Myspoti matches (`onPlayPause`, `playSize = 40.dp`,
  `skipSize = 34.dp`), which is the single most "Apple" detail in the file.
- **The source line.** Apple shows a quality badge in Now Playing when lossless is enabled, and tapping
  it explains the encoding: "the lossless badge also appears in Now Playing. To learn more about a
  song's lossless encoding, tap the Lossless badge on an album page or in Now Playing"
  ([Apple Support: Listen to lossless music](https://support.apple.com/guide/apple-vision-pro/listen-to-lossless-music-devfb04be0c/visionos)).
  Myspoti has the analogue — `sourceLabel` + `playingSourceLossless()` in the accent, tap for
  `QualitySheet`, long-press for stats (`ImmersivePlayer.kt:906-1000`). At parity, and better for
  local/extension sources.
- **AirPlay.** Apple exposes the route picker as a first-class control ("Permit rerouting of audio when
  possible… People often want to select a different audio output device", [HIG Playing audio](https://developer.apple.com/design/human-interface-guidelines/playing-audio)).
  Myspoti opens `DevicesSheet` from a Cast glyph, and the glyph does not change when a route is
  active. Small, but the glyph is the only status the user gets while casting (item 20).

### 4.2 Lyrics

Apple's lyrics view, per its support guide: the Lyrics button toggles time-synced lyrics (or the plain
text if none); a **Translation and Pronunciation** control offers "Show Translation", "Show
Pronunciation", "Hide Original"; the language follows Preferred Languages; and the layout preference
lives under Settings → Music → Larger Text ([Apple Support](https://support.apple.com/en-us/105076)).
Tapping a line seeks; on the Mac guide, "Jump to a certain verse: Scroll, then select any line
(available when lyrics appear in time with the music)"
([Apple Support: lyrics on Mac](https://support.apple.com/guide/music/view-and-enter-lyrics-musf438ffc97/mac)).

Myspoti exceeds this in the *content* (word-level timing via `lyrics/KaraokeModel.kt` and
`KaraokePanel.kt`, a Genius explanatory-note sheet via `ImmersiveMeaningSheet.kt`) and matches it in
seek-on-tap (`ImmersiveLyricsPanel.kt:1224`). What it lacks is the *control*: translation and
romanisation are separate toggles driven from the song options sheet, with no single place that says
"this song, in my language" and no "hide original" (item 9).

### 4.3 The queue sheet

Covered in 1.4. One Apple detail not yet in ours: the now-playing row in the queue keeps its own
transport, so the queue is a place you can *operate*, not only reorder. Myspoti's queue header shows
shuffle and repeat but the now-playing row is not itself a control surface
(`ImmersiveQueuePanel.kt:288`).

### 4.4 Sleep timer, crossfade, AutoMix, AutoPlay

Apple ships **AutoMix** ("Like a DJ… using time stretching and beat matching", on by default —
[artists.apple.com](https://artists.apple.com/support/5550-ios-26-whats-new)), **Crossfade** and
**AutoPlay** as three distinct toggles, all reachable from Now Playing
([Apple Support: player controls](https://support.apple.com/en-tm/guide/iphone/iph676daac9b/ios)), and
improved AutoMix again in iOS 27 with "even better transitions" and expansion to tvOS and HomePod
([9to5Mac](https://9to5mac.com/2026/09/18/apple-music-in-ios-27-five-new-features-iphone/)).

Apple has **no native sleep timer**; iOS users stop playback through the Clock app's "When Timer Ends
→ Stop Playing". Myspoti's `ImmersiveSleepTimerSheet` is therefore ahead of the reference, and the
lesson is the opposite of an import: keep ours, and surface it where Apple buries it (the "..." menu
in Now Playing).

### 4.5 The small details users notice

From Apple's control list and from using the app:

- The elapsed clock increments once a second, and the *right-hand* clock is the duration at rest and
  the remaining time while dragging.
- Play/pause morphs rather than swapping (Myspoti: `GlyphSwap`, `ui/components/`).
- The favourite (star) is a single tap in the credits row, not in a menu. Myspoti: `StarAction`
  beside the credits (`ImmersivePlayer.kt:997`). At parity.
- The scrubber's filled portion runs to the *buffered* edge with a lighter tail.
- Volume is a system-independent slider inside the player, and the hardware keys still work.

---

## 5. Accessibility, and performance as experience

### 5.1 What Apple asks for, in its own numbers

- **Larger text**: "Ideally, give people the option to enlarge text by at least **200 percent** (or
  140 percent in watchOS apps)" ([HIG Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility)).
- **Contrast**: WCAG AA minima for text (4.5:1 at body sizes, 3:1 for large text), plus a distinct
  Increased Contrast appearance. Myspoti already measures its tertiary text at 5.3:1 on the page
  (`ImmersiveTheme.kt:28-32`) — better than most of the platform.
- **Reduce Motion** and **Reduce Transparency** are both system settings the app must honour; the
  Liquid Glass variants "can differ in response to… accessibility settings that reduce transparency or
  increase contrast" ([HIG Materials](https://developer.apple.com/design/human-interface-guidelines/materials#Liquid-Glass)).
  Apple's iOS 27 slider is explicitly disabled while either is on.
- **VoiceOver**: every control needs a label and a value, and the scrubbable timeline needs an
  adjustable trait, not a tap. "**Describe your app's interface and content for VoiceOver**"
  ([HIG Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility); [HIG VoiceOver](https://developer.apple.com/design/human-interface-guidelines/voiceover)).

Myspoti: reduce motion is wired deeply (`rememberReduceMotion` in ~20 call sites, and
`ImmersiveMotion` returns identity modifiers under it); contrast is measured and documented; the
scrubber exposes `ProgressBarRangeInfo` and `setProgress` so TalkBack can scrub
(`ui/components/NowPlaying.kt:201-209`). Missing: a 200 %-text pass (fixed 56 dp capsule, 60 dp rows,
a 40 dp glyph slot will clip), and a reduce-transparency mode that is more than an intensity choice.

### 5.2 Why Apple's 120 Hz holds where ours slips

MOTION.md §6 covers the process-level answer (render server, triple buffering, ProMotion arbitration).
The parts that a Compose app can copy are *structural*, and they are all in Apple's material guidance
rather than in a performance talk:

1. **The material is on the functional layer, and the content layer is opaque.** A blurred glass
   surface samples a handful of stable pixels; a page-width glass header samples the whole scroll.
   Apple's "don't use Liquid Glass in the content layer" is also a frame-budget rule.
2. **Scroll edge effects instead of a full-bleed bar.** Apple blurs and fades *at the edge*, over a
   short distance, rather than maintaining a full-width material whose sampling window changes every
   frame ([HIG Materials](https://developer.apple.com/design/human-interface-guidelines/materials#Liquid-Glass)).
3. **Fewer material instances.** iOS 26's signed-distance-field shapes let adjacent glass merge into
   one object with one filter pass; `glassEffectUnion`/`GlassEffectContainer` exists for exactly this.
   On Android the analogue is one recorded backdrop, many draws (Haze's `hazeGlassContainer`
   `mergeDistance`/`groupKey`, or `LayerBackdrop` here).
4. **Materialise, don't fade.** Animating a glass surface's *alpha* forces a full re-render of the
   material each frame; animating the effect (or moving an already-rendered layer) does not
   (WWDC25 219/284, via [MOTION.md](../MOTION.md) §5).

Myspoti's `shell/backdrop/` is already the right architecture — a recorded `LayerBackdrop` sampled by
position, with AGSL for the lens on Android 13+ and `RenderEffect` blur on 12. The two risk points are
(a) the top bar's material fading in via `alpha` in a `graphicsLayer`
(`shell/ImmersiveTopBar.kt:455-462`) while sampling the live page, and (b) two separate glass
surfaces (bar, mini player) sampling the same backdrop every frame. Both are item 17's target.

---

## 6. What to bring down, ranked

Ranked by *experience per unit of risk*, not by size. "Type" is **polish** (no new screen, no new
state) or **structural** (touches layout/state ownership). Impact is 5-point. Risk is to the existing
look. Line numbers verified against this checkout.

| # | Change | Type | Effort | Impact | Risk |
|---|---|---|---|---|---|
| 1 | Artwork wash reaches artist pages | structural | M | ●●●●● | medium |
| 2 | The inline mini player sheds its transport | polish | S | ●●●●○ | low |
| 3 | Hold prev/next to rewind and fast-forward | polish | S | ●●●●○ | low |
| 4 | Scrubber: remaining time, tabular clocks, end ticks | polish | S | ●●●○○ | low |
| 5 | A real Dynamic Type pass (200 %) | structural | M | ●●●●○ | medium |
| 6 | A "Solid surfaces" appearance, and the contrast floor | structural | M | ●●●○○ | low |
| 7 | Landscape: lyrics beside the sleeve | structural | S | ●●●○○ | low |
| 8 | Haptics with meaning | polish | S | ●●●○○ | none |
| 9 | One "Translate & Pronounce" sheet | polish | S | ●●●○○ | low |
| 10 | The queue names its source and links back | polish | S | ●●●○○ | low |
| 11 | Dismiss the player from anywhere on the sheet | polish | S | ●●●○○ | low |
| 12 | The sleeve as an object: shadow, press scale | polish | S | ●●○○○ | low |
| 13 | Apple's exact type ramp, with tracking | polish | S | ●●○○○ | low |
| 14 | Search remembers queries, not only items | polish | S | ●●●○○ | low |
| 15 | Empty states that name the reason and offer one action | polish | S | ●●○○○ | none |
| 16 | Sheets inset from the edges | polish | S | ●●●○○ | medium |
| 17 | One material instance for the whole bottom chrome | structural | M | ●●●○○ | medium |
| 18 | A Radio tab | structural | M | ●●●○○ | medium |
| 19 | A semantics pass on player, queue and lyrics | polish | S | ●●●○○ | none |
| 20 | The output glyph is state, not just a button | polish | S | ●●○○○ | none |
| 21 | Queue's now-playing row is operable | polish | S | ●●○○○ | low |
| 22 | Glass audit: demote content-layer surfaces to opaque | structural | M | ●●○○○ | medium |

---

### 1. The artwork wash reaches artist pages — **structural, M, impact ●●●●●, risk medium**

**Apple.** iOS 26.4 gave album and playlist pages "a background colour that complements the
artwork", with text kept white or black and the glass bars blending into the wash
([9to5Mac](https://9to5mac.com/2026/03/25/apple-music-in-ios-26-4-has-new-design-for-albums-playlists-and-more/),
[bzamayo](https://bzamayo.com/ios-26-new-album-page-design-music)). iOS 27 completed the set: "Artist
pages get a refreshed look… Like albums, artist pages now have fullscreen color backgrounds that
complement their header image" ([9to5Mac](https://9to5mac.com/2026/09/18/apple-music-in-ios-27-five-new-features-iphone/)).

**Why it matters.** This is the only place where Apple Music in this era has a *different look*, and it
is the look users screenshot. A washed page also solves a Myspoti problem: our album header floats a
14 dp-radius sleeve on black, so the top third of every album page is a black void with a square on it.

**Here.** `screens/ImmersiveContextScreen.kt:187` reads `ApplePagesPref.on`; when on, the page draws
`ApplePageWash` (`ImmersiveContextScreenParts.kt:442`) and the `AppleContextHeader`/`ApplePlayPill`
treatment (`:923`, `:1105`). `screens/ImmersiveArtistScreen.kt:291` instead calls `ArtistBackdrop`, and
artist releases (`ImmersiveArtistReleasesScreen.kt`) have no wash at all. Concretely: extract the wash
into `components/` (it is three calls and a gradient), then render it in `ImmersiveArtistScreen` behind
`ArtistBackdrop`, with the artist header image as the palette source and a stronger top scrim because
artist headers are photographic, not flat. Second: make the wash read *foreground neutral* — pass white
and white-alpha text into the header instead of `tint` (compare `AppleContextHeader` at `:961`).

**Risk.** Mesh gradients behind a photographic header can go muddy; the palette extractor
(`rememberArtworkColors`) is built for square art. Cap chroma and darken by ≥ 35 % before drawing text,
as `ApplePageWash:456-460` already does.

---

### 2. The inline mini player sheds its transport — **polish, S, impact ●●●●○, risk low**

**Apple.** HIG: the mini player is the tab bar's accessory and minimises *inline with it*
([HIG Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars)); WWDC25 284
states Music hides the accessory's controls in that state (via [MOTION.md](../MOTION.md) §4). The
inline state is for *orientation*, not operation.

**Why it matters.** The folded chrome is the state a user is in for the whole time they are browsing,
which is most of the session. Ours squeezes cover + two text lines + two 40 dp glyph slots into the
width left of a 56 dp pill (`shell/ImmersiveChrome.kt:196-262`), so at 360 dp the title truncates to
about six characters.

**Here.** `player/ImmersiveMiniPlayer.kt:160-200` (text block and both glyph slots). Feed the fold
progress into the capsule: at `p > 0.5`, `AnimatedVisibility`-out the two trailing glyph slots and the
artist line, and drop the cover to 28 dp. Optionally keep a single tap-to-pause on the artwork. The
capsule then reads as one object with the pill, and the room left is text.

**Risk.** Losing play/pause one scroll away; mitigate by keeping the tap target on the capsule itself
(already `PlayerSheet.show()`), so a tap never means "pause" ambiguously.

---

### 3. Hold prev/next to rewind and fast-forward — **polish, S, impact ●●●●○, risk low**

**Apple.** "Go back to the beginning of the song. Tap again to play the previous song… **Touch and
hold to rewind** through the current song"; and "Skip to the next song. **Touch and hold to
fast-forward**" ([Apple Support](https://support.apple.com/en-tm/guide/iphone/iph676daac9b/ios)).

**Why it matters.** It is the cheapest way to seek in a car, on a bike, with gloves — and it is the
gesture users try first when the scrubber is too small to hit. Myspoti's scrubber is 7 dp tall while
active on a 1–2 % band; hold-to-seek turns the two biggest buttons into a seek surface.

**Here.** `ui/components/NowPlaying.kt` `NowPlayingTransport` (shared by
`PlayerControls.kt:359` `OriginalTransportRow` and the apple player's transport at
`ImmersivePlayer.kt:427`). Add `detectTapGestures(onPress, onLongPress, onTap)`: on long press start a
ramp at 2× (then 4× after 2 s) calling `actions.seekDelta(±ms)` on a 100 ms tick, with
`Haptics.click()` at start and `Haptics.confirm()` at release. Requires a small
`seekTo(current + delta)` helper on `ImmersivePlayerActions` (seekTo exists; the delta form does not).

**Risk.** None to look; a long press on next and a tap are separable by 350–400 ms.

---

### 4. Scrubber: remaining time, tabular clocks, end ticks — **polish, S, impact ●●●○○, risk low**

**Apple.** Duration at rest, remaining while dragging; the elapsed clock never shifts width. HIG:
"Consider giving live feedback as the value of a slider changes"; "Use tick marks to increase clarity
and accuracy" ([HIG Sliders](https://developer.apple.com/design/human-interface-guidelines/sliders)).

**Why it matters.** During a scrub, "how much is left" is the question; "how long is this song" is not.
And a clock that jitters at 4 Hz makes the whole control feel unstable — the exact opposite of Apple's
calm.

**Here.** `ui/components/NowPlaying.kt:164-223` (`PlayerProgress`) and `:226-280` (`PlayerTimes`).
Add `fontFeatureSettings = "tnum"` to the clock style; change the right label to `"-" + format(duration
- position)` while `scrub.scrubbing` (the state already exists in `PlayerScrub`,
`PlayerControls.kt:145`); add `Haptics` ticks at 0 %/100 % on release.

**Risk.** None.

---

### 5. A real Dynamic Type pass (200 %) — **structural, M, impact ●●●●○, risk medium**

**Apple.** "Ideally, give people the option to enlarge text by at least 200 percent"
([HIG Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility));
"increase the size of meaningful interface icons as font size increases" and keep hierarchy
([HIG Typography](https://developer.apple.com/design/human-interface-guidelines/typography)).

**Why it matters.** Compose `sp` already scales; our *containers* do not. At 1.3× the mini player's
two lines overflow a fixed 56 dp capsule (`ImmersiveMiniPlayer.kt:78`), the library's 60 dp rows clip
(`ImmersiveTheme.kt:82`), and the player's `HEADER_HEIGHT` will cut the title — a bug already reported
twice in the code's own comments (`ImmersivePlayer.kt:905-912`).

**Here.** Make three tokens scale-aware: `MINI_HEIGHT` → `56.dp * fontScale.coerceIn(1f, 1.4f)`,
`Immersive.RowHeight` → `max(60.dp, 1.6f * bodyLineHeight)`, and the player header's fixed height →
`wrapContentHeight`. Then a sweep of `maxLines`/`TextOverflow` on the 12 screens that set fixed
heights.

**Risk.** Medium: capsule and row heights changing with the font affect the fold geometry, so test at
1.0/1.3/2.0 with the fold both open and closed.

---

### 6. A "Solid surfaces" appearance, and the contrast floor — **structural, M, impact ●●●○○, risk low**

**Apple.** Clear/Tinted in iOS 26.1 became a slider in iOS 27 — "from ultraclear to fully tinted" —
placed in Settings → Appearance, and disabled when "Reduce Transparency and Increase Contrast are
both off" → i.e. those two accessibility settings *override* the aesthetic choice
([Apple Support](https://support.apple.com/guide/iphone/whats-new-in-ios-27-iphfed2c4091/ios),
[MacRumors](https://www.macrumors.com/how-to/ios-27-tone-down-liquid-glass-transparency/)).

**Why it matters.** Our glass has two knobs (`LiquidGlassPref` on/off, `GlassIntensity` three steps)
that read as *taste*. Apple has made the same choice read as *accessibility*, with the taste control
disabled underneath. That framing matters for a look this loud, and it is what a reviewer will ask for.

**Here.** `shell/ImmersiveGlass.kt:64-73` already resolves a `GlassPath`; add `SOLID` (opaque
`Immersive.Raised` with the rim only) driven by a new `SolidSurfacesPref`. In
`pages/ImmersiveSettingsScreen.kt` (near the glass rows, ~`:1070`) present the three as "Glass",
"Frost", "Solid" and grey out Glass/Frost while Solid is on. Pair it with a contrast floor: when Solid
is on, `TextSecondary` moves 0.60 → 0.72 alpha.

**Risk.** Low; a fourth enum value, and every call site already branches on the path.

---

### 7. Landscape: lyrics beside the sleeve — **structural, S, impact ●●●○○, risk low**

**Apple.** iOS 27: "iOS 27 adds support for landscape layouts to many system apps, including Apple
Music… More important to me though, lyrics are now available side-by-side with artwork"
([9to5Mac](https://9to5mac.com/2026/09/18/apple-music-in-ios-27-five-new-features-iphone/)) — on a
phone, not only on a tablet.

**Why it matters.** Myspoti already built this: `LandscapePlayer` has a `sidePane` that opens the
lyrics or the queue in a third column beside the controls
(`player/ImmersivePlayer.kt:1017-1110`). It is gated at `SIDE_PANE_MIN_WIDTH = 1100.dp` (`:1114`),
and a phone on its side is 780–930 dp, so on exactly the device Apple shipped the feature for, our
lyrics still *replace* the sleeve instead of standing beside it.

**Here.** Lower the gate: `sidePane = panel != Panel.NONE && maxWidth >= 600.dp`, and give the sleeve
column `weight(0.9f)` against the pane's `1.1f` so the card stays on screen while a line is read. The
pane already handles both panels and takes `contentPadding`; nothing else changes.

**Risk.** Low. The controls column is inside a `verticalScroll`, so it survives the narrower width;
check the transport row at 600 dp.

---

### 8. Haptics with meaning — **polish, S, impact ●●●○○, risk none**

**Apple.** "Use system-provided haptic patterns according to their documented meanings… If the
documented use case for a pattern doesn't make sense in your app, avoid using the pattern to mean
something else"; "Avoid overusing haptics"; "Make haptics optional"
([HIG Playing haptics](https://developer.apple.com/design/human-interface-guidelines/playing-haptics)).

**Why it matters.** Haptics are the only feedback that survives a locked phone in a pocket and a phone
in a car mount. Ours currently has three meanings for ten events.

**Here.** `di/Haptics.kt:22-59`. Add `select()` (`SEGMENT_TICK`, API 30+), `edge()` (`CLOCK_TICK`),
`drop()` (`CONFIRM`), and use them at: tab change (`shell/FloatingTabBar.kt` selection spring landing),
queue reorder (`lyrics/ImmersiveQueuePanel.kt` drag release), scrub ends (`NowPlaying.kt`), like
(`StarAction`, `ImmersivePlayer.kt:997`). Honour a new `HapticsPref` in Settings.

**Risk.** None; the abstraction already exists and no call site changes meaning.

---

### 9. One "Translate & Pronounce" sheet — **polish, S, impact ●●●○○, risk low**

**Apple.** A single control with three options — "Show Translation", "Show Pronunciation", "Hide
Original" — and a separate lyrics text-size preference
([Apple Support](https://support.apple.com/en-us/105076)).

**Why it matters.** For a listener whose language is not the song's, this is the feature. Ours has
the capability (`ImmersiveLyricsPanel.kt:223-269` for translation, `KaraokeModel` for romanisation) but
exposes it as two independent toggles in a different sheet, so nothing tells you the pair exists.

**Here.** New `sheets/ImmersiveTranslationSheet.kt` with three `ImmersiveSwitchRow`s, opened from the
existing translate chip (`ImmersiveLyricsPanel.kt:267`) and from
`ImmersiveSongOptionsSheet.kt`. Keep the current prefs as the backing store; add `hideOriginal`.

**Risk.** Low; lyric layout must handle "original hidden" (the translation becomes the primary line —
a `primary` flag in the row model at `:642`).

---

### 10. The queue names its source and links back — **polish, S, impact ●●●○○, risk low**

**Apple.** The queue is a page in the player, and "Playing Next" is continuous with what came before —
there is no separate queue destination to get lost in
([Apple Support](https://support.apple.com/guide/music-web/queue-up-your-songs-apdm275ada6c/web)).

**Why it matters.** Our standalone `Routes.Queue` (`lyrics/ImmersiveQueuePanel.kt` used from
`ImmersivePlayer` *and* as a page) shows "next from <context>" but the context name is inert. The
question a user actually has is "what am I playing from, and how do I get to it?"

**Here.** `ImmersiveQueuePanel.kt:332` (`R.string.next_from` heading). Make the heading a
`combinedClickable` row with a chevron that navigates to the album/playlist/artist route when the
context resolves — `ContextViewModel` already caches these (`screens/ImmersiveLibraryScreen.kt:169`, `ContextViewModel.prefetchSoon`).

**Risk.** Low.

---

### 11. Dismiss the player from anywhere on the sheet — **polish, S, impact ●●●○○, risk low**

**Apple.** Now Playing is a sheet; a sheet dismisses by dragging down, from the content, not from one
handle ([HIG Sheets](https://developer.apple.com/design/human-interface-guidelines/sheets)).

**Why it matters.** Ours accepts the drag on the sleeve and one strip
(`ImmersivePlayer.kt:352`, `:1035`), but the credits block and the wash between them are dead. On a
small phone the sleeve is more than half the screen, so this is mostly fine — on a tablet it is not,
because the sleeve is capped by `PLAYER_MAX_WIDTH` and the dead area grows.

**Here.** Apply `dragToClose()` to the player's root `Column` with `pointerInput` that ignores
consumed events from the scrubber and the vertical lists. The priority rule already exists in
`swipeToChangeTrack` (`:225-229`: "a vertical one is left untouched for dragToClose").

**Risk.** Low; the main hazard is stealing vertical drags from the lyrics list when a panel is open, so
keep it disabled while `panel != Panel.NONE`.

---

### 12. The sleeve as an object: shadow, press scale — **polish, S, impact ●●○○○, risk low**

**Apple.** The artwork is the one element that floats above the wash and animates; it carries a soft
shadow and a small radius, and the playback controls interact with it optically (iOS 26 feature list,
"immersive, animated album artwork that interacts beautifully with the glass of the playback controls";
INFERENCE for the shadow itself).

**Why it matters.** Our sleeve is drawn flush on the wash (`ImmersivePlayer.kt:796`), so the "object
over glass" relationship that the whole look is built on only exists in the bar, not in the player.

**Here.** `PlayerArtwork` (`:796-856`). Add `Modifier.shadow(24.dp, RoundedCornerShape(12.dp),
ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = …)` and a `0.985f` press scale while the
player is being dragged. Cheap, and it is the same shadow language as `shadow/Shadow.kt`.

**Risk.** Shadows on a full-bleed sleeve add a visible border of black at the edges; test against bright
artwork.

---

### 13. Apple's exact type ramp, with tracking — **polish, S, impact ●●○○○, risk low**

**Apple.** The Large (default) ramp: Large Title 34/41, Title 1 28/34, Title 2 22/28, Title 3 20/25,
Headline 17/22, Body 17/22, Subhead 15/20, Caption 1 12/16
([HIG Typography](https://developer.apple.com/design/human-interface-guidelines/typography#Specifications)).

**Why it matters.** Ours is within a point almost everywhere (`ImmersiveTheme.kt:46-60`), which is
exactly why the three deviations are visible: the 32/38 title is 6 % small, and 16/21 body is 1 pt light
with a tighter leading ratio, so body copy clusters.

**Here.** Two constants changed, plus `letterSpacing`: −0.4 sp at ≥ 28 sp (display optical sizes track
tighter), 0 at body, +0.2 sp at ≤ 12 sp. Inter supports tracking in `TextStyle.copy(letterSpacing=…)`
with no extra font file.

**Risk.** Low; a 1 pt body change ripples into every list row height, so re-check `RowHeight`.

---

### 14. Search remembers queries, not only items — **polish, S, impact ●●●○○, risk low**

**Apple.** "When you display a person's recent searches before they start typing… you can help people
search faster and type less" ([HIG Searching](https://developer.apple.com/design/human-interface-guidelines/searching)).

**Why it matters.** Our recents are *items opened from results* — a browse history
(`ImmersiveSearchScreen.kt:127`). If I type "björk" and open an album, the next time I type "b" I am
offered the album, not the term; Apple would offer the term, which is what lets me refine.

**Here.** `data/preferences/RecentItem` plus `addRecentItem` (`ImmersiveSearchScreen.kt:139-142`).
Add a parallel query log (last 8, deduped, cleared by the same "clear all") rendered above the item
recents as `SuggestionRow`s (`:425`) — the row composable already exists.

**Risk.** Low; one more pref key, and the existing clear-all must clear both.

---

### 15. Empty states that name the reason and offer one action — **polish, S, impact ●●○○○, risk none**

**Apple.** "If a section is empty, explain why its content is unavailable"
([HIG Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars)); and don't
hide the entry point.

**Why it matters.** A blank queue or an empty podcast library is the moment a user decides the app is
broken. Ours says one sentence and stops (`library_podcasts_empty`, `immersive_queue_empty`).

**Here.** `components/ImmersiveSections.kt` (or a new `ImmersiveEmptyState`): a 44 dp glyph, a title,
one sentence of *why*, and one button. Apply at the queue (`ImmersiveQueuePanel.kt:366`), library
chips (`ImmersiveLibraryScreen.kt:216`), search with no results, and downloads.

**Risk.** None.

---

### 16. Sheets inset from the edges — **polish, S, impact ●●●○○, risk medium**

**Apple.** iOS 26 half sheets are "inset from the edges of the display"
([MacStories](https://www.macstories.net/stories/ios-and-ipados-26-the-macstories-review/16/)), with all
four corners rounded and glass edges — the sheet reads as a floating card over a dimmed page rather
than a tray pulled up from the bottom.

**Why it matters.** It is the cheapest way to make our sheets look like 2026 rather than 2021, and it
makes every sheet consistent with the *floating* tab bar and mini player above it. Right now our sheets
span the full width with two rounded top corners (`sheets/ImmersiveSheet.kt:68`,
`ImmersiveSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`), so the bar floats and the
sheet is welded to the frame.

**Here.** Change `ImmersiveSheetShape` to all-corners 34 dp and add an 8 dp horizontal inset inside
`ImmersiveSheetOnGlass` (`ImmersiveGlassSheet.kt:90+`), keeping the drag handle and the existing
`ModalBottomSheet` internals. That single shape is used by every Immersive sheet, so all of them move
together.

**Risk.** Medium: 8 dp off each side costs real width in the song options sheet and the queue; check
the longest row labels (French strings) at 360 dp.

---

### 17. One material instance for the whole bottom chrome — **structural, M, impact ●●●○○, risk medium**

**Apple.** Glass objects merge into a single filter pass because their shapes are signed distance
fields; adjacent controls share a container (`glassEffectUnion`/`GlassEffectContainer`). The HIG's
"use Liquid Glass sparingly" is the same economy stated as taste
([HIG Materials](https://developer.apple.com/design/human-interface-guidelines/materials#Liquid-Glass),
[MOTION.md](../MOTION.md) §5).

**Why it matters.** We draw the tab pill, the standalone Search circle and the mini capsule as three
independent glass surfaces, each sampling the same `LayerBackdrop` every frame
(`shell/ImmersiveTabBar.kt`, `shell/ImmersiveChrome.kt`, `player/ImmersiveMiniPlayer.kt`). Three blur
passes where Apple uses one, on the surface that is on screen 100 % of the time.

**Here.** `shell/ImmersiveChrome.kt` layout function already places all three in one `Layout`; give the
whole row one `immersiveGlassSurface` beneath them (a single shape covering pill + capsule, clipped by
the union), and drop the per-surface material. Alternatively adopt Haze 2.2's
`hazeGlassContainer(mergeDistance, groupKey)` as MOTION.md §6 already proposes for the bar.

**Risk.** Medium: the selection lens deliberately refracts *the bar itself* (a knowing departure noted
in `FloatingTabBar.kt`'s header); hoisting the material must not flatten the lens.

---

### 18. A Radio tab — **structural, M, impact ●●●○○, risk medium**

**Apple.** Radio is one of Music's five top-level sections: live stations, shows, and the editorial
that goes with them.

**Why it matters.** Radio is the only section whose value does not depend on the user having a library.
In a client where the Spotify account may be quiet, offline, or logged out, a broadcast surface is the
best possible "always something playing" destination — and it is currently three taps deep
(`Routes.LiveRadio` under Home).

**Here.** `shell/ImmersiveTabBar.kt:201` (`TabItems`) + `Routes`. Add `Routes.Radio` with its own icon
and route to the existing Live Radio page; the pill grows from 3 tabs + search circle to 4 + search,
which still fits at 360 dp (`FloatingTabBar` centres the cluster).

**Risk.** Medium: a fourth tab widens the pill and shrinks each tab's touch width to ~52 dp (still above
the 48 dp minimum), and it changes the fold geometry that item 2 touches. Sequence item 2 first.

---

### 19. A semantics pass on player, queue and lyrics — **polish, S, impact ●●●○○, risk none**

**Apple.** "Describe your app's interface and content for VoiceOver" ([HIG Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility));
VoiceOver reads a slider's value, not its pixels.

**Why it matters.** TalkBack is how a significant minority uses the app, and the player is the screen
they use most. Our scrubber is already good (`NowPlaying.kt:201-209`); everything around it is patchy.

**Here.** Add `semantics { }` at: the mini player (one node: "Now playing, <title> by <artist>", with
`customActions` for play/pause/next), `ImmersiveQueuePanel` rows (`CollectionInfo`, reorder actions as
`customActions` instead of a drag handle), `ImmersiveLyricsPanel` lines (currently a tap that seeks
reads as an unlabelled clickable — give each line `contentDescription = "Line: …"` and a
`customAction("Seek here")`), and the tab pill (`shell/ImmersiveChrome.kt:283`, which already has a
label).

**Risk.** None.

---

### 20. The output glyph is state, not just a button — **polish, S, impact ●●○○○, risk none**

**Apple.** Rerouting is expected and visible: "Permit rerouting of audio when possible. People often want
to select a different audio output device" ([HIG Playing audio](https://developer.apple.com/design/human-interface-guidelines/playing-audio)).

**Why it matters.** Cast is the feature most likely to fail silently (wrong device, dropped session).
Today the Cast glyph is identical whatever route is active, and the true device is only in the credits
line for some sources.

**Here.** `player/ImmersivePlayer.kt:513` (`AppleFootButton` with `Icons.Rounded.Cast`) and
`ui/components/AudioRoute.kt`. Swap the icon to a filled variant with the accent tint when a remote
route is active, and add the device name to the source line (`playingSourceLabel()` already has the
shape of that call).

**Risk.** None.

---

### 21. The queue's now-playing row is operable — **polish, S, impact ●●○○○, risk low**

**Apple.** The queue's current row carries its own transport, so the queue can be driven without
leaving it (INFERENCE from the sheet; consistent with the player being the queue's home per
[Apple Support](https://support.apple.com/guide/music-web/queue-up-your-songs-apdm275ada6c/web)).

**Why it matters.** Ours shows a playing indicator (`ImmersiveQueuePanel.kt:288`) but no controls; to
pause, you close the queue.

**Here.** `ImmersiveQueuePanel.kt:288-306`: add a compact play/pause + next to the now-playing heading,
bound to `SongPlayer` (the panel already touches it).

**Risk.** Low; the heading is inside a `LazyColumn` item, so no re-measure churn.

---

### 22. Glass audit: demote content-layer surfaces — **structural, M, impact ●●○○○, risk medium**

**Apple.** "**Don't use Liquid Glass in the content layer**… use standard materials for elements in the
content layer, such as app backgrounds" ([HIG Materials](https://developer.apple.com/design/human-interface-guidelines/materials#Liquid-Glass)).

**Why it matters.** It is both a taste rule and a frame rule (§5.2). Every glass surface on a scrolling
content layer is a per-frame sampling cost and a legibility risk.

**Here.** 31 call sites of `immersiveGlassSurface`. Most are correct (bars, sheets, player). The ones to
re-examine are the ones that sit *between* content: `screens/ImmersiveContextScreen.kt`'s
`AppleGlassCircle`s over a wash (`ImmersiveContextScreenParts.kt:470`), and any glass card inside
`LazyColumn` items. Replace them with a flat `Immersive.Raised`/white-alpha fill; keep glass for things
that float and move.

**Risk.** Medium: the glass circles on the album page are part of its look. Do this last and only where
a frame profile shows a cost.

---

## 7. What not to copy

- **Five tabs by default.** Apple has five because its five sections are different media. We have
  three and a detached Search; adding Radio (item 18) is the *only* addition that pays.
- **No sleep timer.** Apple's absence is not a feature. Keep ours, surface it.
- **Six pins.** A cap is a good idea; six is Apple's number for its own table. Ours can be a section
  header and no cap, as long as the pinned block is visually separated.
- **The "..."-first philosophy.** Apple hides many actions one level down. Our long-press sheet is a
  better instrument; the HIG rule we must keep is that nothing is *only* there.
- **Named-line lyric highlighting only.** Apple lights the line; we light the word. Do not regress.
- **State restoration.** Apple Music is widely criticised for not restoring where you were
  (the top comment on the iOS 27 feature story is precisely this). Ours should keep doing better.
- **Glass on the page itself.** The tab bar over a wash (iOS 26.4) is beautiful because the wash is
  opaque; putting glass *on* a mesh gradient would be the thing Apple's own page forbids.

## 8. Sources

**Apple design guidance** (all fetched 7 December 2026)
- HIG [Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars) · [Materials](https://developer.apple.com/design/human-interface-guidelines/materials) · [Color](https://developer.apple.com/design/human-interface-guidelines/color) · [Typography](https://developer.apple.com/design/human-interface-guidelines/typography) · [Layout](https://developer.apple.com/design/human-interface-guidelines/layout) · [Sheets](https://developer.apple.com/design/human-interface-guidelines/sheets) · [Modality](https://developer.apple.com/design/human-interface-guidelines/modality) · [Menus](https://developer.apple.com/design/human-interface-guidelines/menus) · [Context menus](https://developer.apple.com/design/human-interface-guidelines/context-menus) · [Sliders](https://developer.apple.com/design/human-interface-guidelines/sliders) · [Playing audio](https://developer.apple.com/design/human-interface-guidelines/playing-audio) · [Playing haptics](https://developer.apple.com/design/human-interface-guidelines/playing-haptics) · [Searching](https://developer.apple.com/design/human-interface-guidelines/searching) · [Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility) · [VoiceOver](https://developer.apple.com/design/human-interface-guidelines/voiceover) · [Motion](https://developer.apple.com/design/human-interface-guidelines/motion)
- [SF Pro, developer.apple.com/fonts](https://developer.apple.com/fonts/)
- [All new features in iOS 26 (PDF)](https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf) — Music section: AutoMix, Lyrics Translation and Pronunciation, Music Pins, Replay; and the animated-artwork + glass-controls sentence

**Apple support and product pages**
- [Use the music player controls on iPhone](https://support.apple.com/en-tm/guide/iphone/iph676daac9b/ios) — mini player, swipe-to-change-track, hold-to-rewind, tap-the-artist, AutoPlay/AutoMix/Crossfade toggles
- [See lyrics in Apple Music](https://support.apple.com/en-us/105076) — timed lyrics, Translation and Pronunciation, Larger Text
- [Image and lyrics on Mac](https://support.apple.com/guide/music/view-and-enter-lyrics-musf438ffc97/mac) — jump to a verse by selecting a line
- [Queue up your songs](https://support.apple.com/guide/music-web/queue-up-your-songs-apdm275ada6c/web) — Up Next, Clear, AutoPlay, drag, Play Next/Play Later
- [Apple Music Classical: queue](https://support.apple.com/guide/apple-music-classical/queue-up-your-music-hdr5xvmpmmy3/web) — a separate app for a separate media type
- [Listen to lossless music](https://support.apple.com/guide/apple-vision-pro/listen-to-lossless-music-devfb04be0c/visionos) — the lossless badge in Now Playing, tap for encoding
- [What's new in iOS 27](https://support.apple.com/guide/iphone/whats-new-in-ios-27-iphfed2c4091/ios) — the Liquid Glass slider "from ultraclear to fully tinted"
- [Apple Music: Spatial Audio and Lossless](https://www.apple.com/newsroom/2021/05/apple-music-announces-spatial-audio-and-lossless-audio/) — Atmos/Lossless badges on album pages
- [Apple introduces Liquid Glass (newsroom)](https://www.apple.com/newsroom/2025/06/apple-introduces-a-delightful-and-elegant-new-software-design/) — "real-time rendering… reacts to movement with specular highlights"; tab bars "shrink to bring focus to the content"
- [iOS 26: what's new for Apple Music (artists)](https://artists.apple.com/support/5550-ios-26-whats-new) — AutoMix "on by default", lyrics translation eligibility

**Reviews and reporting**
- MacStories, [iOS 26 review, Music chapter](https://www.macstories.net/stories/ios-and-ipados-26-the-macstories-review/15/) and [Design chapter on sheets](https://www.macstories.net/stories/ios-and-ipados-26-the-macstories-review/16/)
- 9to5Mac, [Apple Music in iOS 26.4](https://9to5mac.com/2026/03/25/apple-music-in-ios-26-4-has-new-design-for-albums-playlists-and-more/) and [Apple Music in iOS 27](https://9to5mac.com/2026/09/18/apple-music-in-ios-27-five-new-features-iphone/)
- Benjamin Mayo, [iOS 26.4 introduces a redesigned albums page](https://bzamayo.com/ios-26-new-album-page-design-music)
- Macworld, [Apple Music's swipe gesture](https://www.macworld.com/article/2918525/apple-music-finally-gets-a-swipe-gesture-to-change-tracks-and-ive-never-been-happier.html)
- MacRumors, [iOS 27: tone down Liquid Glass transparency](https://www.macrumors.com/how-to/ios-27-tone-down-liquid-glass-transparency/); 9to5Mac, [the iOS 27 slider](https://9to5mac.com/2026/06/15/ios-27-adds-new-liquid-glass-slider-on-iphone-heres-what-it-lets-you-do/)

**Repository cross-references**
- [MOTION.md](../MOTION.md) — springs, interruptibility, Liquid Glass rules, frame budget (WWDC25 219/284, WWDC18 803, tech talks 10855/10857)
- This checkout, `base/app/src/main/java/com/music/spotui/ui/immersive/**`, at 2.10.2
