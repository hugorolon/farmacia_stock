-- Stock minimo por producto (PostgreSQL), usado por el informe de reposicion / sugerencia de compra.
-- NULL o 0 = sin minimo (la sugerencia se basa solo en lo vendido).
-- Se puede ejecutar mas de una vez (IF NOT EXISTS).
--   psql -h <host> -U postgres -d <base> -f stock-minimo.sql

ALTER TABLE public.productos ADD COLUMN IF NOT EXISTS stock_minimo double precision;

COMMENT ON COLUMN public.productos.stock_minimo IS
    'Stock minimo deseado; el informe de reposicion sugiere comprar cuando el stock queda por debajo';
