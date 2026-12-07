@echo off
setlocal
cd /d "%~dp0"
call "%~dp0build.bat"
if errorlevel 1 exit /b 1
dir /s /b test\*.java > bin\tests.txt 2>nul
for %%F in (bin\tests.txt) do if %%~zF==0 (
    echo No tests yet
    exit /b 0
)
if not exist lib\junit-platform-console-standalone*.jar (
    echo Missing JUnit jar: put junit-platform-console-standalone-1.x.jar in lib\
    exit /b 1
)
javac -J-Xmx512m --release 11 -encoding UTF-8 -cp "bin;lib\*" -d bin @bin\tests.txt
if errorlevel 1 exit /b 1
java -Xmx512m -cp "bin;lib\*" org.junit.platform.console.ConsoleLauncher --scan-class-path bin
