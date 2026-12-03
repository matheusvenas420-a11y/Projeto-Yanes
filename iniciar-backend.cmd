@echo off
setlocal EnableExtensions DisableDelayedExpansion
title Yanes - Backend

pushd "%~dp0backend" || (
    echo Nao foi possivel abrir a pasta backend do Yanes.
    pause
    exit /b 1
)

set "YANES_JDK="
if defined JAVA_HOME call :usar_jdk "%JAVA_HOME%"
if not defined YANES_JDK call :usar_jdk "%ProgramFiles%\Apache NetBeans\jdk"
if not defined YANES_JDK for /f "delims=" %%J in ('where javac.exe 2^>nul') do if not defined YANES_JDK call :usar_jdk "%%~dpJ.."
if not defined YANES_JDK (
    echo JDK 21 ou mais recente nao encontrado. Instale o JDK ou aponte JAVA_HOME para ele.
    goto :falha
)
set "JAVA_HOME=%YANES_JDK%"

if not defined FIREBASE_CREDENTIALS_PATH set "FIREBASE_CREDENTIALS_PATH=..\credencial.json"
if not exist "%FIREBASE_CREDENTIALS_PATH%" (
    echo Credencial do Firebase nao encontrada.
    echo Salve credencial.json na raiz do Yanes ou configure FIREBASE_CREDENTIALS_PATH.
    goto :falha
)

set "YANES_MAVEN=%ProgramFiles%\Apache NetBeans\java\maven\bin\mvn.cmd"
if not exist "%YANES_MAVEN%" set "YANES_MAVEN=%CD%\mvnw.cmd"

echo Iniciando o backend do Yanes. Use Ctrl+C para parar.
call "%YANES_MAVEN%" --no-transfer-progress "-Dspring-boot.run.jvmArguments=-Dspring.devtools.restart.enabled=false" spring-boot:run
if errorlevel 1 goto :falha
popd
exit /b 0

:falha
echo.
echo O backend do Yanes foi encerrado com erro.
pause
popd
exit /b 1

:usar_jdk
if not exist "%~1\bin\javac.exe" exit /b
if not exist "%~1\bin\java.exe" exit /b
pushd "%~1\bin" || exit /b
set "YANES_JAVA_MAJOR="
for /f "tokens=1-3" %%A in ('.\java.exe -version 2^>^&1') do if "%%B"=="version" for /f "delims=.-+" %%V in ("%%~C") do set "YANES_JAVA_MAJOR=%%V"
popd
if not defined YANES_JAVA_MAJOR exit /b
if %YANES_JAVA_MAJOR% LSS 21 exit /b
for %%D in ("%~1") do set "YANES_JDK=%%~fD"
exit /b
