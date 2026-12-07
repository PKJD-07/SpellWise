@echo off
setlocal
cd /d "%~dp0"
if exist bin rmdir /s /q bin
mkdir bin
dir /s /b src\*.java > bin\sources.txt
javac -J-Xmx512m --release 11 -encoding UTF-8 -d bin @bin\sources.txt
if errorlevel 1 exit /b 1
del bin\sources.txt
echo Build OK
