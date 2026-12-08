// Teste do servidor com um "yt-dlp" falso (não acessa o YouTube). Uso: node test.mjs
import { writeFileSync, chmodSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
const d = mkdtempSync(path.join(tmpdir(), 'fake-'));
const fake = path.join(d, 'yt-dlp');
writeFileSync(fake, `#!/bin/sh
case "$1" in --version) echo 2099.01.01; exit 0;; -U) exit 0;; esac
for a in "$@"; do last="$a"; done
prev=""; out=""
for a in "$@"; do [ "$prev" = "-o" ] && out="$a"; prev="$a"; done
case "$last" in *PRIVATE*) echo "ERROR: Private video" >&2; exit 1;; *BOT*) echo "Sign in to confirm you're not a bot" >&2; exit 1;; esac
f=$(echo "$out" | sed 's/%(title).100B/Titulo/; s/%(id)s/abc/; s/%(ext)s/mp3/')
printf 'ID3FAKEAUDIO' > "$f"
`);
chmodSync(fake, 0o755);
process.env.YTDLP_BIN = fake; process.env.PORT = '0'; process.env.MVM_TOKEN = 'segredo';
process.env.ALLOWED_ORIGINS = 'https://ok.example'; process.env.RATE_PER_HOUR = '5';
const { server, youtubeUrl } = await import('./server.mjs');
await new Promise(r => server.listen(0, r));
const B = 'http://127.0.0.1:' + server.address().port, H = { Authorization: 'Bearer segredo', Origin: 'https://ok.example' };
const A = u => B + '/api/audio?url=' + encodeURIComponent(u);
let n = 0; const ok = m => console.log('OK ', ++n, m);

assert.equal(youtubeUrl('veja https://youtu.be/abc123.'), 'https://youtu.be/abc123'); 
assert.equal(youtubeUrl('https://youtube.com/playlist?list=1'), null);
assert.equal(youtubeUrl('https://evil.com/?u=https://youtu.be/x'), null); ok('validação de links igual à do site');

let r = await fetch(B + '/api/health'); let j = await r.json(); assert.equal(j.ok, true); assert.equal(j.ytdlp, '2099.01.01'); ok('health');
r = await fetch(A('https://youtu.be/abc123')); assert.equal(r.status, 401); ok('sem token → 401');
r = await fetch(A('https://youtu.be/abc123'), { headers: { Authorization: 'Bearer segredo', Origin: 'https://evil.example' } }); assert.equal(r.status, 403); ok('origem não permitida → 403');
r = await fetch(A('https://example.com/a.mp3'), { headers: H }); assert.equal(r.status, 400); ok('link que não é do YouTube → 400');
r = await fetch(A('https://youtu.be/PRIVATE1'), { headers: H }); assert.equal(r.status, 422); assert.match((await r.json()).error, /privado/); ok('vídeo privado → mensagem amigável');
r = await fetch(A('https://youtu.be/BOT1'), { headers: H }); assert.equal(r.status, 502); assert.match((await r.json()).error, /robô/); ok('bloqueio anti-bot → mensagem amigável');
r = await fetch(A('https://youtu.be/abc123'), { headers: H });
assert.equal(r.status, 200); assert.equal(r.headers.get('content-type'), 'audio/mpeg');
assert.equal(r.headers.get('access-control-allow-origin'), 'https://ok.example');
assert.match(r.headers.get('access-control-expose-headers'), /Content-Disposition/);
assert.match(r.headers.get('content-disposition'), /Titulo%20\[abc\]\.mp3|Titulo \[abc\]\.mp3/i);
assert.equal((await r.text()), 'ID3FAKEAUDIO'); ok('download devolve o MP3 com Content-Length/Disposition e CORS');
r = await fetch(B + '/api/audio', { method: 'OPTIONS', headers: { Origin: 'https://ok.example', 'Access-Control-Request-Headers': 'authorization' } });
assert.equal(r.status, 204); assert.match(r.headers.get('access-control-allow-headers'), /Authorization/); ok('preflight CORS');
r = await fetch(B + '/api/update', { method: 'POST' }); assert.equal(r.status, 401);
r = await fetch(B + '/api/update', { method: 'POST', headers: H }); j = await r.json(); assert.equal(r.status, 200); assert.equal(j.version, '2099.01.01'); ok('update exige token');
let last; for (let i = 0; i < 4; i++) last = await fetch(A('https://youtu.be/abc123'), { headers: H }); await last.arrayBuffer();
assert.equal(last.status, 429); ok('limite por hora → 429');
server.close(); console.log('\nTudo certo (' + n + ' verificações).'); process.exit(0);
