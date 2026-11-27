-- Padron de RUC de la DNIT (ex SET), descargado de
-- https://www.dnit.gov.py/web/portal-institucional/listado-de-ruc-con-sus-equivalencias
-- Lo carga el backend: POST /api/padron-ruc/actualizar (o la tarea mensual).
-- Se reemplaza completo en cada actualizacion.

CREATE TABLE IF NOT EXISTS public.padron_ruc (
    ruc           varchar(20)  PRIMARY KEY,
    dv            varchar(2),
    razon_social  varchar(300) NOT NULL,
    ruc_anterior  varchar(30),
    estado        varchar(40)
);

-- datos de la ultima actualizacion (una sola fila, id = 1)
CREATE TABLE IF NOT EXISTS public.padron_ruc_actualizacion (
    id             integer      PRIMARY KEY,
    fecha          timestamp    NOT NULL,
    registros      bigint       NOT NULL,
    fecha_dnit     varchar(40),
    usuario        varchar(60)
);
