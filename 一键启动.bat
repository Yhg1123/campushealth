@echo off
chcp 65001 >nul
rem 【项目启动】打开线上校园健康系统，本机开发使用单独的启动入口。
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
