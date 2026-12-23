@echo off
chcp 65001 >nul
cd /d "E:\idea java\campushealth"
set "JAVA_HOME=C:\Users\Feng\.jdks\ms-21.0.11"
set "PATH=%JAVA_HOME%\bin;%PATH%"
node .runtime\demo-isolated.mjs
pause
