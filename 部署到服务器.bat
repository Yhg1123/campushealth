@echo off
chcp 65001 >nul
rem 【服务部署】调用 deploy-server.mjs 更新线上版本。
node "%~dp0scripts\deploy-server.mjs"
pause
