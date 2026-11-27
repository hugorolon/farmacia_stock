package py.com.prestosoftware.domain.services;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.EntityManager;

/**
 * Toma de inventario fisica.
 *
 * 1. crear: guarda una foto del stock del deposito (stock_sistema) para los productos elegidos.
 * 2. conteos: se carga la cantidad contada de cada producto (se puede guardar de a partes).
 * 3. cerrar: por cada producto contado, diferencia = contado - stock_sistema. Los sobrantes generan un
 *    ajuste de ENTRADA y los faltantes uno de SALIDA (tablas ajuste_stock, visibles en el kardex), y la
 *    diferencia se suma al stock actual del deposito. Se usa la foto y no el stock al cerrar para que las
 *    ventas/compras hechas durante el conteo no se cuenten dos veces. Los productos sin contar no se tocan.
 */
@Service
public class TomaInventarioService {

	private static final double EPS = 1e-9;
	private final EntityManager em;

	public TomaInventarioService(EntityManager em) {
		this.em = em;
	}

	// ------------------------------------------------------------------ consultas

	@Transactional(readOnly = true)
	public List<Map<String, Object>> listar() {
		@SuppressWarnings("unchecked")
		List<Object[]> rows = em.createNativeQuery("SELECT t.id, t.fecha, t.deposito_id, t.situacion, t.obs, t.filtro,"
				+ " t.fecha_cierre, t.ajuste_entrada_id, t.ajuste_salida_id,"
				+ " (SELECT count(*) FROM toma_inventario_detalles d WHERE d.toma_id = t.id),"
				+ " (SELECT count(*) FROM toma_inventario_detalles d WHERE d.toma_id = t.id AND d.cantidad_contada IS NOT NULL)"
				+ " FROM tomas_inventario t ORDER BY t.id DESC LIMIT 200").getResultList();
		List<Map<String, Object>> result = new ArrayList<>();
		for (Object[] r : rows) {
			result.add(cabecera(r));
		}
		return result;
	}

	@Transactional(readOnly = true)
	public Map<String, Object> obtener(long id) {
		Map<String, Object> toma = cabecera(cabeceraRow(id));
		@SuppressWarnings("unchecked")
		List<Object[]> rows = em.createNativeQuery("SELECT producto_id, producto, stock_sistema, cantidad_contada, costo"
				+ " FROM toma_inventario_detalles WHERE toma_id = ?1 ORDER BY producto")
				.setParameter(1, id).getResultList();
		List<Map<String, Object>> detalles = new ArrayList<>();
		for (Object[] r : rows) {
			Map<String, Object> d = new LinkedHashMap<>();
			d.put("productoId", ((Number) r[0]).longValue());
			d.put("producto", r[1]);
			d.put("stockSistema", num(r[2]));
			d.put("cantidadContada", r[3] == null ? null : num(r[3]));
			d.put("costo", r[4] == null ? null : num(r[4]));
			detalles.add(d);
		}
		toma.put("detalles", detalles);
		return toma;
	}

	// ------------------------------------------------------------------ crear

