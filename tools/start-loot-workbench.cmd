@echo off
cd /d "%~dp0.."
python tools\loot-workbench\server.py %*
pause
