-- =========================================================
-- RDS Solicitudes (mesatech-rds-solicitudes) - base solicitudes_db
-- Ejecutar desde la EC2 B conectado como admin:
--   mysql -h <ENDPOINT_RDS_SOLICITUDES> -u admin -p < 02_rds_solicitudes.sql
-- =========================================================
CREATE DATABASE IF NOT EXISTS solicitudes_db
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE solicitudes_db;

-- Copia local de categorias recibidas por RabbitMQ (duenio: microservicio Solicitudes)
-- categoria_id es el id ORIGINAL de Catalogo (no autogenerado): relaciona copia y origen.
CREATE TABLE IF NOT EXISTS categoria_local (
  categoria_id    BIGINT       NOT NULL,
  nombre          VARCHAR(100) NOT NULL,
  event_id        VARCHAR(36)  NOT NULL,          -- eventId del mensaje que la creo
  fecha_evento    DATETIME(6)  NOT NULL,          -- fechaEvento del mensaje
  fecha_recepcion DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (categoria_id)
) ENGINE=InnoDB;

-- Solicitudes de soporte (continuidad EP1) + referencia a la categoria local
CREATE TABLE IF NOT EXISTS solicitudes (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  titulo              VARCHAR(255) NOT NULL,
  descripcion         TEXT,
  categoria_id        BIGINT       NULL,
  categoria           VARCHAR(100) NULL,          -- nombre (se mantiene por compatibilidad con EP1)
  prioridad           VARCHAR(50)  NULL,
  usuario_solicitante VARCHAR(255) NULL,
  estado              VARCHAR(20)  NOT NULL DEFAULT 'CREADA',
  fecha_creacion      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  CONSTRAINT fk_solicitud_categoria_local
    FOREIGN KEY (categoria_id) REFERENCES categoria_local (categoria_id)
) ENGINE=InnoDB;

-- Usuario de aplicacion: solo DML sobre su propia base
-- Reemplazar CAMBIAR_PASSWORD antes de ejecutar. No subir este archivo con la password real.
CREATE USER IF NOT EXISTS 'solicitudes_app'@'%' IDENTIFIED BY 'CAMBIAR_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON solicitudes_db.* TO 'solicitudes_app'@'%';
FLUSH PRIVILEGES;

-- Verificacion
SHOW TABLES;
DESCRIBE categoria_local;
DESCRIBE solicitudes;
SHOW GRANTS FOR 'solicitudes_app'@'%';
