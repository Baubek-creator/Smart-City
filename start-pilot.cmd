@echo off
setlocal
cd /d "%~dp0frontend" || exit /b 1
docker info >nul 2>&1
if errorlevel 1 (
    echo Starting Docker Desktop...
    start "" "%ProgramFiles%\Docker\Docker\Docker Desktop.exe"
    for /l %%i in (1,1,60) do (
        timeout /t 2 /nobreak >nul
        docker info >nul 2>&1 && goto docker_ready
    )
    echo Docker Desktop did not start. Open it and try again.
    exit /b 1
)
:docker_ready
for /f %%P in ('docker ps -q --filter "publish=5173"') do (
    echo Port 5173 is used by the main environment. Run stop.cmd first.
    exit /b 1
)
for %%C in (pilot-n24-pg pilot-n24-mail pilot-n24-api) do (
    docker inspect --type container %%C >nul 2>&1 || (
        echo Cannot start: %%C is missing. Verify the pilot data and backups before restoring it.
        exit /b 1
    )
)
docker start pilot-n24-pg pilot-n24-mail || exit /b 1
docker start pilot-n24-api || exit /b 1
set "VITE_DEV_API_PROXY_TARGET=http://127.0.0.1:18089"
echo Waiting for the server...
for /l %%i in (1,1,60) do (
    curl.exe -fsS --max-time 2 "%VITE_DEV_API_PROXY_TARGET%/api/reference-data/categories" >nul 2>&1 && goto api_ready
    timeout /t 2 /nobreak >nul
)
echo The server did not respond. Check docker logs pilot-n24-api.
exit /b 1
:api_ready
curl.exe -fsS -D - -o nul --max-time 3 http://127.0.0.1:5173/api/reference-data/categories 2>nul | findstr /i /c:"application/json" >nul
if not errorlevel 1 (
    echo Smart Almaty is running at http://127.0.0.1:5173
    exit /b 0
)
call npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort
exit /b %errorlevel%
