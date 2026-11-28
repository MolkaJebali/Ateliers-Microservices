@echo off
title API Gateway (Port 8080)
set "JAVA_HOME=C:\Program Files\Java\jdk-19"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd /d "%~dp0backend\gateway"
echo ============================================================
echo Demarrage de l'API Gateway sur le port 8080 (profil dynamique : Eureka requis)
echo Swagger unifie : http://localhost:8080/swagger-ui.html
echo Autres profils : run-gateway.bat static ^| java-static ^| java-dynamic
echo ============================================================
if "%~1"=="" (
    call .\mvnw.cmd spring-boot:run
) else (
    call .\mvnw.cmd spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=%~1
)
pause
