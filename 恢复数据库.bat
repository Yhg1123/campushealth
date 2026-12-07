@echo off
chcp 65001 >nul
node "%~dp0scripts\server-tools.mjs" restore
pause
