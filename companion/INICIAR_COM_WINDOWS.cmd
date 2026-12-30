@echo off
chcp 65001 >nul
title Abrir o NEXUS junto com o Windows
set "ONIRA_ALVO=%~dp0ABRIR_NEXUS_PC.cmd"
set "ONIRA_PASTA=%~dp0."
if not exist "%ONIRA_ALVO%" (echo Nao achei ABRIR_NEXUS_PC.cmd nesta pasta. & goto fim)
echo OPCIONAL. Cria um atalho na pasta Inicializar do SEU usuario do Windows.
echo A janela do NEXUS passa a abrir minimizada quando voce entra no Windows.
echo Nao pede administrador, nao muda a energia do PC e nao cria servico.
echo Para desfazer: NAO_INICIAR_COM_WINDOWS.cmd
echo.
choice /C SN /M "Criar o atalho"
if errorlevel 2 goto fim
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $s=(New-Object -ComObject WScript.Shell); $l=$s.CreateShortcut([IO.Path]::Combine([Environment]::GetFolderPath('Startup'),'ONIRA no PC.lnk')); $l.TargetPath=$env:ONIRA_ALVO; $l.Arguments='--auto'; $l.WorkingDirectory=$env:ONIRA_PASTA; $l.WindowStyle=7; $l.Save()"
if errorlevel 1 (echo. & echo O Windows nao deixou criar o atalho. Nada foi mudado. & goto fim)
echo.
echo Feito. Vale a partir da proxima vez que voce entrar no Windows.
:fim
echo.
pause
