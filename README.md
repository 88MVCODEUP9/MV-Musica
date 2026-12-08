<div align="center">

# 🎵 MV Música

### Seu player de música pessoal direto no navegador

**[▶ Abrir o app →](https://88mvcodeup9.github.io/MV-Musica/)**

[![GitHub Pages](https://img.shields.io/badge/GitHub%20Pages-online-2F6BFF?style=flat-square&logo=github)](https://88mvcodeup9.github.io/MV-Musica/)
[![PWA](https://img.shields.io/badge/PWA-instalável-04B45F?style=flat-square)](https://88mvcodeup9.github.io/MV-Musica/)
</div>

[![Versão](https://img.shields.io/badge/versão-3.0.0-9FAACE?style=flat-square)](https://github.com/88mvcodeup9/MV-Musica)
---

## O que é

MV Música é um player de música completo que roda no navegador, sem instalar nada. Você importa seus MP3, cria playlists, usa o equalizador, programa um temporizador para dormir e baixa músicas do YouTube quando o servidor está configurado. No celular funciona como app — basta tocar em **Adicionar à tela inicial**.

Baseado no app Android **MV Música 3.0.0** (Kotlin/Compose), convertido para um site estático / PWA hospedado no GitHub Pages. Mesmas telas, cores e fluxos do original.

---

## Screenshots

<table>
<tr>
<td align="center" width="25%">

**Baixar músicas**

<img src="CAPA/screenshot-01.png" width="180" alt="Tela de download — cola o link do YouTube e baixa o MP3 diretamente para o aparelho com capa e metadados embutidos.">

Tela de **Baixar**: cole o link do YouTube e toque em *Baixar para o aparelho*. O MP3 chega com capa e metadados embutidos. No modo nativo (rodando pelo `iniciar.sh`) uma cópia também é salva na pasta `musicas/`.

</td>
<td align="center" width="25%">

**Biblioteca**

<img src="CAPA/screenshot-02.png" width="180" alt="Tela de Biblioteca mostrando a coleção pessoal com filtro Todas / Favoritas, capa do álbum e duração de cada faixa.">

Sua **coleção pessoal**: todas as músicas importadas ou baixadas aparecem aqui, com capa, artista e duração. Filtre por **Todas** ou **Favoritas** com um toque.

</td>
<td align="center" width="25%">

**Player**

<img src="CAPA/screenshot-03.png" width="180" alt="Player em tela cheia com capa grande do álbum, barra de progresso, controles de repetir, anterior, pausar, próxima e aleatório.">

**Player em tela cheia** com capa grande, barra de progresso, controles de repetir faixa, anterior, pausar/tocar, próxima e aleatório. Funciona com a tela bloqueada via Media Session API.

</td>
<td align="center" width="25%">

**Arquivo salvo**

<img src="CAPA/screenshot-04.png" width="300" alt="Pasta musicas/ no explorador de arquivos mostrando o MP3 baixado com capa em miniatura — 7 Minutoz GUERREIRO Tai Lung (Kung Fu Panda).mp3">

O MP3 baixado aparece na pasta **`musicas/`** do projeto com capa em miniatura — pronto para usar em qualquer player ou transferir para outro dispositivo.

</td>
</tr>
</table>

---

## Funcionalidades

| Recurso | Detalhe |
|---|---|
| 🎵 Player completo | Fila, aleatório, repetir faixa, anterior/próxima |
| 📚 Biblioteca | IndexedDB — músicas ficam salvas mesmo fechando o navegador |
| 📋 Playlists | Criar, renomear, adicionar e remover faixas |
| ❤️ Favoritos | Marcar músicas e filtrar pela coleção de favoritas |
| 🎚️ Equalizador | 5 bandas via Web Audio API |
| ⏱️ Temporizador | Para de tocar em 15 / 30 / 45 / 60 / 90 min |
| ⬇️ Baixar do YouTube | Requer servidor próprio ou modo nativo (ver abaixo) |
| 🔗 Links diretos | Arquivos de áudio por URL funcionam sem servidor (se tiver CORS) |
| 📂 Importar arquivos | Selecione arquivos ou uma pasta inteira |
| 🔒 Tela bloqueada | Controles via Media Session API (notificação do sistema) |
| 📱 PWA instalável | "Adicionar à tela inicial" transforma em app |

---

## Usar agora

Acesse **[https://88mvcodeup9.github.io/MV-Musica/](https://88mvcodeup9.github.io/MV-Musica/)** em qualquer navegador. Nenhuma instalação necessária.

**Para instalar como app no celular:** abra o link no Chrome ou Safari → menu → *Adicionar à tela inicial*.

---

## Rodar localmente (modo nativo — recomendado para baixar do YouTube)

Um único comando abre o site **e** já habilita o download do YouTube, sem configurar nada:

```bash
./iniciar.sh
# Windows: duplo clique em iniciar.bat
```

Abre em **http://localhost:8787**. O servidor (`server/server.mjs`) serve o site e executa o `yt-dlp` + `ffmpeg` desta mesma pasta. Se os binários não estiverem na pasta, o script os baixa automaticamente.

```bash
./iniciar.sh --rede   # acessível também pelo celular/TV na mesma rede Wi-Fi
```

Cada MP3 baixado fica em **Meus MP3** no navegador e uma cópia vai para a pasta `musicas/`.

> Precisa de **Node.js 20+**. No Windows, instale o `ffmpeg` via `winget install ffmpeg` se não for baixado automaticamente.

---

## Publicar no GitHub Pages (seu próprio fork)

1. Faça um fork deste repositório.
2. Vá em **Settings → Pages → Build and deployment → GitHub Actions**.
3. O workflow `.github/workflows/static.yml` já está configurado — qualquer `push` na branch `main` publica automaticamente.
4. O site fica disponível em `https://SEU-USUARIO.github.io/MV-Musica/`.

---

## Servidor de download (site no GitHub Pages + YouTube)

O GitHub Pages serve apenas arquivos estáticos — para baixar do YouTube você precisa de um servidor rodando `yt-dlp` + `ffmpeg`. Duas opções:

**Opção A — modo nativo (mais simples):** rode `./iniciar.sh` no seu computador. O site e o servidor sobem juntos em `http://localhost:8787`.

**Opção B — servidor remoto (VPS, Raspberry Pi, PC em casa):**

```bash
cd server
cp .env.example .env        # defina ALLOWED_ORIGINS e MVM_TOKEN
docker compose up -d --build
curl http://localhost:8787/api/health
```

Depois, no site: **Configurações → Servidor de download** → informe o endereço e o token → *Testar* → *Salvar*.

> O GitHub Pages usa HTTPS, então o servidor também precisa de HTTPS (Caddy, Nginx + Let's Encrypt ou Cloudflare Tunnel).

Para deixar o servidor já preenchido para todos os aparelhos, edite `config.js`:

```js
window.MVM_SERVER = 'https://seu-servidor.com';
```

---

## Equivalências Android → Web

| Android | Web |
|---|---|
| Room (songs, playlists) | IndexedDB (mesmas entidades, cascata ao excluir) |
| ExoPlayer + fila | `<audio>` com mesma lógica de fila, anterior/próxima, repetir faixa |
| PlaybackService / notificação | Media Session API |
| MediaStore (varredura do aparelho) | Seleção de arquivos/pasta + leitura de tags ID3 com `jsmediatags` |
| SleepTimer | Temporizador (15/30/45/60/90 min) |
| Equalizador do sistema | Equalizador de 5 bandas (Web Audio API) |
| Seletor de foto de fundo | `<input type=file>` → salvo no IndexedDB |
| yt-dlp + FFmpeg | `server/` (Node + yt-dlp + FFmpeg) |
| Compartilhar link do YouTube | Web Share Target do PWA |
| Pasta Music/MV Musica | IndexedDB + botão **Salvar** em Meus MP3 |
| Regra > 1 min 20 s | Mantida em Início, Busca e Biblioteca |

---

## Limitações

- **Download do YouTube** não funciona no GitHub Pages puro — precisa do servidor.
- **Varredura automática do dispositivo** — navegadores não permitem; você escolhe os arquivos manualmente.
- **Áudio com a tela bloqueada** depende do navegador (iOS Safari tem restrições adicionais).
- Limpar os dados do site no navegador apaga a biblioteca — use **Salvar** em Meus MP3 para guardar cópias locais.

---

## Testes

```bash
# 21 verificações em Chromium (importar, tocar, playlists, download, service worker…)
pip install playwright && playwright install chromium
python3 tests/smoke.py

# Modo nativo (site + servidor na mesma origem)
python3 tests/e2e_nativo.py

# Site + servidor com yt-dlp falso (sem acessar o YouTube de verdade)
python3 tests/e2e_youtube.py

# Só o servidor (validação, CORS, token, limites)
cd server && node test.mjs
```

---

## Backup do código original

`_original-android/` contém o código-fonte Kotlin intacto do app Android 3.0.0. O APK (253 MB) não foi incluído por passar do limite de 100 MB por arquivo do GitHub; ele está no seu `CODIGOFONTE_V3.zip`.

---

<div align="center">

Feito com ♥ · [Abrir o app](https://88mvcodeup9.github.io/MV-Musica/)

</div>
