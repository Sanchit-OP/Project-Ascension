@echo off
title Reach check (close this window to end it)
cd /d "%~dp0"
echo The server must be closed while this runs.
java\bin\java.exe ReachCheck.java 25565
pause
