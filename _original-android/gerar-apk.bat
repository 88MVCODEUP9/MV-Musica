@echo off
setlocal EnableExtensions EnableDelayedExpansion
rem ===========================================================================
rem  gerar-apk.bat - Gera o APK do projeto MV Musica.
rem
rem  Uso:
rem    gerar-apk.bat [opcoes]
rem
rem  Opcoes:
rem    release^|debug     Tipo de build (padrao: release)
rem    -c, --clean       Executa "clean" antes do build
rem    --no-daemon       Executa o Gradle sem daemon (util em CI)
rem    -o, --output-dir  Pasta de destino do APK (padrao: .\artifacts)
rem    -h, --help        Mostra esta ajuda
rem
rem  Exemplos:
rem    gerar-apk.bat
rem    gerar-apk.bat debug --clean
rem    gerar-apk.bat release --no-daemon -o C:\apks
rem
rem  Requisitos: JDK 17+ e Android SDK (local.properties, ANDROID_HOME ou
rem  ANDROID_SDK_ROOT).
rem
rem  Observacao: o build release usa a assinatura de debug (app/build.gradle.kts).
rem  Para publicar na Play Store, configure um keystore proprio.
rem ===========================================================================

set "PROJECT_DIR=%~dp0"
cd /d "%PROJECT_DIR%" 2>nul || (
    echo [ERRO] Nao foi possivel acessar a pasta do projeto: %PROJECT_DIR%
    exit /b 1
)

set "BUILD_TYPE=release"
set "DO_CLEAN=0"
set "NO_DAEMON=0"
set "OUTPUT_DIR=%PROJECT_DIR%artifacts"
set "LOCAL_PROPERTIES=%PROJECT_DIR%local.properties"

rem ----------------------------------------------------------------- argumentos
:parse_args
if "%~1"=="" goto args_done
if /I "%~1"=="release" (
    set "BUILD_TYPE=release"
) else if /I "%~1"=="debug" (
    set "BUILD_TYPE=debug"
) else if /I "%~1"=="-c" (
    set "DO_CLEAN=1"
) else if /I "%~1"=="--clean" (
    set "DO_CLEAN=1"
) else if /I "%~1"=="--no-daemon" (
    set "NO_DAEMON=1"
) else if /I "%~1"=="-h" (
    goto show_help
) else if /I "%~1"=="--help" (
    goto show_help
) else if /I "%~1"=="-o" (
    goto need_output_dir
) else if /I "%~1"=="--output-dir" (
    goto need_output_dir
) else (
    echo [ERRO] Argumento invalido: %~1
    echo Use --help para ver as opcoes.
    exit /b 2
)
shift
goto parse_args

:need_output_dir
shift
if "%~1"=="" (
    echo [ERRO] A opcao --output-dir exige um caminho.
    exit /b 2
)
set "OUTPUT_DIR=%~1"
shift
goto parse_args

:args_done
set "GRADLE_TASK=assembleRelease"
if /I "%BUILD_TYPE%"=="debug" set "GRADLE_TASK=assembleDebug"

if not exist "%OUTPUT_DIR%" mkdir "%OUTPUT_DIR%" 2>nul
if not exist "%OUTPUT_DIR%\" (
    echo [ERRO] Nao foi possivel criar/acessar a pasta de saida: %OUTPUT_DIR%
    exit /b 1
)
pushd "%OUTPUT_DIR%" || exit /b 1
set "OUTPUT_DIR=!CD!"
popd

rem --------------------------------------------------------------- preflight
echo [INFO] Verificando o ambiente...

where java >nul 2>&1
if errorlevel 1 (
    echo [ERRO] Java ^(JDK 17 ou superior^) nao encontrado no PATH.
    exit /b 1
)

set "JAVA_VERSION="
for /f "tokens=1,2,3" %%A in ('java -version 2^>^&1') do (
    if /I "%%B"=="version" if not defined JAVA_VERSION set "JAVA_VERSION=%%~C"
)
if not defined JAVA_VERSION (
    echo [AVISO] Nao foi possivel identificar a versao do Java; continuando...
) else (
    if "!JAVA_VERSION:~0,2!"=="1." set "JAVA_VERSION=!JAVA_VERSION:~2!"
    set "JAVA_MAJOR="
    for /f "tokens=1 delims=." %%M in ("!JAVA_VERSION!") do set "JAVA_MAJOR=%%M"
    if defined JAVA_MAJOR if !JAVA_MAJOR! LSS 17 (
        echo [ERRO] E necessario JDK 17 ou superior. Encontrado: !JAVA_VERSION!
        exit /b 1
    )
    echo [INFO] Java: !JAVA_VERSION!
)

rem local.properties tem prioridade; depois variaveis de ambiente; depois
rem o local padrao do Android Studio. Um sdk.dir de outra maquina e ignorado.
set "SDK_DIR="
set "NEED_WRITE=0"
if exist "%LOCAL_PROPERTIES%" (
    for /f "usebackq tokens=1,* delims==" %%A in ("%LOCAL_PROPERTIES%") do (
        if /I "%%A"=="sdk.dir" set "SDK_DIR=%%B"
    )
) else (
    set "NEED_WRITE=1"
)
if defined SDK_DIR if not exist "%SDK_DIR%\" (
    echo [AVISO] O sdk.dir de local.properties nao existe nesta maquina: !SDK_DIR!
    set "SDK_DIR="
)
if not defined SDK_DIR (
    if defined ANDROID_HOME set "SDK_DIR=%ANDROID_HOME%"
    if not defined SDK_DIR if defined ANDROID_SDK_ROOT set "SDK_DIR=%ANDROID_SDK_ROOT%"
    if not defined SDK_DIR if defined LOCALAPPDATA if exist "%LOCALAPPDATA%\Android\Sdk" set "SDK_DIR=%LOCALAPPDATA%\Android\Sdk"
    if defined SDK_DIR set "NEED_WRITE=1"
)

