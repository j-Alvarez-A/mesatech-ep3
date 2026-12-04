#!/usr/bin/env bash
# EC2 A: lote reproducible contra el servicio propietario (ms-solicitudes, red privada).
# Los eventos los origina la operacion real (POST / PUT estado), no se inyectan a mano.
#
#   ./lote.sh crear <cantidad> <categoriaId>   crea N solicitudes (ALTA/MEDIA/BAJA rotando) -> lote-ids.txt
#   ./lote.sh ciclo                             por cada id: EN_PROCESO y RESUELTA (2 eventos/solicitud)
#
# "ciclo" se puede repetir sobre los MISMOS ids (RESUELTA -> EN_PROCESO = reabrir), asi los lotes
# de concurrencia 1 y 3 tienen el mismo volumen y la misma distribucion de keys.
set -euo pipefail
SOL="${SOL_URL:-http://172.31.17.166:8081/v1/solicitudes}"
IDS=lote-ids.txt
PRIORIDADES=(ALTA MEDIA BAJA)

estado() {  # $1 id  $2 estado
  curl -s -o /dev/null -w "%{http_code}" -X PUT -H 'Content-Type: application/json' \
       -d "{\"estado\":\"$2\"}" "$SOL/$1/estado"
}

case "${1:-}" in
  crear)
    N="$2"; CAT="$3"; : > "$IDS"
    echo "inicio_utc=$(date -u +%FT%T.%3NZ)"
    for i in $(seq 1 "$N"); do
      P=${PRIORIDADES[$(( (i-1) % 3 ))]}
      ID=$(curl -s -X POST -H 'Content-Type: application/json' \
           -d "{\"titulo\":\"Lote EP3 $i\",\"descripcion\":\"carga de prueba\",\"categoriaId\":$CAT,\"prioridad\":\"$P\",\"usuarioSolicitante\":\"lote@mesatech.test\"}" \
           "$SOL" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
      echo "$ID" >> "$IDS"
    done
    echo "fin_utc=$(date -u +%FT%T.%3NZ)  creadas=$(wc -l < "$IDS")  ids=$(paste -sd, "$IDS")"
    ;;
  ciclo)
    TOTAL=0
    echo "inicio_utc=$(date -u +%FT%T.%3NZ)"
    while read -r ID; do
      [ -z "$ID" ] && continue
      a=$(estado "$ID" EN_PROCESO); b=$(estado "$ID" RESUELTA)
      [ "$a" = "200" ] && TOTAL=$((TOTAL+1)); [ "$b" = "200" ] && TOTAL=$((TOTAL+1))
    done < "$IDS"
    echo "fin_utc=$(date -u +%FT%T.%3NZ)  eventos_de_estado_generados=$TOTAL"
    ;;
  *)
    echo "Uso: $0 crear <cantidad> <categoriaId> | $0 ciclo"; exit 1 ;;
esac
