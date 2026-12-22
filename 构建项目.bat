@echo off
chcp 65001 >nul
rem 【项目构建】由启动器构建前端资源与 Java 服务。
node "%~dp0scripts\launcher.mjs" build
pause