if not defined SDK_DIR (
    echo [ERRO] Android SDK nao encontrado. Defina ANDROID_HOME/ANDROID_SDK_ROOT
    echo         ou crie %LOCAL_PROPERTIES% com sdk.dir=C:\caminho\para\Sdk
    exit /b 1
)
if not exist "%SDK_DIR%\" (
    echo [ERRO] O diretorio do Android SDK nao existe: %SDK_DIR%
    exit /b 1
)
echo [INFO] Android SDK: %SDK_DIR%

if "%NEED_WRITE%"=="1" (
    rem Em arquivos .properties, cada barra invertida deve ser duplicada.
    set "SDK_DIR_PROPS=!SDK_DIR:\=\\!"
    > "%LOCAL_PROPERTIES%" echo sdk.dir=!SDK_DIR_PROPS!
    if errorlevel 1 (
        echo [AVISO] Nao foi possivel gravar local.properties; o Gradle usara as variaveis de ambiente.
    ) else (
        echo [INFO] local.properties atualizado com sdk.dir=!SDK_DIR!
    )
)

if not exist "%PROJECT_DIR%gradlew.bat" (
    echo [ERRO] gradlew.bat nao encontrado em: %PROJECT_DIR%
    exit /b 1
)

rem -------------------------------------------------------------------- build
set "GRADLE_ARGS="
if "%NO_DAEMON%"=="1" set "GRADLE_ARGS= --no-daemon"

echo [INFO] Executando: gradlew.bat %GRADLE_TASK%%GRADLE_ARGS%
if "%DO_CLEAN%"=="1" (
    call "%PROJECT_DIR%gradlew.bat" clean %GRADLE_TASK%%GRADLE_ARGS%
) else (
    call "%PROJECT_DIR%gradlew.bat" %GRADLE_TASK%%GRADLE_ARGS%
)
if errorlevel 1 (
    echo [ERRO] Falha ao compilar ^(%GRADLE_TASK%^). Verifique o log do Gradle acima.
    exit /b 1
)

rem ----------------------------------------------------------------- artefato
set "APK_SOURCE=%PROJECT_DIR%app\build\outputs\apk\%BUILD_TYPE%\app-%BUILD_TYPE%.apk"
if not exist "%APK_SOURCE%" (
    echo [ERRO] Build concluido, mas o APK nao foi encontrado:
    echo         %APK_SOURCE%
    exit /b 1
)

set "VERSION_NAME="
for /f "tokens=3" %%A in ('findstr /c:"versionName" "%PROJECT_DIR%app\build.gradle.kts" 2^>nul') do (
    if not defined VERSION_NAME set "VERSION_NAME=%%~A"
)
if not defined VERSION_NAME set "VERSION_NAME=sem-versao"

set "APK_NAME=mvmusica-%VERSION_NAME%-%BUILD_TYPE%.apk"
set "APK_TARGET=%OUTPUT_DIR%\%APK_NAME%"
copy /Y "%APK_SOURCE%" "%APK_TARGET%" >nul
if errorlevel 1 (
    echo [ERRO] Falha ao copiar o APK para: %APK_TARGET%
    exit /b 1
)

set "APK_HASH="
where certutil >nul 2>&1
if not errorlevel 1 (
    for /f "skip=1 tokens=*" %%H in ('certutil -hashfile "%APK_TARGET%" SHA256') do (
        if not defined APK_HASH set "APK_HASH=%%H"
    )
)
if defined APK_HASH (
    set "APK_HASH=!APK_HASH: =!"
    > "%APK_TARGET%.sha256" echo !APK_HASH!  !APK_NAME!
)

set "APK_BYTES=0"
for %%F in ("%APK_TARGET%") do set "APK_BYTES=%%~zF"
set /a APK_MB=APK_BYTES/1048576 >nul 2>&1

echo.
echo [INFO] Build concluido com sucesso!
echo   Tipo     : %BUILD_TYPE%
echo   Versao   : %VERSION_NAME%
echo   APK      : %APK_TARGET%
echo   Tamanho  : !APK_BYTES! bytes ^(~!APK_MB! MB^)
if defined APK_HASH (
    echo   SHA-256  : !APK_HASH!
    echo   Hash em  : %APK_TARGET%.sha256
)
echo.
exit /b 0

rem --------------------------------------------------------------------- ajuda
:show_help
echo Uso: gerar-apk.bat [opcoes]
echo.
echo   release^|debug     Tipo de build ^(padrao: release^)
echo   -c, --clean       Executa "clean" antes do build
echo   --no-daemon       Executa o Gradle sem daemon ^(util em CI^)
echo   -o, --output-dir  Pasta de destino do APK ^(padrao: .\artifacts^)
echo   -h, --help        Mostra esta ajuda
echo.
echo Exemplos:
echo   gerar-apk.bat
echo   gerar-apk.bat debug --clean
echo   gerar-apk.bat release --no-daemon -o C:\apks
exit /b 0
