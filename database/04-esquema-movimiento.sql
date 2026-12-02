USE bd_movimiento;
CREATE TABLE IF NOT EXISTS movimiento (
  id BIGINT NOT NULL AUTO_INCREMENT,
  producto_id BIGINT NOT NULL,
  tipo VARCHAR(10) NOT NULL,
  cantidad INT NOT NULL,
  fecha DATETIME NOT NULL,
  observacion VARCHAR(255) NULL,
  anulado BOOLEAN NOT NULL DEFAULT FALSE,
  PRIMARY KEY (id),
  CONSTRAINT ck_movimiento_cantidad CHECK (cantidad > 0),
  CONSTRAINT ck_movimiento_tipo CHECK (tipo IN ('ENTRADA', 'SALIDA')),
  INDEX idx_movimiento_producto_fecha (producto_id, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Actualiza instalaciones importadas desde la Evaluación 03.
SET @sql_anulado = IF(
  EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'movimiento' AND COLUMN_NAME = 'anulado'
  ),
  'DO 0',
  'ALTER TABLE movimiento ADD COLUMN anulado BOOLEAN NOT NULL DEFAULT FALSE'
);
PREPARE agregar_anulado FROM @sql_anulado;
EXECUTE agregar_anulado;
DEALLOCATE PREPARE agregar_anulado;

CREATE TABLE IF NOT EXISTS producto_saldo (
  producto_id BIGINT NOT NULL,
  PRIMARY KEY (producto_id)
) ENGINE=InnoDB;
