@echo off
setlocal
cd /d "%~dp0"
title ShiftBell - Push to GitHub

echo.
echo  ============================================================
echo   ShiftBell  -^>  GitHub cloud build
echo  ============================================================
echo.
echo   This launcher bypasses the script execution policy,
echo   which is why double-clicking the .ps1 file directly fails.
echo.

powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0push-to-github.ps1"
set "RC=%ERRORLEVEL%"

echo.
echo  ------------------------------------------------------------
echo   Exit code: %RC%
if not "%RC%"=="0" echo   Something failed. Screenshot the red text above.
echo  ------------------------------------------------------------
echo.
pause
endlocal
