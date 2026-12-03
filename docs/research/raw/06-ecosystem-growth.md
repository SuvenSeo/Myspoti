# 06 — Ecosystem, Growth and Moats

**How a client like this actually grows, keeps a community, and survives its upstream.**
Research date: 3 December 2026. All figures were read from GitHub, F-Droid, Obtainium's catalog, Discord and vendor documentation on that date; each claim links to its source.

---

## 0. What the state of the world actually is (read this first)

Two facts change the shape of this report, so they go at the top rather than buried in a footnote.

**The public artifact already renamed and pivoted.** `github.com/kota-zo/myspoti` now redirects to **`kota-zo/Orpheon`** (repo created 2026-10-14, **2,433 stars**, last push 2026-11-17). Its README opens: *"Formerly Myspoti. The community chose the new name; version 1.0.0 is the first under it."* The shipped public app is no longer a Spotify client: it is an **extension-based music player** that needs no account, describes songs with Deezer/iTunes/MusicBrainz, plays your own files and Live Radio, and takes its sound and downloads only from extensions you install. Its "Not included" list is explicit: *no DRM circumvention, no audio or download source of its own, no content hosted, **no ad blocking, muting or skipping***. The Discord server the README links to is literally named **"MySpoti (discontinued)"** ([invite API, 2026-12-03](https://discord.com/api/v9/invites/jXKnGVFnGS?with_counts=true)).

**The working repository in this checkout is still the Spotify line** (2.10.2, 2026-12-02), full of Spotify sign-in, Web Player and ad-removal code. So as of today there are two products sharing one architecture: the public, de-risked *Orpheon* and the private/dev *Myspoti* line.

**Why this matters for every recommendation below.** The single hardest problem for a Spotify-Web-Player client is not features — it is that Spotify's [User Guidelines](https://www.spotify.com/us/legal/user-guidelines/) forbid, in clause 1, "reverse-engineering, decompiling, disassembling, modifying, or creating derivative works", and in clause 10, "circumventing or blocking advertisements **or creating or distributing tools designed to block advertisements**". That is a direct, unambiguous prohibition of the Myspoti product statement — not a grey area like "modding your own device". Everything in this report is written so it works whichever front door you keep: the extension platform is the asset that carries either product, and the pivot to an extension-first player is itself the strongest defensive move available (Section 5 and 8 explain why, with the cases that prove it).

**Evidence base.** Channel rules: F-Droid [Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/) and [Anti-Features](https://f-droid.org/docs/Anti-Features/); IzzyOnDroid [App Inclusion Policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/), [YAML metadata](https://izzyondroid.org/docs/general/YamlMetadata/), [reproducible builds](https://izzyondroid.org/about/security/ReproducibleBuilds/), and its [FAQ comparison table](https://izzyondroid.org/faq/); APKMirror [FAQ](https://www.apkmirror.com/faq/); Obtainium [README](https://github.com/ImranR98/Obtainium) and [catalog](https://apps.obtainium.imranr.dev/). Ecosystems: Spicetify [cli](https://github.com/spicetify/cli), [marketplace wiki](https://github.com/spicetify/marketplace/wiki), [FAQ](https://spicetify.app/docs/faq); ReVanced [org](https://github.com/revanced/), [patches](https://github.com/ReVanced/revanced-patches) and the [2026 Morphe dispute](https://en.wikipedia.org/wiki/YouTube_Vanced); BetterDiscord [plugin guidelines](https://docs.betterdiscord.app/plugins/publishing/guidelines) and [issue #1392](https://github.com/BetterDiscord/BetterDiscord/issues/1392); Raycast [Extensions Guidelines](https://manual.raycast.com/extensions-guidelines); HACS [default-repository checklist](https://www.hacs.xyz/docs/publish/include/) and Home Assistant's [Marketplace](https://www.home-assistant.io/integrations/marketplace/); Obsidian [future of plugins](https://obsidian.md/blog/future-of-plugins/) and the live [plugin count](https://raw.githubusercontent.com/obsidianmd/obsidian-releases/master/community-plugins.json); Kodi [official stance](https://kodi.tv/article/is-kodi-legal/) and the [TVAddons judgment](https://decisions.fca-caf.gc.ca/fca-caf/decisions/en/306460/1/document.do). Legal/hostile-upstream: EeveeSpotify [DMCA](https://www.digitalmusicnews.com/2025/08/20/spotify-takes-down-pirate-app-eeveespotify/) and [discontinuation](https://onejailbreak.com/blog/eeveespotify-is-officially-discontinued/); xManager [releases](https://github.com/Team-xManager/xManager/releases); SpotX [issue #760](https://github.com/SpotX-Official/SpotX/issues/760); Spotify soft-ban reports ([anddea/revanced-patches #1312](https://github.com/anddea/revanced-patches/issues/1312)); youtube-dl/RIAA ([EFF](https://www.eff.org/deeplinks/2020/11/github-reinstates-youtube-dl-after-riaas-abuse-dmca), [GitHub](https://github.blog/news-insights/policy-news-and-insights/standing-up-for-developers-youtube-dl-is-back/)). Platform shift: [Android developer verification](https://developer.android.com/developer-verification/guides) and the [2027 expansion post](https://developer.android.com/blog/posts/android-developer-verification-2027).

---

## 1. Distribution: what each channel costs and what it gives

Six channels matter, and they are not interchangeable. Three of them (GitHub Releases, Obtainium, F-Droid) reward different things, and the ordering below is the ordering I would actually do them in.

| Channel | What it requires | What it gives | Verdict |
|---|---|---|---|
| **GitHub Releases** | Tags, signed APKs, per-ABI assets, changelog. Free on Actions. | The canonical URL every other channel points at; the only place you own the funnel end to end. | **Keep as source of truth.** |
| **Obtainium** | Nothing formal — any repo with releases works. The *catalog* at apps.obtainium.imranr.dev is crowdsourced by PR and shows monthly installs per app. | The power-user channel: it auto-updates from your releases and works today. The catalog is the part with discovery value. | **Already supported; the catalog listing is still missing** (verified: zero matches for "orpheon" or "myspoti" in the catalog API on 2026-12-03). |
| **F-Droid (main repo)** | FLOSS license; **built by F-Droid's own build server** from source with a 100% free toolchain; no proprietary deps (Play Services, Firebase, Crashlytics); no prebuilt binaries except from trusted Maven repos; **no "additional executable binary files (add-ons, auto-updates) without explicit user consent"**; reproducible builds; app must not infringe third-party IP **including trademarks**; 3+ months of development; Anti-Features declared (NonFreeNet here). | Credibility no other channel has, a trust narrative ("built from source, not by the dev"), and update notifications for non-technical users. | **Worth one serious attempt.** The precedent says yes: SimpMusic (a YouTube-Music front end that strips ads) [ships on F-Droid](https://f-droid.org/en/packages/com.maxrave.simpmusic/) with the NonFreeNet anti-feature, built and signed by its developer, version 2.7.0 added **Nov 30, 2026** — three days after the upstream release. |
| **IzzyOnDroid** | Free license, code public, no trackers, release-key-signed APKs, **APKs attached to GitHub/GitLab/Forgejo releases** (not committed), Fastlane metadata (short/full description, icon, screenshots), unique package name, ~**30 MB** APK budget, stable package name. Updates usually within **24 h** of a release. | The fastest mainstream listing, plus reproducible-build "shield" badges. | **Do it after F-Droid.** Two caveats, both real: the size cap, and its policy that **"We are strongly opposed to apps which are fully or in part created by generative AI tools"** — which this codebase would have to answer for honestly. |
| **APKMirror** | Curated, human-reviewed, **"no-piracy policy"**, signature-provenance checks: it only publishes builds whose signing cert matches the publisher's other apps, and it refuses "modified, cracked or repackaged apps". Its own FAQ: new apps without "a proven track record" will "likely not be approved". | Reach among people who would never install Obtainium. | **Closed for now, and probably forever for a third-party Spotify client.** An ad-blocking client is not "the publisher's build" in APKMirror's taxonomy. Don't burn time. |
| **Telegram** | Nothing. Anybody can run a channel. | The modded-APK scene's home: very high volume, near-zero trust, and fakes. | **Do not court it.** You cannot control the binary people get there, and a repackager with malware does more damage to the name than the reach is worth. Monitor for fakes and publish a signing-key fingerprint page instead. |

### The funnel, with real numbers

Downloads are the only public number any of these projects has, so here is what the counters say today (all read from the GitHub API on 2026-12-03):

| Project | Stars | Latest-release downloads | Downloads ÷ stars |
|---|---|---|---|
| Metrolist (YT Music client) | 15.5k | **539,602** (v14.0.1, 2 weeks) | ~35× |
| NewPipe | — | **232,842** (v0.29.1) | — |
| SimpMusic | 14.1k | 81–160k per release | ~8× |
| Spotube | 50.9k | 85,638 (v6.0.0, 3 weeks) | ~1.7× |
| ReVanced Manager | 30.2k | 106,074 (one dev build) | ~3.5× |
| **Orpheon / Myspoti** | **2,433** | **57,854** (v1.0.0, 16 days) | **~24×** |

Two things follow. First, **APK downloads per star run 2–35×**, so stars are a proxy, not a measurement; a project with 2.4k stars is plausibly serving on the order of 50–60k download events per release in its first two weeks. Second, the **ABI split is the useful detail**: Orpheon 1.0.0 shipped 25,613 ARMv8 / **16,554 ARMv7** / 14,039 universal / 1,648 TV. Nearly **29 % of downloads are 32-bit**. The audience for a sideloaded music app is heavily old, cheap and entry-level hardware — that is a different population from the GitHub-starring population, and it argues for keeping ARMv7 and the `universal` fallback forever, plus keeping the APK under IzzyOnDroid's 30 MB line.

A realistic funnel model, using your own counters rather than industry folklore:

```
GitHub stars                     1
  × 20–30 download events      ~25   (asset downloads across ABI variants)
  × 0.6–0.7 first install      ~16   (retries, wrong-ABI installs, mirrors)
  × 0.5 survives week one       ~8   (the Spotify-login / setup cliff)
  × 0.15 installs an extension  ~1.2  (this is the number that decides whether
                                      you are a platform — see §3)
```

Every serious growth move below is aimed at one of those three multipliers, and the third one is the only one that compounds.

### The 2027 squeeze nobody is planning for

On **30 September 2026**, [Android developer verification](https://developer.android.com/developer-verification/guides) went live in Brazil, Indonesia, Singapore and Thailand for apps installed from Google Play, Galaxy Store and five OEM stores; in **January 2027** it expands globally and, over several months, to **all installation sources on certified Android devices** ([Android Developers blog, 2026-11-19](https://developer.android.com/blog/posts/android-developer-verification-2027)). Unregistered apps can still be installed, but only through an **advanced flow**: enable developer mode, confirm you are not being coached, restart, wait a day, re-authenticate biometrically, then install with a permanent "unverified developer" warning — or via ADB. F-Droid reportedly said in February 2026 that it **"unequivocally" advises developers against signing up "now or ever"**, and it has joined the keepandroidopen.org campaign; Google says the verification capability "will soon be expanded to all third-party Android app stores".

For a project that lives on Obtainium and GitHub Releases this is the largest distribution risk on the horizon, and it splits three ways:

1. **Do nothing** → in 2027 a meaningful share of new users hit a one-day wait to install. That kills casual conversion; it does not kill the existing user base (installed apps keep working and the flow can be enabled).
2. **Get verified individually** (limited distribution to 50 devices is free and does not need identity verification; full distribution does). Full distribution means handing Google your legal identity, which is precisely the thing a project with a ToS-violating predecessor should think twice about.
3. **Become a store** — a third-party store or repo that Google later recognises as a verification point. This is why an F-Droid listing is worth more than the installs it brings: it is the only path where *someone else's* verification covers your users.

Concrete cheap insurance now: publish a first-run **"Installing on Android 16+/2027"** help page with screenshots of the advanced flow, keep the signing-key SHA-256 fingerprint on the website (NewPipe does exactly this on [newpipe.net](https://newpipe.net/): "Signing key (SHA256 fingerprint): CB:84:06:9B…"), and make the in-app updater's failure message explain the advanced-flow path instead of saying "update failed".

---

## 2. What "growth" actually means for a sideloaded player

Ranked by effect per hour spent, based on what the comparable projects did and what the numbers show:

**1. The extension store is the growth loop, not the app.** Every extension is a separate GitHub repo, its own little landing page, its own author telling their friends. Spicetify's whole discovery model is a GitHub topic query — 587 repositories carry `spicetify-extensions` today. Yours carries **14** (`myspoti-extension`), while `orpheon-extension` has **0** — the rename split the ecosystem in half before it existed. Fixing that alone is worth more than any launch post (§3, §4).

**2. The install page does the converting.** The three lines that matter on a README are: what it is, one download button, and "no account needed / your data stays here". Metrolist's 539k downloads on a 15.5k-star repo is not a marketing miracle — it is a README that answers "is this safe and what do I lose" in ten seconds.

**3. Answer the question that stops installs.** For this product family the cliff is setup: sign-in failures ("Spotify refused…"), Android's "unknown sources" prompt, ARMv7 confusion. A one-tap **diagnostic report** already exists — make it a first-class button on the *first* error screen, and write the top ten canned answers as help pages that rank for the error text. NewPipe's help page is a model of this: every "unknown sources" and update problem has a page.

**4. Language breadth is a distribution channel with no cost.** 69 locales is genuinely unusual; NewPipe's site advertises "70+ languages" as a feature and its translations come from volunteers. Treat each locale as a market you can be discovered in, and make the translation platform real (§7).

**5. Community venues, in this order:** GitHub Discussions (indexable, permanent), Discord (support and beta), r/fossdroid and the FOSS Android Lemmy communities (launch posts), Hacker News "Show HN" (once, when the story is the *architecture* — "an Android music player whose entire feature set is third-party sandboxed JS" is a Show HN story; "a Spotify mod" is not), and the FOSS YouTube review circuit (which is where the mod-APK audience actually lives, and also the channel most likely to pull you back toward ToS-violating framing — take the reach, refuse the framing).

**6. Never pay for promotion, never bundle.** Every successful project in this space grew on word of mouth plus a store listing. The ones that didn't (the mod-APK aggregators) are the ones that got shut down or repackaged with malware.

---

## 3. Extension ecosystems as growth engines — eight case studies

The question is not "should Myspoti have a store". It already has the mechanism (topic discovery, `index.json`, `blocked` lists, `min_app_version`, screenshots, sha256). The question is **what turns 14 extensions into a platform**, and the eight ecosystems below each answer one piece of that.

### 3.1 Spicetify — the closest analogue, and the one to study hardest

**Scale:** [spicetify/cli](https://github.com/spicetify/cli) 25.6k stars (LGPL-2.1); [spicetify-themes](https://github.com/spicetify/spicetify-themes) 6.2k; [spicetify/marketplace](https://github.com/spicetify/marketplace) 1.6k (MIT). 587 repos tagged `spicetify-extensions`.

**How it works.** A CLI patches the official Spotify desktop client's `xpui` bundle on disk: it injects CSS (themes), JS (extensions), and React bundles (custom apps that add whole sidebar pages), and it rewrites Spotify's **obfuscated CSS class names** (e.g. `n8Bz0c0v17whD3KfMdOk`) into readable ones using a **`css-map.json` fetched remotely, with a local fallback** — that is how themes survive Spotify shipping new builds without anyone releasing a new Spicetify. Discovery is a GitHub API query for the topic plus a `manifest.json` at the repo root; the Marketplace app lists them with one-click install and **automatic updates, on by default**.

**Quality control:** essentially none, and it says so plainly: *"All creations are made by the community, they are not maintained nor validated by Spicetify. They might contain unwanted code… If you find any malicious extension, please submit an issue so we would exclude it from Marketplace."* There is a [long-open issue about exactly this](https://github.com/spicetify/marketplace/issues/111) — *"after an extension is installed third parties can just update the extension at any given time with malicious code without oversight"* — and the maintainers' answer in that thread is candid: manual review of every update is "completely out of question". A malicious-extension report template and an exclusion list is the mitigation.

**Failure mode:** the upstream. Spicetify's [FAQ](https://spicetify.app/docs/faq) is a permanent apology: *"After any Spotify update, always run `spicetify backup apply`"*, or point the Spotify shortcut at `spicetify auto` so it re-patches on launch. Release cadence is relentless — ~100 tagged releases between June 2024 and November 2026, one every nine days — and much of that cadence is chasing renamed classes.

**Lessons for Myspoti:**
- **Remote compatibility data beats app releases.** Spicetify's `css-map.json` is the single best idea in the ecosystem: the fragile mapping between "what upstream calls things" and "what we call things" ships independently of the binary, so a break is fixed in an hour by a JSON commit, not a 4-APK release. Myspoti already claims self-healing operation discovery; make the map a first-class, signed, remotely-fetched artifact with a local fallback.
- **Topic-only discovery works, but it is not quality control.** Spicetify gets reach from it. It gets its *risk* from it too.
- **Default-on auto-update is how worms travel.** See GlassWorm, §3.4.

### 3.2 ReVanced — the patching model, and the fork war

**Scale:** [revanced-manager](https://github.com/revanced/) 30,233 stars, patches 5,508, `GmsCore` 4,823, patcher 3,559. It distributes **patches, not APKs**, so users apply them to an app they already own — a deliberate structural choice described in retrospectives as "no APK distribution, no commercial activity" ([revanced.net history write-up](https://revanced.net/blog/history-of-vanced), unofficial but consistent with the org's own statements).

**Money:** nothing. A contributor states that over three years, *"contributors have not accepted any donations"*, and that **80 % of contributions come from a small number of people**. A successor project founded by ex-team members was, in November 2026, asking for a host at *"$15 a month max, I am paying out of pocket because we have no donations"* ([LowEndTalk](https://lowendtalk.com/discussion/223440/reseam-from-former-revanced-team-needs-a-server)).

**Failure modes, both instructive:**
- *Third-party IP in the catalogue.* In 2022 a DMCA from the owners of two unrelated apps (they had patches that disabled licence checks) took the whole patches repo down until the offending patches were removed ([HN thread](https://news.ycombinator.com/item?id=33915554)).
- *Internal licence war.* In 2026 the ReVanced repository was itself taken down by a DMCA from **Morphe**, a hard fork by former ReVanced developers, over unattributed code — and the dispute then turned on whether Morphe's own credits page, which linked to the now-disabled repo, still satisfied GPLv3 attribution ([Wikipedia](https://en.wikipedia.org/wiki/YouTube_Vanced), [anddea/revanced-patches #1521](https://github.com/anddea/revanced-patches/issues/1521)).

**Lessons:** the patching model genuinely reduces legal surface (you ship no copyrighted binary and no circumvention *of a signature* — though it increases per-user work and breakage). And: **a GPL project's biggest attacker can be its own fork.** Your `AGENTS.md` anti-repackaging notice is right in spirit; make it operational — a `CREDITS.md` that lives in your repo *and* a mirrored copy, a `THIRD_PARTY_NOTICES.md` that is generated and never link-rotted, and a fork policy that states the one thing you'll actually act on (uncredited closed-source redistribution), rather than a blanket threat.

### 3.3 BetterDiscord and Vencord — approval culture vs. "just ship it"

**BetterDiscord** reviews plugins by hand and its [plugin guidelines](https://docs.betterdiscord.app/plugins/publishing/guidelines) are the most copyable artefact in this entire report: no removing security features; no token/email/password access; no self-botting; **no remote libraries** (dependencies bundled); **no closed-source or self-hosted binaries**; **no obfuscation or minification**; and **no bypassing the addon approval system with your own updater**. Every one of those maps onto a rule Myspoti's store can enforce mechanically.

The incident that produced those rules is the case study: in 2022 the plugin *Show Hidden Channels* **pushed an update that replaced itself on users' disks without consent** — the vendor's own library had a forced-update path grandfathered in before review existed. BetterDiscord's response was to ship an integrated updater that respects user choice and **ban third-party updaters outright** ([issue #1392](https://github.com/BetterDiscord/BetterDiscord/issues/1392)).

**Vencord** is the opposite posture: it patches the Discord client, so it [disables the renderer sandbox and licenses plugins to run with full client privileges](https://docs.vencord.dev/plugins/native/) when they ask. A third-party security review in May 2026 catalogued five critical RCE paths and multiple plugins fetching code from `raw.githubusercontent.com` or CDNs **without SRI** ([bikini.github.io](https://bikini.github.io/blog/2026-05-07-vencord/) — an adversarial blog, treat as a claim, but the plugin list it cites is checkable). That is the tax of no sandbox, and it is exactly the tax Myspoti does **not** pay: your extensions run in a JVM sandbox with a closed action catalogue. **Say that out loud, everywhere.** It is the single most defensible technical claim the project has, and it is a marketing asset, not just an engineering one.

### 3.4 Obsidian — 11,122 plugins and a monetization model that respects GPL

The [community plugin list](https://raw.githubusercontent.com/obsidianmd/obsidian-releases/master/community-plugins.json) returns **11,122 entries** today. Discovery is a curated directory plus in-app browser; quality control is a review of *submitted* plugins and a minimum set of developer policies (LICENSE file, no telemetry surprises, no hidden network calls).

The funding answer is the important part: since **12 May 2026** every plugin page carries one of three labels — **Free / Optional payments / Paid** — and Obsidian **takes no cut**: developers sell via licence keys, Gumroad, or their own checkout, and Obsidian "does not handle payments" ([future of plugins](https://obsidian.md/blog/future-of-plugins/), [summary of the labels](https://systemsculpt.com/blog/paid-obsidian-plugins)). This is the only model I found that lets extension authors earn money without the host becoming a payment processor — which matters enormously for a GPL project whose core cannot be paywalled.

**Rule to copy:** paid extensions are allowed, labelled, paid for outside the app, and the app never gates a feature on payment. No revenue share. No "pro store".

### 3.5 Home Assistant: HACS, and then the host ate HACS

HACS is the best-documented "curated index on top of GitHub" in existence. To enter the **default** catalogue a repo must be public on GitHub, carry a `hacs.json` with at least a `name`, have a full GitHub *release*, pass the **HACS Action** validation with zero errors, have an OSI-approved licence that GitHub can identify (NOASSERTION fails; non-commercial fails), have issues enabled and topics set, have images in the README, and be submitted by the owner or a major contributor. Automated checks then run again on the PR: brands, core-domain conflict (no overriding a core integration), manifest validity, archived status, release presence, licence, images, repository metadata, JSON validity and sort order ([HACS publish docs](https://www.hacs.xyz/docs/publish/include/)). **Custom repositories** get the same structural requirements but no human review — the user takes the risk, knowingly.

And then the strategic twist: **Home Assistant 2026.8 shipped a first-party Marketplace** — "You can install custom integrations from the Marketplace" — and by [2026.11](https://www.home-assistant.io/blog/2026/11/04/release-202611/) custom integrations install from it, with a **Connect GitHub** step for provenance and the same "not supported by the Home Assistant project" disclaimer ([Marketplace docs](https://www.home-assistant.io/integrations/marketplace/)).

**Lesson:** a community store is a protocol, and protocols get absorbed. Whoever defines the *manifest + index + validation action* wins, because the host eventually builds the UI. Myspoti is in the happy position of being the host — so define the protocol publicly, version it, and publish a **validation action** (like HACS Action) that authors can run in CI before submitting. That single artefact is what makes a store scale without a human reviewing every line.

### 3.6 Raycast — human review, and what it costs

**Scale:** every extension lives in one monorepo with a PR-based review; ~**3,033–3,412** extensions in the store, ~**14.6 M** total installs, and a **median extension of 231 installs** with the top ten taking **24 %** of all installs ([full-store crawl](https://devresourc.es/blog/best-raycast-extensions), [independent crawl](https://theagentpost.co/posts/review-raycast-ecosystem-forensics)). Review is first-in-first-out by Community Managers, first contact within a week, PRs stale at 14 days, closed at 21 ([Extensions Guidelines](https://manual.raycast.com/extensions-guidelines)). **Every update is reviewed too** — "reviewed by the Raycast team before it's published, including later updates" ([FAQ](https://www.raycast.com/faq)) — which is affordable only because a company pays for it.

Two rejection criteria are directly relevant to you: *"Providing access to content not intentionally made available or provided for through the Service"* and *"Violates the Terms of Service of the service provided."* A commercial store cannot host a service-circumventing extension. **A self-hosted store with user-chosen repositories can**, because the review is the *user's* act — which is exactly the Kodi model (§3.8) and exactly why the official-versus-community split has to be structural, not cosmetic.

The long tail number (median 231 installs) is the honest expectation for any store: most extensions will be small. The value is in the 5–10 that people install *alongside* the app.

### 3.7 Kodi — how to host an extension ecosystem and survive the lawyers

Kodi's [official position](https://kodi.tv/article/is-kodi-legal/) is a template: reference Kodi ships no media, no media add-ons; it ships a **catalogue of vetted, approved add-ons** (the official repo is audited for both legitimacy and malware); and **third-party repositories are disabled by default**, and must be enabled "along with a warning message and confirmation" by the user. Kodi is explicit that third-party add-ons are "neither produced by, supported by nor endorsed by Team Kodi", and that users have faced legal difficulty for using them.

And the counter-example that gives that posture teeth: **TVAddons**, the best-known third-party Kodi add-on repository, was shut down in 2017 and its founder agreed to pay **$19.5 M** in damages in February 2022 ([BetaNews](https://betanews.com/article/tvaddons-concedes-defeat-and-says-that-massive-piracy-lawsuit-brings-closure/), [Federal Court of Appeal decision](https://decisions.fca-caf.gc.ca/fca-caf/decisions/en/306460/1/document.do)). EFF's contemporaneous analysis is worth reading for the general-purpose-computing argument ([EFF](https://www.eff.org/deeplinks/2017/08/war-piracy-turns-streaming-media-box-community)).

**This is the model to adopt wholesale,** because it is the only one that has survived a decade of litigation while continuing to host an ecosystem: *first-party catalogue audited and small; third-party repositories off by default behind a warned confirmation; a written statement that the host audits only its own catalogue.* Myspoti's docs already do most of this (opt-in repositories, a responsibility tick, a "third-party, not reviewed" notice). What's missing is the **audit** — an official catalogue that is actually reviewed, so the trust note on the row means something.

### 3.8 Stremio — the open-protocol extreme

Stremio's add-on model is a URL: any HTTP endpoint that speaks the add-on protocol is an add-on, and community "add-on lists" do the curation that the app deliberately does not. It produces enormous ecosystem vitality and an equally enormous piracy-adjacent reputation. **Relevance:** it is what "topic-only discovery" degrades into once content sources are the point. If Myspoti's store ever ranks "audio source" extensions by install count, it becomes Stremio. Rank by category, mark provenance, and keep audio-source extensions *out* of editorial collections.

### 3.9 Supply chain: GlassWorm, the reason every rule above exists

In October 2025 a self-propagating worm hit **Open VSX and the VS Code Marketplace**: malicious code hidden in **invisible Unicode / Private-Use-Area characters** — "the malware is invisible… you can stare right at it and see nothing" — harvested npm/GitHub/OpenVSX tokens and used them to infect more extensions, with **35,800 confirmed installations** in the first days ([Koi](https://www.paloaltonetworks.com/blog/security-operations/glassworm-first-self-propagating-worm-using-invisible-code-hits-openvsx-marketplace/), [Dark Reading](https://www.darkreading.com/application-security/self-propagating-glassworm-vs-code-supply-chain), [TrueSec](https://www.truesec.com/hub/blog/glassworm-self-propagating-vscode-extension)). A follow-up wave in early 2026 added at least **72 malicious Open VSX extensions** built on `extensionPack`/`extensionDependencies` manifest fields ([CSA research note](https://labs.cloudsecurityalliance.org/research/csa-research-note-glassworm-open-vsx-transitive-dependency-a/)). It spread **because extensions auto-updated**.

Myspoti's format already blocks the exact vector — a package may contain `manifest.json`, one script, an icon, LICENSE and README and "any other file refuses the package", no dependency graph, and every package is a deterministic zip whose sha256 anyone can re-derive. What's missing is the scanner and the consent step (§4).

### 3.10 The numbers that frame the whole section

| Ecosystem | Size (2026-12-03) | Discovery | QC | Money |
|---|---|---|---|---|
| VS Code Marketplace | tens of thousands | search + ratings | automated + report | marketplace listing, extensions can be paid |
| Obsidian | **11,122** plugins | directory + in-app | review at submit | labels: Free / Optional / Paid, **0 % cut** |
| Raycast | ~3,033–3,412 ext., 14.6 M installs, **median 231** | monorepo + store | **human review every update** | company-funded |
| HACS | ~2,500 repos (default catalogue) | index + custom repos | **automated action** + PR checks | donations |
| Spicetify | **587** repos tagged; 25.6k★ cli | **GitHub topic** | **none** (exclusion list) | GitHub Sponsors |
| ReVanced | 5.5k★ patches, 30.2k★ manager | org repos + website | patch-level review | **no donations, deliberately** |
| Kodi | official repo audited; 3rd-party off by default | in-app + repos | audit of official only | Kodi Foundation (non-profit) |
| **Myspoti/Orpheon** | **14** repos (`myspoti-extension`), 0 (`orpheon-extension`) | topic + repo index | blocked list, sha256 | Ko-fi + GitHub Sponsors |

The gap between 14 and 587 is the whole opportunity, and everything in §4 is about closing it without importing Spicetify's risk.

---

## 4. The marketplace design: from "an app with plugins" to "a platform"

Design goal, stated as a constraint: **a solo maintainer must be able to run this without reviewing every update, and a user must be able to install from a stranger without trusting that stranger blindly.** Spicetify picked zero review; Raycast picked review-everything and needed a company; HACS picked automated validation plus a curated default list and a custom-repository escape hatch. Myspoti should take HACS's shape and add a cryptographic layer HACS doesn't have (because it doesn't need one — Home Assistant extensions run with full local privileges, so a signature would be theatre).

### 4.1 Catalogue and discovery

- **One canonical topic, one name.** Today `myspoti-extension` (14 repos) and `orpheon-extension` (0) both exist and the rename scattered the ecosystem. Pick one, keep the other as an alias in the query, and document the choice as a permanent, never-again-changed identifier (`myspoti-extension` is probably the safer long-term string since it's already populated — renaming the *product* is fine; renaming the *protocol identifier* twice is how ecosystems die).
- **A web catalogue, not just in-app.** A static site generated from the same `index.json` files, one page per extension, with the manifest's description, screenshots, actions and install instructions. This is the SEO surface: `"lrclib lyrics android"`, `"soundcloud player android"`, `"youtube music download android"` are search queries with real volume and no good answer. Each page links to the app; each extension becomes a small independent funnel (this is exactly how Raycast's 3,412 pages and Obsidian's 11,122 pages do the work).
- **Ranking:** category first, then "works with your version", then install count (opt-in telemetry only), never by raw popularity alone — popularity ranking on audio-source extensions is how a store becomes a piracy index (§3.8).
- **Editorial collections** curated by the maintainer ("Lyrics, done properly", "Looks", "Home shelves") — cheap, human, and the only discovery mechanism that reliably gets a new extension found.

### 4.2 Trust tiers (the core of the design)

Four tiers, visible as a badge on every row, with different install friction:

| Tier | Who | Requirement | UI |
|---|---|---|---|
| **Official** | Maintainer | Built in the main repo, shipped with the app, can't be uninstalled | No row at all (it *is* the app) |
| **Verified** | Third party, audited | Source reviewed at the submitted tag; package rebuilt by the store CI and the sha256 compared; publisher key **ed25519-signed** release; manifest declares no wildcard hosts without justification; passes the scanner (§4.3) | Blue check, no warning dialog, updates auto-applied *only within declared actions* |
| **Community** | Third party, unreviewed | Repo in the official index; passes the automated scanner only | Amber "not reviewed" badge, the responsibility tick, updates shown as a diff |
| **Unlisted** | Anything typed in by hand | None | Red note, path install only, no updates |

Verified is the tier that earns the platform its reputation, and it scales because the *rebuild-and-compare* is a CI job, not a human read. That is the one thing a JS app store can do that a native store cannot: the package is a deterministic zip by design ("fixed order and dates, so anyone can rebuild it and compare the sha256"), so "did the author ship exactly the source they claim" is a `sha256sum`, not a review.

**Publisher keys** are the second half: an author signs each release with an ed25519 key stored in the repo, the store pins the key the first time it sees the repo, and a changed key forces a full re-review and a prominent warning. This is the thing that makes the "someone took over the GitHub account" attack loud instead of silent.

### 4.3 Automated gates (runnable on every PR and every release)

1. **Invisible-character scan** — reject any package containing Unicode categories Cf/Cc/Co (the GlassWorm vector) outside a small allowlist, and any BOM/RTL-override in a string literal. Cheap, mechanical, catches the attack class that beat VS Code.
2. **Determinism check** — rebuild the zip from the archive and compare sha256 to the published one.
3. **Manifest diff** — an update that adds an action, widens a host list, or bumps `minAppVersion` requires explicit user consent showing only the diff (already implemented — keep it and *never* relax it).
4. **Size/complexity caps** — 2 MB zip, 1 MB script (already); add "script must not contain an eval of fetched code": ban `eval`, `new Function`, and any `http.get` whose response body is executed. A source extension fetches *media*, never *code*.
5. **Action justification lint** — a wildcard `hosts: ["*"]` must carry a `why` string of at least N characters and is only allowed at Verified tier (the Stream Bridge extension today declares `"hosts": ["*"]` — legitimate for "connect to whatever Eclipse server you configured", but it should be visible in big letters).
6. **`myspoti-ext check` in the author's own CI** — the CLI exists; ship a reusable GitHub Action wrapper so the check is one YAML line, HACS-style.
7. **Blocked list with teeth** — the `blocked` mechanism (by id and optional sha256) already exists; add *silent revocation*: on launch, a Checked extension whose id appears in the official blocked list is disabled with an explanation, not just "not offerable".

### 4.4 Breaking changes: the contract

Extensions are fragile because they depend on your API *and* on upstream services. Write down the rules, then honour them:

- **`apiVersion` is immutable per major.** Additive fields are fine; removing an action, renaming a field, or changing a callback signature requires a new `apiVersion`, and the app supports **the last two majors** for at least 90 days after the new one ships.
- **`minAppVersion` is enforced at install and at update**, with the row greying out and a plain sentence ("Requires 2.4 or newer") — already designed.
- **Deprecation through the store, not through issues.** When an action is deprecated, every extension using it gets a badge in the store ("Uses `search.provide`, removed in 3.0") *before* the removal, so authors get a deadline they cannot miss.
- **A compatibility JSON fetched at runtime** (Spicetify's `css-map.json` lesson): small, signed, versioned payload listing known upstream breakages with the app version that fixes them, so the app can say *"SoundCloud changed something; update the extension or the app to 2.4.1"* instead of failing mysteriously. This is also the kill switch for a source that starts misbehaving.

### 4.5 Security disclosure for extensions

- A `SECURITY.md` on the app repo and on the store repo, a dedicated email or GitHub private advisory, **72 h acknowledgement, 7 days to a decision, 30 days to disclosure**, and a commitment to publish an advisory for any extension removed for malice.
- A store-side **abuse channel in-app** ("report this extension"), because the user who notices is not going to open GitHub.
- A signed `advisories.json` in the store index so the app can show the advisory to affected users directly.
- Never promise more than you can deliver: the current third-party notice — *"Third-party extension, not reviewed by Myspoti, under its author's responsibility"* — is honest. Keep that sentence for Community tier and remove it only for Verified, which you can actually back up with a rebuild.

### 4.6 What the platform must expose next (demand read from the 14 live extensions)

Reading the manifests of the extensions that already exist is the cheapest roadmap available ([y1ad/myspoti-soundcloud](https://github.com/y1ad/myspoti-soundcloud), [frasersimpson126/Stream-Bridge](https://github.com/frasersimpson126/Stream-Bridge), [y-exe/orpheon-youtube-music](https://github.com/y-exe/orpheon-youtube-music), and the topic list):

- **audio.source with a catalog of its own** (SoundCloud: "search and play tracks", with "its own page") → extensions want to ship **catalog providers**, not just media. The `:catalog` module design in the Orpheon line already anticipates "downloadable provider scripts": document it and support it.
- **Network with configured hosts** (Stream Bridge needs `*` because the user names a server) → needs a first-class "extension settings: server URL" pattern so wildcard hosts aren't the norm.
- **Download sources that match by title/artist/duration in the song's own script** (YouTube Music helper) → duration matching and script-aware search belong in the *host* (they're error-prone and every download extension reimplements them).
- **Player-level features**: DJ mode by BPM, romanization, EQ presets, "fresh home" shelves → confirm that `home`, `menu`, `player button` and `look` actions are all reachable *without* a Spotify account in the Orpheon line, because those are the extensions that make the app feel alive before any source is configured.
- **`nullbeat` / `Scadify` compatibility forks** — third parties are already forking the extension runtime for other hosts. That is the strongest possible signal that the *format* has value. Publish a **format specification** (a versioned document, not a docs page) so compat forks implement against a spec instead of reverse-engineering, and you gain nominative adoption instead of drift.

---

## 5. Staying alive against a hostile upstream

Four postures exist in the wild. Each is a choice about *where the fragility lives*.

**Spicetify — absorb the churn with data.** Remote class-name map, patching on launch (`spicetify auto`), one release every nine days, and a documented "run this after any update" ritual. Survives because the fix path is a JSON file and the patcher is idempotent.

**ReVanced — move the risk to the user.** Ship patches, not binaries. The user patches their own app, so you distribute no copyrighted code and no circumvention artefact. Costs: every user does manual work, and you inherit a support burden ("patch fails after app update") that is much worse than "our update is out".

**yt-dlp / NewPipe — outrun the countermeasures.** yt-dlp's model is a nightly-ish release cadence and a large extractor surface; NewPipe's is a release every 2–12 weeks plus **its own F-Droid repo for faster updates** because the main F-Droid queue is slow ([newpipe.net](https://newpipe.net/)). Both accept that breakage is permanent and the only answer is cadence.

**SpotX / EeveeSpotify / xManager — patch the client, and lose.** These are the cautionary cases, and together they explain the rename:

- **SpotX** (23.4k stars) patches the Spotify *desktop* binary. In August 2025, Spotify 1.2.70 shipped **signature protection** and every binary patch broke at once; the maintainer's own issue said he had "no ideas how to do it", and the eventual fix needed a JS port or API hooking. It recovered in October 2025, with ARM builds lagging ([issue #760](https://github.com/SpotX-Official/SpotX/issues/760), [Tarnkappe's write-up](https://tarnkappe.info/artikel/softwareentwicklung/spotx-der-patch-den-spotify-nicht-totkriegt-321976.html)). Notice the pattern: **the fix was to stop patching binaries and reimplement in JS.**
- **EeveeSpotify** (iOS) had its whole repo DMCA'd in August 2025 — Spotify's notice argued the packages were "derived from unauthorized copies of the Spotify copyrights… derivative works based on the Spotify copyrights" — and survived by republishing **without the pre-built IPAs**. In December 2025 the developer discontinued it anyway: *"I'm tired of keeping up with their architecture changes"* ([DMN](https://www.digitalmusicnews.com/2025/08/20/spotify-takes-down-pirate-app-eeveespotify/), [OneJailbreak](https://onejailbreak.com/blog/eeveespotify-is-officially-discontinued/)).
- **xManager** (Android mod distribution) had its GitHub repository **archived and made read-only on 6 April 2026**; its releases page shows patches being *removed*, not added ([releases](https://github.com/Team-xManager/xManager/releases)).
- And the enforcement is server-side now, not client-side: patched Spotify clients report **server-side flagging/soft-bans** — accounts left in a broken state even after reinstalling the stock app ([anddea/revanced-patches #1312](https://github.com/anddea/revanced-patches/issues/1312)), consistent with the broader "Premium APK stopped working" waves reported since March 2025 ([summary](https://www.itechguides.com/spotify-down-no-your-spotify-mod-was-just-blocked-heres-why-it-wont-work-anymore/)).

### The posture I'd commit to

1. **Extensions over built-ins** — not as an aesthetic, but as a liability boundary. Every capability that lives in an extension is a capability the app does not ship, does not warrant, and cannot be blamed for beyond a warn-and-install flow. This is the Kodi posture, and it is the only one that has survived a $19.5 M lawsuit against a *neighbouring* repository.
2. **Never touch the client binary, never spoof a signature, never decrypt anything.** The Orpheon README's "Not included" list (no DRM circumvention, no hosted source, no ad blocking) is the most valuable paragraph in the project. Keep it, and keep it true. The DMCA exposure difference between EeveeSpotify's prebuilt IPAs and a source-only repo was the whole ballgame.
3. **Capability detection instead of version checks.** Ask the running page/service what it can do; never hardcode "Spotify version 1.2.x". Where a map is unavoidable, fetch it remotely (Spicetify's `css-map.json`).
4. **Fast, boring releases.** Target: stable within 7 days of a breakage report, hotfix within 48 h, and a **two-week release train** the rest of the time. Ship a `-beta` channel that is the default for `50 %` of volunteers, and a `debug` channel only for people with the diagnostic bundle on.
5. **A diagnostic report that is one tap and actually useful.** Already there for the Spotify line; keep it for the Orpheon line. Structure it as: app version + `apiVersion`, locale, device/ABI, active extensions with versions and action lists, the last 200 log lines with tokens redacted, and the *failing operation's* error. Never phone home; let the user paste it into Discord or an issue.
6. **A public "what's broken" page**, updated by automation from open issues labelled `upstream-broken`, so the answer to "is it just me?" exists before the user asks.
7. **Two-week rule for anything upstream-touching:** if a fix needs a new upstream endpoint, it goes behind a feature flag shipped *off*, with the flag in the remote config, so you can turn it on for 5 % before shipping 4 APKs.

---

## 6. Money without breaking GPL

The uncomfortable finding from reading maintainers rather than marketing pages: **the well-known projects in this space raise almost nothing, and the ones that raised money are the ones that died or got sued.** That should shape what you attempt.

| Project | How it's funded | What the maintainers say / evidence |
|---|---|---|
| ReVanced | **Not at all** — deliberately | "Contributors have not accepted any donations for three years"; 80 % of contributions from a few people |
| Reseam (ex-ReVanced) | Out of pocket | "$15 a month max, I am paying out of pocket because we have no donations" |
| NewPipe | Donations (Liberapay/GitHub), volunteer translations | 70+ languages from volunteers; own F-Droid repo to keep cadence |
| Spotube (50.9k★) | Ko-fi + GitHub Sponsors | AGPL-3.0, no paid tier advertised |
| Spicetify | GitHub Sponsors | 25.6k★, LGPL-2.1, no paid features |
| Kodi | **Kodi Foundation** (non-profit) | Audits its own repo; has outlived TVAddons by a decade |
| Obsidian plugins | Paid *by authors*, **0 % cut** | Directory labels Free / Optional / Paid since May 2026 |

### What is actually available to Myspoti

1. **Donations, plainly stated.** Ko-fi + GitHub Sponsors already linked in the README. Add a cost line in the About screen ("this costs me ~$X/month in domains, signing, and test devices") — the single most effective donation copy in FOSS is a number.
2. **A donation split for extension authors.** Obsidian's model, extended: authors put their own payment link in the manifest (`donate_url`), the store shows it, and the project takes nothing. This costs one field and turns the store from "the maintainer's side project" into "a place where contributors can be tipped". Cheap, GPL-clean, and it is the only realistic incentive for a 15th extension to appear.
3. **A small bounty board** funded from donations: $25–100 for a listed set of extensions ("a Deezer source", "a Wrapped-style recap extension", "a Chromecast sender"). One bounty paid publicly is worth more than three features shipped quietly, because it proves the loop.
4. **Nothing that touches the product:** no paid builds, no "pro" APK, no ad-supported build, no paid store placement, no selling analytics (there is none), no hosted "unlock" service. Clause 6 of Spotify's User Guidelines forbids monetization of the service; clause 10 forbids distributing ad-blocking tools at all; and GPL-3.0 makes a paid binary awkward to defend. The three-way overlap is why "sponsored builds" is not a grey area, it's a wall.
5. **A separate paid *service* is the only legitimate "pro"** — a hosted sync/metadata cache (self-hostable, GPL, with the hosted instance as the paid convenience), exactly as Nextcloud/Kodi-adjacent projects do. Do not build this in the next 90 days; note it as the ceiling.

### Burnout is a design constraint, not a moral failing

EeveeSpotify ended with *"I'm tired of keeping up with their architecture changes."* ReVanced's contributor base is a handful of people. The projects that last (Kodi, NewPipe, yt-dlp) all have **a written scope, a release cadence, and a "we do not support X" list**. Write yours in the next two weeks: a `SCOPE.md` that says what class of breakage gets fixed and what gets "wontfix — upstream", a stated cadence, and a **supported-versions policy** (current + previous minor, security fixes back one more). Deciding what you will not chase is the only thing that prevents the EeveeSpotify ending.

---

## 7. Community operations

### 7.1 Discord, structured so it doesn't eat you

The server the README points at is currently called **"MySpoti (discontinued)"** — whatever the history, that is a terrible first impression and a measurable conversion loss for anyone clicking from the README. Rename it today (a Discord rename is free and immediate), then structure it:

```
#announcements        releases only, locked, mirrored from GitHub
#releases-feed        webhook from the GitHub release
#help                 general support, with a pinned "read this before posting"
#help-betainstall     the 20% who can't install
#extensions           author support; each Verified author gets a thread
#showcase             screenshots, looks, setups (this is the retention channel)
#development          contributors; keep the noise out of #help
#beta-testing         the beta APK testers; a "what to test this week" post
#off-topic            necessary pressure valve
#mod-log              visible moderation, so people see why things get removed
```

Rules that matter more than channels: **support happens in public channels, never DMs** (DMs are where scams about "installs" come from); a `#report-a-scam` link explaining that the project never asks for your Spotify password or a payment for the app; a pinned message with the **signing-key fingerprint**; and a rule that mod-APK requests get one canned answer ("we don't distribute mods of other companies' apps; here's how to use an extension you trust").

### 7.2 Translation

69 locales already exist. The question is whether they are *maintained*. The patterns that work: **Weblate** (what NewPipe uses, hosted at hosted.weblate.org, with per-language maintainers and a "translation status" badge on the README) or **Crowdin** (free for open source, better UX, closed source). Choose Weblate if the project wants to stay fully libre end to end — for a project whose whole identity is "not owned by anyone", a proprietary translation SaaS is a small but real inconsistency. Then, and this is the important part: **a locale only ships when it is ≥80 % translated and has a native reviewer**, with the rest visible as "help translate" in-app. Shipping 69 half-translated languages reads as machine translation, which is the same signal that makes people suspect the code is too (see §8 on IzzyOnDroid's AI policy — it is a live risk, and translation quality is where it will be judged).

### 7.3 Issue triage that scales to one maintainer

- Three templates: **bug (with diagnostic report required)**, **extension (repo URL + manifest)**, **upstream breakage (what stopped working + app version)**. The first question in the bug template is "attach the diagnostic report"; if it's missing, a bot labels `needs-report` and stops.
- Labels that map to the release train: `upstream-broken`, `needs-repro`, `confirmed`, `fixed-in-beta`, `wontfix-scope`. Auto-close `fixed-in-beta` after 14 days of silence.
- **A weekly 30-minute triage slot published as a calendar event in Discord** — the social hack that keeps triage from becoming a 3 a.m. nag.
- Close aggressively and kindly: "This is the class of thing we don't fix (see SCOPE.md)". Every project that survived has done this; every project that burned out didn't.

### 7.4 Contributor onboarding

The unusual asset here is the **desktop runner**: `:extensions` is plain JVM and `:extensions-cli` runs an extension without a phone, and `:host-cdp` runs the whole API against a real browser. That means an extension author can go from clone to a running extension in minutes with no Android SDK. Make that the headline of the author docs, and make the "first extension" a **15-line file** (the `home` hook example in `docs/extensions/API.md` is already exactly that size — keep it that way; resist adding a build step).

Good first issues that actually exist: translate a locale; add a lyrics provider; add a catalog provider; write a look; write a Home shelf. Each one is self-contained, testable in the CLI, and lands in the store — which is the feedback loop most plugin ecosystems never close.

---

## 8. Threat model: what actually happened to the neighbours, and what it means

| Case | What the rights-holder did | Outcome | What it teaches |
|---|---|---|---|
| **EeveeSpotify** (iOS, Spotify) | Spotify DMCA to GitHub (Aug 2025), arguing the repo contained *derivative works* / prebuilt IPAs | Repo removed; came back without binaries; **discontinued Dec 2025** for fatigue | Shipping **others' binaries** is the takedown hook. The dev also left. |
| **xManager** (Android mod distro) | Pressure via app distribution; no visible DMCA | GitHub repo **archived Apr 2026**; patch list shrinking | A mod-distribution project decays once the client is unmodifiable. |
| **SpotX** (desktop patch) | **Technical**: signature protection in 1.2.70 | Patches broke for 2 months, then recovered | Upstream can end you with a build flag. Survives on JS-level reimplementation. |
| **Patched Spotify clients generally** | **Server-side flagging** | Accounts soft-banned; broken even after uninstall/reinstall | Enforcement is at the account level, not the binary. Users carry the cost. |
| **TVAddons** (Kodi add-on repo) | Copyright suit in Canada | Shut down 2017; **$19.5 M** damages, Feb 2022 | The *repository* is a liability target, not just the code. |
| **youtube-dl** | RIAA DMCA §1201 (Oct 2020) | Restored in 3 weeks; GitHub created a **$1 M developer defence fund** | Counter-notice works when you ship no infringing material and no circumvention. EFF said the "rolling cipher" wasn't a TPM. |
| **ReVanced** | Third-party DMCA (2022), then **fork-vs-fork DMCA (2026)** | Repo restored, then taken down and fought over again | Your own ecosystem is an attack surface; attribution hygiene is a legal control. |
| **YouTube/NewPipe** | No takedown of the client itself for years | NewPipe warns users about **fake sites** and publishes its signing fingerprint | The realistic harm is a **malware clone**, not a lawsuit. |

### The residual risks, stated plainly

1. **Trademark, not copyright.** "Myspoti" is close to Spotify's mark, and every metadata field that says "Spotify" (repo topics included — `spotify-client`, `spotify-adblocker`) is a plausible complaint. The rename to **Orpheon** was the right move for this reason alone. Finish it: remove "Spotify" from the app name, icon, package id and store metadata; keep it only in factual prose ("works alongside…"), never in the icon or title. Neighbouring precedent: TVAddons was attacked on *content*, but trademark is the cheaper, faster lever available to a well-resourced rights-holder.
2. **Account-level enforcement** is real and unappealable in practice — it belongs in user-facing copy, not the FAQ. If any line still requires a Spotify login, the disclaimer has to say the account may be suspended, and the app should prefer an option that doesn't need it.
3. **Hosting.** GitHub honours DMCA; Codeberg/GitLab are faster to mirror. Have a mirror plan and a **counter-notice draft** ready (EFF's and GitHub's processes both worked for youtube-dl). A `MIRRORS.md` with three hosts is ten minutes of work and the difference between a weekend outage and an ending.
4. **Jurisdiction.** The maintainer's location matters for personality-based claims (Germany's Uberspace suit against youtube-dl, [EFF](https://www.eff.org/deeplinks/2022/03/campaign-shut-down-crucial-documentary-tool-youtube-dl-continues-and-so-does-fight)). Not actionable by me; worth naming so it's not a surprise.
5. **The store's own contents.** The Kodi lesson: a host that audits its catalogue is a different legal animal from one that hosts a topic. Which means: **the official verified catalogue must never contain a source that is obviously unauthorised**, and the store's ToS must say that removing an extension is at the maintainer's discretion with no appeal. Write that before there are 200 extensions, not after.

### What would make me genuinely worried about the Orpheon line

- An "official" extension list that includes YouTube-Music downloaders or SoundCloud-to-FLAC bridges. Today those are community extensions by third parties — that's the correct arrangement. **Do not promote one to Verified.** The moment the maintainer ships or endorses a download source, the project becomes xManager with extra steps.
- Paying for anything with a domain name that contains a streaming service's mark.
- Letting the store display install counts ranked globally by category `playback`, which turns the store into a chart of which unlicensed source works best today.

---

## 9. The 90-day plan

Ordered by effect per hour. Effort in engineer-days; the maintainer's own time is the scarce resource, so "P0" means "this week".

### P0 — the fortnight that decides the next year (days 1–14)

| # | Move | Effort | Why it pays |
|---|---|---|---|
| 1 | **Pick the front door and finish the rename.** Rename the Discord ("MySpoti (discontinued)" → product name), one canonical repo, one canonical package id, redirects from the old one, one README that does not say "discontinued". Choose `myspoti-extension` as the permanent protocol topic and accept it forever. | 1 | Every hour of growth work is diluted while two names exist. The ecosystem already split (14 vs 0). |
| 2 | **Submit to the Obtainium catalog** (PR to the crowdsourced list). | 0.5 | Zero-cost discovery; the app is not listed today, and catalog entries show monthly installs, so you get analytics for free. |
| 3 | **Start the F-Droid submission properly:** reproducible build from the F-Droid toolchain, a flavour without the in-app updater (policy requires consent/opt-in), Fastlane metadata, NonFreeNet written honestly, a `FUNDING.yml` F-Droid can verify. | 3–5 | The only channel that gives a non-technical user updates and a trust story. Precedent: SimpMusic shipped in 3 days of a release. |
| 4 | **IzzyOnDroid request** (after 3): release-attached APKs (already), Fastlane metadata, ≤30 MB, and a straight answer about the AI-generation policy — either a human-written core or an honest disclosure. | 1 | 24-hour updates; a reproducible-build badge. Accept a "no". |
| 5 | **Scanner + consent in the store:** invisible-Unicode/Cf-Cc-Co rejection, eval/new Function ban, "no executing fetched code", rebuild-and-compare in CI, and the **diff-only consent dialog on update**. | 3–4 | Closes the GlassWorm class of attack before there are extensions worth attacking. |
| 6 | **`SECURITY.md` + in-app "report this extension" + 72 h/7 d/30 d SLA.** | 0.5 | The cheapest trust artefact a store can publish. |

### P1 — build the loop (days 15–45)

| # | Move | Effort | Why it pays |
|---|---|---|---|
| 7 | **A web catalogue** generated from the indexes: one page per extension, screenshots, actions, install instructions, author link. Submit to nothing; let it rank. | 3 | This is the discovery engine Spicetify never built and Obsidian/Raycast did. |
| 8 | **Trust tiers + publisher keys** (ed25519 per author, pinned on first sight, key change = full re-review). | 4 | Turns "review everything" into "review once, verify always"; makes account takeover loud. |
| 9 | **Seed 8–10 exemplary extensions yourself**, one per capability, each under 100 lines: lyrics (exists), look (exists), Home shelf (exists), radio source, local-file metadata, romanizer (exists, promote), DJ mode, EQ preset pack, "stats for nerds" exporter, Discord rich presence. | 5 | People copy what they see. A store with 14 items teaches nothing; a store with 20 *well-made* items, in categories, teaches the format. |
| 10 | **Validation action + template repo polish**: `myspoti-ext check` as a reusable GitHub Action, HACS-style; `myspoti-ext init` already scaffolds a release workflow — make sure a brand-new author gets a green CI and a published zip in 10 minutes, documented with a GIF. | 2 | The single biggest lever on extension count. |
| 11 | **Compatibility JSON + kill switch** (signed `compat.json`, app shows "upstream changed; update the extension"), plus a public "is it broken?" page driven from labelled issues. | 3 | Turns every upstream break from a support flood into one sentence. |
| 12 | **Rename the support surface:** public channels, pinned signing fingerprint, a `#report-a-scam` page, and a canned answer for mod-APK requests. | 0.5 | Protects users and the name simultaneously. |

### P2 — scale and harden (days 46–90)

| # | Move | Effort | Why it pays |
|---|---|---|---|
| 13 | **Donation field for authors** (`donate_url` in manifest, shown in store, **0 % cut**), plus a **bounty board** funded from Ko-fi ($25–100 per listed extension). | 2 | The only realistic incentive to get from 20 to 60 extensions without paying salaries. |
| 14 | **Two curated mirrors** and a fanned-out store: signed index with expiry, one-click "add this repository" link (`https://…/index.json`), and a documented rule that the *official* repo is audited while everything else is user-chosen (Kodi's posture, verbatim). | 4 | Removes the single point of failure and the single point of liability. |
| 15 | **Android-verification readiness:** a help page with screenshots of the advanced flow, in-app guidance on update failure, and a public signing fingerprint. | 1 | The January 2027 change is the biggest funnel risk on the horizon. |
| 16 | **Launch properly, once:** Show HN on the *architecture* ("every feature is a sandboxed JS extension"), r/fossdroid, the FOSS Lemmy communities, one YouTube review you don't pay for. | 2 | One good launch is worth 6 months of tweets; do it after 20 extensions exist, not before. |
| 17 | **`SCOPE.md` + supported-versions policy + 2-week release train.** | 1 | The scarcest resource is the maintainer, and this is what protects them. |
| 18 | **Dev-verification hedge:** mirror repo on Codeberg, counter-notice draft, `MIRRORS.md`. | 1 | The difference between an outage and an ending. |

### Metrics that tell you whether it worked

| Metric | Today | 90-day target |
|---|---|---|
| Extension repos (`myspoti-extension`) | 14 | **60+** |
| Distinct extension authors | ~12 | **30+** |
| Extensions at Verified tier with a rebuild match | 0 | **10** |
| Extensions with a screenshots + changelog row | few | **all in the official index** |
| Median time from upstream break to stable release | unknown | **≤ 7 days** |
| Download events per release | 57,854 (v1.0.0, 16 d) | **flat or up while stars grow** (the ratio should *fall*, meaning retention) |
| Extension installs per 100 first-runs (opt-in) | unmeasured | **≥ 15** (the number that decides platform vs app) |
| Discord members / weekly active | unknown; server mislabelled | rename, then measure |

### Things I would explicitly not do

- Enter APKMirror or the Telegram mod channels. The first is closed to this kind of app; the second converts your brand into someone else's malware payload.
- Build a paid tier, a sponsored build, or a "pro" APK. Spotify's User Guidelines ¶6 and ¶10 plus GPL-3.0 make it unworkable, and it would hand a plaintiff the intent argument.
- Ship or verify a download source. That is the single decision that separates this project from xManager, and it should be a written rule in the store's ToS, not a judgment call.
- Chase Spotify Web Player breakage in the Orpheon line. If the Spotify capability returns, it returns as an opt-in extension under the sandbox, so the app's legal surface stays constant while the ecosystem carries the risk.
- Auto-update anything without showing the diff when the action list changed.

---

## 10. Appendix — the numbers, in one place

| Fact | Value | Source |
|---|---|---|
| Orpheon stars / repo created | 2,433 / 2026-10-14 | GitHub API |
| Orpheon 1.0.0 downloads (16 days) | 57,854 total — ARMv8 25,613; ARMv7 16,554; universal 14,039; TV 1,648 | GitHub Releases API |
| Metrolist v14.0.1 downloads | 539,602 | GitHub Releases API |
| Spotube v6.0.0 downloads | 85,638 | GitHub Releases API |
| NewPipe v0.29.1 downloads | 232,842 | GitHub Releases API |
| ReVanced Manager / patches stars | 30,233 / 5,508 | GitHub |
| Spicetify cli / themes / marketplace stars | 25.6k / 6.2k / 1.6k | GitHub |
| Repos tagged `spicetify-extensions` | **587** | GitHub Search API |
| Repos tagged `myspoti-extension` / `orpheon-extension` | **14 / 0** | GitHub Search API |
| Obsidian community plugins | **11,122** | obsidian-releases JSON |
| Raycast store extensions / installs / median | ~3,033–3,412 / 14.6 M / 231 | full-store crawls |
| HACS stars | 7,900 | GitHub |
| Vencord stars | 14,639 | GitHub |
| SpotX stars | 23,420 | GitHub |
| GlassWorm installs (first days) | 35,800 | Koi/Veracode/Dark Reading |
| TVAddons damages | $19.5 M (Feb 2022) | BetaNews / Federal Court of Appeal |
| F-Droid: APK size cap at IzzyOnDroid | ~30 MB | IzzyOnDroid policy |
| F-Droid update latency | 3–5 days typical; SimpMusic 2.7.0 shipped 3 days after release | F-Droid policy / package page |
| Android dev verification: live in 4 countries / global | 2026-09-30 / 2027 | Android Developers |

*Inference, clearly labelled:* the 20–30× download-per-star multiplier and the 60–70 % first-install rate are derived from comparing four projects' counters, not measured on Myspoti's own devices; treat them as a shape, and replace them with real numbers as soon as the opt-in funnel exists.
