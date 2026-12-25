@echo off
cd /d "%~dp0"
python "E:\code\Project-Ascension\tools\read-journal.py" "logs\ascension-journal" -o "last-session.md"
if exist last-session.md start notepad last-session.md
pause
