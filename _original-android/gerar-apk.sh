#!/usr/bin/env bash
#
# gerar-apk.sh - Gera o APK do projeto MV Musica.
#
# Uso:
#   ./gerar-apk.sh [opcoes]
#
# Opcoes:
#   release|debug     Tipo de build (padrao: release)
#   -c, --clean       Executa "clean" antes do build
#   --no-daemon       Executa o Gradle sem daemon (util em CI)
#   -o, --output-dir  Pasta de destino do APK (padrao: ./artifacts)
#   -h, --help        Mostra esta ajuda
#
# Exemplos:
#   ./gerar-apk.sh
#   ./gerar-apk.sh debug --clean
#   ./gerar-apk.sh release --no-daemon -o /tmp/apks
#
# Requisitos: JDK 17+ e Android SDK (local.properties, ANDROID_HOME ou
# ANDROID_SDK_ROOT).
#
# Observacao: o build release deste projeto usa a assinatura de debug
# (app/build.gradle.kts). Para publicar na Play Store, configure um keystore
# proprio e um signingConfig de release.

set -euo pipefail

PROJECT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd -P)"
cd "$PROJECT_DIR"

log()  { printf '[INFO] %s\n' "$*"; }
warn() { printf '[AVISO] %s\n' "$*" >&2; }
die()  { printf '[ERRO] %s\n' "$*" >&2; exit 1; }

usage() {
    cat <<'EOF'
Uso: ./gerar-apk.sh [opcoes]

  release|debug     Tipo de build (padrao: release)
  -c, --clean       Executa "clean" antes do build
  --no-daemon       Executa o Gradle sem daemon (util em CI)
  -o, --output-dir  Pasta de destino do APK (padrao: ./artifacts)
  -h, --help        Mostra esta ajuda

Exemplos:
  ./gerar-apk.sh
  ./gerar-apk.sh debug --clean
  ./gerar-apk.sh release --no-daemon -o /tmp/apks
EOF
}

# ------------------------------------------------------------------ argumentos
BUILD_TYPE="release"
DO_CLEAN=0
NO_DAEMON=0
OUTPUT_DIR="$PROJECT_DIR/artifacts"
LOCAL_PROPERTIES="$PROJECT_DIR/local.properties"

while [ "$#" -gt 0 ]; do
    case "$1" in
        release|debug)
            BUILD_TYPE="$1"
            ;;
        -c|--clean)
            DO_CLEAN=1
            ;;
        --no-daemon)
            NO_DAEMON=1
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        -o|--output-dir)
            [ "$#" -ge 2 ] || die "A opcao $1 exige um caminho."
            OUTPUT_DIR="$2"
            shift
            ;;
        -*)
            die "Opcao desconhecida: $1 (use --help)."
            ;;
        *)
            die "Argumento invalido: $1 (use --help)."
            ;;
    esac
    shift
done

case "$BUILD_TYPE" in
    release) GRADLE_TASK="assembleRelease" ;;
    debug)   GRADLE_TASK="assembleDebug" ;;
esac

# ---------------------------------------------------------------- preflight
log "Verificando o ambiente..."

command -v java >/dev/null 2>&1 || die "Java (JDK 17+) nao encontrado no PATH."

JAVA_RAW="$(java -version 2>&1 | sed -n '1s/.*version "\([^"]*\)".*/\1/p')"
[ -n "$JAVA_RAW" ] || die "Nao foi possivel determinar a versao do Java via 'java -version'."

JAVA_MAJOR="${JAVA_RAW%%.*}"
if [ "$JAVA_MAJOR" = "1" ]; then
    # Formato antigo: 1.8.0_XXX
    JAVA_MAJOR="${JAVA_RAW#1.}"
    JAVA_MAJOR="${JAVA_MAJOR%%.*}"
fi
case "$JAVA_MAJOR" in
    ''|*[!0-9]*) die "Versao de Java nao reconhecida: $JAVA_RAW" ;;
esac
[ "$JAVA_MAJOR" -ge 17 ] || die "E necessario JDK 17 ou superior (encontrado: $JAVA_RAW)."
log "Java: $JAVA_RAW"

# SDK: local.properties tem prioridade; depois variaveis de ambiente; depois
# o local padrao. Se vier do ambiente, gravamos no local.properties para o
# Gradle (e o Android Studio) reaproveitarem.
SDK_DIR=""
NEED_WRITE=0
if [ -f "$LOCAL_PROPERTIES" ]; then
    SDK_DIR="$(awk '/^[[:space:]]*sdk\.dir[[:space:]]*=/ {
        sub(/^[^=]*=[[:space:]]*/, ""); sub(/\r$/, ""); print; exit
    }' "$LOCAL_PROPERTIES")"
    if [ -n "$SDK_DIR" ] && [ ! -d "$SDK_DIR" ]; then
        warn "O sdk.dir de local.properties nao existe nesta maquina: $SDK_DIR"
        SDK_DIR=""
    fi
else
    NEED_WRITE=1
fi

