@echo off
setlocal
cd /d "%~dp0"

call build.bat
if errorlevel 1 exit /b 1

if exist package-input rmdir /s /q package-input
mkdir package-input
copy /Y mqtt-client.jar package-input\mqtt-client.jar >nul

if exist dist rmdir /s /q dist

jpackage --type app-image --input package-input --name MqttClient --main-jar mqtt-client.jar --dest dist
if errorlevel 1 (
    echo Package failed.
    exit /b 1
)

rmdir /s /q package-input

echo Package finished: dist\MqttClient\MqttClient.exe
