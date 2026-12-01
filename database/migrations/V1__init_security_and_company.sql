-- =============================================================================
-- JafethSoft Web - Migracion Flyway V1
-- Alcance: Plataforma base de seguridad (perfiles, usuarios), configuracion
--          del emisor (configuracion_empresa) y control atomico de consecutivos
--          (control_consecutivos).
-- Motor objetivo: PostgreSQL 16.3 (UTF8, zona horaria America/Bogota)
-- Referencias: postgresql-target-model.md, ADR-002, ADR-003, ADR-007, ADR-010
-- Politicas obligatorias:
--   * 100% FKs con ON DELETE RESTRICT (cero ON DELETE CASCADE).
--   * CERO usuarios, hashes o contrasenas en SQL (AdminBootstrapRunner / ADR-010).
--   * Semillas de control_consecutivos son TEMPORALES para dev/test (PD-07).
--   * Sin DDL destructivo (sin DROP DATABASE / DROP SCHEMA / DROP TABLE).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Tabla: perfiles (catalogo cerrado de roles confirmados - ADR-003)
-- -----------------------------------------------------------------------------
CREATE TABLE perfiles (
    id          BIGINT GENERATED ALWAYS AS IDENTITY NOT NULL,
    codigo      VARCHAR(10)  NOT NULL,
    nombre      VARCHAR(50)  NOT NULL,
    authority   VARCHAR(30)  NOT NULL,
    descripcion VARCHAR(255) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_perfiles PRIMARY KEY (id),
    CONSTRAINT uq_perfiles_codigo UNIQUE (codigo),
    CONSTRAINT uq_perfiles_nombre UNIQUE (nombre),
    CONSTRAINT uq_perfiles_authority UNIQUE (authority),
    CONSTRAINT ck_perfiles_codigo_formato CHECK (
        codigo = trim(codigo) AND length(codigo) > 0
    ),
    CONSTRAINT ck_perfiles_nombre_not_blank CHECK (
        length(trim(nombre)) > 0
    ),
    CONSTRAINT ck_perfiles_authority_prefijo CHECK (
        authority LIKE 'ROLE\_%' ESCAPE '\'
        AND authority = trim(authority)
        AND length(authority) > 5
    ),
    CONSTRAINT ck_perfiles_descripcion_not_blank CHECK (
        length(trim(descripcion)) > 0
    )
);

COMMENT ON TABLE perfiles IS 'Catalogo cerrado de roles operativos (ADR-003): Administrador, Contador y Vendedor.';

-- -----------------------------------------------------------------------------
-- 2. Tabla: usuarios (identidades autenticables y control de bloqueo - ADR-010)
-- -----------------------------------------------------------------------------
CREATE TABLE usuarios (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY NOT NULL,
    codigo                VARCHAR(20)  NOT NULL,
    nombre                VARCHAR(100) NOT NULL,
    password_hash         VARCHAR(255) NOT NULL,
    perfil_id             BIGINT       NOT NULL,
    activo                BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password  BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_login_attempts SMALLINT     NOT NULL DEFAULT 0,
    locked_until          TIMESTAMPTZ  NULL,
    last_login_at         TIMESTAMPTZ  NULL,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by            BIGINT       NULL,
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_by            BIGINT       NULL,

    CONSTRAINT pk_usuarios PRIMARY KEY (id),
    CONSTRAINT uq_usuarios_codigo UNIQUE (codigo),
    CONSTRAINT fk_usuarios_perfil_id FOREIGN KEY (perfil_id)
        REFERENCES perfiles (id) ON DELETE RESTRICT,
    CONSTRAINT fk_usuarios_created_by FOREIGN KEY (created_by)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_usuarios_updated_by FOREIGN KEY (updated_by)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT ck_usuarios_codigo_formato CHECK (
        codigo = trim(codigo) AND length(codigo) > 0
    ),
    CONSTRAINT ck_usuarios_nombre_not_blank CHECK (
        length(trim(nombre)) > 0
    ),
    CONSTRAINT ck_usuarios_password_hash_min_len CHECK (
        length(trim(password_hash)) >= 60
    ),
    CONSTRAINT ck_usuarios_failed_login_attempts_no_negativo CHECK (
        failed_login_attempts >= 0
    )
);

