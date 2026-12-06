@echo off
setlocal
cd /d "%~dp0"
title ShiftBell - Force Push

echo.
echo  ============================================================
echo   Force push to remote
echo  ============================================================
echo.
echo   WARNING: this OVERWRITES everything on the remote repo
echo   with your local code.
echo.
echo   Only use it when the normal push failed with a message
echo   like "repository is not empty" / "fetch first" / "rejected".
echo.
echo   Remote currently configured:
echo   ------------------------------------------------------------
git remote -v
echo   ------------------------------------------------------------
echo.
pause
echo.

powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "git push -u origin main --force"
set "RC=%ERRORLEVEL%"

echo.
echo  ------------------------------------------------------------
echo   Exit code: %RC%
if not "%RC%"=="0" (
    echo   Failed. If it says "origin does not appear to be a git repository"
    echo   or "No such remote", run 1-Push-to-GitHub.bat first to set the remote.
)
echo  ------------------------------------------------------------
echo.
pause
endlocal
