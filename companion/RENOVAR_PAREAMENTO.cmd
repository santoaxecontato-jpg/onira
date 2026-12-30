@echo off
chcp 65001 >nul
title Revogar o pareamento antigo
cd /d "%~dp0"
echo Isto REVOGA o tablet atual: a chave e o token antigos deixam de valer.
echo Use se o tablet ou o arquivo de pareamento foi perdido ou visto por alguem.
echo Se o endereco do PC so mudou, NAO precisa disto: o tablet reencontra sozinho.
echo Feche antes a janela principal do NEXUS.
echo.
choice /C SN /M "Revogar agora"
if errorlevel 2 exit /b
call "%~dp0ABRIR_NEXUS_PC.cmd" --rotate
