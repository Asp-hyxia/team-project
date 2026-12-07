@echo off
setlocal
cd /d "%~dp0" || exit /b 1
call mvnw.cmd -q compile exec:exec
exit /b %errorlevel%
