@echo off
title Install Vazhnye Daty
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0install.ps1" -TimeoutSec 300
echo.
pause
