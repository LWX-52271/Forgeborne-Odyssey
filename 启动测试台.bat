@echo off
chcp 65001 >nul
cd /d "%~dp0"
title Forgeborne Odyssey - 快速检验台
rem 直接进存档（改这里换存档目录名；留空就停在主菜单）
if not defined FASTTEST_WORLD set "FASTTEST_WORLD=新的世界"
echo.
echo   快速检验台启动中…… 浏览器会自动打开 http://127.0.0.1:8788
echo   自动进入存档：%FASTTEST_WORLD%
echo   关闭这个黑窗口 = 关闭检验台（不会关掉已启动的游戏）
echo.
node "%~dp0_devtools\fasttest\server.mjs"
pause
