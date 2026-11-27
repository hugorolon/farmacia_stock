package py.com.prestosoftware.domain.services;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import py.com.prestosoftware.data.models.Producto;

/**
 * Kardex de producto: todos los movimientos de stock en orden cronologico con saldo corrido.
 *
 * Se arma desde los documentos (compras, ventas, devoluciones, ajustes, transferencias y transformaciones),
 * no desde las columnas de stock del producto. Por eso tambien devuelve el stock actual del sistema y la
 * diferencia contra el saldo calculado: si no es 0, hubo movimientos que no actualizaron el stock (o al reves).
 */
@Service
public class KardexService {

	/** deposito = 0 significa todos los depositos. */
	private static final String SQL = "SELECT k.fecha, k.tipo, k.doc, k.ref, k.dep, k.cant, k.precio FROM ("
			// COMPRA: entra al deposito de la compra
			+ " SELECT CAST(c.fecha AS date) AS fecha, 1 AS orden, CAST('COMPRA' AS varchar) AS tipo, c.id AS doc,"
			+ "   CAST(COALESCE(c.proveedor_nombre, '') AS varchar) AS ref, c.deposito_id AS dep,"
			+ "   CAST(d.cantidad AS double precision) AS cant, CAST(d.precio AS double precision) AS precio"
			+ " FROM compras c JOIN compra_detalles d ON d.compra_id = c.id"
			+ " WHERE d.producto_id = ?1 AND COALESCE(c.situacion, '') NOT IN ('ANULADO', 'CANCELADO')"
			// DEVOLUCION: de venta entra, de compra sale
			+ " UNION ALL"
			+ " SELECT CAST(dv.fecha AS date), 2, CAST('DEVOLUCION ' || COALESCE(dv.tipo_devolucion, '') AS varchar), dv.id,"
			+ "   CAST(COALESCE(dv.referencia, '') AS varchar), dv.deposito_id,"
			+ "   CAST(CASE WHEN dv.tipo_devolucion = 'COMPRA' THEN -dd.cantidaddev ELSE dd.cantidaddev END AS double precision),"
			+ "   CAST(dd.costo AS double precision)"
			+ " FROM devoluciones dv JOIN devolucion_detalles dd ON dd.devolucion_id = dv.id"
			// la devolucion copia todas las lineas de la factura; cantidaddev = 0 son las no devueltas
			+ " WHERE dd.producto_id = ?1 AND COALESCE(dd.cantidaddev, 0) <> 0 AND COALESCE(dv.situacion, '') <> 'ANULADO'"
			// AJUSTE: ENTRADA suma, SALIDA resta (la cantidad se guarda en cantidad_nueva)
			+ " UNION ALL"
			+ " SELECT CAST(a.fecha AS date), 3, CAST('AJUSTE ' || COALESCE(a.tipo_ajuste, '') AS varchar), a.id,"
			+ "   CAST(COALESCE(a.obs, '') AS varchar), a.deposito_id,"
			+ "   CAST(CASE WHEN a.tipo_ajuste = 'SALIDA' THEN -ad.cantidad_nueva ELSE ad.cantidad_nueva END AS double precision),"
			+ "   CAST(ad.costo AS double precision)"
			+ " FROM ajuste_stock a JOIN ajuste_stock_detalles ad ON ad.ajuste_id = a.id"
			+ " WHERE ad.producto_id = ?1 AND COALESCE(a.situacion, '') <> 'ANULADO'"
			// TRANSFERENCIA: sale del origen y entra al destino
			+ " UNION ALL"
			+ " SELECT CAST(t.fecha AS date), 3, CAST('TRANSFERENCIA SALIDA' AS varchar), t.id,"
			+ "   CAST('A DEP. ' || COALESCE(CAST(t.deposito_destino AS varchar), '') AS varchar), t.deposito_origen,"
			+ "   CAST(-td.cantidad AS double precision), CAST(td.precio AS double precision)"
			+ " FROM transferencia_productos t JOIN transferencia_producto_detalles td ON td.transferencia_producto_id = t.id"
			+ " WHERE td.producto_id = ?1 AND COALESCE(t.situacion, '') <> 'ANULADO'"
			+ " UNION ALL"
			+ " SELECT CAST(t.fecha AS date), 2, CAST('TRANSFERENCIA ENTRADA' AS varchar), t.id,"
			+ "   CAST('DE DEP. ' || COALESCE(CAST(t.deposito_origen AS varchar), '') AS varchar), t.deposito_destino,"
			+ "   CAST(td.cantidad AS double precision), CAST(td.precio AS double precision)"
			+ " FROM transferencia_productos t JOIN transferencia_producto_detalles td ON td.transferencia_producto_id = t.id"
			+ " WHERE td.producto_id = ?1 AND COALESCE(t.situacion, '') <> 'ANULADO'"
			// TRANSFORMACION: el producto origen sale, los productos destino entran (situacion 1 = activa)
			+ " UNION ALL"
			+ " SELECT CAST(tr.fecha AS date), 3, CAST('TRANSFORMACION SALIDA' AS varchar), tr.id,"
			+ "   CAST(COALESCE(tr.obs, '') AS varchar), tr.deposito_origen,"
			+ "   CAST(-tr.cantidad AS double precision), CAST(NULL AS double precision)"
			+ " FROM transformacion_productos tr"
			+ " WHERE tr.producto_origen = ?1 AND tr.situacion = 1"
			+ " UNION ALL"
			+ " SELECT CAST(tr.fecha AS date), 2, CAST('TRANSFORMACION ENTRADA' AS varchar), tr.id,"
			+ "   CAST(COALESCE(tr.obs, '') AS varchar), tr.deposito_destino,"
			+ "   CAST(trd.cantidad AS double precision), CAST(trd.precio AS double precision)"
			+ " FROM transformacion_productos tr"
			+ " JOIN transformacion_producto_detalles trd ON trd.transformacion_producto_id = tr.id"
			+ " WHERE trd.producto_destino = ?1 AND tr.situacion = 1"
			// VENTA: sale del deposito de la venta
			+ " UNION ALL"
			+ " SELECT CAST(v.fecha AS date), 4, CAST('VENTA' AS varchar), v.id,"
			+ "   CAST(COALESCE(v.cliente_nombre, '') AS varchar), v.deposito_id,"
			+ "   CAST(-d.cantidad AS double precision), CAST(d.precio AS double precision)"
			+ " FROM ventas v JOIN venta_detalles d ON d.venta_id = v.id"
			+ " WHERE d.producto_id = ?1 AND COALESCE(v.situacion, '') NOT IN ('ANULADO', 'CANCELADO')"
			+ ") k"
			+ " WHERE (?2 = 0 OR k.dep = ?2)"
			+ " ORDER BY k.fecha, k.orden, k.doc";

