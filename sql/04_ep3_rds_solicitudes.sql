-- =========================================================
-- EP3 · RDS Solicitudes (mesatech-rds-solicitudes) - base solicitudes_db
-- Tablas de los consumidores Kafka de mesatech.solicitud.creada (grupo-seguimiento)
-- y mesatech.solicitud.estado (grupo-historial).
-- Ejecutar desde la EC2 B con el usuario maestro:
--   mysql -h <ENDPOINT_RDS_SOLICITUDES> -u admin -p < 04_ep3_rds_solicitudes.sql
-- =========================================================
USE solicitudes_db;

CREATE TABLE IF NOT EXISTS seguimiento_solicitud (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  event_id         VARCHAR(36)  NOT NULL,
  solicitud_id     BIGINT       NOT NULL,
  prioridad        VARCHAR(50)  NOT NULL,
  tipo_atencion    VARCHAR(20)  NOT NULL,   -- PREFERENTE | NORMAL
  fecha_evento     DATETIME(6)  NOT NULL,
  fecha_registro   DATETIME(6)  NOT NULL,
  kafka_particion  INT          NOT NULL,
  kafka_offset     BIGINT       NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_seguimiento_event_id (event_id),
  KEY idx_seguimiento_solicitud (solicitud_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS historial_estado_solicitud (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  event_id         VARCHAR(36)  NOT NULL,
  solicitud_id     BIGINT       NOT NULL,
  estado_anterior  VARCHAR(20)  NOT NULL,
  estado_nuevo     VARCHAR(20)  NOT NULL,
  resultado        VARCHAR(20)  NOT NULL,   -- SALIO_DE_ATENCION | EN_SEGUIMIENTO
  fecha_evento     DATETIME(6)  NOT NULL,
  fecha_registro   DATETIME(6)  NOT NULL,
  kafka_particion  INT          NOT NULL,
  kafka_offset     BIGINT       NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_historial_event_id (event_id),
  KEY idx_historial_solicitud (solicitud_id)
) ENGINE=InnoDB;

SHOW TABLES;
