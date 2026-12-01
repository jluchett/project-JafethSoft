-- =============================================================================
-- JafethSoft Web - Script Independiente de Verificacion QA/Seguridad (Etapa E1.3)
-- Archivo: database/tests/e1_verify_tc_db.sql
-- Responsable: Agente Independiente de QA y Seguridad (qa-security)
-- Alcance: Verificacion reproducible de TC-DB-01 a TC-DB-06 (alcance PostgreSQL)
--          tras aplicar V1__init_security_and_company.sql y V2__create_caja_menor.sql.
--
-- EJECUCION AUTORIZADA (EXCLUSIVAMENTE CONTRA jafethsoft_test):
--   & "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 `
--       -U jafethsoft_test_user -d jafethsoft_test -v ON_ERROR_STOP=1 `
--       -f database\tests\e1_verify_tc_db.sql
--
-- GARANTIAS DE SEGURIDAD:
--   1. Salvaguarda absoluta: aborta inmediatamente si current_database() <> 'jafethsoft_test'.
--   2. Cero sentencias destructivas de esquema o tabla.
--   3. Toda insercion sintetica (usuarios y caja_menor dummy) corre dentro de
--      BEGIN ... ROLLBACK para dejar jafethsoft_test limpia al finalizar.
--   4. Cero secretos reales ni PII productiva.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 0. SALVAGUARDA ABSOLUTA DE BASE DE DATOS OBJETIVO
-- -----------------------------------------------------------------------------
DO $$
BEGIN
    IF current_database() <> 'jafethsoft_test' THEN
        RAISE EXCEPTION
            'ABORTADO POR SEGURIDAD: este script solo puede ejecutarse en jafethsoft_test (BD actual: %).',
            current_database();
    END IF;

    RAISE NOTICE '[SAFEGUARD OK] Ejecutando verificacion E1.3 en BD: % (usuario: %).',
        current_database(), current_user;
END;
$$;

-- -----------------------------------------------------------------------------
-- 1. TC-DB-01: ESQUEMA, CODIFICACION, ZONA HORARIA, CONSTRAINTS Y SEMILLAS
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    v_encoding        TEXT;
    v_tz              TEXT;
    v_tables          TEXT[];
    v_expected_tables CONSTANT TEXT[] := ARRAY[
        'caja_menor',
        'configuracion_empresa',
        'control_consecutivos',
        'perfiles',
        'usuarios'
    ];
    v_cnt             BIGINT;
    v_has_flyway      BOOLEAN;
BEGIN
    -- 1.1 Codificacion UTF8 y zona horaria America/Bogota
    SELECT pg_encoding_to_char(encoding)
      INTO v_encoding
      FROM pg_database
     WHERE datname = current_database();

    IF v_encoding <> 'UTF8' THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: encoding esperado UTF8, obtenido %.', v_encoding;
    END IF;

    v_tz := current_setting('TimeZone');
    IF v_tz <> 'America/Bogota' THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: TimeZone esperada America/Bogota, obtenida %.', v_tz;
    END IF;

    -- 1.2 Exactamente 5 tablas de dominio en esquema public (excluyendo flyway_schema_history si existe)
    SELECT COALESCE(array_agg(table_name::text ORDER BY table_name), ARRAY[]::text[])
      INTO v_tables
      FROM information_schema.tables
     WHERE table_schema = 'public'
       AND table_type = 'BASE TABLE'
       AND table_name <> 'flyway_schema_history';

    IF v_tables <> v_expected_tables THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: tablas esperadas %, encontradas %.',
            v_expected_tables, v_tables;
    END IF;

    SELECT EXISTS (
        SELECT 1
          FROM information_schema.tables
         WHERE table_schema = 'public'
           AND table_name = 'flyway_schema_history'
    ) INTO v_has_flyway;

    -- 1.3 100% de restricciones validadas (convalidated = TRUE)
    SELECT COUNT(*)
      INTO v_cnt
      FROM pg_constraint c
      JOIN pg_namespace n ON n.oid = c.connamespace
     WHERE n.nspname = 'public'
       AND c.convalidated = FALSE;

    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: existen % restricciones con convalidated = FALSE.', v_cnt;
    END IF;

    -- 1.4 Semillas de perfiles: exactamente 3 roles cerrados (ADR-003)
    SELECT COUNT(*) INTO v_cnt FROM perfiles;
    IF v_cnt <> 3 THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: perfiles esperados = 3, encontrados = %.', v_cnt;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM perfiles
         WHERE codigo = '01' AND nombre = 'ADMINISTRADOR' AND authority = 'ROLE_ADMIN'
    ) OR NOT EXISTS (
        SELECT 1 FROM perfiles
         WHERE codigo = '02' AND nombre = 'CONTADOR' AND authority = 'ROLE_ACCOUNTANT'
    ) OR NOT EXISTS (
        SELECT 1 FROM perfiles
         WHERE codigo = '03' AND nombre = 'VENDEDOR' AND authority = 'ROLE_SELLER'
    ) THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: semillas de perfiles no coinciden con ADR-003.';
    END IF;

    -- 1.5 Semilla singleton de configuracion_empresa: 1 fila generica sin PII productiva
    SELECT COUNT(*) INTO v_cnt FROM configuracion_empresa;
    IF v_cnt <> 1 THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: configuracion_empresa esperada = 1 fila, encontradas = %.', v_cnt;
    END IF;

    IF NOT EXISTS (
        SELECT 1
          FROM configuracion_empresa
         WHERE es_principal = TRUE
           AND nit = '000000000-0'
           AND telefono_principal = '0000000000'
           AND email IS NULL
           AND logo_path IS NULL
           AND firma_autorizado_path IS NULL
           AND formato_papel_egreso = 'CARTA'
           AND formato_papel_cuenta_cobro = 'MEDIA_CARTA'
           AND razon_social ILIKE '%DEMO%'
    ) THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: fila singleton de configuracion_empresa no cumple plantilla generica sin PII.';
    END IF;

    -- 1.6 Semillas temporales de control_consecutivos: 4 tipos (ADR-007 / PD-07)
    SELECT COUNT(*) INTO v_cnt FROM control_consecutivos;
    IF v_cnt <> 4 THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: control_consecutivos esperados = 4, encontrados = %.', v_cnt;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM control_consecutivos
         WHERE tipo_documento = 'CAJA_MENOR' AND ultimo_numero = 0 AND prefijo IS NULL
    ) OR NOT EXISTS (
        SELECT 1 FROM control_consecutivos
         WHERE tipo_documento = 'FACTURA' AND ultimo_numero = 999 AND prefijo IS NULL
    ) OR NOT EXISTS (
        SELECT 1 FROM control_consecutivos
         WHERE tipo_documento = 'CLIENTE' AND ultimo_numero = 999 AND prefijo IS NULL
    ) OR NOT EXISTS (
        SELECT 1 FROM control_consecutivos
         WHERE tipo_documento = 'INGRESO' AND ultimo_numero = 0 AND prefijo = 'EDA'
    ) THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: semillas temporales de control_consecutivos no coinciden con especificacion.';
    END IF;

    -- 1.7 Politica ADR-010: 0 usuarios sembrados en SQL y 0 egresos iniciales
    SELECT COUNT(*) INTO v_cnt FROM usuarios;
    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: tabla usuarios debe iniciar con 0 filas tras V1/V2 (encontradas: %).', v_cnt;
    END IF;

    SELECT COUNT(*) INTO v_cnt FROM caja_menor;
    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'TC-DB-01 FALLO: tabla caja_menor debe iniciar con 0 filas en jafethsoft_test (encontradas: %).', v_cnt;
    END IF;

    RAISE NOTICE '[TC-DB-01 OK] Esquema (5 tablas), UTF8, America/Bogota, 3 perfiles, 1 empresa sin PII, 4 consecutivos temporales y 0 usuarios verificados (flyway_schema_history presente: %).',
        v_has_flyway;
END;
$$;

-- -----------------------------------------------------------------------------
-- 2. TC-DB-06 (ALCANCE CATALOGO POSTGRESQL): TIPOS, IDENTITY, INDICES Y TRIGGER
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    v_cnt             BIGINT;
    v_idx_def         TEXT;
    v_indnatts        SMALLINT;
    v_indnkeyatts     SMALLINT;
    v_has_pred        BOOLEAN;
    v_is_unique       BOOLEAN;
    v_expected_idx    CONSTANT TEXT[] := ARRAY[
        'idx_caja_menor_activos_fecha',
        'idx_caja_menor_anulado_por',
        'idx_caja_menor_created_by',
        'idx_caja_menor_fecha_estado',
        'pk_caja_menor',
        'uq_caja_menor_numero'
    ];
    v_actual_idx      TEXT[];
BEGIN
    -- 2.1 Moneda exacta: caja_menor.valor es NUMERIC(14,2)
    IF NOT EXISTS (
        SELECT 1
          FROM information_schema.columns
         WHERE table_schema = 'public'
           AND table_name = 'caja_menor'
           AND column_name = 'valor'
           AND data_type = 'numeric'
           AND numeric_precision = 14
           AND numeric_scale = 2
           AND is_nullable = 'NO'
    ) THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: caja_menor.valor no es NUMERIC(14,2) NOT NULL.';
    END IF;

    -- 2.2 Cero columnas timestamp without time zone; exactamente 11 columnas TIMESTAMPTZ
    SELECT COUNT(*)
      INTO v_cnt
      FROM information_schema.columns
     WHERE table_schema = 'public'
       AND table_name IN ('perfiles', 'usuarios', 'configuracion_empresa', 'control_consecutivos', 'caja_menor')
       AND data_type = 'timestamp without time zone';

    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: se encontraron % columnas TIMESTAMP sin zona horaria.', v_cnt;
    END IF;

    SELECT COUNT(*)
      INTO v_cnt
      FROM information_schema.columns
     WHERE table_schema = 'public'
       AND table_name IN ('perfiles', 'usuarios', 'configuracion_empresa', 'control_consecutivos', 'caja_menor')
       AND data_type = 'timestamp with time zone';

    IF v_cnt <> 11 THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: columnas TIMESTAMPTZ esperadas = 11, encontradas = %.', v_cnt;
    END IF;

    -- 2.3 PKs subrogadas BIGINT GENERATED ALWAYS AS IDENTITY en las 4 tablas con id
    SELECT COUNT(*)
      INTO v_cnt
      FROM information_schema.columns
     WHERE table_schema = 'public'
       AND table_name IN ('perfiles', 'usuarios', 'configuracion_empresa', 'caja_menor')
       AND column_name = 'id'
       AND data_type = 'bigint'
       AND is_identity = 'YES'
       AND identity_generation = 'ALWAYS';

    IF v_cnt <> 4 THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: PKs BIGINT GENERATED ALWAYS AS IDENTITY esperadas = 4, encontradas = %.', v_cnt;
    END IF;

    -- 2.4 Los 5 indices operativos de caja_menor (+ pk_caja_menor = 6)
    SELECT COALESCE(array_agg(indexname::text ORDER BY indexname), ARRAY[]::text[])
      INTO v_actual_idx
      FROM pg_indexes
     WHERE schemaname = 'public'
       AND tablename = 'caja_menor';

    IF v_actual_idx <> v_expected_idx THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: indices de caja_menor esperados %, encontrados %.',
            v_expected_idx, v_actual_idx;
    END IF;

    -- 2.5 Verificar uq_caja_menor_numero (UNIQUE)
    SELECT i.indisunique
      INTO v_is_unique
      FROM pg_index i
      JOIN pg_class c ON c.oid = i.indexrelid
      JOIN pg_namespace n ON n.oid = c.relnamespace
     WHERE n.nspname = 'public'
       AND c.relname = 'uq_caja_menor_numero';

    IF v_is_unique IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: uq_caja_menor_numero no es UNIQUE.';
    END IF;

    -- 2.6 Verificar idx_caja_menor_fecha_estado (fecha DESC, estado)
    SELECT pg_get_indexdef(c.oid)
      INTO v_idx_def
      FROM pg_class c
      JOIN pg_namespace n ON n.oid = c.relnamespace
     WHERE n.nspname = 'public'
       AND c.relname = 'idx_caja_menor_fecha_estado';

    IF v_idx_def NOT ILIKE '%(fecha DESC, estado)%' THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: idx_caja_menor_fecha_estado no coincide con (fecha DESC, estado): %', v_idx_def;
    END IF;

    -- 2.7 Verificar idx_caja_menor_activos_fecha: parcial WHERE estado = 'ACTIVO' + INCLUDE (valor)
    SELECT i.indnatts, i.indnkeyatts, (i.indpred IS NOT NULL), pg_get_indexdef(c.oid)
      INTO v_indnatts, v_indnkeyatts, v_has_pred, v_idx_def
      FROM pg_index i
      JOIN pg_class c ON c.oid = i.indexrelid
      JOIN pg_namespace n ON n.oid = c.relnamespace
     WHERE n.nspname = 'public'
       AND c.relname = 'idx_caja_menor_activos_fecha';

    IF v_indnatts <> 2
       OR v_indnkeyatts <> 1
       OR v_has_pred IS DISTINCT FROM TRUE
       OR v_idx_def NOT ILIKE '%INCLUDE (valor)%'
       OR v_idx_def NOT ILIKE '%ACTIVO%' THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: idx_caja_menor_activos_fecha no cumple parcial + INCLUDE (valor). Def: %', v_idx_def;
    END IF;

    -- 2.8 Verificar idx_caja_menor_anulado_por: parcial WHERE anulado_por IS NOT NULL
    SELECT (i.indpred IS NOT NULL), pg_get_indexdef(c.oid)
      INTO v_has_pred, v_idx_def
      FROM pg_index i
      JOIN pg_class c ON c.oid = i.indexrelid
      JOIN pg_namespace n ON n.oid = c.relnamespace
     WHERE n.nspname = 'public'
       AND c.relname = 'idx_caja_menor_anulado_por';

    IF v_has_pred IS DISTINCT FROM TRUE OR v_idx_def NOT ILIKE '%anulado_por IS NOT NULL%' THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: idx_caja_menor_anulado_por no es parcial sobre anulado_por IS NOT NULL. Def: %', v_idx_def;
    END IF;

    -- 2.9 Verificar trigger de inmutabilidad activo en caja_menor
    IF NOT EXISTS (
        SELECT 1
          FROM pg_trigger t
          JOIN pg_class c ON c.oid = t.tgrelid
          JOIN pg_namespace n ON n.oid = c.relnamespace
         WHERE n.nspname = 'public'
           AND c.relname = 'caja_menor'
           AND t.tgname = 'trg_caja_menor_proteger_inmutabilidad'
           AND NOT t.tgisinternal
           AND t.tgenabled = 'O'
    ) THEN
        RAISE EXCEPTION 'TC-DB-06 FALLO: trigger trg_caja_menor_proteger_inmutabilidad ausente o deshabilitado.';
    END IF;

    RAISE NOTICE '[TC-DB-06 OK] Catalogo PG verificado: NUMERIC(14,2), 11 TIMESTAMPTZ, 4 BIGINT IDENTITY, 5 indices operativos (incl. parcial + INCLUDE) y trigger activo. (Nota: clean-disabled en YAMLs se verifica en E2).';
END;
$$;

-- -----------------------------------------------------------------------------
-- 3. PRUEBAS TRANSACCIONALES AISLADAS (TC-DB-02, TC-DB-03, TC-DB-04, TC-DB-05)
--    Envueltas en BEGIN ... ROLLBACK para dejar jafethsoft_test limpia.
-- -----------------------------------------------------------------------------
BEGIN;

DO $$
DECLARE
    v_perfil_admin_id  BIGINT;
    v_perfil_seller_id BIGINT;
    v_seller_id        BIGINT;
    v_admin_id         BIGINT;
    v_egreso_id        BIGINT;
    v_egreso_ts        CONSTANT TIMESTAMPTZ := TIMESTAMPTZ '2026-12-01 10:00:00-05';
    v_valor_guardado   NUMERIC(14,2);
    v_estado_actual    VARCHAR(20);
    v_nombre_actual    VARCHAR(255);
    v_dummy_hash       CONSTANT VARCHAR(255) :=
        '{argon2}$argon2id$v=19$m=19456,t=2,p=1$DUMMYTESTSALT00000000$DUMMYTESTHASH00000000000000000000000000000000';
    v_sqlstate         TEXT;
    v_constraint       TEXT;
    v_message          TEXT;
    v_cnt              BIGINT;
BEGIN
    -- Doble salvaguarda dentro de la transaccion de escritura sintetica
    IF current_database() <> 'jafethsoft_test' THEN
        RAISE EXCEPTION 'ABORTADO POR SEGURIDAD: BD actual (%) <> jafethsoft_test.', current_database();
    END IF;

    -- Preparar dos usuarios sinteticos (vendedor y administrador) para las pruebas
    SELECT id INTO STRICT v_perfil_admin_id  FROM perfiles WHERE codigo = '01';
    SELECT id INTO STRICT v_perfil_seller_id FROM perfiles WHERE codigo = '03';

    INSERT INTO usuarios (codigo, nombre, password_hash, perfil_id, activo, must_change_password)
    VALUES ('QA_ADMIN_TMP', 'ADMIN SINTETICO QA', v_dummy_hash, v_perfil_admin_id, TRUE, FALSE)
    RETURNING id INTO v_admin_id;

    INSERT INTO usuarios (codigo, nombre, password_hash, perfil_id, activo, must_change_password, created_by)
    VALUES ('QA_SELLER_TMP', 'VENDEDOR SINTETICO QA', v_dummy_hash, v_perfil_seller_id, TRUE, FALSE, v_admin_id)
    RETURNING id INTO v_seller_id;

    -- =========================================================================
    -- TC-DB-02: CHECK (valor >= 1000.00), limites monetarios y positivos exactos
    -- =========================================================================
    BEGIN
        INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, created_by, created_at)
        VALUES (900001, 'BENEFICIARIO QA', 999.99, 'CONCEPTO QA', v_egreso_ts, 'NOVECIENTOS NOVENTA Y NUEVE PESOS', v_seller_id, v_egreso_ts);
        RAISE EXCEPTION 'TC-DB-02 FALLO: valor = 999.99 debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_valor_minimo' THEN
                RAISE EXCEPTION 'TC-DB-02 FALLO (999.99): esperado 23514/ck_caja_menor_valor_minimo, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, created_by, created_at)
        VALUES (900002, 'BENEFICIARIO QA', 0.00, 'CONCEPTO QA', v_egreso_ts, 'CERO PESOS', v_seller_id, v_egreso_ts);
        RAISE EXCEPTION 'TC-DB-02 FALLO: valor = 0.00 debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_valor_minimo' THEN
                RAISE EXCEPTION 'TC-DB-02 FALLO (0.00): esperado 23514/ck_caja_menor_valor_minimo, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, created_by, created_at)
        VALUES (900003, 'BENEFICIARIO QA', -500.00, 'CONCEPTO QA', v_egreso_ts, 'MENOS QUINIENTOS PESOS', v_seller_id, v_egreso_ts);
        RAISE EXCEPTION 'TC-DB-02 FALLO: valor = -500.00 debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_valor_minimo' THEN
                RAISE EXCEPTION 'TC-DB-02 FALLO (-500.00): esperado 23514/ck_caja_menor_valor_minimo, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, created_by, created_at)
        VALUES (0, 'BENEFICIARIO QA', 1000.00, 'CONCEPTO QA', v_egreso_ts, 'MIL PESOS', v_seller_id, v_egreso_ts);
        RAISE EXCEPTION 'TC-DB-02 FALLO: numero = 0 debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_numero_positivo' THEN
                RAISE EXCEPTION 'TC-DB-02 FALLO (numero=0): esperado 23514/ck_caja_menor_numero_positivo, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO usuarios (codigo, nombre, password_hash, perfil_id)
        VALUES ('QA_BADHASH', 'HASH CORTO', repeat(' ', 64), v_perfil_seller_id);
        RAISE EXCEPTION 'TC-DB-02 FALLO: password_hash solo espacios debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_usuarios_password_hash_min_len' THEN
                RAISE EXCEPTION 'TC-DB-02 FALLO (password_hash): esperado 23514/ck_usuarios_password_hash_min_len, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    -- Limite positivo exacto valor = 1000.00
    INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, created_by, created_at)
    VALUES (900010, 'BENEFICIARIO LIMITE', 1000.00, 'COMPRA PAPELERIA', v_egreso_ts, 'MIL PESOS M/CTE', v_seller_id, v_egreso_ts)
    RETURNING id INTO v_egreso_id;

    -- Valor con decimales 1500.50 conservado intacto en NUMERIC(14,2)
    INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, created_by, created_at)
    VALUES (900011, 'BENEFICIARIO DECIMALES', 1500.50, 'DOMICILIO', v_egreso_ts, 'MIL QUINIENTOS UN PESOS M/CTE', v_seller_id, v_egreso_ts)
    RETURNING valor INTO v_valor_guardado;

    IF v_valor_guardado <> 1500.50 THEN
        RAISE EXCEPTION 'TC-DB-02 FALLO: valor 1500.50 alterado al persistir (guardado: %).', v_valor_guardado;
    END IF;

    RAISE NOTICE '[TC-DB-02 OK] Rechazo 23514 para valor 999.99 / 0 / -500, numero 0 y hash invalido; aceptacion exacta de 1000.00 y 1500.50.';

    -- =========================================================================
    -- TC-DB-03: UNIQUE en caja_menor.numero, usuarios.codigo y singleton empresa
    -- =========================================================================
    BEGIN
        INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, created_by, created_at)
        VALUES (900010, 'OTRO BENEFICIARIO', 2000.00, 'DUPLICADO', v_egreso_ts, 'DOS MIL PESOS M/CTE', v_seller_id, v_egreso_ts);
        RAISE EXCEPTION 'TC-DB-03 FALLO: caja_menor.numero duplicado debio ser rechazado (23505).';
    EXCEPTION
        WHEN unique_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23505' OR v_constraint <> 'uq_caja_menor_numero' THEN
                RAISE EXCEPTION 'TC-DB-03 FALLO (numero): esperado 23505/uq_caja_menor_numero, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO usuarios (codigo, nombre, password_hash, perfil_id)
        VALUES ('QA_SELLER_TMP', 'DUPLICADO', v_dummy_hash, v_perfil_seller_id);
        RAISE EXCEPTION 'TC-DB-03 FALLO: usuarios.codigo duplicado debio ser rechazado (23505).';
    EXCEPTION
        WHEN unique_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23505' OR v_constraint <> 'uq_usuarios_codigo' THEN
                RAISE EXCEPTION 'TC-DB-03 FALLO (usuarios.codigo): esperado 23505/uq_usuarios_codigo, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO configuracion_empresa (
            es_principal, razon_social, nit, regimen_tributario,
            direccion, ciudad, telefono_principal
        ) VALUES (
            TRUE, 'SEGUNDA EMPRESA', '900000001-1', 'REGIMEN PRUEBA',
            'DIRECCION PRUEBA', 'BOGOTA', '3000000001'
        );
        RAISE EXCEPTION 'TC-DB-03 FALLO: segunda fila configuracion_empresa (TRUE) debio fallar (23505).';
    EXCEPTION
        WHEN unique_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23505' OR v_constraint <> 'uq_configuracion_empresa_singleton' THEN
                RAISE EXCEPTION 'TC-DB-03 FALLO (singleton TRUE): esperado 23505/uq_configuracion_empresa_singleton, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO configuracion_empresa (
            es_principal, razon_social, nit, regimen_tributario,
            direccion, ciudad, telefono_principal
        ) VALUES (
            FALSE, 'SEGUNDA EMPRESA', '900000002-2', 'REGIMEN PRUEBA',
            'DIRECCION PRUEBA', 'BOGOTA', '3000000002'
        );
        RAISE EXCEPTION 'TC-DB-03 FALLO: fila configuracion_empresa (FALSE) debio fallar (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_configuracion_empresa_es_principal' THEN
                RAISE EXCEPTION 'TC-DB-03 FALLO (singleton FALSE): esperado 23514/ck_configuracion_empresa_es_principal, obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    RAISE NOTICE '[TC-DB-03 OK] Unicidad 23505 en caja_menor.numero, usuarios.codigo y singleton configuracion_empresa verificada.';

    -- =========================================================================
    -- TC-DB-04: Estados validos, CHECK bidireccional y trigger de inmutabilidad
    -- =========================================================================
    BEGIN
        INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, estado, created_by, created_at)
        VALUES (900020, 'QA', 5000.00, 'QA', v_egreso_ts, 'CINCO MIL PESOS', 'PENDIENTE', v_seller_id, v_egreso_ts);
        RAISE EXCEPTION 'TC-DB-04 FALLO: estado invalido PENDIENTE debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE;
            IF v_sqlstate <> '23514' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (estado invalido): SQLSTATE obtenido %', v_sqlstate;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (
            numero, nombre, valor, concepto, fecha, letras, estado,
            created_by, created_at, anulado_por, anulado_en, motivo_anulacion
        ) VALUES (
            900021, 'QA', 5000.00, 'QA', v_egreso_ts, 'CINCO MIL PESOS', 'ANULADO',
            v_seller_id, v_egreso_ts, NULL, v_egreso_ts + INTERVAL '1 minute', 'Motivo valido'
        );
        RAISE EXCEPTION 'TC-DB-04 FALLO: ANULADO sin anulado_por debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_auditoria_anulacion' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (sin anulado_por): obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (
            numero, nombre, valor, concepto, fecha, letras, estado,
            created_by, created_at, anulado_por, anulado_en, motivo_anulacion
        ) VALUES (
            900022, 'QA', 5000.00, 'QA', v_egreso_ts, 'CINCO MIL PESOS', 'ANULADO',
            v_seller_id, v_egreso_ts, v_admin_id, NULL, 'Motivo valido'
        );
        RAISE EXCEPTION 'TC-DB-04 FALLO: ANULADO sin anulado_en debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_auditoria_anulacion' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (sin anulado_en): obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (
            numero, nombre, valor, concepto, fecha, letras, estado,
            created_by, created_at, anulado_por, anulado_en, motivo_anulacion
        ) VALUES (
            900023, 'QA', 5000.00, 'QA', v_egreso_ts, 'CINCO MIL PESOS', 'ANULADO',
            v_seller_id, v_egreso_ts, v_admin_id, v_egreso_ts + INTERVAL '1 minute', NULL
        );
        RAISE EXCEPTION 'TC-DB-04 FALLO: ANULADO con motivo NULL debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_auditoria_anulacion' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (motivo NULL): obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (
            numero, nombre, valor, concepto, fecha, letras, estado,
            created_by, created_at, anulado_por, anulado_en, motivo_anulacion
        ) VALUES (
            900024, 'QA', 5000.00, 'QA', v_egreso_ts, 'CINCO MIL PESOS', 'ANULADO',
            v_seller_id, v_egreso_ts, v_admin_id, v_egreso_ts + INTERVAL '1 minute', '     '
        );
        RAISE EXCEPTION 'TC-DB-04 FALLO: ANULADO con motivo solo espacios debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_auditoria_anulacion' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (motivo espacios): obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (
            numero, nombre, valor, concepto, fecha, letras, estado,
            created_by, created_at, motivo_anulacion
        ) VALUES (
            900025, 'QA', 5000.00, 'QA', v_egreso_ts, 'CINCO MIL PESOS', 'ACTIVO',
            v_seller_id, v_egreso_ts, 'Motivo ilegal en ACTIVO'
        );
        RAISE EXCEPTION 'TC-DB-04 FALLO: ACTIVO con motivo_anulacion no nulo debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_auditoria_anulacion' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (ACTIVO con motivo): obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    BEGIN
        INSERT INTO caja_menor (
            numero, nombre, valor, concepto, fecha, letras, estado,
            created_by, created_at, anulado_por, anulado_en, motivo_anulacion
        ) VALUES (
            900026, 'QA', 5000.00, 'QA', v_egreso_ts, 'CINCO MIL PESOS', 'ANULADO',
            v_seller_id, v_egreso_ts, v_admin_id, v_egreso_ts - INTERVAL '1 second', 'Fecha anterior'
        );
        RAISE EXCEPTION 'TC-DB-04 FALLO: anulado_en < created_at debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_constraint = CONSTRAINT_NAME;
            IF v_sqlstate <> '23514' OR v_constraint <> 'ck_caja_menor_anulado_en_valido' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (anulado_en < created_at): obtenido %/%', v_sqlstate, v_constraint;
            END IF;
    END;

    -- Trigger de inmutabilidad: intento de UPDATE en los 9 campos originales
    BEGIN
        UPDATE caja_menor SET id = v_egreso_id + 10000 WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.id debio ser rechazado.';
    EXCEPTION
        WHEN SQLSTATE '428C9' OR check_violation THEN
            NULL;
    END;

    BEGIN
        UPDATE caja_menor SET numero = 999999 WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.numero debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE numero): % / %', v_sqlstate, v_message;
            END IF;
    END;

    BEGIN
        UPDATE caja_menor SET nombre = 'NOMBRE ALTERADO' WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.nombre debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE nombre): % / %', v_sqlstate, v_message;
            END IF;
    END;

    BEGIN
        UPDATE caja_menor SET valor = 2000.00 WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.valor debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE valor): % / %', v_sqlstate, v_message;
            END IF;
    END;

    BEGIN
        UPDATE caja_menor SET concepto = 'CONCEPTO ALTERADO' WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.concepto debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE concepto): % / %', v_sqlstate, v_message;
            END IF;
    END;

    BEGIN
        UPDATE caja_menor SET fecha = v_egreso_ts + INTERVAL '1 hour' WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.fecha debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE fecha): % / %', v_sqlstate, v_message;
            END IF;
    END;

    BEGIN
        UPDATE caja_menor SET letras = 'LETRAS ALTERADAS' WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.letras debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE letras): % / %', v_sqlstate, v_message;
            END IF;
    END;

    BEGIN
        UPDATE caja_menor SET created_by = v_admin_id WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.created_by debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE created_by): % / %', v_sqlstate, v_message;
            END IF;
    END;

    BEGIN
        UPDATE caja_menor SET created_at = v_egreso_ts + INTERVAL '1 second' WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: UPDATE sobre caja_menor.created_at debio ser rechazado (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%inmutables%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (UPDATE created_at): % / %', v_sqlstate, v_message;
            END IF;
    END;

    -- Transicion legitima ACTIVO -> ANULADO
    UPDATE caja_menor
       SET estado           = 'ANULADO',
           anulado_por      = v_admin_id,
           anulado_en       = v_egreso_ts + INTERVAL '5 minutes',
           motivo_anulacion = 'Error de digitacion verificado en prueba QA'
     WHERE id = v_egreso_id;

    SELECT estado, nombre, valor
      INTO STRICT v_estado_actual, v_nombre_actual, v_valor_guardado
      FROM caja_menor
     WHERE id = v_egreso_id;

    IF v_estado_actual <> 'ANULADO'
       OR v_nombre_actual <> 'BENEFICIARIO LIMITE'
       OR v_valor_guardado <> 1000.00 THEN
        RAISE EXCEPTION 'TC-DB-04 FALLO: transicion ACTIVO -> ANULADO altero datos inesperadamente.';
    END IF;

    -- Reactivacion ANULADO -> ACTIVO rechazada
    BEGIN
        UPDATE caja_menor
           SET estado           = 'ACTIVO',
               anulado_por      = NULL,
               anulado_en       = NULL,
               motivo_anulacion = NULL
         WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: reactivacion ANULADO -> ACTIVO debio ser rechazada (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%ANULADO%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (reactivacion): % / %', v_sqlstate, v_message;
            END IF;
    END;

    -- Re-anulacion / alteracion de auditoria rechazada
    BEGIN
        UPDATE caja_menor
           SET motivo_anulacion = 'Intento de reescribir motivo de auditoria'
         WHERE id = v_egreso_id;
        RAISE EXCEPTION 'TC-DB-04 FALLO: modificacion posterior de auditoria en ANULADO debio ser rechazada (23514).';
    EXCEPTION
        WHEN check_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE, v_message = MESSAGE_TEXT;
            IF v_sqlstate <> '23514' OR v_message NOT ILIKE '%ANULADO%' THEN
                RAISE EXCEPTION 'TC-DB-04 FALLO (re-anulacion): % / %', v_sqlstate, v_message;
            END IF;
    END;

    RAISE NOTICE '[TC-DB-04 OK] Estados, CHECK bidireccional, anulado_en >= created_at, inmutabilidad de 9 campos y bloqueo ANULADO -> ACTIVO verificados.';

    -- =========================================================================
    -- TC-DB-05: ON DELETE RESTRICT (23503) y CERO ON DELETE CASCADE en catalogo
    -- =========================================================================
    BEGIN
        DELETE FROM usuarios WHERE id = v_seller_id;
        RAISE EXCEPTION 'TC-DB-05 FALLO: DELETE FROM usuarios (referenciado en created_by) debio ser rechazado (23503).';
    EXCEPTION
        WHEN foreign_key_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE;
            IF v_sqlstate <> '23503' THEN
                RAISE EXCEPTION 'TC-DB-05 FALLO (created_by): SQLSTATE obtenido %', v_sqlstate;
            END IF;
    END;

    BEGIN
        DELETE FROM usuarios WHERE id = v_admin_id;
        RAISE EXCEPTION 'TC-DB-05 FALLO: DELETE FROM usuarios (referenciado en anulado_por) debio ser rechazado (23503).';
    EXCEPTION
        WHEN foreign_key_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE;
            IF v_sqlstate <> '23503' THEN
                RAISE EXCEPTION 'TC-DB-05 FALLO (anulado_por): SQLSTATE obtenido %', v_sqlstate;
            END IF;
    END;

    BEGIN
        DELETE FROM perfiles WHERE id = v_perfil_seller_id;
        RAISE EXCEPTION 'TC-DB-05 FALLO: DELETE FROM perfiles referenciado debio ser rechazado (23503).';
    EXCEPTION
        WHEN foreign_key_violation THEN
            GET STACKED DIAGNOSTICS v_sqlstate = RETURNED_SQLSTATE;
            IF v_sqlstate <> '23503' THEN
                RAISE EXCEPTION 'TC-DB-05 FALLO (perfil_id): SQLSTATE obtenido %', v_sqlstate;
            END IF;
    END;

    SELECT COUNT(*)
      INTO v_cnt
      FROM pg_constraint c
      JOIN pg_namespace n ON n.oid = c.connamespace
     WHERE n.nspname = 'public'
       AND c.contype = 'f'
       AND c.confdeltype = 'c';

    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'TC-DB-05 FALLO: se encontraron % FKs con ON DELETE CASCADE (confdeltype = c).', v_cnt;
    END IF;

    SELECT COUNT(*)
      INTO v_cnt
      FROM pg_constraint c
      JOIN pg_namespace n ON n.oid = c.connamespace
     WHERE n.nspname = 'public'
       AND c.contype = 'f'
       AND c.confdeltype <> 'r';

    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'TC-DB-05 FALLO: se encontraron % FKs sin ON DELETE RESTRICT (confdeltype <> r).', v_cnt;
    END IF;

    SELECT COUNT(*)
      INTO v_cnt
      FROM pg_constraint c
      JOIN pg_namespace n ON n.oid = c.connamespace
     WHERE n.nspname = 'public'
       AND c.contype = 'f'
       AND c.confdeltype = 'r';

    IF v_cnt <> 6 THEN
        RAISE EXCEPTION 'TC-DB-05 FALLO: FKs esperadas con ON DELETE RESTRICT = 6, encontradas = %.', v_cnt;
    END IF;

    RAISE NOTICE '[TC-DB-05 OK] DELETE referenciado rechazado (23503) y 6/6 FKs con ON DELETE RESTRICT (0 CASCADE).';
END;
$$;

-- Reversion obligatoria de todos los datos sinteticos de prueba
ROLLBACK;

-- -----------------------------------------------------------------------------
-- 4. VERIFICACION POST-ROLLBACK (LIMPIEZA DETERMINISTA DE jafethsoft_test)
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    v_users BIGINT;
    v_caja  BIGINT;
BEGIN
    SELECT COUNT(*) INTO v_users FROM usuarios;
    SELECT COUNT(*) INTO v_caja  FROM caja_menor;

    IF v_users <> 0 OR v_caja <> 0 THEN
        RAISE EXCEPTION 'LIMPIEZA FALLO: tras ROLLBACK quedaron filas residuales (usuarios=%, caja_menor=%).',
            v_users, v_caja;
    END IF;

    RAISE NOTICE '[VERIFICACION E1.3 COMPLETADA] TC-DB-01..06 (alcance PostgreSQL) superados al 100%% en jafethsoft_test. BD intacta tras ROLLBACK.';
END;
$$;
