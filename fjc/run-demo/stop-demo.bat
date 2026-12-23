@echo off
chcp 65001 >nul
echo stop > "E:\idea java\campushealth\.runtime\demo-stop.flag"
echo Stop signal sent.
timeout /t 2 >nul
