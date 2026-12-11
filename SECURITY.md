# Security

## Reporting a problem

Please report security problems privately, through GitHub's **Report a vulnerability** button on the repository's
Security tab, not in a public issue. Include the app version (Settings → About), the steps to reproduce, and what an
attacker could do with it.

You should hear back within a week. Fixes ship in the next release, and the report is credited in the changelog
unless you'd rather it wasn't.

## Supported versions

Only the newest stable release gets fixes. The in-app updater offers it.

## What counts

- Anything that lets another app, a web page, an extension or a network attacker read your account, your library
  or your files, or run code in the app.
- A way to install an update that isn't signed with the Spotless release key.
- Extension sandbox escapes. Extension-specific notes are in [docs/extensions/SECURITY.md](docs/extensions/SECURITY.md).

Problems in Spotify's own service should go to Spotify.
