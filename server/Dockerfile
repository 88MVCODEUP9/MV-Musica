FROM node:22-slim
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg ca-certificates curl \
 && rm -rf /var/lib/apt/lists/*
# yt-dlp standalone (inclui os componentes de YouTube); fica gravável pelo usuário "node" para o /api/update
RUN mkdir -p /opt/yt-dlp && curl -fsSL https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp_linux -o /opt/yt-dlp/yt-dlp \
 && chmod +x /opt/yt-dlp/yt-dlp && chown -R node:node /opt/yt-dlp
ENV YTDLP_BIN=/opt/yt-dlp/yt-dlp NODE_ENV=production PORT=8787
WORKDIR /app
COPY --chown=node:node package.json server.mjs ./
USER node
EXPOSE 8787
HEALTHCHECK --interval=30s --timeout=10s CMD node -e "fetch('http://127.0.0.1:'+process.env.PORT+'/api/health').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"
CMD ["node", "server.mjs"]
