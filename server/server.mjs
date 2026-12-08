// MV Música — servidor de extração de áudio (yt-dlp + FFmpeg). Sem dependências npm.
import http from 'node:http';
import { spawn } from 'node:child_process';
import { mkdtemp, readdir, stat, rm, mkdir, copyFile } from 'node:fs/promises';
import { createReadStream, existsSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { tmpdir } from 'node:os';
import path from 'node:path';

const env = process.env;
const HERE = path.dirname(fileURLToPath(import.meta.url)), ROOT = path.resolve(HERE, '..');
const exe = n => [n, n + '.exe'].map(f => path.join(ROOT, f)).find(existsSync);
function cookiesFromEnv(content) {
  try { const f = path.join(tmpdir(), 'mvm-cookies.txt'); writeFileSync(f, content.replace(/\\n/g, '\n'), { mode: 0o600 }); return f; }
  catch (e) { console.error('[cookies]', e.message); return ''; }
}
export const CFG = {
  port: +env.PORT || 8787,
  host: env.HOST || '0.0.0.0',
  ytdlp: env.YTDLP_BIN || exe('yt-dlp') || 'yt-dlp',   // usa o yt-dlp da pasta do projeto, se existir
  ffmpeg: env.FFMPEG_BIN || exe('ffmpeg') || '',        // idem para o ffmpeg (senão usa o do PATH)
  saveDir: env.MVM_SAVE_DIR || '',                      // se definido, guarda também uma cópia dos MP3 nesta pasta
  staticDir: env.STATIC_DIR ?? (existsSync(path.join(ROOT, 'index.html')) ? ROOT : ''), // serve o site junto (modo local)
  origins: (env.ALLOWED_ORIGINS || '*').split(',').map(s => s.trim()).filter(Boolean), // ex.: https://usuario.github.io
  token: env.MVM_TOKEN || '',                       // opcional; obrigatório para /api/update
  maxConcurrent: +env.MAX_CONCURRENT || 2,
  maxDuration: +env.MAX_DURATION_SECONDS || 1800,   // 30 min
  maxFileMB: +env.MAX_FILE_MB || 120,
  ratePerHour: +env.RATE_PER_HOUR || 30,            // por IP
  timeoutMs: (+env.TIMEOUT_SECONDS || 300) * 1000,
  cookies: env.YTDLP_COOKIES || (env.YTDLP_COOKIES_CONTENT ? cookiesFromEnv(env.YTDLP_COOKIES_CONTENT) : ''), // caminho de cookies.txt, ou o conteúdo dele em YTDLP_COOKIES_CONTENT
  jsRuntime: env.YTDLP_JS_RUNTIME ?? 'node',        // YouTube exige um runtime JS no yt-dlp recente
  trustProxy: env.TRUST_PROXY === '1',
};

/* Mesma regra do YoutubeShare.kt / do site: só links de vídeo do YouTube. */
export function youtubeUrl(text) {
  const found = (String(text).match(/https?:\/\/[^\s<>"]+/gi) || []).map(v => v.replace(/[.,;)\]}]+$/, ''));
  for (const v of found) {
    try {
      const u = new URL(v), h = u.hostname.toLowerCase(), p = u.pathname;
      const ok = (h === 'youtu.be' && p.length > 1) ||
        ((h === 'youtube.com' || h.endsWith('.youtube.com')) &&
          ((p === '/watch' && (u.searchParams.get('v') || '').length > 0) ||
            ['/shorts/', '/live/', '/embed/'].some(x => p.startsWith(x) && p.length > x.length)));
      if (ok) return u.href;
    } catch { /* ignora */ }
  }
  return null;
}

const json = (res, code, obj, extra = {}) => {
  res.writeHead(code, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store', ...extra });
  res.end(JSON.stringify(obj));
};

function cors(req, res) {
  const o = req.headers.origin;
  if (!o) return true;
  const allowed = CFG.origins.includes('*') || CFG.origins.includes(o);
  if (allowed) {
    res.setHeader('Access-Control-Allow-Origin', CFG.origins.includes('*') ? '*' : o);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
    res.setHeader('Access-Control-Expose-Headers', 'Content-Length, Content-Disposition');
    res.setHeader('Access-Control-Max-Age', '600');
  }
  return allowed;
}

const authOk = req => !CFG.token || (req.headers.authorization || '') === 'Bearer ' + CFG.token;

/* Limite por IP (janela deslizante de 1 h, em memória). */
const hits = new Map();
function limited(ip) {
  const now = Date.now(), arr = (hits.get(ip) || []).filter(t => now - t < 3.6e6);
  if (arr.length >= CFG.ratePerHour) { hits.set(ip, arr); return true; }
  arr.push(now); hits.set(ip, arr); return false;
}
setInterval(() => { const now = Date.now(); for (const [k, v] of hits) if (!v.some(t => now - t < 3.6e6)) hits.delete(k); }, 6e5).unref();

let running = 0;

function run(cmd, args, { timeout = CFG.timeoutMs } = {}) {
  return new Promise(resolve => {
    const p = spawn(cmd, args, { stdio: ['ignore', 'pipe', 'pipe'] });
    let out = '', err = '', done = false;
    const kill = setTimeout(() => { if (!done) { err += '\nTIMEOUT'; p.kill('SIGKILL'); } }, timeout);
    p.stdout.on('data', d => { out += d; if (out.length > 5e6) out = out.slice(-5e6); });
    p.stderr.on('data', d => { err += d; if (err.length > 5e5) err = err.slice(-5e5); });
    p.on('error', e => { done = true; clearTimeout(kill); resolve({ code: -1, out, err: String(e) }); });
    p.on('close', code => { done = true; clearTimeout(kill); resolve({ code, out, err }); });
  });
}

/* Traduz a saída do yt-dlp em mensagens que o usuário entende. */
export function friendly(err) {
  const e = String(err);
  if (/TIMEOUT/.test(e)) return [504, 'A conversão demorou demais e foi cancelada. Tente um vídeo mais curto.'];
  if (/ENOENT/.test(e)) return [500, 'yt-dlp não está instalado no servidor.'];
  if (/Sign in to confirm|not a bot|cookies/i.test(e)) return [502, 'O YouTube bloqueou este servidor (pediu confirmação de que não é um robô). Veja "Cookies" no README do servidor.'];
  if (/Private video|members-only|Join this channel/i.test(e)) return [422, 'Este vídeo é privado ou exclusivo para membros.'];
  if (/age|confirm your age/i.test(e) && /restricted|inappropriate/i.test(e)) return [422, 'Este vídeo tem restrição de idade.'];
  if (/not available in your country|blocked it in your country|geo/i.test(e)) return [422, 'Este vídeo não está disponível na região do servidor.'];
  if (/Video unavailable|has been removed|does not exist|account associated/i.test(e)) return [404, 'Vídeo indisponível ou removido.'];
  if (/live event|is live|premiere/i.test(e) && !/does not pass filter/i.test(e)) return [422, 'Transmissões ao vivo e estreias ainda não começadas não podem ser baixadas.'];
  if (/does not pass filter|File is larger than/i.test(e)) return [413, `Vídeo muito longo ou grande (limite: ${Math.round(CFG.maxDuration / 60)} min / ${CFG.maxFileMB} MB).`];
  if (/HTTP Error 429|Too Many Requests/i.test(e)) return [503, 'O YouTube limitou as requisições deste servidor. Tente de novo mais tarde.'];
  if (/ffmpeg|ffprobe/i.test(e) && /not found|not installed/i.test(e)) return [500, 'FFmpeg não está instalado no servidor.'];
  return [502, 'Não foi possível extrair o áudio deste vídeo.'];
}

function baseArgs() {
  const a = ['--no-playlist', '--no-warnings', '--no-update', '--ignore-config', '--no-cache-dir'];
  if (CFG.jsRuntime) a.push('--js-runtimes', CFG.jsRuntime);
  if (CFG.ffmpeg) a.push('--ffmpeg-location', CFG.ffmpeg);
  if (CFG.cookies) a.push('--cookies', CFG.cookies);
  return a;
}

async function handleAudio(req, res, url, ip) {
  const link = youtubeUrl(url.searchParams.get('url') || '');
  if (!link) return json(res, 400, { error: 'Link inválido. Envie o link de um vídeo do YouTube.' });
  if (limited(ip)) return json(res, 429, { error: 'Limite de downloads por hora atingido. Tente mais tarde.' });
  if (running >= CFG.maxConcurrent) return json(res, 503, { error: 'Servidor ocupado com outros downloads. Tente em instantes.' }, { 'Retry-After': '15' });

  running++;
  let dir;
  let aborted = false;
  res.on('close', () => { if (!res.writableEnded) aborted = true; });
  try {
    dir = await mkdtemp(path.join(tmpdir(), 'mvm-'));
    const args = [...baseArgs(),
      '-f', 'bestaudio/best', '-x', '--audio-format', 'mp3', '--audio-quality', '0',
      '--embed-metadata', '--embed-thumbnail', '--convert-thumbnails', 'jpg',
      '--parse-metadata', '%(uploader,channel)s:%(meta_artist)s',
      '--match-filter', `!is_live & duration<=?${CFG.maxDuration}`,
      '--max-filesize', CFG.maxFileMB + 'M',
      '--windows-filenames', '--trim-filenames', '120',
      '-o', path.join(dir, '%(title).100B [%(id)s].%(ext)s'),
      '--', link];
    const r = await run(CFG.ytdlp, args);
    if (aborted) return;
    const files = (await readdir(dir)).filter(f => f.toLowerCase().endsWith('.mp3'));
    if (r.code !== 0 && !files.length || !files.length) {
      console.error('[yt-dlp]', r.code, r.err.split('\n').slice(-6).join(' | '));
      const [code, msg] = friendly(r.err || 'sem saída');
      return json(res, code, { error: msg });
    }
    const file = path.join(dir, files[0]), size = (await stat(file)).size;
    const name = files[0];
    if (CFG.saveDir) { try { await mkdir(CFG.saveDir, { recursive: true }); await copyFile(file, path.join(CFG.saveDir, name)); } catch (e) { console.error('[saveDir]', e.message); } }
    res.writeHead(200, {
      'Content-Type': 'audio/mpeg', 'Content-Length': size, 'Cache-Control': 'no-store',
      'Content-Disposition': `attachment; filename="${name.replace(/[^\x20-\x7e]/g, '_').replace(/["\\]/g, '_')}"; filename*=UTF-8''${encodeURIComponent(name)}`,
    });
    await new Promise(ok => { const s = createReadStream(file); s.on('error', ok); res.on('close', ok); s.pipe(res); s.on('end', ok); });
  } catch (e) {
    console.error('[audio]', e);
    if (!res.headersSent) json(res, 500, { error: 'Erro interno do servidor.' });
  } finally {
    running--;
    if (dir) rm(dir, { recursive: true, force: true }).catch(() => {});
  }
}

async function handleUpdate(req, res) {
  const localOnly = !CFG.token && CFG.host === '127.0.0.1'; // modo nativo: só este computador acessa, então não precisa de token
  if (!CFG.token && !localOnly) return json(res, 403, { error: 'Atualização desativada: defina MVM_TOKEN no servidor.' });
  if (!localOnly && !authOk(req)) return json(res, 401, { error: 'Token inválido.' });
  const before = await run(CFG.ytdlp, ['--version'], { timeout: 20000 });
  const up = await run(CFG.ytdlp, ['-U'], { timeout: 120000 });
  const after = await run(CFG.ytdlp, ['--version'], { timeout: 20000 });
  const v0 = before.out.trim(), v1 = after.out.trim();
  if (up.code !== 0 && v0 === v1) return json(res, 502, { error: 'Não foi possível atualizar o yt-dlp (' + (up.err.trim().split('\n').pop() || 'sem detalhes') + ').', version: v1 });
  json(res, 200, { version: v1, previous: v0, updated: v0 !== v1 });
}

/* Site estático (modo local): só estes arquivos são servidos; nunca server/, binários, .env ou músicas. */
const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.png': 'image/png', '.webmanifest': 'application/manifest+json', '.json': 'application/json' };
const STATIC_OK = /^\/(index\.html|sw\.js|config\.js|manifest\.webmanifest|(icons|vendor)\/[A-Za-z0-9._-]+)$/;
function serveStatic(req, res, pathname) {
  if (!CFG.staticDir || (req.method !== 'GET' && req.method !== 'HEAD')) return false;
  const p = pathname === '/' ? '/index.html' : pathname;
  if (!STATIC_OK.test(p) || p.includes('..')) return false;
  const file = path.join(CFG.staticDir, p);
  if (!existsSync(file)) return false;
  res.writeHead(200, { 'Content-Type': MIME[path.extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-cache' });
  if (req.method === 'HEAD') res.end(); else createReadStream(file).pipe(res);
  return true;
}

export const server = http.createServer(async (req, res) => {
  const allowed = cors(req, res);
  if (req.method === 'OPTIONS') { res.writeHead(allowed ? 204 : 403); return res.end(); }
  if (req.headers.origin && !allowed) return json(res, 403, { error: 'Origem não permitida.' });
  const ip = (CFG.trustProxy && String(req.headers['x-forwarded-for'] || '').split(',')[0].trim()) || req.socket.remoteAddress || '?';
  let url;
  try { url = new URL(req.url, 'http://x'); } catch { return json(res, 400, { error: 'Requisição inválida.' }); }
  try {
    if (serveStatic(req, res, url.pathname)) return;
    if (url.pathname === '/' || url.pathname === '/api/health') {
      const v = await run(CFG.ytdlp, ['--version'], { timeout: 15000 });
      return json(res, 200, { ok: true, ytdlp: v.code === 0 ? v.out.trim() : null, tokenRequired: !!CFG.token, ffmpeg: !!CFG.ffmpeg, savesTo: CFG.saveDir ? path.basename(CFG.saveDir) : null, maxDurationSeconds: CFG.maxDuration });
    }
    if (url.pathname === '/api/audio' && req.method === 'GET') {
      if (!authOk(req)) return json(res, 401, { error: 'Token inválido ou ausente.' });
      return await handleAudio(req, res, url, ip);
    }
    if (url.pathname === '/api/update' && req.method === 'POST') return await handleUpdate(req, res);
    json(res, 404, { error: 'Não encontrado.' });
  } catch (e) {
    console.error(e);
    if (!res.headersSent) json(res, 500, { error: 'Erro interno do servidor.' });
  }
});

if (import.meta.url === `file://${process.argv[1]}`) {
  server.listen(CFG.port, CFG.host, () => {
    console.log(`MV Música em http://${CFG.host === '0.0.0.0' ? 'localhost' : CFG.host}:${CFG.port}  (${CFG.staticDir ? 'site + ' : ''}servidor de download)`);
    console.log(`  yt-dlp: ${CFG.ytdlp}\n  ffmpeg: ${CFG.ffmpeg || '(do PATH)'}${CFG.saveDir ? '\n  cópias em: ' + CFG.saveDir : ''}`);
  });
}
