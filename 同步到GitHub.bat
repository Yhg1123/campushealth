@echo off
chcp 65001 >nul
rem 【版本同步】调用 sync-github.mjs 执行同步，运行前核对本地改动。
node "%~dp0scripts\sync-github.mjs" %*
pause
