[# MV Música — versão Web
](https://88mvcodeup9.github.io/MV-Musica/)

Conversão do app Android **MV Música 3.0.0** (Kotlin/Compose) para um site/PWA estático, pronto para o **GitHub Pages**.
Mesmas telas, textos, cores e fluxos: Início, Buscar, Baixar, Meus MP3, Biblioteca, Playlists, Player e Configurações.

## Rodar localmente
```bash
python3 -m http.server 8000      # dentro desta pasta
# abra http://localhost:8000
```

## Publicar no GitHub Pages
1. Crie um repositório e envie **o conteúdo desta pasta na raiz** (`index.html` na raiz).
2. *Settings → Pages → Build and deployment → Deploy from a branch → `main` / `(root)`*.
3. O site fica em `https://SEU-USUARIO.github.io/SEU-REPOSITORIO/`. Todos os caminhos são relativos e a navegação usa `#/rota`, então funciona em subpasta e ao recarregar a página.
4. No celular, *Instalar app / Adicionar à tela inicial* instala o PWA (funciona offline).

## Equivalências Android → Web
| Android | Web |
|---|---|
| Room (songs, playlists, playlist_song_cross_ref) | IndexedDB (mesmas entidades, favoritas, "ouvidas recentemente", cascata ao excluir) |
| ExoPlayer + fila + aleatório/repetir faixa | `<audio>` com a mesma lógica de fila (`queueFor`, anterior/próxima, repetir faixa) |
| PlaybackService / notificação | Media Session API (controles na tela de bloqueio e notificação) |
| MediaStore (busca de áudio do aparelho) | Seleção de arquivos/pasta + leitura de tags ID3 e capa com `jsmediatags` |
| SleepTimer | Temporizador (15/30/45/60/90 min) |
| Equalizador do sistema | Equalizador de 5 bandas (Web Audio API) |
| Seletor de foto de fundo | `<input type=file>` → salvo no IndexedDB |
| yt-dlp + FFmpeg (Baixar) | `server/` (Node + yt-dlp + FFmpeg) chamado pelo site |
| Compartilhar link do YouTube (ACTION_SEND) | Web Share Target do PWA |
| Pasta Music/MV Musica | IndexedDB + botão **Salvar** em Meus MP3 (baixa o arquivo para o dispositivo) |
| Regra "só listar músicas > 1 min 20 s" | Mantida em Início, Busca e Biblioteca |

## Limitações inevitáveis (não foram escondidas)
- **Baixar do YouTube** precisa do servidor da pasta `server/` (yt-dlp + FFmpeg não rodam no navegador nem no GitHub Pages). Veja a seção abaixo. Links diretos de arquivos de áudio funcionam sem servidor (se ele liberar CORS).
- **Áudio simultâneo**: o navegador/sistema controla o foco de áudio; o interruptor aparece desativado.
- **Varredura automática do aparelho**: navegadores não permitem. Você escolhe arquivos ou uma pasta; eles são copiados para o IndexedDB (ocupam espaço do navegador; limpar os dados do site apaga a biblioteca — use **Salvar** para guardar cópias).
- Reprodução com a tela bloqueada depende do navegador (Media Session ajuda; no iOS Safari é mais restrito).

## Modo nativo: baixar músicas dentro do site (recomendado)
Um comando abre o site **e** já deixa baixar do YouTube nele, sem configurar nada. O servidor (`server/server.mjs`) serve o site e roda o `yt-dlp` + `ffmpeg` desta pasta.

```bash
./iniciar.sh            # abre em http://localhost:8787  (Windows: duplo clique em iniciar.bat)
./iniciar.sh --rede     # também acessível pelo celular/TV na mesma rede Wi-Fi (use o IP do computador)
```
- Precisa de **Node.js 20+** (e `python3` se o `yt-dlp` for o arquivo padrão). Se `yt-dlp`/`ffmpeg` não estiverem na pasta, o `iniciar.sh` baixa; no Windows, coloque `ffmpeg.exe` na pasta ou use `winget install ffmpeg`.
- Em **Baixar**, cole o link do YouTube: o MP3 (com capa e metadados) entra em **Meus MP3** e uma **cópia também fica na pasta `musicas/`**.
- Em **Configurações → Servidor de download** aparece "Nativo". **Atualizar ferramentas** atualiza o yt-dlp (no modo nativo local funciona direto; com `--rede` ou servidor remoto exige `MVM_TOKEN`).
- Só os arquivos do site são servidos; `server/`, binários, `.env` e `musicas/` não ficam acessíveis pelo navegador. Sem `--rede`, só este computador acessa.

## Servidor remoto (site no GitHub Pages + servidor próprio)
Alternativa: manter o site estático e rodar só o servidor em outro lugar.
O site continua estático. Para links do YouTube ele chama `GET /api/audio?url=…` no seu servidor, que roda `yt-dlp` + `ffmpeg`, devolve um **MP3** com título, artista e capa embutidos (o site lê as tags como nos outros arquivos) e apaga os temporários.

**Subir com Docker** (VPS, Raspberry Pi, PC em casa…):
```bash
cd server
cp .env.example .env        # defina ALLOWED_ORIGINS (seu site) e MVM_TOKEN (senha)
docker compose up -d --build
curl http://localhost:8787/api/health
```
Sem Docker: instale Node 20+, `ffmpeg` e o `yt-dlp`, e rode `node server.mjs`.

**Usar no site:** *Configurações → Servidor de download* → endereço (ex.: `https://musica.seudominio.com`) e token → *Testar* → *Salvar*. Para já vir preenchido em todos os aparelhos, edite `config.js`.

> O site é HTTPS (GitHub Pages), então o servidor também precisa de **HTTPS** (navegadores bloqueiam HTTP misto). Opções simples: Caddy/Nginx com Let's Encrypt, ou Cloudflare Tunnel. Com proxy, use `TRUST_PROXY=1`.

**Proteções incluídas:** só links de vídeo do YouTube (sem playlists), CORS restrito a `ALLOWED_ORIGINS`, token opcional, limite por IP/hora, downloads simultâneos, duração e tamanho máximos, timeout e arquivos temporários removidos. O botão *Atualizar ferramentas* atualiza o yt-dlp no servidor (exige `MVM_TOKEN`).

**Limites que vale conhecer:**
- O YouTube muda com frequência: se parar de funcionar, toque em *Atualizar ferramentas* (ou reconstrua a imagem).
- IPs de datacenter/VPS às vezes são bloqueados ("confirme que não é um robô"). Em casa costuma funcionar; num VPS pode ser preciso um `cookies.txt` (`YTDLP_COOKIES`). Use uma conta secundária, pois cookies de conta podem ser sinalizados pelo YouTube.
- Baixar vídeos pode ir contra os Termos de Serviço do YouTube e direitos autorais. Use apenas para conteúdo que você tem autorização para salvar.
- A conversão acontece inteira no servidor antes de o arquivo chegar ao site; por isso o progresso mostra "extraindo e convertendo" e só depois a porcentagem.

## Testes
`python3 tests/smoke.py` (precisa de `pip install playwright` + `playwright install chromium`): 21 verificações em Chromium — importar, tocar, pausar, próxima/anterior, repetir/aleatório, favoritar, busca, playlists (criar/adicionar/renomear), temporizador, equalizador, download direto, Meus MP3, persistência após recarregar, excluir, Share Target e service worker. Sem erros de console.

`python3 tests/e2e_nativo.py` testa o modo nativo (site + servidor na mesma origem, cópia em `musicas/`, arquivos sensíveis não servidos). `python3 tests/e2e_youtube.py` testa o site + `server/server.mjs` com um yt-dlp **falso** (configurar servidor, token, baixar, salvar em Meus MP3, atualizar). `cd server && node test.mjs` testa só o servidor (validação, CORS, token, limites, mensagens de erro). Nenhum dos dois acessa o YouTube de verdade.

## Backup
`_original-android/` guarda o código-fonte Kotlin original, intacto. O APK (253 MB) não foi copiado por passar do limite de 100 MB por arquivo do GitHub; ele continua no seu `CODIGOFONTE_V3.zip`.
