package py.com.prestosoftware.domain.services;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

/**
 * Informe de reposicion / sugerencia de compra.
 *
 * Para cada producto activo (no servicio) con ventas en el periodo o con stock minimo:
 *   promedio diario = vendido en los ultimos N dias / N
 *   objetivo        = max(stock minimo, promedio diario x dias de cobertura deseados)
 *   sugerido        = objetivo - stock actual (redondeado hacia arriba), si es mayor a 0
 * El proveedor y costo sugeridos salen de la ultima compra del producto (o de la ficha si nunca se compro).
 */
@Service
public class ReposicionService {

	private static final String SQL = "WITH vend AS ("
			+ " SELECT d.producto_id, SUM(d.cantidad) AS cant"
			+ " FROM ventas v JOIN venta_detalles d ON d.venta_id = v.id"
			+ " WHERE v.fecha >= CURRENT_DATE - CAST(?2 AS integer) AND v.fecha <= CURRENT_DATE"
			+ " AND COALESCE(v.situacion, '') NOT IN ('ANULADO', 'CANCELADO')"
			+ " AND (?1 = 0 OR v.deposito_id = ?1)"
			+ " GROUP BY d.producto_id),"
			+ " ultc AS ("
			+ " SELECT DISTINCT ON (d.producto_id) d.producto_id, c.proveedor_id, c.fecha, d.precio"
			+ " FROM compras c JOIN compra_detalles d ON d.compra_id = c.id"
			+ " WHERE COALESCE(c.situacion, '') NOT IN ('ANULADO', 'CANCELADO')"
			+ " ORDER BY d.producto_id, c.fecha DESC, c.id DESC)"
			+ " SELECT p.id, p.descripcion,"
			+ " CAST(CASE ?1 WHEN 1 THEN COALESCE(p.dep_01, 0) WHEN 2 THEN COALESCE(p.dep_02, 0)"
			+ "   WHEN 3 THEN COALESCE(p.dep_03, 0) WHEN 4 THEN COALESCE(p.dep_04, 0) WHEN 5 THEN COALESCE(p.dep_05, 0)"
			+ "   ELSE COALESCE(p.dep_01, 0) + COALESCE(p.dep_02, 0) + COALESCE(p.dep_03, 0)"
			+ "      + COALESCE(p.dep_04, 0) + COALESCE(p.dep_05, 0) END AS double precision) AS stock,"
			+ " CAST(p.stock_minimo AS double precision),"
			+ " CAST(COALESCE(vend.cant, 0) AS double precision) AS vendido,"
			+ " COALESCE(ultc.proveedor_id, p.proveedor_id) AS proveedor_id,"
			+ " COALESCE(pr.nombre, pr.razon_social) AS proveedor,"
			+ " CAST(COALESCE(ultc.precio, p.precio_costo) AS double precision) AS costo,"
			+ " ultc.fecha AS ult_compra"
			+ " FROM productos p"
			+ " LEFT JOIN vend ON vend.producto_id = p.id"
			+ " LEFT JOIN ultc ON ultc.producto_id = p.id"
			+ " LEFT JOIN proveedores pr ON pr.id = COALESCE(ultc.proveedor_id, p.proveedor_id)"
			+ " WHERE p.activo = 1 AND COALESCE(p.es_servicio, 0) = 0"
			+ " AND (COALESCE(vend.cant, 0) > 0 OR COALESCE(p.stock_minimo, 0) > 0)";

	private final EntityManager entityManager;

	public ReposicionService(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @param deposito       0 = todos los depositos
	 * @param dias           dias de ventas a analizar (para el promedio diario)
	 * @param cobertura      dias de venta que se quieren cubrir con el stock
	 * @param soloBajoMinimo true = solo productos con stock minimo cargado y stock por debajo
	 */
	@Transactional(readOnly = true)
	public List<Map<String, Object>> getSugerencias(long deposito, int dias, int cobertura, boolean soloBajoMinimo) {
		@SuppressWarnings("unchecked")
		List<Object[]> rows = entityManager.createNativeQuery(SQL)
				.setParameter(1, deposito)
				.setParameter(2, dias)
				.getResultList();

		SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy");
		List<Map<String, Object>> result = new ArrayList<>();
		for (Object[] r : rows) {
			double stock = num(r[2]);
			double minimo = num(r[3]);
			double vendido = num(r[4]);
			double promedio = vendido / dias;
			boolean bajoMinimo = minimo > 0 && stock < minimo;
			if (soloBajoMinimo && !bajoMinimo) {
				continue;
			}

			double objetivo = Math.max(minimo, promedio * cobertura);
			double sugerido = Math.ceil(objetivo - stock - 1e-9);
			if (sugerido <= 0) {
				continue;
			}

			String motivo = stock <= 0 ? "SIN STOCK" : bajoMinimo ? "BAJO MINIMO" : "POCA COBERTURA";
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("productoId", ((Number) r[0]).longValue());
			m.put("descripcion", r[1]);
			m.put("stock", stock);
			m.put("stockMinimo", minimo > 0 ? minimo : null);
			m.put("vendido", vendido);
			m.put("promedioDiario", promedio);
			m.put("coberturaDias", promedio > 0 ? stock / promedio : null);
			m.put("sugerido", sugerido);
			m.put("motivo", motivo);
			m.put("proveedorId", r[5] == null ? null : ((Number) r[5]).longValue());
			m.put("proveedor", r[6]);
			m.put("costo", r[7] == null ? null : num(r[7]));
			m.put("ultimaCompra", r[8] == null ? null : df.format((Date) r[8]));
			result.add(m);
		}

		// primero lo mas urgente: sin stock, bajo minimo, y luego por menor cobertura
		result.sort(Comparator
				.comparingInt((Map<String, Object> m) -> prioridad((String) m.get("motivo")))
				.thenComparingDouble(m -> m.get("coberturaDias") == null ? Double.MAX_VALUE : (Double) m.get("coberturaDias"))
				.thenComparing(m -> String.valueOf(m.get("descripcion"))));
		return result;
	}

	private static int prioridad(String motivo) {
		switch (motivo) {
		case "SIN STOCK": return 0;
		case "BAJO MINIMO": return 1;
		default: return 2;
		}
	}

	private static double num(Object o) {
		return o == null ? 0d : ((Number) o).doubleValue();
	}
}
