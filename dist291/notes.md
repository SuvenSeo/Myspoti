Myspoti 2.9.1 — crash fixes only.

Nothing visual changed. If something is still wrong in this build, it is not the player and not the fonts.

## Fixed

- **Crash when opening the profile.** The glass rework in 2.9.0 wrapped every sheet's content in its own vertical scroll, while almost every sheet's content already scrolls. Two scrollers nested in one direction is a layout Compose cannot measure, so the sheet threw the moment it opened. The sheet now keeps out of the content's way; only the song sheets, whose rows are plain, take its scroll.
- **Crash when tapping the source line on the player** ("… via Mornye · FLAC"). Same cause: that opens the quality sheet, which is the same kind of sheet. Same fix.
- **Opaque status bar band across the top of an artist page opened from an album.** The second full-bleed page saved the first page's transparent bars as the app's normal colours and restored them while the new page was on screen. Only the first page in saves now, and only the last one out restores.
- **The inbox showing "No messages yet" for up to eight seconds** after a cold start, with the bell badge stuck at zero. It now reads this account's file first instead of waiting on the account id.

Known and still queued for 2.9.2 and 2.9.3: the player rebuild to the Apple Music reference and its closing animation, the playlist colour tinting, the font picker, and the remaining review findings (the offline index read-before-write guard, the year deck's download count on a cold start, a cancelled update download).

## Installing

Over 2.9.0, same key, keeps your data. Or let the app offer it: it checks on launch and every six hours, and Settings → About has a manual check.

`Myspoti-2.9.1-source.zip` is the complete corresponding source (GPL-3.0).

```
6872b063b26c1f80cc25e073fce1ab3fc68c4bc560dc66b4fa1efa796017c28e  Myspoti-2.9.1-ARMv8.apk
9a78b29f1bdf858c625b45d314d78eea6894d9b46e11cc85096801b454f63104  Myspoti-2.9.1-ARMv7.apk
9f82bc83a357175a6271ed9d5b3ba867cde2935de2767eb31801285da6a37ab6  Myspoti-2.9.1-universal.apk
aa528750910d8a746a36672582837f75a913362c081ca92160274b01decbb13f  Myspoti-2.9.1-source.zip
```
