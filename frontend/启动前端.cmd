@echo off
chcp 65001 >nul
rem 【本机开发】通过项目启动器打开本机开发环境。
setlocal
where node.exe >nul 2>nul
if errorlevel 1 (
  echo Please install Node.js 22.12 or newer.
  pause
  exit /b 1
)
node "%~dp0..\scripts\launcher.mjs" start %*
if errorlevel 1 (
  pause
  exit /b 1
)
exit /b 0
