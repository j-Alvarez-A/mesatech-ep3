-- =========================================================
-- EP3 · RDS Catalogo (mesatech-rds-catalogo) - base catalogo_db
-- Tabla del consumidor Kafka de mesatech.prioridad.nombre (grupo-revision-prioridad).
-- Ejecutar desde la EC2 A con el usuario maestro:
--   mysql -h <ENDPOINT_RDS_CATALOGO> -u admin -p < 03_ep3_rds_catalogo.sql
-- catalogo_app ya tiene SELECT/INSERT/UPDATE/DELETE sobre catalogo_db.* (no requiere cambios).
-- =========================================================
USE catalogo_db;

CREATE TABLE IF NOT EXISTS revision_prioridad (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  event_id         VARCHAR(36)  NOT NULL,
  prioridad_id     BIGINT       NOT NULL,
  nombre_anterior  VARCHAR(50)  NOT NULL,
  nombre_nuevo     VARCHAR(50)  NOT NULL,
  resultado        VARCHAR(20)  NOT NULL,   -- REQUIERE_REVISION | CORRECCION_FORMATO
  fecha_evento     DATETIME(6)  NOT NULL,   -- UTC
  fecha_registro   DATETIME(6)  NOT NULL,   -- UTC
  kafka_particion  INT          NOT NULL,
  kafka_offset     BIGINT       NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_revision_event_id (event_id),          -- idempotencia: un evento = una fila
  KEY idx_revision_prioridad (prioridad_id)
) ENGINE=InnoDB;

SHOW TABLES;
DESCRIBE revision_prioridad;
