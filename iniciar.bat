@echo off
rem MV Musica - modo nativo (Windows). Duplo clique abre o site em http://localhost:8787
cd /d "%~dp0"
where node >nul 2>nul || (echo Instale o Node.js 20+ em https://nodejs.org & pause & exit /b 1)
if not exist yt-dlp.exe (
  echo Baixando yt-dlp.exe...
  curl -fL https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe -o yt-dlp.exe || (echo Falhou. Baixe o yt-dlp.exe e coloque nesta pasta. & pause & exit /b 1)
)
if not exist ffmpeg.exe (
  where ffmpeg >nul 2>nul || (echo Falta o ffmpeg. Coloque ffmpeg.exe nesta pasta ^(https://www.gyan.dev/ffmpeg/builds/^) ou rode: winget install ffmpeg & pause & exit /b 1)
)
if not exist musicas mkdir musicas
set HOST=127.0.0.1
set PORT=8787
set MVM_SAVE_DIR=%cd%\musicas
echo Abra: http://localhost:8787  ^(feche esta janela para parar^)
node server\server.mjs
