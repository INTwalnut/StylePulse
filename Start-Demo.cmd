@echo off
setlocal
cd /d "%~dp0"
where docker >nul 2>&1
if errorlevel 1 (
  echo Please install and start Docker Desktop, or use the Java and Redis instructions in README.md.
  pause
  exit /b 1
)
docker compose up -d
if errorlevel 1 (
  pause
  exit /b 1
)
echo Waiting for StylePulse...
for /l %%n in (1,1,60) do (
  curl.exe -fsS --max-time 2 http://127.0.0.1:8080/api/workbench 2>nul | findstr /C:"SH-2026-0001" >nul
  if not errorlevel 1 goto ready
  timeout /t 2 /nobreak >nul
)
docker compose logs --tail 30 app
pause
exit /b 1
:ready
timeout /t 2 /nobreak >nul
start "" http://127.0.0.1:8080/
echo To stop StylePulse, run docker compose down in this folder.
pause