if [ -z "$SDK_DIR" ]; then
    CANDIDATE="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
    if [ -z "$CANDIDATE" ] && [ -n "${HOME:-}" ] && [ -d "$HOME/Android/Sdk" ]; then
        CANDIDATE="$HOME/Android/Sdk"
    fi
    if [ -n "$CANDIDATE" ]; then
        SDK_DIR="$CANDIDATE"
        NEED_WRITE=1
    fi
fi

[ -n "$SDK_DIR" ] || die "Android SDK nao encontrado. Defina ANDROID_HOME/ANDROID_SDK_ROOT ou crie local.properties com sdk.dir=..."
[ -d "$SDK_DIR" ] || die "O diretorio do Android SDK nao existe: $SDK_DIR"
log "Android SDK: $SDK_DIR"

if [ "$NEED_WRITE" -eq 1 ]; then
    SDK_DIR_ESCAPED="${SDK_DIR//\\/\\\\}"
    printf 'sdk.dir=%s\n' "$SDK_DIR_ESCAPED" > "$LOCAL_PROPERTIES" \
        || warn "Nao foi possivel gravar local.properties; o Gradle usara as variaveis de ambiente."
    log "local.properties atualizado com sdk.dir=$SDK_DIR"
fi

COMPILE_SDK="$(awk '/compileSdk[[:space:]]*=/ { gsub(/[^0-9]/, ""); print; exit }' \
    "$PROJECT_DIR/app/build.gradle.kts" 2>/dev/null || true)"
if [ -n "$COMPILE_SDK" ] && [ ! -d "$SDK_DIR/platforms/android-$COMPILE_SDK" ]; then
    warn "A plataforma android-$COMPILE_SDK nao esta instalada; o Gradle tentara baixa-la."
fi

GRADLEW="$PROJECT_DIR/gradlew"
[ -f "$GRADLEW" ] || die "gradlew nao encontrado em: $PROJECT_DIR"
chmod +x "$GRADLEW" 2>/dev/null || warn "Nao foi possivel marcar gradlew como executavel; tentando via interpretador."

# ------------------------------------------------------------------- build
GRADLE_CMD=("$GRADLEW")
if [ "$DO_CLEAN" -eq 1 ]; then
    GRADLE_CMD+=(clean)
fi
GRADLE_CMD+=("$GRADLE_TASK")
if [ "$NO_DAEMON" -eq 1 ]; then
    GRADLE_CMD+=(--no-daemon)
fi

log "Executando: ${GRADLE_CMD[*]}"
if ! "${GRADLE_CMD[@]}"; then
    die "Falha ao compilar ($GRADLE_TASK). Verifique o log do Gradle acima."
fi

# ------------------------------------------------------------------ artefato
APK_SOURCE="$PROJECT_DIR/app/build/outputs/apk/$BUILD_TYPE/app-$BUILD_TYPE.apk"
[ -f "$APK_SOURCE" ] || die "Build concluido, mas o APK nao foi encontrado em: $APK_SOURCE"

mkdir -p "$OUTPUT_DIR" || die "Nao foi possivel criar a pasta de saida: $OUTPUT_DIR"
OUTPUT_DIR="$(cd -- "$OUTPUT_DIR" && pwd -P)"

VERSION_NAME="$(awk '/versionName[[:space:]]*=/ {
    gsub(/"/, ""); sub(/^[^=]*=[[:space:]]*/, ""); print; exit
}' "$PROJECT_DIR/app/build.gradle.kts" 2>/dev/null || true)"
[ -n "$VERSION_NAME" ] || VERSION_NAME="sem-versao"

APK_NAME="mvmusica-${VERSION_NAME}-${BUILD_TYPE}.apk"
APK_TARGET="$OUTPUT_DIR/$APK_NAME"
cp -f "$APK_SOURCE" "$APK_TARGET" || die "Falha ao copiar o APK para: $APK_TARGET"

APK_HASH=""
if command -v sha256sum >/dev/null 2>&1; then
    APK_HASH="$(sha256sum "$APK_TARGET" | awk '{print $1}')"
elif command -v shasum >/dev/null 2>&1; then
    APK_HASH="$(shasum -a 256 "$APK_TARGET" | awk '{print $1}')"
fi
if [ -n "$APK_HASH" ]; then
    printf '%s  %s\n' "$APK_HASH" "$APK_NAME" > "$APK_TARGET.sha256" \
        || warn "Nao foi possivel gravar o arquivo .sha256"
fi

APK_BYTES="$(wc -c < "$APK_TARGET" | tr -d '[:space:]')"
APK_MB="$(awk -v b="$APK_BYTES" 'BEGIN { printf "%.1f", b / 1048576 }')"

printf '\n'
log "Build concluido com sucesso!"
printf '  Tipo     : %s\n' "$BUILD_TYPE"
printf '  Versao   : %s\n' "$VERSION_NAME"
printf '  APK      : %s\n' "$APK_TARGET"
printf '  Tamanho  : %s bytes (%.1f MB)\n' "$APK_BYTES" "$APK_MB"
if [ -n "$APK_HASH" ]; then
    printf '  SHA-256  : %s\n' "$APK_HASH"
    printf '  Hash em  : %s.sha256\n' "$APK_TARGET"
fi
printf '\n'

exit 0
