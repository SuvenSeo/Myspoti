@echo off
rem Myspoti, GPL-3.0. Puts an Myspoti shortcut on the desktop and in the Start menu, pointing at Myspoti.exe in this folder.
rem PowerShell makes the shortcuts (no VBScript, which Windows 11 is removing); nothing is installed.
setlocal
set "DIR=%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$d = $env:DIR.TrimEnd('\'); $sh = New-Object -ComObject WScript.Shell;" ^
  "foreach ($f in @([Environment]::GetFolderPath('Desktop'), [Environment]::GetFolderPath('Programs'))) {" ^
  "  $l = $sh.CreateShortcut((Join-Path $f 'Myspoti.lnk')); $l.TargetPath = Join-Path $d 'Myspoti.exe';" ^
  "  $l.WorkingDirectory = $d; $l.IconLocation = (Join-Path $d 'Myspoti.exe') + ',0'; $l.Description = 'Myspoti, a music player'; $l.Save() }"
if errorlevel 1 (echo The shortcuts could not be made. & pause & exit /b 1)
echo Myspoti is on your desktop and in the Start menu. Keep this folder where it is.
pause
