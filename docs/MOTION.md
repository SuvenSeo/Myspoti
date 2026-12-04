# The motion, from Apple's own documents

Research written 4 December 2026, for the Immersive look. Four reports sit behind it in
`~/.capy/work/motion/`: the Human Interface Guidelines' motion model, what Apple Music actually
animates, iOS 26's Liquid Glass, and the frame-level reasons an iPhone holds 120 fps where we
don't. Every claim is cited to Apple's documentation or a WWDC transcript, or labelled INFERENCE.

**The short answer: our springs are not the problem, and tuning them first is the wrong move.**
Apple's advantage is architectural — its animations are pure functions of a progress value that a
gesture drives, run by the render server in another process, on a frame budget the app is not in
the loop for. Our tabs slide with a fixed tween, our player sheet is a one-shot tween, and our
material is redrawn by us every frame. Those three are the gap; the curves are the least of it.

---

## 1. What the HIG actually says

The Motion page is entirely qualitative. It contains **no durations at all** — its only number is
"a consistent frame rate of 30 to 60 fps" for games ([HIG Motion](https://developer.apple.com/design/human-interface-guidelines/motion)).
Four rules carry the weight:

> "**Add motion purposefully…** Don't add motion for the sake of adding motion."
> "**Make motion optional.**"
> "**In apps, generally avoid adding motion to UI interactions that occur frequently.**"
> "**Let people cancel motion.**… don't make people wait for an animation to complete before they
> can do anything, especially if they have to experience it more than once."

So anything claiming "Apple's guidance is 300 ms" is quoting a blog, not Apple.

## 2. Springs: what is specified

`Animation.spring(response:dampingFraction:blendDuration:)` defaults to **response 0.5,
dampingFraction 0.825**; `interactiveSpring` to **0.15 / 0.86 / 0.25** ([SwiftUI
docs](https://developer.apple.com/documentation/swiftui/animation/interactivespring(response:dampingfraction:blendduration:))).
`response` is the period of the undamped oscillator, T = 2π/ω₀, and `dampingFraction` is the
damping ratio — WWDC18 "Designing Fluid Interfaces" states both in those words
([transcript](https://developer.apple.com/videos/play/wwdc2018/803/)).

**Compose maps directly**: `SpringSimulation.getStiffness()` returns the natural frequency squared,
so `stiffness = (2π/response)²` at mass 1, and `dampingRatio` is `dampingFraction` unchanged.

| Apple | Compose | Response |
|---|---|---|
| `.spring()` 0.5 / 0.825 | `spring(stiffness = 158f, dampingRatio = 0.825f)` | 0.50 |
| `interactiveSpring` 0.15 / 0.86 | `spring(stiffness = 1755f, dampingRatio = 0.86f)` | 0.15 |
| Compose `spring()` default 1500f / 1.0 | — | **0.16 — 3× faster than Apple's default** |
| `slideSpring` 195f / 1.0 (`ImmersiveMotion.kt:76`) | — | **0.45 — the most Apple-correct number in the file** |
| `chromeSpring` 320f / 0.82 (`:64`, damping as `0.82`) | — | 0.35 |
| `glassSpring` 320f / 0.72 | — | 0.35 |

**The damping rule is by input type, not by widget.** WWDC18 verbatim: the mini-bar → Now Playing
transition gets "100% damping… because the tap doesn't have any momentum", while swipe-to-dismiss
gets 80%. Our `chromeSpring` at 0.82 and `glassSpring` at 0.72 are bouncier than Apple's widest
documented value, and they run on taps.

## 3. Interruptibility: the one architectural rule

Apple splits a transition into **a pure function of progress** and **a driver**:
`UIViewPropertyAnimator` exposes `fractionComplete`, `isReversed` and
`continueAnimation(withTimingParameters:durationFactor:)`; `UIPercentDrivenInteractiveTransition`
drives `update(_:)`, `cancel()`, `finish()` ([docs](https://developer.apple.com/documentation/uikit/uiviewpropertyanimator),
[percent-driven](https://developer.apple.com/documentation/uikit/uipercentdriveninteractiveTransition)).
`UIViewControllerAnimatedTransitioning` states it as a prohibition: "The animations you create
using this protocol must not be interactive" ([docs](https://developer.apple.com/documentation/uikit/uiviewcontrolleranimatedtransitioning)).
iOS 18's `NavigationTransition.zoom` makes that dyadic form a public API: the zoom can be "grab[bed],
drag[ged], and control[led]… anytime during their animation" ([Apple](https://developer.apple.com/documentation/uikit/enhancing-your-app-with-fluid-transitions)).

Ours is not that shape. The player sheet opens as a **one-shot 380 ms tween** (`PlayerSheet.kt:88,101-141`);
the drag only hands its release offset to the close (`PlayerScreen.kt:344`). Page fades are
steered through a **`@Volatile` global** (`PageFade.enterMs` / `exitMs`, `ImmersiveMotion.kt:160,206-209`),
which WWDC24 10145 warns against directly: "keep temporary transition state to a minimum"
([transcript](https://developer.apple.com/videos/play/wwdc2024/10145/)).

## 4. What Apple Music actually animates

1. **The player backdrop is not palette extraction.** FLEX inspection (unofficial, quoted in
   [aadishv.dev](https://www.aadishv.dev/music/)) shows layered copies of the artwork, each rotated
   by an angle that rises with distance from an offset, blurred, composited in a Metal shader. No
   amount of `TINT_MS` tuning converges on it.
2. **The player is not a detent sheet** — no grabber, full height, and its close lands on the mini
   player's top edge, not "a fraction of the expanded frame" ([WWDC21 10063](https://developer.apple.com/videos/play/wwdc2021/10063/)).
3. **iOS 26's tab motion is in the bar, not the pages**: the HIG documents the Music case
   ("minimize the tab bar and move the accessory inline with it"), and WWDC25 284 adds that Music
   hides mini-player controls when inline ([WWDC25 284](https://developer.apple.com/videos/play/wwdc2025/284/)).
   The pages themselves appear to cut.

## 5. Liquid Glass, and the one rule we break

From the iOS 26 sessions and a reproducible simulator teardown
([sspai](https://sspai.com/post/100983)): a `CABackdropLayer` carrying a private `glassBackground`
filter (refraction, blur, vibrancy, tone), a `CASDFLayer` for the rim, and luma-tracking properties
for the light/dark flip. Shapes merge because they are signed distance fields, not paths. Full-screen
glass measured ≈ **2× the CPU of the old Gaussian material**.

Two rules matter to us:

> "Instead of fading, Liquid Glass objects **materialize** in and out by gradually modulating the
> light bending and lensing." (WWDC25 219)
> "Always prefer setting the effect property over the alpha." (WWDC25 284)

Our page transition fades the glass with the page — the exact thing Apple forbids. Apple also
forbids glass on glass; our tab bar's selection lens refracts the bar on purpose, which is a
knowing departure.

**What we can adopt:** Haze **2.2.0** (released 2 December 2026) ships `haze-glass` with
refraction, specular, edge shadow and `hazeGlassContainer(mergeDistance)`, whose `groupKey` is
`glassEffectUnion` ([docs](https://raw.githubusercontent.com/chrisbanes/haze/main/docs/effects/glass/containers.md)).
We pin **1.3.1** (`base/app/build.gradle.kts:178`).

## 6. Why the frames hold

iOS runs animations and scroll deceleration in the render server, a separate process — the app is
not in the per-frame loop ([WWDC tech talk 10857](https://developer.apple.com/videos/play/tech-talks/10857/)).
A missed commit is absorbed by one extra frame of buffering ("may switch to triple buffering",
[10855](https://developer.apple.com/videos/play/tech-talks/10855/)); on Android the same overrun
drops the frame outright, and adding buffers is BufferStuffing, i.e. latency
([Android](https://developer.android.com/topic/performance/issues/render), [Perfetto](https://perfetto.dev/docs/data-sources/frametimeline)).
ProMotion arbitrates the rate for the system (`CADisableMinimumFrameDurationOnPhone` defaults NO);
on Android an app must ask, which is what `preferredDisplayModeId` in 5.1.0 now does.

---

## What to do, in order

1. **Damping by input type.** Taps get no overshoot: `dampingRatio = 1.0` for the chrome spring's
   tap-driven folds. Gestures keep 0.86–0.80. This is Apple's own rule and it is two numbers.
2. **Adopt response/damping as the tokens**, with `stiffness = (2π/response)²` computed, so the
   numbers in `ImmersiveMotion` read as Apple's. Never inherit Compose's 1500f default.
3. **Make the player sheet one progress value.** The tap animates it to 1, the drag sets it
   directly, the close reverses it — the same dyadic shape as `UIPercentDrivenInteractiveTransition`.
   This is the largest real gap and it is architectural, not cosmetic.
4. **Take the `@Volatile` page-fade globals out of the transition.** A page's own fade should be read
   from the transition it is in, not from a shared field a later transition can overwrite.
5. **Do not fade the glass.** When the tab pill and the chrome materialize, set the effect, not the
   alpha.
6. **Bump Haze to 2.2.0** for glass containers, and use the merge for the tab bar and the player
   header rather than drawing them as two materials.
7. **Then, and only then, the surface**: the artwork backdrop as layered twisted copies in our
   existing AGSL pass, which is what Apple Music is doing and what a palette never becomes.

Explicitly not worth doing first: matching a curve, adding more simultaneous motion, or a
cross-fade anywhere the material is involved.
