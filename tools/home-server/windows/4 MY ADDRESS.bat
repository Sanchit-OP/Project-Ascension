@echo off
echo Give this to your friends (Multiplayer, Add Server). It can change after some days.
echo.
powershell -NoProfile -Command "Get-NetIPAddress -AddressFamily IPv6 | Where-Object { $_.IPAddress -match '^2' -and $_.SuffixOrigin -ne 'Random' -and $_.AddressState -eq 'Preferred' } | ForEach-Object { '[' + $_.IPAddress + ']:25565' }"
echo.
pause