CREATE INDEX idx_usuarios_perfil_id
    ON usuarios (perfil_id);

CREATE INDEX idx_usuarios_activo
    ON usuarios (activo)
    WHERE activo = TRUE;

COMMENT ON TABLE usuarios IS 'Identidades autenticables con hash DelegatingPasswordEncoder/Argon2id y bloqueo temporal por fuerza bruta (ADR-010). Sin semillas en SQL.';

-- -----------------------------------------------------------------------------
-- 3. Tabla: configuracion_empresa (singleton del emisor para PDFs - ADR-004)
-- -----------------------------------------------------------------------------
CREATE TABLE configuracion_empresa (
    id                         BIGINT GENERATED ALWAYS AS IDENTITY NOT NULL,
    es_principal               BOOLEAN      NOT NULL DEFAULT TRUE,
    razon_social               VARCHAR(150) NOT NULL,
    nombre_comercial           VARCHAR(150) NULL,
    nit                        VARCHAR(30)  NOT NULL,
    regimen_tributario         VARCHAR(100) NOT NULL,
    direccion                  VARCHAR(200) NOT NULL,
    ciudad                     VARCHAR(80)  NOT NULL,
    telefono_principal         VARCHAR(30)  NOT NULL,
    telefono_secundario        VARCHAR(30)  NULL,
    email                      VARCHAR(120) NULL,
    leyenda_legal_cuenta_cobro VARCHAR(500) NULL,
    logo_path                  VARCHAR(255) NULL,
    firma_autorizado_path      VARCHAR(255) NULL,
    formato_papel_egreso       VARCHAR(30)  NOT NULL DEFAULT 'CARTA',
    formato_papel_cuenta_cobro VARCHAR(30)  NOT NULL DEFAULT 'MEDIA_CARTA',
    created_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_by                 BIGINT       NULL,

    CONSTRAINT pk_configuracion_empresa PRIMARY KEY (id),
    CONSTRAINT uq_configuracion_empresa_singleton UNIQUE (es_principal),
    CONSTRAINT fk_configuracion_empresa_updated_by FOREIGN KEY (updated_by)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT ck_configuracion_empresa_es_principal CHECK (
        es_principal = TRUE
    ),
    CONSTRAINT ck_configuracion_empresa_razon_social_not_blank CHECK (
        length(trim(razon_social)) > 0
    ),
    CONSTRAINT ck_configuracion_empresa_nit_not_blank CHECK (
        length(trim(nit)) > 0
    ),
    CONSTRAINT ck_configuracion_empresa_regimen_tributario_not_blank CHECK (
        length(trim(regimen_tributario)) > 0
    ),
    CONSTRAINT ck_configuracion_empresa_direccion_not_blank CHECK (
        length(trim(direccion)) > 0
    ),
    CONSTRAINT ck_configuracion_empresa_ciudad_not_blank CHECK (
        length(trim(ciudad)) > 0
    ),
    CONSTRAINT ck_configuracion_empresa_telefono_principal_not_blank CHECK (
        length(trim(telefono_principal)) > 0
    ),
    CONSTRAINT ck_configuracion_empresa_formato_papel_egreso CHECK (
        formato_papel_egreso IN ('CARTA', 'MEDIA_CARTA', 'TIRILLA')
    ),
    CONSTRAINT ck_configuracion_empresa_formato_papel_cuenta_cobro CHECK (
        formato_papel_cuenta_cobro IN ('CARTA', 'MEDIA_CARTA')
    )
);

COMMENT ON TABLE configuracion_empresa IS 'Registro singleton (1 unica fila) con datos parametrizables del emisor para reportes PDF.';

