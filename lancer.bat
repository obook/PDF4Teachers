@echo off
rem Compile les sources actuelles (incrémental) puis lance PDF4Teachers.
cd /d "%~dp0"
call gradlew.bat run %*
