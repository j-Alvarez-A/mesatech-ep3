# EP3 · Instrucciones reproducibles

## Despliegue
1. EC2 D: `~/kafka/docker-compose.yml` (este repo, `kafka/`) → `docker compose up -d` → `./crear-topicos.sh`.
2. RDS (usuario maestro): `sql/03_ep3_rds_catalogo.sql` desde EC2 A y `sql/04_ep3_rds_solicitudes.sql` desde EC2 B.
3. Compilar `ms-catalogo`, `ms-solicitudes` y `bff` (`mvnw clean package -DskipTests`), copiar los JAR y `sudo systemctl restart ms-catalogo bff` (A) / `ms-solicitudes` (B).
4. Variables opcionales en los `.env`: `KAFKA_BOOTSTRAP` (por defecto `172.31.19.116:9092`), `KAFKA_CONCURRENCY_CREADA|ESTADO|PRIORIDAD` (1 o 3), `KAFKA_DEMORA_ESTADO_MS` (solo incidente de lag).

## Tres flujos (vía API Gateway → BFF, con token)
| Operación | Request | Resultado esperado en RDS |
|---|---|---|
| Crear solicitud ALTA / MEDIA | `POST /api/solicitudes` (cliente) | `seguimiento_solicitud`: PREFERENTE / NORMAL |
| Cambiar estado | `PUT /api/solicitudes/{id}/estado` `{"estado":"EN_PROCESO"}` y luego `RESUELTA` (operador) | `historial_estado_solicitud`: EN_SEGUIMIENTO y SALIO_DE_ATENCION |
| Renombrar prioridad | `PUT /api/catalogo/{id}/nombre` `{"nombre":"Alta"}` y `{"nombre":"Baja Prioridad"}` (admin) | `revision_prioridad`: CORRECCION_FORMATO y REQUIERE_REVISION |

Consulta: `GET /api/solicitudes/{id}/seguimiento`, `GET /api/catalogo/{id}/revisiones`.

## Validación (EC2 D, carpeta kafka/)
```bash
./publicar-evento.sh mesatech.solicitud.creada 9001 eventos/solicitud-creada-invalido.json
./publicar-evento.sh mesatech.solicitud.creada 9001 eventos/solicitud-creada-valido.json
./publicar-evento.sh mesatech.solicitud.estado 9001 eventos/solicitud-estado-invalido.json
./publicar-evento.sh mesatech.solicitud.estado 9001 eventos/solicitud-estado-valido.json
./publicar-evento.sh mesatech.prioridad.nombre 9001 eventos/prioridad-nombre-invalido.json
./publicar-evento.sh mesatech.prioridad.nombre 9001 eventos/prioridad-nombre-valido.json
```
Evidencia: log `RECHAZADO` con campo y motivo; ninguna fila con el eventId inválido; fila con el eventId válido; mensaje en `mesatech.eventos.rechazados`.

## Particiones, concurrencia y lag
```bash
# EC2 A
./lote.sh crear 30 <categoriaId>     # 30 solicitudes = 30 keys fijas
# EC2 B: KAFKA_DEMORA_ESTADO_MS=300 y KAFKA_CONCURRENCY_ESTADO=1 en solicitudes.env -> restart
# EC2 D (otra terminal)
./medir-lag.sh grupo-historial mesatech.solicitud.estado 2
# EC2 A
./lote.sh ciclo                       # 60 eventos de estado
# Repetir con KAFKA_CONCURRENCY_ESTADO=3 (mismo lote, mismas keys)
./asignaciones.sh                     # particion -> miembro (CONSUMER-ID / CLIENT-ID)
```
Durante la prueba los flujos `creada` y `prioridad` siguen funcionando (grupos distintos).

## Log de operación
```bash
# en cada EC2 (A y B)
ls ~/mesatech/logs/              # ms-catalogo.jsonl, ms-solicitudes.jsonl
grep '<eventId>' ~/mesatech/logs/*.jsonl      # reconstruir un caso
```
Unir en el PC: `Get-Content ms-catalogo.jsonl, ms-solicitudes.jsonl | Sort-Object | Set-Content operacion.jsonl`
