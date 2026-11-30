@echo off
chcp 65001 >nul
setlocal
where node.exe >nul 2>nul
if errorlevel 1 (
  echo Node.js is required. Please install Node.js 22.12 or newer.
  pause
  exit /b 1
)
node "%~dp0scripts\launcher.mjs" start %*
if errorlevel 1 (
  pause
  exit /b 1
)
exit /b 0
