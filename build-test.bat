@echo off
REM SYNWAVE-ANDROID - written by SYNWAVE-DOCS/tools/sync_ci_tools.py
cd /d "%~dp0"
python tools/synwave_ci_validate.py
if errorlevel 1 exit /b 1
call gradlew.bat :app:assembleDebug
if errorlevel 1 exit /b 1
call gradlew.bat :app:testDebugUnitTest
if errorlevel 1 exit /b 1
