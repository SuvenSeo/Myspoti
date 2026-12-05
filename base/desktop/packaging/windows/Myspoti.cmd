@echo off
rem Myspoti, GPL-3.0. The same start as Myspoti.exe, with a console that shows what the app prints (for a problem report).
setlocal
"%~dp0runtime\bin\java.exe" -Xms128m -Xmx1g -XX:SoftMaxHeapSize=384m -XX:+UseZGC -Xss512k -Dfile.encoding=UTF-8 -Djpackage.app-version=@APPVERSION@ -cp "%~dp0app\*" app.myspoti.desktop.MainKt %*
if errorlevel 1 pause
