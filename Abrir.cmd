@echo off
cd /d "%~dp0"
java -jar Som.jar
if errorlevel 1 (
    echo Verifique se instalou Java 21. Na primeira vez, execute Preparar-Windows.cmd.
    pause
)
