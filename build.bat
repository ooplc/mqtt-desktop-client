@echo off
setlocal
cd /d "%~dp0"

if exist out rmdir /s /q out
mkdir out

javac -encoding UTF-8 -d out src\MqttClientApp.java
if errorlevel 1 (
    echo Build failed.
    exit /b 1
)

jar --create --file mqtt-client.jar --main-class MqttClientApp -C out .
if errorlevel 1 (
    echo Jar package failed.
    exit /b 1
)

echo Build finished: mqtt-client.jar
