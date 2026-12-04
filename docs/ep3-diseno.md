# EP3 · Diseño de eventos Kafka (MesaTech Cloud)

## Topología

| Hecho de negocio | Tópico (3 particiones) | Productor (operación real) | Key | Consumidor · grupo | RDS / tabla |
|---|---|---|---|---|---|
| Se crea una solicitud | `mesatech.solicitud.creada` | ms-solicitudes · `POST /v1/solicitudes` | `solicitudId` | ms-solicitudes · `grupo-seguimiento` | RDS Solicitudes · `seguimiento_solicitud` |
| Cambia el estado | `mesatech.solicitud.estado` | ms-solicitudes · `PUT /v1/solicitudes/{id}/estado` | `solicitudId` | ms-solicitudes · `grupo-historial` | RDS Solicitudes · `historial_estado_solicitud` |
| Se renombra una prioridad | `mesatech.prioridad.nombre` | ms-catalogo · `PUT /v1/catalogo/{id}/nombre` | `prioridadId` | ms-catalogo · `grupo-revision-prioridad` | RDS Catálogo · `revision_prioridad` |
| Evento rechazado | `mesatech.eventos.rechazados` | DefaultErrorHandler (DeadLetterPublishingRecoverer) | key original | — (revisión manual) | — |

- **Cada servicio consume los eventos de su dominio y escribe solo en su RDS.**
- **Key = id de la entidad**: todos los eventos de una misma solicitud/prioridad caen en la misma partición → orden garantizado y offsets crecientes. Entidades distintas se reparten entre las 3 particiones (hash de la key).
- **Un grupo por tópico**: el lag de cada flujo se mide por separado y un flujo lento no frena a los otros.
- **Concurrencia 3** por listener = 1 hilo por partición (máximo paralelismo útil con 3 particiones). Configurable con `KAFKA_CONCURRENCY_*`.

## Reglas (en un `@Service`)

| Service | Regla | Resultados |
|---|---|---|
| `SeguimientoService` | prioridad `ALTA` (sin distinguir mayúsculas) → preferente | `PREFERENTE` / `NORMAL` |
| `HistorialEstadoService` | estado nuevo `RESUELTA` o `CERRADA` → salió de atención | `SALIO_DE_ATENCION` / `EN_SEGUIMIENTO` (+ estado anterior y nuevo) |
| `RevisionPrioridadService` | se comparan los nombres sin espacios y en minúsculas: iguales → solo formato | `CORRECCION_FORMATO` / `REQUIERE_REVISION` |

Transiciones permitidas (ms-solicitudes): `CREADA→EN_PROCESO|CERRADA`, `EN_PROCESO→RESUELTA|CERRADA`, `RESUELTA→CERRADA|EN_PROCESO` (reabrir), `CERRADA→(ninguna)`. Se mantiene la regla EP1: RESUELTA solo desde EN_PROCESO (400).

## Contratos JSON y validación al recibir

Todos los contratos llevan: `eventId` (identifica el evento), `tipoEvento`, id de la entidad, `fechaEvento` (Instant UTC, momento de la operación) y los datos de la decisión. No llevan datos personales (el correo del solicitante no viaja).

| Contrato | Campo | Restricción | Justificación |
|---|---|---|---|
| todos | `eventId` | `@NotBlank @Pattern(UUID)` | Trazabilidad e idempotencia (UNIQUE en la tabla) |
| todos | `tipoEvento` | `@Pattern(^VALOR$)` | Evita procesar un evento de otro tipo en el tópico equivocado |
| todos | id de entidad | `@NotNull @Positive` | Los ids de RDS son > 0; además debe coincidir con la key |
| todos | `fechaEvento` | `@NotNull` | Momento de la operación (no se exige pasado para no rechazar por desfase de reloj de ms) |
| SolicitudCreada | `prioridad` | `@NotBlank @Size(max=50) @Pattern(letras y espacios)` | Es el dato de la decisión; nombres de prioridad del catálogo |
| SolicitudCreada | `categoriaId` | `@Positive` (opcional) | Referencia a la copia local |
| EstadoCambiado | `estadoAnterior`, `estadoNuevo` | `@NotBlank @Pattern(CREADA|EN_PROCESO|RESUELTA|CERRADA)` + `@AssertTrue` distintos | Valores de negocio cerrados; un "cambio" al mismo estado no es un cambio |
| PrioridadRenombrada | `nombreAnterior` | `@NotBlank @Size(max=50)` | Se necesita para comparar |
| PrioridadRenombrada | `nombreNuevo` | `@NotBlank @Size(max=50) @Pattern(letras y espacios)` + `@AssertTrue` distinto | Mismo dominio que los nombres del catálogo |

El listener recibe el **DTO tipado** (`@Payload @Valid ...Event`): `JsonRecordMessageConverter` convierte el JSON y el validador de Spring se ejecuta **antes** de entrar al método, o sea antes de la regla. Además el listener verifica que **key = id de la entidad**.

## Errores, reintentos y rechazos

| Caso | Ejemplo | Tratamiento | Destino |
|---|---|---|---|
| Dato inválido (contrato) | `prioridad: ""`, `estadoNuevo: "ARCHIVADA"`, `nombreNuevo: "Media 2"` | **Sin reintento** | `mesatech.eventos.rechazados` (misma partición) + log `RECHAZADO` con `campo` y `motivo` |
| JSON no convertible / key incorrecta | tipo erróneo, key ≠ id | Sin reintento | Igual que arriba |
| Fallo transitorio | RDS no responde | **2 reintentos cada 1 s** (3 intentos) → log `REINTENTO_n` | Si se agotan: rechazados + `FALLO_REINTENTOS_AGOTADOS` |
| Productor sin broker | Kafka detenido | Reintento interno acotado (`delivery.timeout.ms=10000`) | Log `ENVIO_FALLIDO`; la operación queda guardada en RDS (502 en renombrar prioridad) |

Tras el rechazo el offset avanza: **el siguiente evento válido con la misma key se procesa**. El rechazo no escribe en la tabla de negocio.

## Log de operación

Cada servicio escribe `~/mesatech/logs/<servicio>.jsonl` (formato ECS, una línea JSON por registro): `@timestamp` (UTC), `log.level`, `service.name`, `message` y el contexto Kafka `grupo`, `topico`, `particion`, `offset`, `key`, `eventId`, `resultado`, `campo`, `motivo`.

Resultados: `ENVIO_CONFIRMADO`, `ENVIO_FALLIDO`, `GUARDADO_PREFERENTE`, `GUARDADO_NORMAL`, `GUARDADO_SALIO_DE_ATENCION`, `GUARDADO_EN_SEGUIMIENTO`, `GUARDADO_CORRECCION_FORMATO`, `GUARDADO_REQUIERE_REVISION`, `DUPLICADO_IGNORADO`, `REINTENTO_n`, `RECHAZADO`, `FALLO_REINTENTOS_AGOTADOS`.
