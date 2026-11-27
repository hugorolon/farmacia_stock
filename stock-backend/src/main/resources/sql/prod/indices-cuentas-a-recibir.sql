-- Indices para cuentas a recibir y cobros a clientes (PostgreSQL).
--
-- Sin estos indices, cada consulta de deuda de un cliente recorre las tablas completas una vez
-- por cuota (item_cobro_clientes ~117 mil filas). Afecta:
--   * Control de limite de credito al guardar una venta a credito (GET /api/clientes/{id}/credito)
--   * Pantalla de cobro a clientes (CobroClienteRepository.getDetalleCobroClienteView)
--
-- Se puede ejecutar mas de una vez (IF NOT EXISTS).
-- CONCURRENTLY no bloquea las escrituras mientras se crea el indice: apto para correr con el
-- sistema en uso. No se puede ejecutar dentro de una transaccion (BEGIN/COMMIT): correr el
-- archivo tal cual, por ejemplo:
--   psql -h <host> -U postgres -d <base> -f indices-cuentas-a-recibir.sql

-- Cobros aplicados a cada cuota (se suman por icl_secuencia_cuenta)
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_item_cobro_clientes_secuencia_cuenta
    ON public.item_cobro_clientes (icl_secuencia_cuenta);

-- Cuotas de cada cuenta a recibir
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_item_cuenta_a_recibir_cuenta
    ON public.item_cuenta_a_recibir (ica_cuenta);

-- Cuentas a recibir por cliente
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_cuenta_a_recibir_entidad
    ON public.cuenta_a_recibir (car_entidad);

-- Actualiza las estadisticas para que el planificador use los indices
ANALYZE public.item_cobro_clientes;
ANALYZE public.item_cuenta_a_recibir;
ANALYZE public.cuenta_a_recibir;
