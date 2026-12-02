Myspoti 2.10.1 — a second way past the sign-in error.

Installs over 2.10.0: same signing key, same app id (`app.myspoti.stable`), your data kept.

## For the "Oops! Something went wrong" on the sign-in page

That message is Spotify's own accounts page refusing the sign-in, usually at the e-mail step. Two causes cover nearly every case, and the app now has a lever for the second one.

1. **Help → Restart the sign-in** (already there): wipes the sign-in page's cookies and storage and reloads it. A half-finished earlier attempt is the commonest cause.
2. **Help → "Use the phone's own browser for the sign-in"** (new): Spotify's risk check treats some browser identities badly, and until now the sign-in page used the same desktop identity as the player. This asks for the phone's own instead — a browser Spotify has not seen from this app — and restarts the flow. Tap it once; it is remembered. Tap it again to go back.
3. If the account was created with **Google**, its sign-in refuses in-app browsers entirely ("this browser or app may not be secure"). Set a password on the account at accounts.spotify.com, then sign in with the e-mail and that password. Facebook and Apple usually work as they are.
4. An old **Android System WebView**, a clock that is not automatic, a VPN or a DNS filter that blocks reCAPTCHA all produce the same banner. Update WebView, set time to automatic, try mobile data.

If it still fails, **Help → Send report** and the file shows which step it stopped on, with the e-mail masked.

## Installing

`Myspoti-2.10.1-ARMv8.apk` for a Galaxy S21 FE, `-ARMv7.apk` for 32-bit phones, `-universal.apk` if unsure, or update in-app. `Myspoti-2.10.1-source.zip` is the complete corresponding source (GPL-3.0).

```
cbe1bc201cd08bba7c93d42e2123b0a0f187d2ccb0d1d862a0018c596f4b131d  Myspoti-2.10.1-ARMv8.apk
c084bffde8470e79faaec3f2f66c1cd151f9725b4e5ca52523783ea0dfcd3d33  Myspoti-2.10.1-ARMv7.apk
ecffddbd67ac5026f8df8f054b26d0dc0237ddffbed220ee765683c06dfbeb6c  Myspoti-2.10.1-universal.apk
```