	/**
	 * @param filtro         texto que debe contener la descripcion (vacio = todos)
	 * @param soloConStock   true = solo productos con stock distinto de 0 en el deposito
	 * @return id de la toma
	 */
	@Transactional
	public long crear(long depositoId, Long usuarioId, String obs, String filtro, boolean soloConStock) {
		String col = columnaStock(depositoId);
		Number abiertas = (Number) em.createNativeQuery(
				"SELECT count(*) FROM tomas_inventario WHERE deposito_id = ?1 AND situacion = 'ABIERTA'")
				.setParameter(1, depositoId).getSingleResult();
		if (abiertas.longValue() > 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Ya hay una toma de inventario ABIERTA para el deposito " + depositoId + ". Cierrela o anulela primero.");
		}

		String texto = filtro == null ? "" : filtro.trim();
		String descFiltro = (texto.isEmpty() ? "Todos los productos" : "Descripcion contiene '" + texto + "'")
				+ (soloConStock ? ", solo con stock" : "");
		Number id = (Number) em.createNativeQuery("INSERT INTO tomas_inventario (fecha, deposito_id, usuario_id, obs, filtro, situacion)"
				+ " VALUES (now(), ?1, ?2, ?3, ?4, 'ABIERTA') RETURNING id")
				.setParameter(1, depositoId).setParameter(2, usuarioId).setParameter(3, obs).setParameter(4, descFiltro)
				.getSingleResult();

		// col viene de columnaStock() (lista fija), no del usuario
		int n = em.createNativeQuery("INSERT INTO toma_inventario_detalles (toma_id, producto_id, producto, stock_sistema, costo)"
				+ " SELECT ?1, p.id, p.descripcion, COALESCE(p." + col + ", 0),"
				+ "   COALESCE(NULLIF(p.precio_costo_promedio, 0), p.precio_costo)"
				+ " FROM productos p"
				+ " WHERE p.activo = 1 AND COALESCE(p.es_servicio, 0) = 0"
				+ "   AND (?2 = '' OR p.descripcion ILIKE '%' || ?2 || '%')"
				+ "   AND (?3 = false OR COALESCE(p." + col + ", 0) <> 0)")
				.setParameter(1, id.longValue()).setParameter(2, texto).setParameter(3, soloConStock)
				.executeUpdate();
		if (n == 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ningun producto activo coincide con el filtro ("
					+ descFiltro + ") en el deposito " + depositoId + "."
					+ (soloConStock ? " Ningun producto tiene stock en ese deposito: desmarque 'solo con stock'"
							+ " para contar todos los productos." : ""));
		}
		return id.longValue();
	}

	// ------------------------------------------------------------------ conteos

