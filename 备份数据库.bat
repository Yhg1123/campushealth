@echo off
chcp 65001 >nul
rem 【数据备份】调用 server-tools 的备份命令。
node "%~dp0scripts\server-tools.mjs" backup
pause
