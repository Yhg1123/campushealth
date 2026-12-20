@echo off
chcp 65001 >nul
node "%~dp0scripts\sync-github.mjs" %*
pause
