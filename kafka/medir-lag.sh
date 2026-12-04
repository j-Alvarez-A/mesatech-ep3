#!/usr/bin/env bash
# EC2 D: mide el consumer lag de un grupo en un topico, por particion, cada N segundos.
# lag = LOG-END-OFFSET - CURRENT-OFFSET ; total = suma de las 3 particiones.
# Uso: ./medir-lag.sh <grupo> <topico> [intervalo_seg=2]
# Ej.: ./medir-lag.sh grupo-historial mesatech.solicitud.estado 2      (Ctrl+C para terminar)
set -uo pipefail
GRUPO="$1"; TOPICO="$2"; INTERVALO="${3:-2}"
CSV="lag-${GRUPO}-$(date -u +%Y%m%dT%H%M%SZ).csv"
echo "hora_utc,grupo,topico,particion,current_offset,log_end_offset,lag,consumer_id" | tee "$CSV"
while true; do
  T=$(date -u +%FT%TZ)
  FILAS=$(docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 \
            --describe --group "$GRUPO" 2>/dev/null \
          | awk -v t="$T" -v g="$GRUPO" -v tp="$TOPICO" \
              '$2==tp {print t","g","tp","$3","$4","$5","$6","$7}' | sort -t, -k4n)
  echo "$FILAS" | tee -a "$CSV"
  echo "$FILAS" | awk -F, -v t="$T" '{ if ($7 ~ /^[0-9]+$/) s += $7 } END { printf "%s,%s,TOTAL,,,,%d,\n", t, "'"$GRUPO"'", s }' | tee -a "$CSV"
  sleep "$INTERVALO"
done
