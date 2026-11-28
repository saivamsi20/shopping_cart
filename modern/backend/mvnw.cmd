@echo off
setlocal
set "MVNW_MAVEN_CMD="
for /f "usebackq delims=" %%i in (`powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0mvnw.ps1"`) do set "MVNW_MAVEN_CMD=%%i"
if not defined MVNW_MAVEN_CMD exit /b 1
call "%MVNW_MAVEN_CMD%" %*
exit /b %ERRORLEVEL%

