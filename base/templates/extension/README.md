# My Extension

A Myspoti extension. It adds one section to the bottom of Home; replace what that section says
with what your extension does.

## Files

| File | Is |
|---|---|
| `manifest.json` | Who made it and what it does: `id` (never changes), `name`, `version`, `versionCode`, `author`, one entry in `actions` per thing it does, each with its `why` (shown to the user before installing). |
| `main.js` | The script: `myspoti.provide('home', fn)` answers when the app asks for sections. |
| `icon.png` | Optional. Square, 256 px or less; without it the store draws the name's first letter. |
| `LICENSE` | Optional, kept in the package. Replace the placeholder with the licence you want. |
| `extension-types/`, `jsconfig.json` | Added by `myspoti-ext init`: the declarations of `myspoti` for your editor, and the settings that use them. Neither is in the package. |
| `scripts/pack.py` | Builds `extension.zip` the same way every time, so anyone can compare its sha256. |
| `.github/workflows/release.yml` | On a `vX.Y.Z` tag: checks the tag against `version`, builds `extension.zip` and attaches it to a release. |

## Try it

From the Myspoti repository (`base/`), with a JDK:

```
./gradlew :extensions-cli:installDist
extensions-cli/build/install/myspoti-ext/bin/myspoti-ext check .
extensions-cli/build/install/myspoti-ext/bin/myspoti-ext run . home
```

`check` must print no `✗`. `run . home` prints the blocks the app would draw. When a hook reaches
the network, `check` still passes and `run` shows whether your requests are allowed.

## Types in your editor

`myspoti` is typed. `myspoti-ext init` writes `extension-types/index.d.ts` next to your script;
without it, copy that file from the Myspoti repository (`base/templates/extension-types`) and add
it to your `jsconfig.json` / `tsconfig.json`:

```json
{ "compilerOptions": { "allowJs": true, "checkJs": true }, "include": ["main.js", "extension-types/index.d.ts"] }
```

`myspoti.provide('home', fn)` then checks `fn`'s answer against the block schema, and every
action, hook and `myspoti` call is named as the app names it.

## Publish

1. Create a public GitHub repository with this layout at its root, and push.
2. Add the topic **`myspoti-extension`** (About → Topics): the store finds it within 6 hours.
3. Raise `version` and `versionCode`, then `git tag v0.1.0 && git push origin v0.1.0`. The
   workflow builds `extension.zip` and releases it; every phone gets it within a day, by itself
   when the update asks nothing new.
4. Optional: `myspoti-ext pack .` prints the sha256 and the index entry, for a repository of
   packages (`myspoti-ext index <folder> <name>`), and `screenshots` in the manifest shows
   pictures of your extension on its store page.

Read [API.md](https://github.com/kota-zo/myspoti/blob/main/docs/extensions/API.md) for the whole
surface and the policy before publishing: no DRM circumvention, piracy, credential theft, fake
plays or malware.
