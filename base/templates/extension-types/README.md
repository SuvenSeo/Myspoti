# myspoti-extension-types

TypeScript declarations for the Myspoti extension API (API version 1): `myspoti`, the actions a
manifest may ask, the 13 hooks with the input each is given and the answer each may return, and
the block schema the app draws.

They describe the app's own declarations, not a summary of the docs: an extension written against
them compiles to calls the sandbox accepts and answers the app can parse.

## Add it to an extension

**Copy the folder.** Copy `index.d.ts` into your repository (`extension-types/index.d.ts`), and
add it to `jsconfig.json` or `tsconfig.json`:

```json
{
  "compilerOptions": { "allowJs": true, "checkJs": true, "strict": true },
  "include": ["main.js", "extension-types/index.d.ts"]
}
```

**Or reference it from the script**, at its first line:

```js
/// <reference path="extension-types/index.d.ts" />
```

**Or install it from a folder**, when you keep it in a shared repository:

```
npm install --save-dev ../myspoti-extension-types
```

```json
{ "compilerOptions": { "types": ["myspoti-extension-types"] } }
```

`myspoti-ext init <folder>` copies this file next to the starter extension, so a new extension is
typed from its first line.

## What it checks

```js
myspoti.provide('home', function () {
  return { blocks: [{ type: 'secion', title: 'x' }] };  // ✗ "secion" is not a block type
});
```

`myspoti.provide` is declared once per hook, so the editor knows `lyrics` gets a `Track` and may
answer `{ provider, lines }`, `home` gets nothing and answers blocks, and `audio-source` may also
answer `{ outcome: 'rate-limited' }`. `myspoti.http.get(...).json()` is `unknown`-safe to type with
`.json<MyShape>()`.

Actions are a closed union (`ActionName`): a `why` for an action the app does not have is an error
in `manifest.json` anyway (`myspoti-ext check`), and the editor says so before you push.

## What it cannot check

The declarations say what the API accepts, never what an extension is allowed to do: the manifest's
`actions` decide, and the app enforces them at run time. Hosts, sizes and time limits are the app's
(`docs/extensions/API.md` section 7): a script that compiles can still be refused.
