@echo off
where mvn.cmd >nul 2>nul
if errorlevel 1 (
  echo Maven is not installed or not available on PATH. Install Maven 3.9+ or set PATH. 1>&2
  exit /b 127
)
call mvn.cmd %*
exit /b %ERRORLEVEL%
