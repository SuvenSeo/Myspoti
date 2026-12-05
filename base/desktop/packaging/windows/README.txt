Myspoti @VERSION@ for Windows (x64), portable
================================================

Myspoti is a music player, GPL-3.0. This folder holds everything it needs
except a browser: its own Java runtime (no Java to install) and the app.

1. Unzip the whole archive somewhere you can keep it (not in the Temp folder).
2. Double-click Myspoti.exe. No console window opens.
   Create-Shortcut.cmd adds an Myspoti shortcut to the desktop and the Start menu.
3. Chrome, Edge, Brave or Chromium has to be installed: the account's player runs in it, with
   no window once you are signed in. To use another one, set the MYSPOTI_BROWSER environment
   variable to its .exe.

Your files (settings, extensions, the browser's profile with your sign-in) are in
%LOCALAPPDATA%\Myspoti (a Newsprint folder left by an earlier version is taken over
there). Deleting that folder signs you out.

Something wrong? Start Myspoti.cmd instead: its console shows what the app prints.

Windows may warn about an unsigned file the first time (SmartScreen: More info, then Run
anyway), as the files are not signed. Media keys and the lock-screen player are not there yet on
Windows.

Licence: GPL-3.0, see LICENSE.
