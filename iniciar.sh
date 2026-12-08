#!/usr/bin/env bash
# MV Música — modo nativo: um comando abre o site e já permite baixar músicas do YouTube dentro dele.
#   ./iniciar.sh            → http://localhost:8787 (só este computador)
#   ./iniciar.sh --rede     → também acessível por celular/TV na mesma rede Wi-Fi
set -euo pipefail
cd "$(dirname "$0")"
DIR="$(pwd)"; PORT="${PORT:-8787}"; HOST=127.0.0.1
[ "${1:-}" = "--rede" ] && HOST=0.0.0.0

command -v node >/dev/null || { echo "Instale o Node.js 20+ (https://nodejs.org) e rode de novo." >&2; exit 1; }

# yt-dlp (precisa de python3 se for o arquivo "yt-dlp" padrão)
if [ ! -x "$DIR/yt-dlp" ]; then
  echo "Baixando yt-dlp..."
  curl -fL "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp" -o "$DIR/yt-dlp"; chmod a+rx "$DIR/yt-dlp"
fi
head -c 2 "$DIR/yt-dlp" | grep -q '#!' && ! command -v python3 >/dev/null && { echo "O yt-dlp precisa do python3 instalado." >&2; exit 1; }

# ffmpeg estático (Linux/macOS), se ainda não estiver na pasta
if [ ! -x "$DIR/ffmpeg" ] && ! command -v ffmpeg >/dev/null; then
  echo "Baixando ffmpeg..."; OS="$(uname -s)"; ARCH="$(uname -m)"; T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
  if [ "$OS" = Linux ]; then
    case "$ARCH" in x86_64|amd64) A=amd64;; aarch64|arm64) A=arm64;; *) echo "Arquitetura $ARCH: coloque o binário 'ffmpeg' nesta pasta." >&2; exit 1;; esac
    curl -fL "https://johnvansickle.com/ffmpeg/releases/ffmpeg-release-$A-static.tar.xz" -o "$T/f.tar.xz"; tar -xf "$T/f.tar.xz" -C "$T"
  elif [ "$OS" = Darwin ]; then
    curl -fL "https://evermeet.cx/ffmpeg/getrelease/ffmpeg/zip" -o "$T/f.zip"; unzip -q "$T/f.zip" -d "$T"
  else echo "Sistema $OS: coloque o 'ffmpeg' nesta pasta." >&2; exit 1; fi
  cp "$(find "$T" -type f -name ffmpeg | head -n1)" "$DIR/ffmpeg"; chmod +x "$DIR/ffmpeg"
fi

mkdir -p "$DIR/musicas"
export HOST PORT MVM_SAVE_DIR="$DIR/musicas" ALLOWED_ORIGINS="${ALLOWED_ORIGINS:-*}"
echo "Abra: http://localhost:$PORT   (Ctrl+C para parar)"
[ "$HOST" = 0.0.0.0 ] && echo "Na rede: use o IP deste computador, ex.: http://192.168.x.x:$PORT"
exec node server/server.mjs
