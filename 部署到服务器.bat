@echo off
chcp 65001 >nul
node "%~dp0scripts\deploy-server.mjs"
pause
