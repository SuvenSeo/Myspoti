Myspoti 2.10.2 — the sign-in page uses the phone's own browser by default.

Installs over 2.10.1: same signing key, same app id (`app.myspoti.stable`), your data kept.

A diagnostic report from a phone that could not sign in showed the sign-in stopping at
`POST accounts.spotify.com/login/code/send` with **HTTP 400**, while the page was being asked for
with a spoofed desktop identity (`X11; Linux x86_64`, Chrome 157) from an Android WebView. Spotify's
anti-bot check rejects that combination before a password is ever involved.

- **Sign-in pages now use the phone's own browser identity by default**; the player keeps the desktop
  one it needs to play. The Help dialog's "Use the phone's own browser for the sign-in" toggle still
  flips it back if a phone turns out to prefer the other.
- Everything else is 2.10.1: the sign-in Help's restart, the performance work, and the 2.9.7 player.

## Installing

`Myspoti-2.10.2-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.10.2-source.zip` is the complete corresponding source (GPL-3.0).

```
9e33e76d9050ec5718334d0de6d770825371cda462ce9b598359955127b751d5  Myspoti-2.10.2-ARMv8.apk
c8c3e1eb98574774a79a0cec0737e9762867e93d28af449636e7d10a77800726  Myspoti-2.10.2-ARMv7.apk
9c8ef7b90ef831c0691970a16191c522e2b2d94c505adbaf46a52b39f8da89ad  Myspoti-2.10.2-universal.apk
```
