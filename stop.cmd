@echo off
cd /d "%~dp0" || exit /b 1
rem The database volume is kept.
docker compose stop
