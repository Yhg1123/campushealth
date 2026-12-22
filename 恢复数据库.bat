@echo off
chcp 65001 >nul
rem 【数据备份】调用 server-tools 的恢复命令，执行前核对所选备份。
node "%~dp0scripts\server-tools.mjs" restore
pause
