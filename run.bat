@echo off
setlocal
cd /d "%~dp0"

if not exist mqtt-client.jar (
    call build.bat
    if errorlevel 1 exit /b 1
)

java -jar mqtt-client.jar