-- -----------------------------------------------------------------------------
-- 4. Tabla: control_consecutivos (numeracion atomica SELECT FOR UPDATE - ADR-007)
-- -----------------------------------------------------------------------------
CREATE TABLE control_consecutivos (
    tipo_documento VARCHAR(30)  NOT NULL,
    ultimo_numero  BIGINT       NOT NULL,
    prefijo        VARCHAR(10)  NULL,
    descripcion    VARCHAR(120) NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_control_consecutivos PRIMARY KEY (tipo_documento),
    CONSTRAINT ck_control_consecutivos_tipo_documento CHECK (
        tipo_documento IN ('CAJA_MENOR', 'FACTURA', 'CLIENTE', 'INGRESO')
    ),
    CONSTRAINT ck_control_consecutivos_ultimo_numero_no_negativo CHECK (
        ultimo_numero >= 0
    ),
    CONSTRAINT ck_control_consecutivos_prefijo_formato CHECK (
        prefijo IS NULL OR (prefijo = trim(prefijo) AND length(prefijo) > 0)
    ),
    CONSTRAINT ck_control_consecutivos_descripcion_not_blank CHECK (
        length(trim(descripcion)) > 0
    )
);

COMMENT ON TABLE control_consecutivos IS 'Control transaccional de consecutivos con bloqueo pesimista SELECT ... FOR UPDATE (ADR-007).';

-- =============================================================================
-- SEMILLAS INICIALES CONTROLADAS (IDEMPOTENTES, SIN PII NI CREDENCIALES)
-- =============================================================================

-- 1) Perfiles cerrados confirmados (ADR-003)
INSERT INTO perfiles (codigo, nombre, authority, descripcion)
VALUES
    ('01', 'ADMINISTRADOR', 'ROLE_ADMIN', 'Acceso total: consultar, crear y anular operaciones; administrar usuarios y configuracion'),
    ('02', 'CONTADOR', 'ROLE_ACCOUNTANT', 'Acceso exclusivo de consulta sobre operaciones, cartera y reportes'),
    ('03', 'VENDEDOR', 'ROLE_SELLER', 'Consultar operaciones y crear facturas, egresos y abonos; sin anulacion ni administracion de usuarios')
ON CONFLICT (codigo) DO NOTHING;

-- 2) Politica ADR-010: NO insertar filas en usuarios ni contrasenas/hashes en SQL.
--    El Administrador inicial se crea exclusivamente mediante AdminBootstrapRunner
--    leyendo variables de entorno (APP_BOOTSTRAP_ADMIN_*).

-- 3) Configuracion singleton generica del emisor sin PII productiva
INSERT INTO configuracion_empresa (
    es_principal,
    razon_social,
    nombre_comercial,
    nit,
    regimen_tributario,
    direccion,
    ciudad,
    telefono_principal,
    telefono_secundario,
    email,
    leyenda_legal_cuenta_cobro,
    logo_path,
    firma_autorizado_path,
    formato_papel_egreso,
    formato_papel_cuenta_cobro
)
VALUES (
    TRUE,
    'EMPRESA DEMO JAFETHSOFT (CONFIGURAR ANTES DE PRODUCCION)',
    'JAFETHSOFT DEMO',
    '000000000-0',
    'REGIMEN NO CONFIGURADO',
    'DIRECCION POR CONFIGURAR',
    'CIUDAD POR CONFIGURAR',
    '0000000000',
    NULL,
    NULL,
    NULL,
    NULL,
    NULL,
    'CARTA',
    'MEDIA_CARTA'
)
ON CONFLICT (es_principal) DO NOTHING;

-- 4) Semillas TEMPORALES de control_consecutivos para entornos dev/test.
--    IMPORTANTE (ADR-007 / PD-07): Estos valores son estrictamente TEMPORALES
--    para desarrollo y pruebas automatizadas. Los numeros iniciales definitivos
--    de produccion seran proporcionados por el propietario cuando la aplicacion
--    este completamente funcional y se aplicaran mediante procedimiento auditado
--    antes de la puesta en produccion.
INSERT INTO control_consecutivos (tipo_documento, ultimo_numero, prefijo, descripcion)
VALUES
    ('CAJA_MENOR', 0, NULL, 'Consecutivo de recibos de egresos de Caja Menor (semilla temporal dev/test - PD-07)'),
    ('FACTURA', 999, NULL, 'Consecutivo de cuentas de cobro / facturas (semilla temporal dev/test - PD-07)'),
    ('CLIENTE', 999, NULL, 'Consecutivo interno de codigos de clientes (semilla temporal dev/test - PD-07)'),
    ('INGRESO', 0, 'EDA', 'Consecutivo de comprobantes de ingreso de mercancia (semilla temporal dev/test - PD-07)')
ON CONFLICT (tipo_documento) DO NOTHING;
