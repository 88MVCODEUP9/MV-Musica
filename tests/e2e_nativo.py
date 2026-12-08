"""Modo nativo: server.mjs serve o site e baixa 'do YouTube' (yt-dlp FALSO) sem configurar nada; confere a cópia em musicas/.  Uso: python3 tests/e2e_nativo.py"""
import os, subprocess, tempfile, wave, math, time, sys, shutil
from playwright.sync_api import sync_playwright
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); tmp = tempfile.mkdtemp(); save = f'{tmp}/musicas'
with wave.open(f'{tmp}/src.wav', 'wb') as w:
    w.setnchannels(1); w.setsampwidth(1); w.setframerate(8000); w.writeframes(bytes(int(128 + 60 * math.sin(2 * math.pi * 440 * i / 8000)) for i in range(8000 * 100)))
fake = f'{tmp}/yt-dlp'
open(fake, 'w').write(f'''#!/bin/sh
case "$1" in --version) echo 2099.01.01; exit 0;; -U) exit 0;; esac
prev=""; out=""; for a in "$@"; do [ "$prev" = "-o" ] && out="$a"; prev="$a"; done
f=$(echo "$out" | sed 's/%(title).100B/Nativa/; s/%(id)s/xyz/; s/%(ext)s/mp3/'); cp {tmp}/src.wav "$f"
''')
os.chmod(fake, 0o755)
env = dict(os.environ, YTDLP_BIN=fake, PORT='8789', HOST='127.0.0.1', MVM_SAVE_DIR=save)
srv = subprocess.Popen(['node', f'{ROOT}/server/server.mjs'], env=env); time.sleep(1.2)
errs = []; ok = lambda m: print('OK ', m)
try:
    import urllib.request, urllib.error
    for bad in ('/server/server.mjs', '/yt-dlp', '/ffmpeg', '/.env', '/musicas/', '/README.md', '/..%2fserver%2fserver.mjs'):
        try: urllib.request.urlopen('http://127.0.0.1:8789' + bad); raise SystemExit('VAZOU: ' + bad)
        except urllib.error.HTTPError as e: assert e.code == 404, (bad, e.code)
    ok('só o site é servido (server/, binários, .env e README dão 404)')
    with sync_playwright() as p:
        br = p.chromium.launch(); pg = br.new_context(viewport={'width': 390, 'height': 844}).new_page()
        pg.on('pageerror', lambda e: errs.append(str(e)))
        pg.goto('http://127.0.0.1:8789/#/download'); pg.wait_for_function('SRV.auto===true'); ok('site detecta o servidor local sozinho (sem configurar)')
        pg.wait_for_selector('text=Download nativo ativo'); ok('tela Baixar mostra modo nativo e a pasta de cópias')
        pg.fill('#url', 'https://youtu.be/dQw4w9WgXcQ'); pg.click('[data-a=dl]'); pg.wait_for_selector('text=Download concluído', timeout=20000)
        assert pg.evaluate("S.songs.some(s=>s.id=='download:Nativa [xyz].mp3')"); ok('baixa dentro do site e salva em Meus MP3')
        assert os.path.exists(f'{save}/Nativa [xyz].mp3'); ok('cópia gravada na pasta musicas/')
        pg.click('text=Atualizar ferramentas'); pg.wait_for_selector('text=já está na versão mais recente'); ok('Atualizar ferramentas funciona no modo nativo local, sem token')
        br.close()
finally:
    srv.terminate(); shutil.rmtree(tmp, ignore_errors=True)
print('ERROS DE JS:', errs or 'nenhum'); sys.exit(1 if errs else 0)