	private final EntityManager entityManager;

	public KardexService(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @param desde     inclusive; null = desde el primer movimiento
	 * @param hasta     inclusive; null = hasta hoy
	 * @param deposito  0 = todos
	 * @return null si el producto no existe
	 */
	@Transactional(readOnly = true)
	public Map<String, Object> getKardex(Long productoId, Date desde, Date hasta, long deposito) {
		Producto producto = entityManager.find(Producto.class, productoId);
		if (producto == null) {
			return null;
		}

		@SuppressWarnings("unchecked")
		List<Object[]> rows = entityManager.createNativeQuery(SQL)
				.setParameter(1, productoId)
				.setParameter(2, deposito)
				.getResultList();

		SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy");
		double saldoInicial = 0, saldo = 0, entradas = 0, salidas = 0, saldoTotal = 0;
		List<Map<String, Object>> movimientos = new ArrayList<>();

		for (Object[] r : rows) {
			Date fecha = (Date) r[0];
			double cant = r[5] == null ? 0d : ((Number) r[5]).doubleValue();
			saldoTotal += cant;

			if (desde != null && fecha != null && fecha.before(desde)) {
				saldoInicial += cant; // antes del rango: solo cuenta para el saldo inicial
				continue;
			}
			if (hasta != null && fecha != null && fecha.after(hasta)) {
				continue;
			}
			if (movimientos.isEmpty()) {
				saldo = saldoInicial;
			}
			saldo += cant;
			if (cant >= 0) {
				entradas += cant;
			} else {
				salidas += -cant;
			}

			Map<String, Object> m = new LinkedHashMap<>();
			m.put("fecha", fecha == null ? "" : df.format(fecha));
			m.put("tipo", r[1]);
			m.put("documento", r[2] == null ? null : ((Number) r[2]).longValue());
			m.put("referencia", r[3]);
			m.put("depositoId", r[4] == null ? null : ((Number) r[4]).longValue());
			m.put("entrada", cant > 0 ? cant : 0d);
			m.put("salida", cant < 0 ? -cant : 0d);
			m.put("saldo", saldo);
			m.put("precio", r[6] == null ? null : ((Number) r[6]).doubleValue());
			movimientos.add(m);
		}

		double stockActual = stockActual(producto, deposito);

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("productoId", productoId);
		result.put("descripcion", producto.getDescripcion());
		result.put("depositoId", deposito);
		result.put("saldoInicial", saldoInicial);
		result.put("entradas", entradas);
		result.put("salidas", salidas);
		result.put("saldoFinal", saldoInicial + entradas - salidas);
		result.put("saldoCalculado", saldoTotal); // todos los movimientos hasta hoy
		result.put("stockActual", stockActual);
		result.put("diferencia", stockActual - saldoTotal);
		result.put("movimientos", movimientos);
		return result;
	}

	private static double stockActual(Producto p, long deposito) {
		Double[] deps = { p.getDepO1(), p.getDepO2(), p.getDepO3(), p.getDepO4(), p.getDepO5() };
		if (deposito >= 1 && deposito <= 5) {
			return nvl(deps[(int) deposito - 1]);
		}
		double total = 0;
		for (Double d : deps) {
			total += nvl(d);
		}
		return total;
	}

	private static double nvl(Double d) {
		return d == null ? 0d : d;
	}
}
