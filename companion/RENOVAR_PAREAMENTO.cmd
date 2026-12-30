@echo off
cd /d "%~dp0"
where py >nul 2>nul
if %errorlevel%==0 (
  py -3 nexus_bridge.py --rotate
) else (
  python nexus_bridge.py --rotate
)
pause
