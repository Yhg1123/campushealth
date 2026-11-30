@echo off
chcp 65001 >nul
node "%~dp0scripts\launcher.mjs" restore
pause
