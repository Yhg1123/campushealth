@echo off
chcp 65001 >nul
title 高校学生健康管理系统 - 前端
cd /d "%~dp0frontend"

if not exist "node_modules" (
  echo [1/2] 首次运行，正在安装依赖 ^(使用国内镜像^)
  call npm install --registry=https://registry.npmmirror.com
)

echo [2/2] 启动前端开发服务 http://localhost:5173
call npm run dev

echo.
echo 前端进程已退出，按任意键关闭窗口。
pause >nul
