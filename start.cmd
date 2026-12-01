@echo off
setlocal
cd /d "%~dp0" || exit /b 1
if not exist .env (
    echo Create .env first: copy env.example.txt .env
    exit /b 1
)
docker info >nul 2>&1 || (
    echo Docker Desktop is not running. Start it and try again.
    exit /b 1
)
docker compose up -d --build --wait
if errorlevel 1 (
    docker compose logs --tail 400 backend | findstr /c:"28P01" >nul
    if not errorlevel 1 (
        echo.
        echo The password in .env differs from the one stored in the database volume.
        echo The data is intact. Do not delete the volume. Run:
        echo   powershell -ExecutionPolicy Bypass -File infrastructure\scripts\sync-db-password.ps1
    )
    exit /b 1
)
echo Smart Shymkent is running at http://localhost:5173
