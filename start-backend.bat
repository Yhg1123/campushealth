@echo off
chcp 65001 >nul
title 高校学生健康管理系统 - 后端
cd /d "%~dp0backend"

set "JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
if not exist "%JAVA_HOME%\bin\java.exe" (
  echo [提示] 未找到默认 JDK 路径，改用系统 PATH 中的 java
)

if exist "target\health-management-1.0.0.jar" (
  echo [1/1] 启动已打包的后端服务 http://localhost:8088/api
  java -jar target\health-management-1.0.0.jar
) else (
  echo [1/1] 未找到 jar，尝试使用 Maven 启动 ^(mvn spring-boot:run^)
  call mvn spring-boot:run
)

echo.
echo 后端进程已退出，按任意键关闭窗口。
pause >nul
