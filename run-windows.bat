@echo off
setlocal
cd /d "%~dp0"
echo FloodAct Ghana - Local Development Launcher
echo --------------------------------------------
call "%~dp0mvnw.cmd" clean test javafx:run
if errorlevel 1 (
  echo.
  echo FloodAct could not start. Review the Maven error above.
  pause
)
endlocal
