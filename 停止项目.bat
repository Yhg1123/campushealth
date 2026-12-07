@echo off
chcp 65001 >nul
setlocal
where node.exe >nul 2>nul
if errorlevel 1 (
  echo Node.js is required.
  pause
  exit /b 1
)
echo Stopping the old local environment only. The online system stays running.
node "%~dp0scripts\launcher.mjs" stop
if errorlevel 1 (
  pause
  exit /b 1
)
timeout /t 2 /nobreak >nul 2>nul
exit /b 0
