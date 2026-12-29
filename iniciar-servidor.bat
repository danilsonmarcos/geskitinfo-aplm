@echo off
rem Arranca o servidor GesKitInfo. Uso: iniciar-servidor.bat [limpar]
rem "limpar" guarda a base de dados actual noutra pasta e recomeca com os dados de teste.
setlocal
cd /d "%~dp0servidor"

netstat -ano | findstr /r /c:":8080 .*LISTENING" >nul
if not errorlevel 1 (
    echo A porta 8080 ja esta ocupada. O servidor ja esta a correr noutra janela?
    exit /b 1
)

if /i "%~1"=="limpar" call :limpar || exit /b 1
if not "%~1"=="" if /i not "%~1"=="limpar" (
    echo Opcao desconhecida: %~1. Uso: iniciar-servidor.bat [limpar]
    exit /b 1
)

if not defined JAVA_HOME call :procurar_java
if not defined JAVA_HOME (
    echo Nao encontrei o JDK 21. Instale-o ou defina a variavel JAVA_HOME.
    exit /b 1
)

echo Servidor GesKitInfo. Para parar: Ctrl+C.
echo   No emulador:    http://10.0.2.2:8080
rem So as redes com saida: ignora as placas virtuais
for /f %%A in ('powershell -NoProfile -Command "(Get-NetIPConfiguration | Where-Object IPv4DefaultGateway).IPv4Address.IPAddress"') do echo   Num telemovel:  http://%%A:8080
echo Esta pronto quando aparecer "Started".
call "%~dp0servidor\gradlew.bat" bootRun --console=plain
exit /b %errorlevel%

:procurar_java
for /d %%J in ("%USERPROFILE%\.jdks\*21*" "%ProgramFiles%\Eclipse Adoptium\jdk-21*" "%ProgramFiles%\Java\jdk-21*" "%ProgramFiles%\Android\Android Studio\jbr*") do if exist "%%~J\bin\java.exe" set "JAVA_HOME=%%~J"
exit /b 0

:limpar
if not exist "data\geskitinfo.mv.db" exit /b 0
set /a N=1
:proxima
if exist "data\antiga-%N%" set /a N+=1& goto proxima
mkdir "data\antiga-%N%" || exit /b 1
move "data\geskitinfo.*" "data\antiga-%N%\" >nul || exit /b 1
echo Base de dados anterior guardada em servidor\data\antiga-%N%
exit /b 0
