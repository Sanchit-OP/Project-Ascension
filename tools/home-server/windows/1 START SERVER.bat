@echo off
title Project Ascension server (type stop to close it)
cd /d "%~dp0"
if not exist world goto run
for /f %%i in ('powershell -NoProfile -Command "Get-Date -Format yyyy-MM-dd_HH-mm-ss"') do set NOW=%%i
echo Saving a copy of the world to backups\%NOW% ...
robocopy world "backups\%NOW%" /E /NFL /NDL /NJH /NJS /NP >nul
:run
java\bin\java.exe -Xmx6G @user_jvm_args.txt @libraries/net/neoforged/neoforge/21.1.249/win_args.txt nogui
echo.
echo The server is closed.
pause
