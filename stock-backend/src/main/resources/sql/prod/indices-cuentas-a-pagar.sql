-- Indices para cuentas a pagar y pagos a proveedores (PostgreSQL).
--
-- Igual que en cuentas a recibir: sin estos indices, calcular lo pendiente de cada cuota recorre
-- las tablas completas una vez por cuota. Afecta:
--   * Flujo de caja proyectado (GET /api/flujo-caja)
--   * Pantalla de pago a proveedores (PagarProveedorRepository.getDetallePagarProveedorView)
--
-- Se puede ejecutar mas de una vez (IF NOT EXISTS). CONCURRENTLY no bloquea las escrituras;
-- no se puede ejecutar dentro de una transaccion (BEGIN/COMMIT): correr el archivo tal cual:
--   psql -h <host> -U postgres -d <base> -f indices-cuentas-a-pagar.sql

-- Pagos aplicados a cada cuota (se suman por ipp_secuencia_cuenta)
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_item_pago_proveedores_secuencia_cuenta
    ON public.item_pago_proveedores (ipp_secuencia_cuenta);

-- Cuotas de cada cuenta a pagar
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_item_cuenta_a_pagar_cuenta
    ON public.item_cuenta_a_pagar (icp_cuenta);

-- Cuotas por secuencia (es la clave que referencian los pagos; la PK de la tabla es "id")
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_item_cuenta_a_pagar_secuencia
    ON public.item_cuenta_a_pagar (icp_secuencia);

-- Cuentas a pagar por proveedor
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_cuenta_a_pagar_proveedor
    ON public.cuenta_a_pagar (id_proveedor);

ANALYZE public.item_pago_proveedores;
ANALYZE public.item_cuenta_a_pagar;
ANALYZE public.cuenta_a_pagar;
