@echo off
chcp 65001 >nul
REM ============================================================
REM  ERP Management System (Java / SpringBoot) - One-click launcher
REM  Default: H2 in-memory database, NO MySQL installation needed.
REM  Frontend is served by the backend at http://localhost:8080
REM ============================================================
setlocal

REM --- JDK / Maven locations (edit if yours differ) ---
set "JAVA_HOME=D:\Program Files\Java\jdk-21"
set "MAVEN_HOME=C:\Users\31419\apache-maven-3.9.9"
set "PATH=%JAVA_HOME%\bin;%MAVEN_HOME%\bin;%PATH%"

cd /d "%~dp0"

echo.
echo [ERP] Starting with H2 in-memory database (no MySQL required)...
echo [ERP] Open browser: http://localhost:8080
echo [ERP] Press Ctrl+C to stop.
echo.

REM test-run uses the test classpath, which contains H2 driver + schema-h2.sql + demo data
call mvn spring-boot:test-run -Dspring-boot.run.profiles=test

endlocal
pause
