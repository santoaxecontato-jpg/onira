@echo off
chcp 65001 >nul
title Parear o tablet com o PC
cd /d "%~dp0"
set "ADB=%~dp0..\platform-tools\adb.exe"
if not exist "%ADB%" (echo Nao achei a pasta platform-tools. Deixe a pasta NEXUS_PC dentro de NEXUS_Instalador. & goto fim)
if exist NEXUS_PAREAMENTO.json goto pronto
set "PY=python"
where py >nul 2>nul && set "PY=py -3"
%PY% nexus_pc.py --arquivo
if not exist NEXUS_PAREAMENTO.json (echo Abra primeiro ABRIR_NEXUS_PC.cmd e espere aparecer "Pronto". & goto fim)
:pronto
echo.
echo No tablet: Configuracoes, Opcoes do desenvolvedor, Depuracao por Wi-Fi.
echo Copie o "Endereco IP e porta" que aparece nessa tela.
echo.
set /p ALVO=IP:porta do tablet: 
"%ADB%" connect %ALVO%
"%ADB%" -s %ALVO% push NEXUS_PAREAMENTO.json /sdcard/Download/NEXUS_PAREAMENTO.json
if errorlevel 1 (echo. & echo Nao consegui enviar. Confira o IP e a porta e tente de novo. & goto fim)
echo.
echo No tablet, abra o NEXUS: engrenagem, Mais, Conexao com o PC, Importar pareamento.
echo Escolha NEXUS_PAREAMENTO.json na pasta Download.
echo.
echo Depois de importar, volte aqui e aperte uma tecla: eu apago as copias do arquivo.
pause >nul
"%ADB%" -s %ALVO% shell rm /sdcard/Download/NEXUS_PAREAMENTO.json
if exist NEXUS_PAREAMENTO.json del NEXUS_PAREAMENTO.json
echo Pronto. O tablet esta pareado.
:fim
echo.
pause
