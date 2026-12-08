"""Teste ponta a ponta: site + server/server.mjs com um yt-dlp FALSO (não acessa o YouTube).  Uso: python3 tests/e2e_youtube.py"""
import http.server, threading, functools, os, subprocess, tempfile, wave, math, time, sys, stat
from playwright.sync_api import sync_playwright
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); tmp = tempfile.mkdtemp()
with wave.open(f'{tmp}/src.wav', 'wb') as w:
    w.setnchannels(1); w.setsampwidth(1); w.setframerate(8000); w.writeframes(bytes(int(128 + 60 * math.sin(2 * math.pi * 440 * i / 8000)) for i in range(8000 * 100)))
fake = f'{tmp}/yt-dlp'
open(fake, 'w').write(f'''#!/bin/sh
case "$1" in --version) echo 2099.01.01; exit 0;; -U) exit 0;; esac
prev=""; out=""; for a in "$@"; do [ "$prev" = "-o" ] && out="$a"; prev="$a"; done
f=$(echo "$out" | sed 's/%(title).100B/Música Teste/; s/%(id)s/abc123/; s/%(ext)s/mp3/'); cp {tmp}/src.wav "$f"
''')
os.chmod(fake, 0o755)
env = dict(os.environ, YTDLP_BIN=fake, PORT='8788', MVM_TOKEN='segredo', ALLOWED_ORIGINS='*')
srv = subprocess.Popen(['node', f'{ROOT}/server/server.mjs'], env=env); time.sleep(1.2)
class Q(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *a): pass
threading.Thread(target=http.server.ThreadingHTTPServer(('127.0.0.1', 8765), functools.partial(Q, directory=ROOT)).serve_forever, daemon=True).start()
errs = []; ok = lambda m: print('OK ', m)
try:
    with sync_playwright() as p:
        br = p.chromium.launch(); pg = br.new_context(viewport={'width': 390, 'height': 844}).new_page()
        pg.on('pageerror', lambda e: errs.append(str(e)))
        pg.goto('http://127.0.0.1:8765/#/download'); pg.fill('#url', 'https://youtu.be/dQw4w9WgXcQ'); pg.click('[data-a=dl]')
        pg.wait_for_selector('#derr:has-text("Servidor de download")'); ok('sem servidor configurado: orienta a configurar')
        pg.evaluate("location.hash='#/configuracoes'"); pg.click('text=Servidor de download'); pg.fill('#su', 'http://127.0.0.1:8788'); pg.fill('#st', 'errado')
        pg.click('dialog >> text=Testar'); pg.wait_for_selector('dialog >> text=Conectado'); ok('Testar conexão (health)')
        pg.click('dialog >> text=Salvar'); assert pg.evaluate("SRV.url=='http://127.0.0.1:8788'"); ok('salva endereço e token')
        pg.evaluate("location.hash='#/download'"); pg.fill('#url', 'https://youtu.be/dQw4w9WgXcQ'); pg.click('[data-a=dl]')
        pg.wait_for_selector('#derr:has-text("Token inválido")'); ok('token errado: mostra a mensagem do servidor')
        pg.evaluate("SRV.token='segredo';localStorage.setItem('mvm.ytToken','segredo')")
        pg.fill('#url', 'https://youtu.be/dQw4w9WgXcQ'); pg.click('[data-a=dl]'); pg.wait_for_selector('text=Download concluído', timeout=20000)
        assert pg.evaluate("S.songs.some(s=>s.id=='download:Música Teste [abc123].mp3')"); ok('YouTube → servidor → MP3 salvo em Meus MP3 com o nome certo')
        pg.click('text=Atualizar ferramentas'); pg.wait_for_selector('text=já está na versão mais recente'); ok('Atualizar ferramentas chama /api/update')
        br.close()
finally:
    srv.terminate()
print('ERROS DE JS:', errs or 'nenhum'); sys.exit(1 if errs else 0)
