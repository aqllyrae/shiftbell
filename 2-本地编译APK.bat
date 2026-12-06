@echo off
setlocal
cd /d "%~dp0"
title ShiftBell - Build APK

echo.
echo  ============================================================
echo   ShiftBell  -^>  Build APK locally
echo  ============================================================
echo.
echo   First run downloads about 900 MB of build tools into
echo   the .toolchain folder. Nothing is installed system-wide.
echo.

powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-apk.ps1"
set "RC=%ERRORLEVEL%"

echo.
echo  ------------------------------------------------------------
echo   Exit code: %RC%
if not "%RC%"=="0" echo   Build failed. Screenshot the log above.
echo  ------------------------------------------------------------
echo.
pause
endlocal
