@echo off
setlocal EnableExtensions
where winget >nul 2>nul || goto :nowinget
for %%P in (EclipseAdoptium.Temurin.21.JRE yt-dlp.yt-dlp Gyan.FFmpeg DenoLand.Deno) do (
    winget install --id %%P --exact --accept-package-agreements --accept-source-agreements
    if errorlevel 1 (
        winget list --id %%P --exact >nul 2>nul
        if errorlevel 1 goto :failed
    )
)
echo Pronto. Feche esta janela e clique duas vezes em Abrir.cmd.
pause
exit /b 0
:nowinget
echo Instale ou atualize o Instalador de Aplicativo da Microsoft Store para usar o winget.
goto :end
:failed
echo A instalacao ficou incompleta. Confira a mensagem acima e tente novamente.
:end
pause
exit /b 1
