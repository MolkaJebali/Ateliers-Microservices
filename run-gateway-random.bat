@echo off
title API Gateway - Random sur Candidat (Port 8090)
set "JAVA_HOME=C:\Program Files\Java\jdk-19"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd /d "%~dp0backend\gateway"
echo ============================================================
echo Demarrage de l'API Gateway sur le port 8090 (profils dynamic + random : Candidat en Random)
echo Swagger unifie : http://localhost:8090/swagger-ui.html
echo ============================================================
call .\mvnw.cmd spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=dynamic,random
pause
