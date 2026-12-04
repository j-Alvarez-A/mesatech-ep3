#!/usr/bin/env bash
# EC2 D: muestra que miembro (hilo consumidor) tiene asignada cada particion, por grupo.
set -euo pipefail
for g in grupo-seguimiento grupo-historial grupo-revision-prioridad; do
  echo "===== $g  ($(date -u +%FT%TZ))"
  docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group "$g" --members --verbose
  docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group "$g"
done
