-- Toma de inventario fisica (PostgreSQL).
--
-- Flujo: se crea la toma para un deposito (se guarda una foto del stock del sistema), se cargan los
-- conteos, y al cerrarla se generan los ajustes de stock (ENTRADA / SALIDA) por las diferencias.
-- Se puede ejecutar mas de una vez (IF NOT EXISTS).
--   psql -h <host> -U postgres -d <base> -f toma-inventario.sql

CREATE TABLE IF NOT EXISTS public.tomas_inventario (
    id              bigserial PRIMARY KEY,
    fecha           timestamp    NOT NULL DEFAULT now(),
    deposito_id     bigint       NOT NULL,
    usuario_id      bigint,
    obs             varchar(255),
    filtro          varchar(255),                       -- descripcion del filtro usado al crear la toma
    situacion       varchar(20)  NOT NULL DEFAULT 'ABIERTA', -- ABIERTA, CERRADA, ANULADA
    fecha_cierre    timestamp,
    usuario_cierre  bigint,
    ajuste_entrada_id bigint,                           -- ajuste_stock generado al cerrar (sobrantes)
    ajuste_salida_id  bigint                            -- ajuste_stock generado al cerrar (faltantes)
);

CREATE TABLE IF NOT EXISTS public.toma_inventario_detalles (
    toma_id         bigint       NOT NULL REFERENCES public.tomas_inventario (id) ON DELETE CASCADE,
    producto_id     bigint       NOT NULL,
    producto        varchar(255),
    stock_sistema   double precision NOT NULL DEFAULT 0, -- foto del stock al crear la toma
    cantidad_contada double precision,                   -- NULL = todavia no contado
    costo           double precision,
    fecha_conteo    timestamp,
    PRIMARY KEY (toma_id, producto_id)
);

CREATE INDEX IF NOT EXISTS idx_tomas_inventario_situacion ON public.tomas_inventario (situacion);
