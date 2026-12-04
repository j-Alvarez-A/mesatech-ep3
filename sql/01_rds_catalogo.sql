-- =========================================================
-- RDS Catalogo (mesatech-rds-catalogo) - base catalogo_db
-- Ejecutar desde la EC2 A conectado como admin:
--   mysql -h <ENDPOINT_RDS_CATALOGO> -u admin -p < 01_rds_catalogo.sql
-- =========================================================
CREATE DATABASE IF NOT EXISTS catalogo_db
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE catalogo_db;

-- Categorias y prioridades originales del catalogo (duenio: microservicio Catalogo)
CREATE TABLE IF NOT EXISTS catalogo (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  nombre         VARCHAR(100) NOT NULL,
  tipo           VARCHAR(20)  NOT NULL,          -- CATEGORIA | PRIORIDAD
  fecha_creacion DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_catalogo_nombre_tipo (nombre, tipo)
) ENGINE=InnoDB;

-- Usuario de aplicacion: solo DML sobre su propia base (sin privilegios administrativos)
-- Reemplazar CAMBIAR_PASSWORD antes de ejecutar. No subir este archivo con la password real.
CREATE USER IF NOT EXISTS 'catalogo_app'@'%' IDENTIFIED BY 'CAMBIAR_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON catalogo_db.* TO 'catalogo_app'@'%';
FLUSH PRIVILEGES;

-- Datos iniciales (prioridades; las categorias se crean desde React para probar el evento)
INSERT IGNORE INTO catalogo (nombre, tipo) VALUES
  ('BAJA', 'PRIORIDAD'), ('MEDIA', 'PRIORIDAD'), ('ALTA', 'PRIORIDAD');

-- Verificacion
SHOW TABLES;
SELECT * FROM catalogo;
SHOW GRANTS FOR 'catalogo_app'@'%';
