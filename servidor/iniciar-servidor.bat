@echo off
REM Inicia o WebService do Caça-Estrelas (precisa do Java 11 ou mais novo).
REM Uso: iniciar-servidor.bat            -> porta 8080
REM      iniciar-servidor.bat 9090       -> outra porta
chcp 65001 >nul
cd /d "%~dp0"
title Caca-Estrelas WebService

set "JAVA_EXE=java"
where java >nul 2>nul
if errorlevel 1 (
    if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" (
        set "JAVA_EXE=%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe"
    ) else (
        echo Java nao encontrado. Instale o JDK ou o Android Studio.
        pause
        exit /b 1
    )
)

"%JAVA_EXE%" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 ServidorPartidas.java %*
pause
