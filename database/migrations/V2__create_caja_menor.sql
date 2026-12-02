-- =============================================================================
-- JafethSoft Web - Migracion Flyway V2
-- Alcance: Modulo vertical de Caja Menor / Egresos (caja_menor) con inmutabilidad
--          operativa, auditoria bidireccional de anulacion e indices optimos
--          para consulta diaria y Cierre Diario (Ola 4).
-- Motor objetivo: PostgreSQL 16.3 (UTF8, zona horaria America/Bogota)
-- Referencias: postgresql-target-model.md, ADR-002, ADR-003, ADR-007, ADR-008
-- Nota sobre DELETE:
--   NO se define trigger BEFORE DELETE bloqueante para permitir la limpieza
--   determinista entre casos de prueba en jafethsoft_test (test-plan.md).
--   La prohibicion operativa de borrado se exige en API/servicio (sin endpoint
--   DELETE) y mediante privilegios minimos de rol de BD en produccion.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Tabla: caja_menor (reemplaza cajamenor de Access)
-- -----------------------------------------------------------------------------
CREATE TABLE caja_menor (
    id               BIGINT GENERATED ALWAYS AS IDENTITY NOT NULL,
    numero           BIGINT        NOT NULL,
    nombre           VARCHAR(255)  NOT NULL,
    valor            NUMERIC(14,2) NOT NULL,
    concepto         VARCHAR(255)  NOT NULL,
    fecha            TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    letras           VARCHAR(255)  NOT NULL,
    estado           VARCHAR(20)   NOT NULL DEFAULT 'ACTIVO',
    created_by       BIGINT        NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    anulado_por      BIGINT        NULL,
    anulado_en       TIMESTAMPTZ   NULL,
    motivo_anulacion VARCHAR(500)  NULL,

    CONSTRAINT pk_caja_menor PRIMARY KEY (id),
    CONSTRAINT uq_caja_menor_numero UNIQUE (numero),
    CONSTRAINT fk_caja_menor_created_by FOREIGN KEY (created_by)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_caja_menor_anulado_por FOREIGN KEY (anulado_por)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT ck_caja_menor_numero_positivo CHECK (
        numero > 0
    ),
    CONSTRAINT ck_caja_menor_nombre_not_blank CHECK (
        length(trim(nombre)) > 0
    ),
    CONSTRAINT ck_caja_menor_valor_minimo CHECK (
        valor >= 1000.00
    ),
    CONSTRAINT ck_caja_menor_concepto_not_blank CHECK (
        length(trim(concepto)) > 0
    ),
    CONSTRAINT ck_caja_menor_letras_not_blank CHECK (
        length(trim(letras)) > 0
    ),
    CONSTRAINT ck_caja_menor_estado_valido CHECK (
        estado IN ('ACTIVO', 'ANULADO')
    ),
    CONSTRAINT ck_caja_menor_anulado_en_valido CHECK (
        anulado_en IS NULL OR anulado_en >= created_at
    ),
    CONSTRAINT ck_caja_menor_auditoria_anulacion CHECK (
        (
            estado = 'ACTIVO'
            AND anulado_por IS NULL
            AND anulado_en IS NULL
            AND motivo_anulacion IS NULL
        )
        OR
        (
            estado = 'ANULADO'
            AND anulado_por IS NOT NULL
            AND anulado_en IS NOT NULL
            AND motivo_anulacion IS NOT NULL
            AND length(trim(motivo_anulacion)) > 0
        )
    )
);

COMMENT ON TABLE caja_menor IS 'Egresos inmutables de Caja Menor en COP (NUMERIC(14,2), minimo $1.000 COP) con anulacion auditada exclusiva de Administrador (ADR-003, ADR-008).';

-- -----------------------------------------------------------------------------
-- 2. Indices optimos (Ola 1 + Index-Only Scan para Cierre Diario Ola 4)
--    Nota: uq_caja_menor_numero ya respalda busquedas exactas por numero.
-- -----------------------------------------------------------------------------
CREATE INDEX idx_caja_menor_fecha_estado
    ON caja_menor (fecha DESC, estado);

CREATE INDEX idx_caja_menor_activos_fecha
    ON caja_menor (fecha)
    INCLUDE (valor)
    WHERE estado = 'ACTIVO';

CREATE INDEX idx_caja_menor_created_by
    ON caja_menor (created_by);

CREATE INDEX idx_caja_menor_anulado_por
    ON caja_menor (anulado_por)
    WHERE anulado_por IS NOT NULL;

-- -----------------------------------------------------------------------------
-- 3. Proteccion de inmutabilidad en UPDATE (ADR-003)
--    * Permite exclusivamente la transicion legitima ACTIVO -> ANULADO
--      conservando intactos los 9 campos originales.
--    * Bloquea cualquier modificacion de campos originales inmutables.
--    * Bloquea reactivacion (ANULADO -> ACTIVO), re-anulacion o edicion de
--      auditoria una vez el egreso esta en estado ANULADO.
--    * Delega validaciones de estado invalido o auditoria incompleta a las
--      restricciones CHECK nativas (SQLSTATE 23514 con nombre de constraint).
-- -----------------------------------------------------------------------------
CREATE FUNCTION fn_caja_menor_proteger_inmutabilidad()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.id IS DISTINCT FROM OLD.id
        OR NEW.numero IS DISTINCT FROM OLD.numero
        OR NEW.nombre IS DISTINCT FROM OLD.nombre
        OR NEW.valor IS DISTINCT FROM OLD.valor
        OR NEW.concepto IS DISTINCT FROM OLD.concepto
        OR NEW.fecha IS DISTINCT FROM OLD.fecha
        OR NEW.letras IS DISTINCT FROM OLD.letras
        OR NEW.created_by IS DISTINCT FROM OLD.created_by
        OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION
            'Operacion rechazada: los campos originales de caja_menor son inmutables (ADR-003).'
            USING ERRCODE = 'check_violation';
    END IF;

    IF OLD.estado = 'ANULADO' THEN
        RAISE EXCEPTION
            'Operacion rechazada: un egreso en estado ANULADO no puede reactivarse ni volver a modificarse (ADR-003).'
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_caja_menor_proteger_inmutabilidad
    BEFORE UPDATE ON caja_menor
    FOR EACH ROW
    EXECUTE FUNCTION fn_caja_menor_proteger_inmutabilidad();