	/**
	 * Guarda conteos [{productoId, cantidad}]; cantidad null borra el conteo.
	 * Un producto que no estaba en la toma se agrega con la foto de su stock actual.
	 * @return cantidad de productos agregados a la toma
	 */
	@Transactional
	public int guardarConteos(long id, List<Map<String, Object>> conteos) {
		Object[] cab = bloquearAbierta(id);
		String col = columnaStock(((Number) cab[2]).longValue());
		int agregados = 0;
		for (Map<String, Object> c : conteos) {
			if (c.get("productoId") == null) {
				continue;
			}
			long productoId = ((Number) c.get("productoId")).longValue();
			Double cantidad = c.get("cantidad") == null ? null : ((Number) c.get("cantidad")).doubleValue();
			if (cantidad != null && cantidad < 0) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cantidad negativa para el producto " + productoId);
			}
			// sin parametros null: PostgreSQL no puede deducir su tipo ("no se pudo determinar el tipo del parametro")
			int n = cantidad == null
					? em.createNativeQuery("UPDATE toma_inventario_detalles SET cantidad_contada = NULL, fecha_conteo = NULL"
							+ " WHERE toma_id = ?1 AND producto_id = ?2")
							.setParameter(1, id).setParameter(2, productoId).executeUpdate()
					: em.createNativeQuery("UPDATE toma_inventario_detalles SET cantidad_contada = ?1, fecha_conteo = now()"
							+ " WHERE toma_id = ?2 AND producto_id = ?3")
							.setParameter(1, cantidad).setParameter(2, id).setParameter(3, productoId).executeUpdate();
			if (n == 0 && cantidad != null) {
				int ins = em.createNativeQuery("INSERT INTO toma_inventario_detalles"
						+ " (toma_id, producto_id, producto, stock_sistema, cantidad_contada, costo, fecha_conteo)"
						+ " SELECT ?1, p.id, p.descripcion, COALESCE(p." + col + ", 0), ?2,"
						+ "   COALESCE(NULLIF(p.precio_costo_promedio, 0), p.precio_costo), now()"
						+ " FROM productos p WHERE p.id = ?3")
						.setParameter(1, id).setParameter(2, cantidad).setParameter(3, productoId).executeUpdate();
				if (ins == 0) {
					throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No existe el producto " + productoId);
				}
				agregados++;
			}
		}
		return agregados;
	}

	// ------------------------------------------------------------------ cerrar / anular

	@Transactional
	public Map<String, Object> cerrar(long id, Long usuarioId) {
		Object[] cab = bloquearAbierta(id);
		long depositoId = ((Number) cab[2]).longValue();
		String col = columnaStock(depositoId);
		String obs = "Toma de inventario #" + id;

		Long entrada = crearAjuste(id, depositoId, usuarioId, obs, "ENTRADA", "> " + EPS);
		Long salida = crearAjuste(id, depositoId, usuarioId, obs, "SALIDA", "< -" + EPS);

		// stock actual del deposito += diferencia (contado - foto)
		int actualizados = em.createNativeQuery("UPDATE productos p SET " + col + " = COALESCE(p." + col + ", 0) + x.dif"
				+ " FROM (SELECT producto_id, cantidad_contada - stock_sistema AS dif FROM toma_inventario_detalles"
				+ "       WHERE toma_id = ?1 AND cantidad_contada IS NOT NULL"
				+ "       AND abs(cantidad_contada - stock_sistema) > " + EPS + ") x"
				+ " WHERE p.id = x.producto_id")
				.setParameter(1, id).executeUpdate();

		em.createNativeQuery("UPDATE tomas_inventario SET situacion = 'CERRADA', fecha_cierre = now(), usuario_cierre = ?1,"
				+ " ajuste_entrada_id = ?2, ajuste_salida_id = ?3 WHERE id = ?4")
				.setParameter(1, usuarioId).setParameter(2, entrada).setParameter(3, salida).setParameter(4, id)
				.executeUpdate();

		Object[] tot = (Object[]) em.createNativeQuery("SELECT count(*), count(cantidad_contada),"
				+ " COALESCE(SUM(CASE WHEN cantidad_contada > stock_sistema THEN (cantidad_contada - stock_sistema) * COALESCE(costo, 0) END), 0),"
				+ " COALESCE(SUM(CASE WHEN cantidad_contada < stock_sistema THEN (stock_sistema - cantidad_contada) * COALESCE(costo, 0) END), 0)"
				+ " FROM toma_inventario_detalles WHERE toma_id = ?1")
				.setParameter(1, id).getSingleResult();

		Map<String, Object> r = new LinkedHashMap<>();
		r.put("tomaId", id);
		r.put("productos", ((Number) tot[0]).longValue());
		r.put("contados", ((Number) tot[1]).longValue());
		r.put("productosAjustados", actualizados);
		r.put("ajusteEntradaId", entrada);
		r.put("ajusteSalidaId", salida);
		r.put("valorSobrante", num(tot[2]));
		r.put("valorFaltante", num(tot[3]));
		return r;
	}

	@Transactional
	public void anular(long id) {
		bloquearAbierta(id);
		em.createNativeQuery("UPDATE tomas_inventario SET situacion = 'ANULADA' WHERE id = ?1")
				.setParameter(1, id).executeUpdate();
	}

	/** Crea el ajuste (ENTRADA o SALIDA) con los productos cuya diferencia cumple la condicion; null si no hay. */
	private Long crearAjuste(long tomaId, long depositoId, Long usuarioId, String obs, String tipo, String condicion) {
		String dif = "(d.cantidad_contada - d.stock_sistema)";
		Number hay = (Number) em.createNativeQuery("SELECT count(*) FROM toma_inventario_detalles d"
				+ " WHERE d.toma_id = ?1 AND d.cantidad_contada IS NOT NULL AND " + dif + " " + condicion)
				.setParameter(1, tomaId).getSingleResult();
		if (hay.longValue() == 0) {
			return null;
		}
		Number ajusteId = (Number) em.createNativeQuery("INSERT INTO ajuste_stock (fecha, obs, situacion, tipo_ajuste, deposito_id, usuario_id)"
				+ " VALUES (now(), ?1, 'ACTIVO', ?2, ?3, ?4) RETURNING id")
				.setParameter(1, obs).setParameter(2, tipo).setParameter(3, depositoId).setParameter(4, usuarioId)
				.getSingleResult();
		// cantidad_nueva = cantidad movida (positiva); el signo lo da tipo_ajuste, igual que AjusteStockPanel
		em.createNativeQuery("INSERT INTO ajuste_stock_detalles"
				+ " (ajuste_id, producto_id, producto, cantidad_actual, cantidad_nueva, cantidad_diferencia, costo, subtotal_costo)"
				+ " SELECT ?1, d.producto_id, d.producto, d.stock_sistema, abs(" + dif + "), " + dif + ","
				+ "   COALESCE(d.costo, 0), abs(" + dif + ") * COALESCE(d.costo, 0)"
				+ " FROM toma_inventario_detalles d"
				+ " WHERE d.toma_id = ?2 AND d.cantidad_contada IS NOT NULL AND " + dif + " " + condicion)
				.setParameter(1, ajusteId.longValue()).setParameter(2, tomaId).executeUpdate();
		return ajusteId.longValue();
	}

	// ------------------------------------------------------------------ auxiliares

	private Object[] bloquearAbierta(long id) {
		@SuppressWarnings("unchecked")
		List<Object[]> rows = em.createNativeQuery("SELECT id, situacion, deposito_id FROM tomas_inventario WHERE id = ?1 FOR UPDATE")
				.setParameter(1, id).getResultList();
		if (rows.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe la toma de inventario " + id);
		}
		Object[] r = rows.get(0);
		if (!"ABIERTA".equals(r[1])) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "La toma " + id + " esta " + r[1] + ": no se puede modificar.");
		}
		return r;
	}

	private Object[] cabeceraRow(long id) {
		@SuppressWarnings("unchecked")
		List<Object[]> rows = em.createNativeQuery("SELECT t.id, t.fecha, t.deposito_id, t.situacion, t.obs, t.filtro,"
				+ " t.fecha_cierre, t.ajuste_entrada_id, t.ajuste_salida_id,"
				+ " (SELECT count(*) FROM toma_inventario_detalles d WHERE d.toma_id = t.id),"
				+ " (SELECT count(*) FROM toma_inventario_detalles d WHERE d.toma_id = t.id AND d.cantidad_contada IS NOT NULL)"
				+ " FROM tomas_inventario t WHERE t.id = ?1").setParameter(1, id).getResultList();
		if (rows.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe la toma de inventario " + id);
		}
		return rows.get(0);
	}

	private static Map<String, Object> cabecera(Object[] r) {
		SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy HH:mm");
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("id", ((Number) r[0]).longValue());
		m.put("fecha", r[1] == null ? null : df.format((Date) r[1]));
		m.put("depositoId", ((Number) r[2]).longValue());
		m.put("situacion", r[3]);
		m.put("obs", r[4]);
		m.put("filtro", r[5]);
		m.put("fechaCierre", r[6] == null ? null : df.format((Date) r[6]));
		m.put("ajusteEntradaId", r[7] == null ? null : ((Number) r[7]).longValue());
		m.put("ajusteSalidaId", r[8] == null ? null : ((Number) r[8]).longValue());
		m.put("productos", ((Number) r[9]).longValue());
		m.put("contados", ((Number) r[10]).longValue());
		return m;
	}

	/** Columna de stock del deposito; el producto solo tiene dep_01..dep_05. */
	private static String columnaStock(long depositoId) {
		if (depositoId < 1 || depositoId > 5) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"El deposito " + depositoId + " no tiene columna de stock en productos (solo 1 a 5).");
		}
		return "dep_0" + depositoId;
	}

	private static double num(Object o) {
		return o == null ? 0d : ((Number) o).doubleValue();
	}
}
