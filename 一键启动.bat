@echo off
chcp 65001 >nul
setlocal
where node.exe >nul 2>nul
if errorlevel 1 (
  start "" "https://123.56.236.57:8443/"
  exit /b 0
)
node "%~dp0scripts\server-tools.mjs" open %*
if errorlevel 1 (
  pause
  exit /b 1
)
exit /b 0
