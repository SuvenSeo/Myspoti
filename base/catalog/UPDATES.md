# Updating the metadata scripts

Myspoti ships the metadata scripts (`deezer.js`, `tidal.js`, `ytmusic.js`) in the app. Debug builds can test newer signed scripts from a configured address.

The updater verifies the ECDSA P-256 / SHA-256 signature of `manifest.json`, its supported API version, the script set version, and the size and SHA-256 of every script. The verified set is installed atomically and checked again when loaded. The app controls the scripts' allowed hosts and time limit. `prelude.js` is bundled with the app.

A downloaded script that fails by itself (an error it throws, an answer that is not one) is set aside for the
bundled script of that provider until the app restarts, and the call is asked again of the bundled one; one that
only ran too long gives that one call to the bundled script. When the bundled script fails too, the provider is
down for that call and the next one in the user's order answers.

## Prepare a signed set

1. Edit the scripts in a working folder (or start from `src/main/resources/app/myspoti/catalog/metadata/`).
2. Pick a `version` higher than the bundled and cached versions.
3. Sign (the private key is kept outside the repository and must never be committed):

       python3 tools/sign_scripts.py <scripts folder> <output folder> <version> <private key.pem>

4. Serve the output folder containing `manifest.json`, `manifest.json.sig` and `scripts/*.js`.

Keep `README.md`, `LICENSE-LGPL-3.0.txt` and `COPYING-GPL-3.0.txt` next to them (the scripts come from Mornye
Extension, LGPL-3.0-only).

## Try a set before publishing it

Build the app with `-PcatalogScriptsPublicKey=<base64>`. Use the public half of the signing key in DER SubjectPublicKeyInfo format, encoded as base64. On a connected Android debug build, from `base/catalog`:

    python3 tools/sign_scripts.py src/main/resources/app/myspoti/catalog/metadata <publish folder> 2 <private key.pem>
    python3 -m http.server 8000 --bind 127.0.0.1 --directory <publish folder>
    adb -s <serial> reverse tcp:8000 tcp:8000
    ../../tools/myspoti-cli catalog.source http://localhost:8000/
    ../../tools/myspoti-cli catalog.update
    ../../tools/myspoti-cli catalog.status
    ../../tools/myspoti-cli catalog.source default
    adb -s <serial> reverse --remove tcp:8000

A configured source is checked periodically when the app can use the network. HTTP is accepted only for device-local loopback in debug builds.

To verify a prepared folder on the computer, set `CATALOG_PUBLISHED_DIR` and `CATALOG_SCRIPTS_PUBLIC_KEY`, then run `../gradlew -p .. :catalog:test --tests '*LocalServeTest*'`.
