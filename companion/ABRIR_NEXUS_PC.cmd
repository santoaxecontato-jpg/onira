@echo off
chcp 65001 >nul
title NEXUS no PC
cd /d "%~dp0"
set "PY="
where py >nul 2>nul && set "PY=py -3"
if not defined PY (python -c "import sys" >nul 2>nul && set "PY=python")
if not defined PY (
  echo.
  echo Falta o Python, um programa gratuito da Microsoft Store / python.org.
  choice /C SN /M "Instalar agora"
  if errorlevel 2 goto fim
  winget install -e --id Python.Python.3.12 --scope user
  echo.
  echo Pronto. Feche esta janela e abra ABRIR_NEXUS_PC.cmd de novo.
  goto fim
)
%PY% -c "import cryptography" >nul 2>nul
if errorlevel 1 (
  echo Instalando um componente gratuito de seguranca...
  %PY% -m pip install --quiet "cryptography>=48.0.1"
)
%PY% nexus_pc.py %*
:fim
echo.
pause
