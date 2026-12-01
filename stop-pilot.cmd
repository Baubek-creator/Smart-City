@echo off
setlocal
cd /d "%~dp0" || exit /b 1
docker info >nul 2>&1 || exit /b 1
set "to_stop="
for %%C in (pilot-n24-api pilot-n24-mail pilot-n24-pg) do (
    for /f "delims=" %%A in ('docker inspect --type container --format "{{.HostConfig.AutoRemove}}" %%C 2^>nul') do (
        if /i "%%A"=="true" (
            echo Stop cancelled: Docker would automatically remove %%C. Back up the pilot before stopping it.
            exit /b 1
        )
        if /i "%%A"=="false" call set "to_stop=%%to_stop%% %%C"
    )
)
powershell.exe -NoProfile -Command ^
  "$ErrorActionPreference = 'Stop';" ^
  "$listener = Get-NetTCPConnection -State Listen | Where-Object { $_.LocalPort -eq 5173 -and $_.LocalAddress -eq '127.0.0.1' } | Select-Object -First 1;" ^
  "if ($listener) {" ^
  "  $process = Get-Process -Id $listener.OwningProcess;" ^
  "  $info = Get-CimInstance Win32_Process -Filter ('ProcessId=' + $process.Id);" ^
  "  $expected = Get-Content -Raw -Encoding UTF8 -LiteralPath 'frontend/package.json';" ^
  "  if ($info.Name -ne 'node.exe' -or $info.CommandLine -notmatch 'vite[\\/]bin[\\/]vite\.js') { throw 'Port 5173 belongs to another process.' };" ^
  "  $actual = (Invoke-WebRequest 'http://127.0.0.1:5173/package.json' -UseBasicParsing -TimeoutSec 4).Content;" ^
  "  if ($actual.Trim() -cne $expected.Trim()) { throw 'The frontend on port 5173 does not match this project.' };" ^
  "  Stop-Process -InputObject $process;" ^
  "}"
if errorlevel 1 exit /b 1
for %%C in (%to_stop%) do docker stop %%C || exit /b 1
echo Smart Shymkent stopped.
