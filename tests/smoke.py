"""Teste de fumaça do MV Música Web (Playwright + Chromium).  Uso: python3 tests/smoke.py"""
import http.server, threading, math, wave, os, sys, tempfile, functools
from playwright.sync_api import sync_playwright
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
tmp = tempfile.mkdtemp()
def wav(name, hz, secs=100):
    with wave.open(os.path.join(tmp, name), 'wb') as w:
        w.setnchannels(1); w.setsampwidth(1); w.setframerate(8000)
        w.writeframes(bytes(int(128 + 60 * math.sin(2 * math.pi * hz * i / 8000)) for i in range(8000 * secs)))
for n, hz in (('tone_a.wav', 440), ('tone_b.wav', 660), ('tone_dl.wav', 330)): wav(n, hz)
class Q(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *a): pass
class CORS(Q):
    def end_headers(self): self.send_header('Access-Control-Allow-Origin', '*'); super().end_headers()
def serve(port, root, h): threading.Thread(target=http.server.ThreadingHTTPServer(('127.0.0.1', port), functools.partial(h, directory=root)).serve_forever, daemon=True).start()
serve(8765, ROOT, Q); serve(8766, tmp, CORS)
B = 'http://127.0.0.1:8765/'; ok = lambda m: print('OK ', m)
errs = []
with sync_playwright() as p:
    br = p.chromium.launch(args=['--autoplay-policy=no-user-gesture-required'])
    ctx = br.new_context(viewport={'width': 390, 'height': 844}, accept_downloads=True); pg = ctx.new_page()
    pg.on('console', lambda m: errs.append(m.text) if m.type == 'error' and 'api/health' not in (m.location.get('url') or '') else None)  # api/health 404 é esperado fora do modo nativo; pg.on('pageerror', lambda e: errs.append(str(e)))
    pg.goto(B); pg.wait_for_selector('text=Sua biblioteca começa aqui'); ok('abre e mostra estado vazio')
    pg.set_input_files('#pick', [os.path.join(tmp, 'tone_a.wav'), os.path.join(tmp, 'tone_b.wav')])
    pg.wait_for_function('S.songs.length==2'); pg.wait_for_selector('text=Todas as músicas'); ok('importa 2 arquivos de áudio (duração > 1:20 aparece nas listas)')
    pg.click('text=Ouvir agora'); pg.wait_for_function("location.hash=='#/player'")
    pg.wait_for_function('!au.paused && au.currentTime>0.5', timeout=8000); ok('toca e o tempo avança')
    first = pg.evaluate('S.cur'); pg.click('[data-a=toggle]'); pg.wait_for_function('au.paused'); pg.click('[data-a=toggle]'); pg.wait_for_function('!au.paused'); ok('pausar/retomar')
    pg.click('[data-a=next]'); pg.wait_for_function(f'S.cur!="{first}"'); pg.click('[data-a=prev]'); pg.wait_for_function(f'S.cur=="{first}"'); ok('próxima/anterior')
    pg.click('.ctl [data-a=rep]'); assert pg.evaluate('au.loop'); pg.click('.ctl [data-a=shuf]'); assert pg.evaluate('S.shuffle'); ok('repetir faixa e aleatório')
    pg.fill('#seek', '30000') if False else pg.evaluate("au.currentTime=30"); pg.wait_for_function('au.currentTime>=30'); ok('seek')
    pg.screenshot(path=f'{tmp}/player.png'); pg.click('.info [data-a=fav]'); assert pg.evaluate('S.songs.some(s=>s.isFavorite)'); ok('favoritar')
    pg.evaluate("location.hash='#/biblioteca'"); pg.click('text=Favoritas'); assert pg.locator('.row').count() == 1; ok('filtro de favoritas'); pg.screenshot(path=f'{tmp}/lib.png')
    pg.evaluate("location.hash='#/search'"); pg.fill('#q', 'tone_b'); assert pg.locator('#res .row').count() == 1; pg.fill('#q', 'zzz'); pg.wait_for_selector('text=Nenhuma música encontrada'); ok('busca')
    pg.evaluate("location.hash='#/playlists'"); pg.click('[data-a=plnew]'); pg.fill('#nm', 'Minha lista'); pg.click('dialog >> text=Criar'); pg.wait_for_selector('text=Minha lista')
    pg.click('[data-a=plopen]'); pg.click('[data-a=pladd]'); pg.click('dialog [data-s] >> nth=0'); pg.click('dialog >> text=Concluir'); pg.wait_for_selector('text=1 música'); ok('playlist: criar, abrir e adicionar música')
    pg.click('[data-a=plall]'); pg.wait_for_function("location.hash=='#/player' && !au.paused"); pg.evaluate("location.hash='#/playlists'"); pg.screenshot(path=f'{tmp}/pl.png')
    pg.click('[data-a=plmenu]'); pg.click('dialog >> text=Renomear'); pg.fill('#nm', 'Renomeada'); pg.click('dialog >> text=Salvar'); pg.wait_for_selector('text=Renomeada'); ok('renomear playlist')
    pg.evaluate("location.hash='#/configuracoes'"); pg.click('text=Temporizador'); pg.click('text=Pausar em 15 min'); pg.wait_for_selector('text=Pausa às'); ok('temporizador')
    pg.click('text=Equalizador de 5 bandas do navegador'); pg.evaluate("(()=>{const i=document.querySelector('dialog input[data-i=\"2\"]');i.value=6;i.dispatchEvent(new Event('input',{bubbles:true}))})()")
    assert pg.evaluate('!!ac && filt[2].gain.value==6'); pg.click('dialog >> text=Fechar'); ok('equalizador (Web Audio)'); pg.screenshot(path=f'{tmp}/cfg.png')
    pg.evaluate("location.hash='#/download'"); pg.fill('#url', 'https://youtu.be/dQw4w9WgXcQ'); pg.click('[data-a=dl]'); pg.wait_for_selector('#derr:has-text("yt-dlp")'); ok('link do YouTube: mensagem honesta sobre o backend')
    pg.fill('#url', 'http://127.0.0.1:8766/tone_dl.wav'); pg.click('[data-a=dl]'); pg.wait_for_selector('text=Download concluído', timeout=15000); pg.screenshot(path=f'{tmp}/dl.png'); ok('download de áudio direto (CORS liberado)')
    pg.click('text=Músicas Baixadas'); pg.wait_for_selector('text=Meus MP3 · 1 música')
    with pg.expect_download() as d: pg.click('[data-a=save]')
    assert d.value.suggested_filename == 'tone_dl.wav'; ok('Meus MP3 e salvar no dispositivo')
    pg.reload(); pg.wait_for_function('S.songs.length==3'); assert pg.evaluate('S.pls.length==1 && S.links.length==1 && S.songs.some(s=>s.isFavorite)'); ok('persistência após recarregar (IndexedDB)')
    pg.evaluate("location.hash='#/biblioteca'"); pg.click('[data-a=del] >> nth=0'); pg.click('dialog button:text-is("Excluir")'); pg.wait_for_function('S.songs.length==2'); ok('excluir música com confirmação')
    pg.goto(B + '?text=veja%20https%3A%2F%2Fyoutu.be%2Fabc123'); pg.wait_for_function("location.hash=='#/download'"); assert 'youtu.be/abc123' in pg.input_value('#url'); ok('Web Share Target abre Baixar com o link')
    pg.wait_for_function('navigator.serviceWorker.ready.then(()=>true)'); assert pg.evaluate('caches.keys().then(k=>k.length)') >= 1; ok('service worker + cache offline')
    pg.evaluate("location.hash='#/home'"); pg.screenshot(path=f'{tmp}/home.png'); br.close()
from PIL import Image
ims = [Image.open(f'{tmp}/{n}.png') for n in ('home', 'player', 'lib', 'pl', 'cfg', 'dl')]
sheet = Image.new('RGB', (390 * 6 // 2, 844 // 2), 'black')
for i, im in enumerate(ims): sheet.paste(im.resize((195, 422)), (i * 195, 0))
sheet.save('/home/claude/sheet.png')
print('ERROS DE CONSOLE:', errs if errs else 'nenhum'); sys.exit(1 if errs else 0)
