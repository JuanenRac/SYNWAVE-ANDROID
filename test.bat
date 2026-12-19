@echo off
REM SYNWAVE-ANDROID - written by SYNWAVE-DOCS/tools/sync_ci_tools.py
cd /d "%~dp0"
call gradlew.bat :app:testDebugUnitTest
if errorlevel 1 exit /b 1
