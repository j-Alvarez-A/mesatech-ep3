#!/usr/bin/env bash
# EC2 D: crea los 4 topicos con exactamente 3 particiones (idempotente) y los describe.
set -euo pipefail
for t in mesatech.solicitud.creada mesatech.solicitud.estado mesatech.prioridad.nombre mesatech.eventos.rechazados; do
  docker exec kafka kafka-topics --bootstrap-server localhost:29092 \
    --create --if-not-exists --topic "$t" --partitions 3 --replication-factor 1
done
docker exec kafka kafka-topics --bootstrap-server localhost:29092 --describe | grep -E "PartitionCount|Partition:"
