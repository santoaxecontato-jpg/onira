@echo off
chcp 65001 >nul
title Nao abrir mais o NEXUS com o Windows
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $f=[IO.Path]::Combine([Environment]::GetFolderPath('Startup'),'ONIRA no PC.lnk'); if(Test-Path -LiteralPath $f){Remove-Item -LiteralPath $f; Write-Host 'Atalho removido. O NEXUS so abre quando voce abrir.'}else{Write-Host 'Nao havia atalho. Nada a desfazer.'}"
if errorlevel 1 echo Nao consegui remover. Win+R, digite shell:startup e apague "ONIRA no PC".
echo.
pause
