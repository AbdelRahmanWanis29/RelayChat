@echo off
setlocal
cd /d "%~dp0.." || exit /b 1
if not exist "backend\target\relaychat-1.0.0.jar" (
    echo Build RelayChat first using the instructions in README.md.
    exit /b 1
)
if defined RELAY_DB goto start
set "RELAY_DB=jdbc:h2:file:./data/relaychat;WRITE_DELAY=0;IFEXISTS=TRUE"
if exist "data\relaychat.mv.db" goto start
if "%~1"=="--init" (
    set "RELAY_DB=jdbc:h2:file:./data/relaychat;WRITE_DELAY=0"
    goto start
)
echo Saved database missing at "%CD%\data\relaychat.mv.db".
echo For a new installation, run scripts\start.cmd --init.
exit /b 1

:start
java -jar "backend\target\relaychat-1.0.0.jar"
exit /b %errorlevel%
