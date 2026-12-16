#!/bin/sh
set -eu
if [ "${BLOCO_MODO:-servidor}" = "cli" ]; then
  # Command line mode: no web server, no scheduler; receives the command's arguments and exits with its code.
  exec java -XX:MaxRAMPercentage=75 -Dspring.main.web-application-type=none \
       -Dloader.main=br.pucminas.bloco.aplicacao.BlocoCliApplication \
       -cp /app/app.jar org.springframework.boot.loader.launch.PropertiesLauncher "$@"
fi
exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar
