#!/usr/bin/env bash
# EC2 D: publica un archivo JSON (contrato) en un topico con una key.
# Uso: ./publicar-evento.sh <topico> <key> <archivo.json>
# Ej.: ./publicar-evento.sh mesatech.solicitud.estado 9001 eventos/solicitud-estado-invalido.json
set -euo pipefail
TOPICO="$1"; KEY="$2"; ARCHIVO="$3"
JSON=$(tr -d '\r\n' < "$ARCHIVO" | sed -E 's/[[:space:]]+/ /g')
printf '%s|%s\n' "$KEY" "$JSON" | docker exec -i kafka kafka-console-producer \
  --bootstrap-server localhost:29092 --topic "$TOPICO" \
  --property parse.key=true --property key.separator='|' --producer-property acks=all
echo "$(date -u +%FT%TZ) publicado topico=$TOPICO key=$KEY archivo=$ARCHIVO"
