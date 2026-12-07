# The visual system, audited against itself

Research written 7 December 2026, for the Immersive look as it stands in 7.1.1. This is not a list of
new screens: it is the places where the look stops looking like one app. `docs/research/apple-music-2026-12.md`
already covers what Apple Music does that we do not, and `docs/MOTION.md` covers Apple's motion model;
both are cited here only where they settle a question. Every claim about our code names file and line,
and every contrast ratio in this document was computed from the value in the code (WCAG 2.x relative
luminance, left in the tables so it can be re-checked).

**The short answer: our tokens are good and our call sites don't use them.** `ImmersiveTheme.kt` has a
correct type ramp, four text greys with measured contrast, five shapes and one gutter — and then nineteen separate
files write their own type sizes (61 hand-written `.sp` in `ui/immersive/` alone), their own
greys (46 distinct `copy(alpha = …)` values), their own horizontal insets (five: 16, 18, 20, 22, 28 dp)
and their own empty states (five variants). The single worst defect is measurable and appears on every
screen: **the accent's own buttons draw white on the accent, which is 3.15:1 on the default pink and
1.92:1 on the green accent a user can pick** — while three other places in the same codebase already do
it right, in black.

---

## 0. How this was measured

- `grep` over `base/app/src/main/java/com/music/spotui/ui/immersive/` for `fontSize`, `.sp`,
  `Color(0x`, `copy(alpha`, `RoundedCornerShape(`, `tween(`, `spring(`, `.size(` and `Toast.`.
  Counts below are those greps, not impressions.
- Contrast ratios from the literal colours in the code, compositing `Color.White.copy(alpha = a)` over
  `#000000` and over `Raised #1C1C1E` before computing the ratio. Apple's own thresholds are the ones
  cited in `docs/research/apple-music-2026-12.md` §2, and the HIG's accessibility table:
  "Up to 17 pts | All | 4.5:1 … 18 pts | All | 3:1 … All | Bold | 3:1"
  ([HIG Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility)).
- Android's touch-target floor is 48 × 48 dp; Apple's is 44 × 44 pt. Both are quoted where relevant.
- "Changes the look" is graded: **no**, **micro** (sub-pixel or only under a finger), **small** (one
  element drawn differently), **medium** (a repeated element), **large** (a screen's character).

---

## 1. What Apple still has that we do not, in the visual system specifically

The 22 items in `apple-music-2026-12.md` are mostly shipped, and I am not repeating them. Five things
remain, and four of them are one idea: **Apple derives a surface's text roles from the surface.**

### 1.1 A colour per role, not per screen

Apple ships every system colour twice — `systemRed` and its accessible variant — and says why:

> "**Prefer system-defined colors.** These colors have their own accessible variants that automatically
> adapt when people adjust their color preferences, such as enabling Increase Contrast…"
> — [HIG Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility)

And it states the number a text role has to clear, by size:

> "**Strive to meet color contrast minimum standards.** … Up to 17 pts, all, 4.5:1; 18 pts, all, 3:1;
> all, bold, 3:1." — same page.

Myspoti has one accent colour that is used as *text on black* (which passes: 6.66:1), as a *flat fill
behind white text* (which fails: 3.15:1), and as a *fill behind black text* (which passes: 6.66:1) —
three different roles, one value. Section 3.1 is the finding.

### 1.2 A control's material, never a solid strip under it

The HIG's rule for the top of a scrolling list is now explicit:

> "**Differentiate controls from content.** Take advantage of the Liquid Glass material … Instead of
> applying a solid or semi-opaque background color beneath controls, use a scroll edge effect to
> visually elevate controls above content."
> — [HIG Layout](https://developer.apple.com/design/human-interface-guidelines/layout)

Myspoti has the scroll edge effect (the floating header, `shell/ImmersiveTopBar.kt:164`,
`ImmersiveTopGlass`), and then puts a **solid** `Immersive.Page` strip under it on Search
(`screens/ImmersiveSearchScreen.kt:204`) and a solid black gradient strip on Apple-style pages
(`screens/ImmersiveContextScreenParts.kt:531`). Finding 3.14.

### 1.3 Placeholders for everything, spinners for nothing

> "**Show something as soon as possible.** … consider showing placeholder text, graphics, or animations
> as content loads, replacing these elements as content becomes available."
> — [HIG Loading](https://developer.apple.com/design/human-interface-guidelines/loading)

We do this beautifully on Home, Library, Search, Downloads and the album page
(`components/ImmersiveSkeletons.kt`, one shimmer, `SHIMMER_PERIOD_MS = 1400`). Extensions and Settings
still drop a `CircularProgressIndicator` into the middle of a row
(`pages/ImmersiveExtensionsScreen.kt:309`, `:331`, `pages/ImmersiveExtensionParts.kt:137`,
`pages/ImmersiveSettingsScreen.kt:1375`). Two loading languages. Finding 3.11.

### 1.4 One empty state, everywhere

Apple Music's library, queue and search empty states are the same component with different words (and
in iOS 26, a symbol). We have five. Finding 3.4.

### 1.5 A destructive colour that means destructive

Apple uses one red for "this deletes something", and it is in the row's *label*, not only in a
confirmation. We have three reds and one pink-instead-of-red. Finding 3.6.

---

## 2. The system as it exists (so the findings have something to fail against)

| Token | Value | Where |
|---|---|---|
| `Immersive.Page` | black, or the extension's BACKGROUND | `ImmersiveTheme.kt:21` |
| `Immersive.Raised` | `#1C1C1E` (black under AMOLED) | `:27` |
| `Immersive.Separator` | white 10 % | `:29` |
| `Immersive.Text` | white | `:32` |
| `Immersive.TextSecondary` | white 60 % — 7.37:1 on black, 6.83:1 on Raised | `:33` |
| `Immersive.TextTertiary` | white 50 % — 5.32:1 / 5.19:1 | `:38` |
| `Immersive.Accent` | extension accent, else the chosen accent, else `#FF4F7B` | `:40` |
| `Immersive.Destructive` | `#FF453A` | `:44` |
| Shapes | 6 / 10 / 14 / 14 / 14 dp | `:47-51` |
| Type | 34/41, 22/28, 20/25, 16/21, 15/20, 12/16, 30/36 | `:55-74`, `AppleTypeRamp` `:124-148` |
| `Gutter` | 20 dp | `:108` |
| `RowHeight` | 60 dp | `:109` |
| `BottomChrome` | 170 dp | `:111` |
| Motion | 150 / 320 / 420 / 600 / 400 ms; springs as response+damping | `motion/ImmersiveMotion.kt:51-57`, `:64-107` |

Everything below is a place that ignores one of those rows.

---

## 3. Findings

Each is tagged **structural** (changes how a piece is built), **cosmetic** (pixels only), or **skip**
(deliberately not worth it). "Look" is the size of the visible change.

### 3.1 Structural + cosmetic — the accent's own content is unreadable on it

`ImmersiveButton(filled = true)` paints `Immersive.Accent` and puts **white** label and glyph on it
(`components/ImmersiveButtons.kt:76-77`, fill applied at `:85`). Every empty state's action button is that button
(`:242`), and so is the lyrics panel's Share (`lyrics/ImmersiveLyricsPanel.kt:917`) and the local-files
"grant access" button (`pages/ImmersiveActivityScreens.kt:287`, `:354`). The selected segment of every
segmented control does the same (`pages/ImmersivePagesParts.kt:108-114`: pill in `Accent`, label
`Color.White`).

Computed, against the six accents a user can pick (`data/api/SupportReminder.kt:45-51`):

| Accent | white on it | black on it |
|---|---|---|
| default `#FF4F7B` | **3.15** | 6.66 |
| green `#1ED760` | **1.92** | 10.94 |
| blue `#509BF5` | **2.86** | 7.35 |
| purple `#AF7AF6` | **3.03** | 6.94 |
| pink `#F573A0` | **2.68** | 7.84 |
| orange `#FF9E3D` | **2.06** | 10.21 |

At 16 sp semibold, 4.5:1 is the requirement; even Apple's 3:1 bold allowance is missed on four of the
six. The correct pattern already exists in three places — the explicit badge (`Color.Black` on a tinted
fill, `player/ImmersivePlayer.kt:983`), the Apple play pill (`screens/ImmersiveContextScreen.kt:1134`),
and the menu's tick (`sheets/ImmersiveSongOptionsSheet.kt:404`).

**Should be:** `Immersive.OnAccent` — a token computed from the accent's luminance (`if (luminance > 0.18)
Color.Black else Color.White`), used by every fill that carries content; the segmented control, the
selected chip, and any future accent plate. **Look:** small, and it fixes the one place a first-time user
looks first (the button under "Nothing here yet"). Effort **S**.

### 3.2 Structural — the player's credits are not on the ramp

`player/ImmersivePlayer.kt:944-997` (and the byte-identical Original player at `:1609-1657`):

```kotlin
val lineH = if (state.adPlaying) 24.sp else 22.sp          // :944
style = Immersive.Title.copy(fontSize = 22.sp, lineHeight = lineH)        // :964  title
style = Immersive.Title.copy(fontSize = 20.sp, lineHeight = lineH,
                             fontWeight = FontWeight.W500)                // :997  artist
```

Three things are wrong at once. (a) `Title` is 22/**28**; the player rewrites the leading to **22** (24 while an ad plays) to fit a
fixed header, so the same style has two leadings in the app. (b) The artist line is *20 sp in Title* — the
largest, boldest second line in the product — where every other "title over subtitle" in the look is 16/15
(`components/ImmersiveRows.kt:252`, `ImmersiveRows.kt:257`). It is the same information a row shows as a
Subhead, drawn 33 % larger because the player's header was once a narrow column. (c) `lineH` changes with
`adPlaying`, so the leading of a *song* title depends on what is playing next.

**Should be:** two ramp steps, `Immersive.PlayerTitle` (22/26, the one deliberate leading exception, named)
and `Immersive.PlayerArtist` (17/22, W500 — still bigger than a row, no longer a second title), with the
leading never keyed on content. **Look:** small-to-medium on the player, which is the app's best screen and
its most type-inconsistent. Effort **S**. Note both players must change: this is finding 3.17's cost.

### 3.3 Cosmetic — four page titles for one role

| Page | Size | file:line |
|---|---|---|
| Every `ImmersivePage` / `ImmersiveLargeTitle` | LargeTitle 34/41 | `shell/ImmersiveTopBar.kt:388` |
| Album / playlist, Apple style on | 28/34 | `screens/ImmersiveContextScreen.kt:967` |
| Album / playlist, Apple style off | 30/36 | `:845` |
| Artist | 44/48, ExtraBold | `screens/ImmersiveArtistScreen.kt:211` |
| Queue / lyrics panel headings | 26/33 and 18/24, 20/26 | `lyrics/ImmersiveLyricsPanel.kt:734`, `:924`, `:930` |
| Section headers | Title 22/28 | `components/ImmersiveSections.kt:98` |
| Collapsed bar title | 17/22 semibold | `shell/ImmersiveTopBar.kt:170` |
| Collapsed bar title, Apple pages | 16/21 semibold | `screens/ImmersiveContextScreenParts.kt:531` |
| Group header in Settings | Caption 12, uppercased | `pages/ImmersivePage.kt:132` |

The 34 and the 30 are defensible (an album page has art above its name). 28 next to 30 is not: the same
page, one toggle apart, is 2 sp different. 44 on the artist and 34 everywhere else is the largest title in
the app and it is not the most important page. And there are two collapsed-bar titles, 1 sp apart, on
pages you can navigate between in one tap.

**Should be:** `Immersive.PageTitle` (34/41), `Immersive.HeroTitle` (30/36 — album, playlist, artist),
`Immersive.BarTitle` (17/22). Three names, applied everywhere. **Look:** medium — every page's name moves
by at most 2 sp, but the *reason* it is that size becomes legible. Effort **M**.

### 3.4 Structural — the empty state, drawn five ways

| Where | Shape | file:line |
|---|---|---|
| Friends, Search, Recents, What's New, Library, profiles, queue-of-a-show | `ImmersiveMessageState`: Body in TextSecondary, optional filled button, centred, 48 dp vertical | `components/ImmersiveButtons.kt:219-244` |
| Downloads | 120 dp illustration + **Title** + Subhead, centred, full screen | `pages/ImmersiveDownloadsScreen.kt:116-133` |
| Local Files | 120 dp illustration + **Title** + Subhead + button — the same component, copied | `pages/ImmersiveActivityScreens.kt:279-289` |
| Queue | a Body line, left-aligned, `padding(top = 32.dp)`, no icon, no action | `lyrics/ImmersiveQueuePanel.kt:421-427` |
| Hidden songs | Subhead centred inside an `immersiveBlock` | `pages/ImmersiveHiddenSongsScreen.kt:26-27` |
| Settings search | Subhead inside a block, no centring | `pages/ImmersiveSettingsScreen.kt:210` |

Two of these are the same bespoke layout duplicated (`LocalEmpty` is a copy of Downloads' block, down to
the 120 dp image and the 24/8 dp spacing), and the queue — the screen a user is most likely to find empty
while looking for something to play — gets the least of it: one sentence at the top of a scrolling list.

**Should be:** one `ImmersiveEmptyState(illustration?, title, body, action?)` with the Downloads/LocalFiles
layout (it is the better one), and `ImmersiveMessageState` demoted to an inline banner for *errors inside a
list*. The queue gets a title, a body and "Find something to play".
**Look:** medium on three screens. Effort **M**.

### 3.5 Structural — two row systems, chosen by a preference, inside one page

The album/playlist track list has two row components:

| | App row | Apple-style row |
|---|---|---|
| cover | 52 dp, radius 6 (`components/ImmersiveRows.kt:54,137`) | 44 dp, radius 5 (`screens/ImmersiveContextScreenParts.kt:423-424`) |
| title | Body 16 Medium (`ImmersiveRows.kt:65`) | Body **15** Medium (`:427`) |
| subtitle | Subhead 15, TextSecondary 60 % (`ImmersiveRows.kt:257`) | Caption **12**, white **55 %** (`:428`) |
| more | 36 dp disc hanging into the gutter | same |

So turning "Apple Music style pages" on
(`data/preferences/ApplePagesPref.kt`) changes every row's cover by 8 dp, its title by 1 sp and its
subtitle by **3 sp and 5 % of white** — on the page whose header already changed by 2 sp (3.3) and whose
back disc moved 4 dp (3.13). The row is the same row. `screens/ImmersiveContextScreenParts.kt:627`
then uses a *third* combination (14 sp at 60 %) for the "show more" rows in the same list.

Separately, `screens/ImmersiveLibraryScreen.kt:687-717` (`LibraryEntryRow`) and `:655-676` (followed
artists) are hand-written copies of `ImmersiveListRow` — 52 dp cover, 14 dp gap, Body Medium, Subhead —
that will drift the first time one of the three is touched.

**Should be:** one row, parameterised by `compact: Boolean` (52/16/15 or 44/15/12 is a legitimate density
choice; it is not a legitimate *style* choice), and the library rows collapse into `ImmersiveListRow` with
a `trailing` pin. **Look:** medium — the Apple-page list gets 3 sp denser, which is the point of the style.
Effort **L**. Structural.

### 3.6 Cosmetic — three reds and a pink

| Token | Value | Used for |
|---|---|---|
| `Immersive.Destructive` | `#FF453A` | menu rows, dialogs, swipe-to-delete (`pages/ImmersivePage.kt:191`, `components/ImmersiveButtons.kt:44`) |
| `AppDestructive` (Classic) | `#F15E6C` | leaked by `theme/Color.kt:22` |
| `Color(0xFFF15E6C)` literal | `#F15E6C` | the profile's "Block" button (`people/ImmersiveProfileScreen.kt:264`) |
| `Immersive.Accent` | pink | `ImmersiveSheetOption(danger = true)` (`sheets/ImmersiveSheet.kt:297`) |
| `Warning` (Classic) | imported from `ui/screens` | every extension incompatibility line (`pages/ImmersiveExtensionDetail.kt:171-191`) |

The sheet's "danger" row — Delete playlist, Remove downloads — is drawn in the accent, i.e. the same pink
as "Add to queue", while the identical action in a group row (`pages/ImmersivePagesParts.kt:275`) is red. The
profile's Block button uses a *fourth* colour because someone pasted Classic's red literal.

**Should be:** `Immersive.Destructive` only, plus `Immersive.DestructiveFill` if a plate is needed;
`Warning` moved into `ImmersiveTheme` as `Immersive.Warning` (`#FFD60A`) so the extensions pages stop
importing the Classic look. **Look:** small, but it is the difference between "this is the same app" and
"this dialog came from somewhere else". Effort **S**.

### 3.7 Cosmetic — 46 greys for four jobs

`grep -o 'copy(alpha = …)'` over `ui/immersive/` returns **46 distinct alpha values** in 61
`Color.White.copy`/`Color.White` sites. The ones that matter are the text ones, because the four tokens
that exist are already correct:

| Value | Ratio on black | Where | Verdict |
|---|---|---|---|
| 0.60 `TextSecondary` | 7.37 | rows, subtitles, sheet notes | correct |
| 0.55 | 6.25 | Apple row subtitle (`ImmersiveContextScreenParts.kt:428`) | a fifth grey |
| 0.50 `TextTertiary` | 5.32 | footers, chevrons | correct |
| 0.45 `UNSUNG_ALPHA` | 4.43 | lyrics, as a *layer* alpha (`look/SweptLyricLine.kt:69`) | **under 4.5**, and over artwork it is arbitrary |
| 0.40 down to 0.26 | 3.66 → 2.09 | disabled glyphs and quiet plates (a disabled extension icon at 0.30, `pages/ImmersiveExtensionParts.kt:96`; the player's unlit glyphs at 0.75, `player/PlayerControls.kt:843`) | decorative only — fine as icons, wrong as any text |

The unsung lyric is the one to fix: the words you have not sung yet are the ones you are reading ahead
to, and they are 45 % of white over a mesh gradient that can be any brightness. Over a pale sleeve
(≈ `#C0B8D0`) that is below 2:1.

**Should be:** a `TextAlpha` enum with four members — Primary 1.0, Secondary 0.60, Tertiary 0.50,
Disabled 0.30 — and a lint-visible rule that `Text(` takes a token, not a `copy(alpha = …)`; the unsung
line switches from a layer alpha to an explicit `TextSecondary` (colour, not opacity), which also stops
it dimming the *sung* sweep. **Look:** small for most screens, medium in lyrics. Effort **M**.

### 3.8 Cosmetic — cover corners are chosen by size, so the same size gets three radii

`components/ImmersiveCover.kt:75` defaults to `CoverMedium` (10 dp) and every call site passes its own
shape. The result, by rendered size:

| Size | Radius | Where |
|---|---|---|
| 40 dp | 6 (`CoverSmall`) | recently played (`pages/ImmersiveRecentlyPlayedScreen.kt:309`) |
| 44 dp | 6 | episode rows (`podcast/ImmersiveEpisodeRow.kt:75`), activity (`pages/ImmersiveActivityScreens.kt:178`) |
| 44 dp | **5** | Apple rows (`ImmersiveContextScreenParts.kt:424`) |
| 52 dp | 6 | song rows (`components/ImmersiveRows.kt:137`) |
| 52 dp | **8** | sheet header (`sheets/ImmersiveSheet.kt:190`), mini player art (`player/ImmersiveMiniPlayer.kt:78`) |
| 64 dp | 6 | podcast episode rows |
| 72 dp | 10 | search top result (`screens/ImmersiveSearchScreen.kt:799`) |
| 120 dp | 10 | both empty-state illustrations |
| full width | 14 (`CoverLarge`) | episode hero, show header |

The same album, at the same 52 dp, is 6 dp in a list and 8 dp in the sheet that lists the same song's
options, one tap apart. The player's own sleeve is 8 (`ArtCorner`, `player/ImmersivePlayer.kt:182`) while
the album page's sleeve is 12 and the Apple sleeve is 8 — and the cover you tap in the player is the page
you land on.

**Should be:** radius as a function of rendered size (the iOS convention: 4 dp up to 48, 6 dp to 96,
10 dp above), computed inside `ImmersiveCover` and overridable only for art. **Look:** micro to small,
everywhere at once. Effort **S**.

### 3.9 Cosmetic — five horizontal insets and a sheet that uses three of them

`Immersive.Gutter = 20.dp` (`ImmersiveTheme.kt:108`). Around it: 16 (`AppleRowTitle` rows,
`ImmersiveContextScreenParts.kt:543`), 18 (sheet menu rows, `sheets/ImmersiveSheet.kt:248`), 22 (sheet
title and rows, `:160`, `:249`), 28 (`HeaderGutter`, `screens/ImmersiveContextScreen.kt:161`), and 12
(mini player, `player/ImmersiveMiniPlayer.kt:131`).

One sheet contains three of them: its title at 22 dp (`sheets/ImmersiveSheet.kt:160`), its track header at
20 dp (`:187`), its rows at 22 dp (`:249`), its menu rows at 18 dp (`:248`). The cover in the header
therefore sits 2 dp right of the glyph in the row under it, and the label sits 2 dp right of the title above
it.

**Should be:** `Gutter` 20 for pages, `Inset` 16 for anything inside a plate, `SheetInset` 20 for
everything in a sheet (iOS uses 20 inside `.insetGrouped` sheets for all three). The 28 dp header gutter
is `Gutter + 8` because the Apple sleeve is inset *further* — that one is a deliberate exception and should
be named `HeroGutter`. **Look:** small but pervasive; it is the finding that most makes screenshots of
different screens look "almost aligned". Effort **S–M**.

### 3.10 Structural — touch targets below the floor, and no compensation

`immersiveClickable` (`components/ImmersiveClickable.kt:60`) applies `combinedClickable` and **no**
minimum touch size, so the drawn size is the hit size:

| Control | Size | file:line |
|---|---|---|
| Player's like / more discs | **34 dp** | `player/PlayerControls.kt:455` |
| Lyrics / queue toggle chips | **36 dp** | `components/ImmersiveButtons.kt:149` |
| Row "more" ⋮ | **36 dp** | `components/ImmersiveRows.kt:287` |
| Download cancel | **32 dp** | `pages/ImmersiveDownloadsScreen.kt:219` |
| Extension row icon | **36 dp** | `pages/ImmersiveExtensionParts.kt:92` |
| Recents play | **30 dp** | `pages/ImmersiveRecentlyPlayedScreen.kt:283` |
| What's New play | **38 dp** | `pages/ImmersiveWhatsNewScreen.kt:180` |
| Episode row play | **40 dp** | `podcast/ImmersiveEpisodeRow.kt:156` |
| Owner name on an album page | text height only (~24 dp) | `screens/ImmersiveContextScreen.kt:1168-1190` |
| Segmented control segment | 38 dp tall (46 in its tray) | `pages/ImmersivePagesParts.kt:123` |
| Tab bar action (minimized) | 38 dp | `shell/ImmersiveTopBar.kt:87` |

The player's 34 dp disc is 71 % of the 48 dp floor, and it sits between the artist line and a second
disc of the same size, so the two most mis-tapped controls in the app are adjacent. `ImmersiveMoreButton` solves the geometry properly (a 36 dp target hung 14 dp into the
gutter via `hangIntoGutter`, `components/ImmersiveRows.kt:281-303`) — the pattern exists, it is just not
used by the other eight.

**Should be:** the touch area grows, the drawing does not. A `Modifier.touchTarget(min = 48.dp)` that
expands the pointer input without changing layout (the same trick `hangIntoGutter` uses in reverse), applied
inside `immersiveClickable`. **Look:** none. Effort **S**. Structural, and the highest accessibility
return in the document.

### 3.11 Cosmetic — skeletons and spinners, side by side

`components/ImmersiveSkeletons.kt` is the model: shimmer, `BlockShape` 6 / `LineShape` 4
(`:52-53`), ragged widths so a column of rows reads as text (`:60-61`), a skeleton per screen that matches
the real metrics (`immersiveSongRowSkeleton` at `:117-124` is exactly `RowCover` + `Gutter`). Home, Library,
Search, Downloads, album, profile, artist and the queue-panel lyrics all use it.

Then four screens use `CircularProgressIndicator`, at four different sizes, with three different colours:
20 dp accent (`pages/ImmersiveExtensionsScreen.kt:309`), 20 dp accent
(`pages/ImmersiveExtensionParts.kt:137`), 22 dp accent (`pages/ImmersiveSettingsScreen.kt:1375`), and the
player's 38 dp white (`player/PlayerControls.kt:526`, `player/ImmersivePodcastPlayer.kt:477`, `:913`).

The player's 38 dp spinner is fine — it stands where the play glyph was, and the rows around it are not
waiting. The three 20 dp ones are not: they replace a *row* of the settings page while the rest of the page
is already drawn, which is the case the skeleton was invented for.

**Should be:** `ImmersiveInlineLoading(height)` — one shimmer bar in a group row's shape — for anything
that loads inside an already-drawn page; `CircularProgressIndicator` only inside a control that already
occupied its footprint. **Look:** small. Effort **S**.

### 3.12 Cosmetic — the motion tokens are right and the call sites are not on them

`motion/ImmersiveMotion.kt:51-57` names five durations and `:78-107` five springs. Outside it:

| Duration | Count | Example |
|---|---|---|
| `tween(250)` | **12** | every player panel crossfade, `player/ImmersivePlayer.kt:503, 739, 1086, 1127, 1148, 1402, 1796, 1839, 1860, 2037` |
| 180 / 160 / 150 / 120 | 8 | glyph crossfades (`player/PlayerControls.kt:469, 934-935`, `lyrics/ImmersiveQueuePanel.kt:536`) |
| 200 | 3 | pill segment icons (`player/PlayerControls.kt:847`), lyric blur (`lyrics/ImmersiveLyricsPanel.kt:653`) |
| 220 / 350 / 400 / 420 | 6 | volume settle (`player/PlayerState.kt:250`), context tint (`screens/ImmersiveContextScreen.kt:297`), lyric glow (`ImmersiveLyricsPanel.kt:775`) |
| 720 | 2 | canvas open (`player/ImmersivePlayer.kt:873`, `:1537`) |

250 ms appears twelve times and has no name; `MEDIUM_MS` is 320 and is used twice. Meanwhile two
`animateColorAsState` calls with **no spec at all** fall back to Compose's `spring()`
(`components/ImmersiveRows.kt:98`, `:184`) — precisely the "never inherit Compose's 1500f default" rule
`docs/MOTION.md` §2 asks us to break. And `ImmersiveChoiceRow` animates a *colour* with
`placementSpring()` (`pages/ImmersivePage.kt:285`), a spring named for moving things.

This is not a request to change the numbers (MOTION.md's first recommendation — damping by input type —
has been partly reversed by 7.1.0's "bouncier motion", and that is a product decision, not a drift). It is a
request to **name** them: `PANEL_MS = 250`, `GLYPH_MS = 180`, and `ImmersiveMotion.colorFade()` used by
every colour animation.

**Should be:** the four missing constants, in `ImmersiveMotion`, and a test that greps the tree for
`tween([0-9]` outside `motion/`. **Look:** none today; it is what stops the look from acquiring a fourth
duration next release. Effort **S**.

### 3.13 Cosmetic — the Apple-style page moves the back button 4 dp and the title 1 sp

| | Normal page | Apple-style page |
|---|---|---|
| back disc inset | `Immersive.Gutter` = 20 dp (`shell/ImmersiveTopBar.kt:182`) | 16 dp (`screens/ImmersiveContextScreenParts.kt:543`) |
| back disc size | 44 → 38 dp while minimized (`shell/ImmersiveTopBar.kt:84-87`) | fixed 44 dp (`:546-556`) |
| collapsed title | 17/22 semibold (`shell/ImmersiveTopBar.kt:170`) | 16/21 semibold (`ImmersiveContextScreenParts.kt:531`) |
| scrim | glass panel with rounded bottom corners | black 55 % gradient (`:517-519`) |
| actions | one glass pill, right at `Gutter` | two separate discs, `spacedBy(10.dp)` |

Scroll an album page, open a track's artist, and the single most-repeated control in the app has moved
4 dp left and its label shrank. This is exactly the class of thing the brief calls "2 dp off": not wrong on
either screen, wrong between them.

**Should be:** the Apple floating bar consumes `LocalBarControlSize` and the same `Gutter`; the two bars
differ only in *whether* there is a bar behind them. **Look:** small. Effort **S**.

### 3.14 Cosmetic — a solid strip under a glass bar

The Search page's sticky field is wrapped in `background(Immersive.Page)`
(`screens/ImmersiveSearchScreen.kt:204`) so the list does not show through it. The page also draws the
floating glass header above it (`shell/ImmersiveTopBar.kt:164`). The result: a black rectangle whose top
edge is where the glass ends, visible while the glass is still fading in (collapse < 1), and on the Apple
pages a black gradient strip (`ImmersiveContextScreenParts.kt:531`) that *replaces* the material rather
than sitting under it.

This is the HIG rule from §1.2, and Myspoti already has the answer three files away: `ImmersiveTopGlass`
draws the material over content, so the sticky header needs no fill at all if it is drawn *under* the glass
panel — which it is.

**Should be:** delete the `background(Immersive.Page)` on the sticky header and let the glass panel cover
it; on Apple pages, keep the scrim but derive it from the wash's own page colour rather than
`Color.Black`. **Look:** small, and only during a scroll — which is to say, always. Effort **S**.

### 3.15 Structural — a Material dialog, a Material text field, and Classic's palette, on the backup page

`pages/ImmersiveSettingsScreen.kt:940-975`: `androidx.compose.material3.AlertDialog` with
`containerColor = tone(0xFF282828)`, titles in `AppText`, body in `AppMuted` at `fontSize = 13.sp`, and a
raw `OutlinedTextField` — inside the Immersive settings page, whose every other row is an
`ImmersiveGroupRow` and whose every other dialog is `ImmersiveAlertDialog` (glass, 28 dp,
`sheets/ImmersiveAlertDialog.kt:13`). This is the one place in the app where a user can see the Classic look
through the Immersive one.

**Should be:** `ImmersiveAlertDialog` plus a `ImmersiveTextField` (the search field already has the plate:
`components/ImmersiveSearchField.kt`). **Look:** large for that one dialog, zero elsewhere. Effort **S**.

### 3.16 Structural — 24 toasts as the entire feedback system

`Toast.makeText` appears 24 times across 9 files (`lyrics/ImmersiveLyricsPanel.kt`,
`pages/ImmersiveDownloadsScreen.kt`, `pages/ImmersiveExtensionDetail.kt`,
`pages/ImmersiveSettingsScreen.kt`, `people/ImmersiveProfileScreen.kt`, `player/PlayerBridge.kt`,
`screens/ImmersiveContextScreen.kt`, `screens/ImmersiveContextScreenParts.kt`,
`sheets/ImmersiveSongOptionsSheet.kt`). Toasts are the Classic look's feedback, they ignore the look
entirely, they cannot be styled, they stack at the bottom where the tab bar and mini player are, and on
Android 12+ they are queued behind the system's own. A "Downloaded" confirmation arrives in a system box
over the floating tab bar, a moment after the row it referred to already changed state.

**Should be:** a single `ImmersiveSnack` — a small glass capsule above the tab bar, `MEDIUM_MS` in,
4 s out, one at a time — and the destructive/successful paths routed through it. Where the state is
already visible (a download badge, a saved heart), say nothing at all: the look's success case is silence
plus a haptic, which is what `Haptics.confirm()` is for (`di/Haptics.kt:21-28`) and which most of these
call sites already do.
**Look:** medium — 24 system boxes replaced by one thing that matches. Effort **M**.

### 3.17 Structural / skip — three player styles, two of them the same code twice

`data/preferences/PlayerStylePref.kt:21` offers ORIGINAL, FULL_BLEED, GLASS. `player/ImmersivePlayer.kt`
holds a full implementation of the first (`~1190-1500`) and of the others (`~180-880`, `~900-1190`), with
the credits block, the panel host, the backdrop and the canvas duplicated: `PlayerCredits`/`OriginalPlayerCredits`,
`PlayerBackdrop`/`OriginalPlayerBackdrop`, `CANVAS_OPEN_MS`/`ORIGINAL_CANVAS_OPEN_MS` (both 720), and the
`Crossfade(tween(250))` repeated six times. Every typographic fix in 3.2 must land `:964` *and* `:1629`,
`:997` *and* `:1657`, `:983` *and* `:1646` — and the two are already 0 sp apart only because someone
remembered.

**Recommendation: skip fixing it, and instead stop adding to it.** Deleting ORIGINAL is a product
decision (7.1.0 made GLASS the default and ORIGINAL the fallback); the engineering rule worth adopting is
that the two styles share `PlayerControls.kt` already, and should share the credits row, the panel host and
the backdrop next time either is touched. Say so in the file's header, do not rewrite it now.
**Effort L. Look: none.**

### 3.18 Micro — two duration formats

`components/ImmersiveRows.kt:315-321` formats `h:mm:ss` above an hour ("1:05:00"); the player's clock
(`player/PlayerControls.kt:395-397`) formats `m:ss` always, so a 65-minute episode reads "65:00" in the
scrubber and "1:05:00" in the row you tapped. Podcast rows (`podcast/ImmersiveEpisodeRow.kt`) use a third
formatter. **Should be:** one `Timecode.format(ms, hourAbove = 3600_000)`, used by all three. **Look:**
micro. Effort **S**.

### 3.19 Micro — six icons out of 221 are not Rounded

`Icons.Rounded` appears 215 times; `Icons.Filled` twice (`screens/ImmersiveMessagesScreen.kt:131`, `:168`)
and `Icons.Outlined` four times (`screens/ImmersiveContextScreen.kt:590`, `:1377`,
`screens/ImmersiveMessagesScreen.kt:137`, `screens/ImmersiveSearchScreen.kt:546`). At 22 dp the weight
difference between Outlined's 2 dp stroke and Rounded's filled forms is visible next to eight filled
glyphs in the same row. **Should be:** Rounded, all of them. **Look:** micro. Effort **S**.

### 3.20 Micro — a hairline has three whites

`Immersive.Separator` is white 10 % (`ImmersiveTheme.kt:29`); `Immersive.GlassEdge` is 12 % (`:42`); the
cover border is a literal 12 % (`components/ImmersiveCover.kt:60`); the artist sleeve border is a literal
10 % (`screens/ImmersiveArtistScreenParts.kt:360`); the queue's "carried row" veil is 14 %
(`lyrics/ImmersiveQueuePanel.kt:450`); the tab bar's unselected indicator is a literal 12 %
(`shell/ImmersiveTabBar.kt:225`). Six values, three meanings (a separator, a rim, a highlight).
**Should be:** `Separator`, `Rim`, `Highlight`. **Look:** micro. Effort **S**.

### 3.21 Cosmetic — the tab bar's labels sit outside the ramp

`shell/ImmersiveTabBar.kt:85-89` defines its own `TextStyle`: 11 sp / 14 sp, Medium, in
`ImmersiveSans` read directly rather than through `Immersive`. That is correct behaviour for a label that
must not grow past its pill (7.0.0 says the bar keeps glyphs rather than cutting words at 320 dp), and 11
sp is iOS's caption size — but it is the one text in the app that does not come from `ImmersiveTheme`, and
it is set in seconds in a file that also measures the bar by `fontScale`. Leave the size; **route it
through a named token** (`Immersive.TabLabel`) so the next person changing the ramp sees it.
**Look:** none. Effort **S**.

### 3.22 Micro — the player's artist line is at 72 % white, over artwork

`player/ImmersivePlayer.kt:1000`: `color = tint.value.copy(alpha = 0.72f)` — 10.59:1 on black, but the
player's ground is the artwork's mesh, which can be near-white. The comment above it
("Over the sleeve itself the artist can no longer be a whisper: it is lifted well above the fade's dark")
knows the problem and solves it by guessing. The sleeve also fades to the page colour at its foot
(`PlayerBackdrop`, `:900-914`), so the *actual* behind the line is a known value — the fade's colour — and
the line should be `TextSecondary` over that, not 72 % over nothing. **Should be:** the credits block gets
its own scrim (`applePagePage(tint)`-style gradient at 0.55, as the Apple header does,
`screens/ImmersiveContextScreenParts.kt:517-519`), and then `TextSecondary`. **Look:** small, and it makes the
player legible on a white album cover. Effort **S**.

### 3.23 Micro — the queue's drag veil is a light wash, its dim is 40 %

`lyrics/ImmersiveQueuePanel.kt:448-452`: the carried row gets `Color.White.copy(alpha = 0.14f)` and the
others fade to `DIMMED_ALPHA = 0.4f`. The library's reorder instead scales the row to 1.03 and fills it
with `Immersive.Raised` (`screens/ImmersiveLibraryScreen.kt:619-620`). Two reorder gestures — both
long-press-then-drag, both in the same app — communicate "I have picked this up" in two different visual
languages. **Should be:** one `ImmersiveMotion.carried()` treatment. **Look:** small. Effort **S**.

### 3.24 Cosmetic — the radius ladder has no rungs

Sheet 28 (`sheets/ImmersiveSheet.kt:72`), dialog 28 (`sheets/ImmersiveAlertDialog.kt:13`), header
bottom corners 28 (`shell/ImmersiveTopBar.kt:422`), player sheet 32 (`player/ImmersivePlayer.kt:1933`),
Home facets bar 22 (`screens/ImmersiveHomeScreen.kt:305`), browse tile 18 (`screens/ImmersiveSearchBrowse.kt:180`),
home chip 12 (`screens/ImmersiveHomeChips.kt:35`), shelf card 14 (`Immersive.CoverMedium`/`HeroCard`),
segmented control 8 (`pages/ImmersivePagesParts.kt:121`), settings font swatch 9 and 10
(`pages/ImmersiveSettingsScreen.kt:1157`, `:1172`), accent chip 18 and 19
(`pages/ImmersiveDiscoverScreens.kt:246`, `:278`). The player's sheet is 4 dp rounder than every other
sheet — the one plate that opens over the whole screen and has the most corner to see.

**Should be:** a named ladder — 8 (control), 12 (chip), 14 (card), 20 (large card), 28 (sheet/dialog),
and the player sheet at 28 like the rest. **Look:** small. Effort **S**.

---

## 4. What is cosmetic, what is structural, and what I would skip

**Structural (five, and they are the expensive ones):** the two row systems (3.5), three player styles
(3.17), toasts as feedback (3.16), one empty-state component (3.4), and expanded touch targets (3.10 —
structural in mechanism, S in size).

**Cosmetic but high-impact (in rank order):** the accent's content colour (3.1), player type (3.2), page
titles (3.3), sheet insets (3.9), cover radii (3.8), the leaked Material dialog (3.15), the solid strip
under glass (3.14).

**I would skip:**
- **Rewriting the Original player.** 3.17 is real but the cost is a week and the benefit is none to a
  user on the default style. Share code from now on, do not refactor today.
- **Raising the tab bar's label from 11 sp.** It is iOS's caption size, it already degrades gracefully to
  glyphs, and changing it would break the bar's measured width at large text.
- **A "Disabled" text grey below 0.45.** The 0.35-0.40 alphas are all on *glyphs* and *plates*, where
  contrast rules for text do not apply. Only the unsung lyric is text, and 3.7 fixes it.
- **Rewriting every `.sp`.** The 61 sites are real, but half are legitimate one-offs (a 10 sp explicit
  badge, a monospace URL at 10-11 sp, a 44 sp artist name). Fix the thirteen that belong to a role that
  exists (3.2, 3.3, 3.21) and leave the rest.
- **More motion.** `docs/MOTION.md` §2's advice stands and 7.1.0 moved the other way on purpose; the only
  motion work here is naming what exists (3.12).

---

## 5. The ranked list

Ranked by how noticeable the defect is to a user in an ordinary session, not by effort. Look-change
abbreviations: none / micro / small / medium / large.

| # | Item | What | Files | Effort | Impact | Look | Class |
|---|---|---|---|---|---|---|---|
| 1 | **White on the accent** | Filled buttons, selected segments and selected chips put white on the accent: 3.15:1 default, 1.92:1 green. Add `Immersive.OnAccent` (black above 0.18 luminance). Three places already do it right. | `ImmersiveTheme.kt`, `components/ImmersiveButtons.kt:76-86`, `pages/ImmersivePagesParts.kt:108-114`, `screens/ImmersiveHomeChips.kt` | S | **Critical** (a11y) | small | cosmetic |
| 2 | **Touch targets** | 34-40 dp hit areas on the player's like/more, the toggle chips, the row ⋮, download cancel, recents play, segments, the album-page owner line. Add `Modifier.touchTarget(48.dp)` inside `immersiveClickable`. | `components/ImmersiveClickable.kt:60`, `player/PlayerControls.kt:455`, `components/ImmersiveButtons.kt:149`, `components/ImmersiveRows.kt:287` +8 | S | **High** (a11y) | none | structural |
| 3 | **Player credits off-ramp** | Title 22/26 (ramp is 22/28), artist 20/26 W500, leading keyed on `adPlaying`. Two steps: `PlayerTitle`, `PlayerArtist`. Land in both player styles. | `player/ImmersivePlayer.kt:944,964,997,1609,1629,1657` | S | High | small–medium | cosmetic |
| 4 | **Empty states, five ways** | Downloads & Local Files duplicate the same block; the queue gets one left-aligned line; library/hidden-songs/settings get a Subhead. One `ImmersiveEmptyState(illustration, title, body, action)`. | `pages/ImmersiveDownloadsScreen.kt:116-133`, `pages/ImmersiveActivityScreens.kt:279-289`, `lyrics/ImmersiveQueuePanel.kt:421-427`, `pages/ImmersiveHiddenSongsScreen.kt:26`, `components/ImmersiveButtons.kt:219` | M | High | medium | structural |
| 5 | **Page titles, four sizes** | 34/41, 30/36, 28/34, 44/48 for the same role; collapsed bar 17 vs 16. Name `PageTitle`, `HeroTitle`, `BarTitle`. | `shell/ImmersiveTopBar.kt:170,388`, `screens/ImmersiveContextScreen.kt:845,967`, `screens/ImmersiveArtistScreen.kt:211`, `screens/ImmersiveContextScreenParts.kt:531` | M | High | small each, medium in sum | cosmetic |
| 6 | **Two row systems on one page** | Album rows are 52/16/15 or 44/15/12 depending on a toggle; a third mix at `:627`. One row with `compact: Boolean`. Fold `LibraryEntryRow` and the followed-artists row in. | `components/ImmersiveRows.kt`, `screens/ImmersiveContextScreenParts.kt:423-428,627`, `screens/ImmersiveLibraryScreen.kt:655,687` | L | High | medium | structural |
| 7 | **Sheet insets 20 / 22 / 18** | One sheet uses three horizontal insets; cover is 2 dp off the glyph under it. `Gutter` 20 (page), `Inset` 16 (in a plate), `SheetInset` 20, `HeroGutter` 28. | `sheets/ImmersiveSheet.kt:160,187,230,248`, `screens/ImmersiveContextScreen.kt:161` | S–M | High | small, pervasive | cosmetic |
| 8 | **46 greys** | `TextAlpha` enum (1.0 / 0.60 / 0.50 / 0.30); ban `copy(alpha = …)` on text; the unsung lyric leaves layer-alpha for an explicit colour. | `ImmersiveTheme.kt:32-38`, `look/SweptLyricLine.kt:69`, `lyrics/ImmersiveLyricsPanel.kt:714-722`, `screens/ImmersiveContextScreenParts.kt:428` | M | Medium-High | small (lyrics: medium) | cosmetic |
| 9 | **Three reds and a pink** | `#FF453A`, `#F15E6C` twice, `Warning` imported from Classic, and "danger" sheet rows in the accent. One `Destructive`, one `Warning`. | `theme/Color.kt:22`, `people/ImmersiveProfileScreen.kt:264`, `sheets/ImmersiveSheet.kt:297`, `pages/ImmersiveExtensionDetail.kt:171` | S | Medium | small | cosmetic |
| 10 | **A Material dialog in the Immersive settings** | `material3.AlertDialog` in Classic colours + `OutlinedTextField`, on the backup page. | `pages/ImmersiveSettingsScreen.kt:940-975`, `sheets/ImmersiveAlertDialog.kt:13` | S | Medium | large (that dialog) | structural |
| 11 | **Solid strip under glass** | Search's sticky header fills `Immersive.Page` under the floating glass; Apple pages replace the material with a black gradient. | `screens/ImmersiveSearchScreen.kt:204`, `screens/ImmersiveContextScreenParts.kt:531` | S | Medium | small | cosmetic |
| 12 | **Cover radii by size, not role** | 52 dp is 6 in a row and 8 in the sheet; 44 dp is 5, 6, 10 in three places; the player's sleeve (8) differs from the page's (12). Derive from size inside `ImmersiveCover`. | `components/ImmersiveCover.kt:75`, `ImmersiveRows.kt:137`, `sheets/ImmersiveSheet.kt:190`, `player/ImmersivePlayer.kt:182`, `screens/ImmersiveContextScreen.kt:154` | S | Medium | micro–small | cosmetic |
| 13 | **Apple-page bar drift** | Back disc 20 vs 16 dp, 44 vs 38 when minimized, title 17 vs 16 sp, scrim vs glass. One bar, parameterised by material. | `shell/ImmersiveTopBar.kt:84-87,170,180`, `screens/ImmersiveContextScreenParts.kt:517-556` | S | Medium | small | cosmetic |
| 14 | **26 unnamed durations** | `tween(250)` twelve times; two `animateColorAsState` on Compose's default spring; a colour on `placementSpring`. Name `PANEL_MS`, `GLYPH_MS`, `ImmersiveMotion.colorFade()`. | `motion/ImmersiveMotion.kt`, `player/ImmersivePlayer.kt` ×10, `components/ImmersiveRows.kt:98,184`, `pages/ImmersivePage.kt:285` | S | Medium (future) | none | cosmetic |
| 15 | **Skeletons vs spinners** | Three 20 dp spinners inside already-drawn settings/extension pages. `ImmersiveInlineLoading`. | `pages/ImmersiveExtensionsScreen.kt:309,331`, `pages/ImmersiveExtensionParts.kt:137`, `pages/ImmersiveSettingsScreen.kt:1375` | S | Medium | small | cosmetic |
| 16 | **24 toasts** | System boxes as the whole feedback system, over the tab bar. One glass `ImmersiveSnack`; silence + haptic where the state is already visible. | 9 files, see 3.16 | M | Medium | medium | structural |
| 17 | **The player's artist over artwork** | 72 % white on an unknown ground. Own scrim, then `TextSecondary`. | `player/ImmersivePlayer.kt:1000` | S | Medium | small | cosmetic |
| 18 | **Two reorder languages** | Queue: 14 % white veil + 40 % dim. Library: 1.03 scale + `Raised` fill. One `carried()` treatment. | `lyrics/ImmersiveQueuePanel.kt:448-452`, `screens/ImmersiveLibraryScreen.kt:619-620` | S | Low-Medium | small | cosmetic |
| 19 | **Radius ladder** | 8 / 12 / 14 / 18 / 22 / 28 / 32, the player's sheet 4 dp rounder than every other sheet. | `player/ImmersivePlayer.kt:1933`, `screens/ImmersiveHomeScreen.kt:305`, `screens/ImmersiveSearchBrowse.kt:180`, `screens/ImmersiveHomeChips.kt:35` | S | Low-Medium | small | cosmetic |
| 20 | **Hairlines: three whites, three meanings** | 10 %, 12 %, 14 % used interchangeably for separator, rim, highlight. `Separator` / `Rim` / `Highlight`. | `ImmersiveTheme.kt:29,42`, `components/ImmersiveCover.kt:60`, `shell/ImmersiveTabBar.kt:225`, `lyrics/ImmersiveQueuePanel.kt:450` | S | Low | micro | cosmetic |
| 21 | **Two duration formats** | "1:05:00" in rows, "65:00" in the scrubber, a third in podcast rows. One `Timecode.format`. | `components/ImmersiveRows.kt:315`, `player/PlayerControls.kt:395`, `podcast/ImmersiveEpisodeRow.kt` | S | Low | micro | cosmetic |
| 22 | **Six non-Rounded icons** | 215 Rounded, 2 Filled, 4 Outlined. | `screens/ImmersiveMessagesScreen.kt:131,137,168`, `screens/ImmersiveContextScreen.kt:590,1377`, `screens/ImmersiveSearchScreen.kt:546` | S | Low | micro | cosmetic |
| 23 | **Tab label token** | 11/14 set outside `ImmersiveTheme`. Name it; do not change it. | `shell/ImmersiveTabBar.kt:85-89` | S | Low | none | cosmetic |
| 24 | **Three player styles, code twice** | Credits/host/backdrop duplicated; every fix lands twice. Do not refactor; add the file-header rule and share the next piece touched. | `player/ImmersivePlayer.kt` (two blocks), `data/preferences/PlayerStylePref.kt:21` | L | Low now, High later | none | **skip (for now)** |

### Order of work I would actually take

1. **#1 and #2** — one afternoon, both are one modifier or one token, and both are the kind of defect
   that is invisible until someone with a green accent or a small thumb tries the app.
2. **#3, #5, #7, #12** — the four "same element, different number" fixes. They are what makes a
   screenshot review possible: after them, a title is a title and a cover is a cover.
3. **#4, #6** — the two structural ones that a user feels: the empty screen and the track list.
4. **#8, #9, #10, #11** — the colour and material leaks.
5. **Everything else** as it is touched.

The thing to take away is not that the number is 24. It is that `ImmersiveTheme.kt` is a genuinely good
system — a measured ramp, measured greys, one gutter, named springs — and that the app's visual
inconsistency is almost entirely *adoption*, not design. The cheapest release the app could ship is one
that changes no decision and makes every screen use the decisions already made.
