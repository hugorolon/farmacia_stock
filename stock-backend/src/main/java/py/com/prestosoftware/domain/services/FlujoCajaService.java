package py.com.prestosoftware.domain.services;

import java.text.SimpleDateFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

/**
 * Flujo de caja proyectado: cuotas pendientes a cobrar (cuentas a recibir) y a pagar (cuentas a pagar)
 * agrupadas por semana o mes segun su vencimiento. Lo ya vencido se informa aparte.
 *
 * Pendiente de una cuota = monto de la cuota - lo cobrado/pagado aplicado a esa cuota.
 * Se excluyen cuotas de ventas anuladas y de compras anuladas o canceladas.
 */
@Service
public class FlujoCajaService {

	/** [tipo, vencimiento, entidad_id, entidad, documento, saldo] de todas las cuotas pendientes hasta ?1. */
	private static final String SQL = "SELECT * FROM ("
			// A COBRAR
			+ " SELECT CAST('COBRAR' AS varchar) AS tipo, ica.ica_vencimiento AS vence, car.car_entidad AS entidad_id,"
			+ "   CAST(COALESCE(cli.nombre, 'ENTIDAD ' || car.car_entidad) AS varchar) AS entidad,"
			+ "   CAST('Venta ' || COALESCE(CAST(car.car_proceso AS varchar), '') || ' cuota ' || COALESCE(ica.ica_documento, '')"
			+ "     AS varchar) AS documento,"
			+ "   CAST(ica.ica_monto - COALESCE(cob.m, 0) AS double precision) AS saldo"
			+ " FROM cuenta_a_recibir car"
			+ " JOIN item_cuenta_a_recibir ica ON ica.ica_cuenta = car.car_numero"
			+ " LEFT JOIN (SELECT icl_secuencia_cuenta, SUM(icl_monto) AS m FROM item_cobro_clientes"
			+ "   GROUP BY icl_secuencia_cuenta) cob ON cob.icl_secuencia_cuenta = ica.ica_secuencia"
			+ " LEFT JOIN ventas v ON v.id = car.car_proceso"
			+ " LEFT JOIN clientes cli ON cli.id = car.car_entidad"
			+ " WHERE car.car_situacion = 0 AND ica.ica_situacion = 0 AND COALESCE(v.situacion, '') <> 'ANULADO'"
			+ "   AND ica.ica_vencimiento <= ?1"
			+ " UNION ALL"
			// A PAGAR
			+ " SELECT CAST('PAGAR' AS varchar), icp.icp_vencimiento, cap.id_proveedor,"
			+ "   CAST(COALESCE(pro.nombre, 'PROVEEDOR ' || cap.id_proveedor) AS varchar),"
			+ "   CAST('Compra ' || COALESCE(CAST(cap.cap_proceso AS varchar), '') || ' cuota ' || COALESCE(icp.icp_documento, '')"
			+ "     AS varchar),"
			+ "   CAST(icp.icp_monto - COALESCE(pag.m, 0) AS double precision)"
			+ " FROM cuenta_a_pagar cap"
			+ " JOIN item_cuenta_a_pagar icp ON icp.icp_cuenta = cap.cap_numero"
			+ " LEFT JOIN (SELECT ipp_secuencia_cuenta, SUM(ipp_monto) AS m FROM item_pago_proveedores"
			+ "   GROUP BY ipp_secuencia_cuenta) pag ON pag.ipp_secuencia_cuenta = icp.icp_secuencia"
			+ " LEFT JOIN compras c ON c.id = cap.cap_proceso"
			+ " LEFT JOIN proveedores pro ON pro.id = cap.id_proveedor"
			+ " WHERE cap.cap_situacion = 0 AND icp.icp_situacion = 0"
			+ "   AND COALESCE(c.situacion, '') NOT IN ('ANULADO', 'CANCELADO')"
			+ "   AND icp.icp_vencimiento <= ?1"
			+ ") t WHERE t.saldo > 0.5 AND t.vence IS NOT NULL"
			+ " ORDER BY t.vence, t.tipo, t.entidad";

	private final EntityManager entityManager;

	public FlujoCajaService(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	/**
	 * @param mensual   true = periodos mensuales; false = semanales (lunes a domingo)
	 * @param cantidad  cantidad de periodos a proyectar desde hoy
	 */
	@Transactional(readOnly = true)
	public Map<String, Object> getFlujo(boolean mensual, int cantidad) {
		LocalDate hoy = LocalDate.now();

		// periodos: el primero arranca hoy y termina al fin de la semana/mes en curso
		List<LocalDate[]> rangos = new ArrayList<>();
		LocalDate desde = hoy;
		for (int i = 0; i < cantidad; i++) {
			LocalDate hasta = mensual ? desde.with(TemporalAdjusters.lastDayOfMonth())
					: desde.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
			rangos.add(new LocalDate[] { desde, hasta });
			desde = hasta.plusDays(1);
		}
		LocalDate fin = rangos.get(rangos.size() - 1)[1];

		@SuppressWarnings("unchecked")
		List<Object[]> rows = entityManager.createNativeQuery(SQL)
				.setParameter(1, java.sql.Date.valueOf(fin))
				.getResultList();

		SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy");
		double[] cobrar = new double[rangos.size()];
		double[] pagar = new double[rangos.size()];
		double vencidoCobrar = 0, vencidoPagar = 0;
		List<Map<String, Object>> cuotas = new ArrayList<>();

		for (Object[] r : rows) {
			String tipo = (String) r[0];
			LocalDate vence = toLocalDate((Date) r[1]);
			double saldo = ((Number) r[5]).doubleValue();
			boolean esCobro = "COBRAR".equals(tipo);

			int periodo = -1; // -1 = vencido
			if (!vence.isBefore(hoy)) {
				for (int i = 0; i < rangos.size(); i++) {
					if (!vence.isAfter(rangos.get(i)[1])) {
						periodo = i;
						break;
					}
				}
				if (periodo < 0) {
					continue; // fuera del horizonte
				}
				if (esCobro) {
					cobrar[periodo] += saldo;
				} else {
					pagar[periodo] += saldo;
				}
			} else if (esCobro) {
				vencidoCobrar += saldo;
			} else {
				vencidoPagar += saldo;
			}

			Map<String, Object> c = new LinkedHashMap<>();
			c.put("periodo", periodo);
			c.put("tipo", tipo);
			c.put("vencimiento", df.format((Date) r[1]));
			c.put("diasVencido", periodo < 0 ? (int) java.time.temporal.ChronoUnit.DAYS.between(vence, hoy) : 0);
			c.put("entidadId", r[2] == null ? null : ((Number) r[2]).longValue());
			c.put("entidad", r[3]);
			c.put("documento", r[4]);
			c.put("saldo", saldo);
			cuotas.add(c);
		}

		List<Map<String, Object>> periodos = new ArrayList<>();
		for (int i = 0; i < rangos.size(); i++) {
			Map<String, Object> p = new LinkedHashMap<>();
			p.put("periodo", i);
			p.put("desde", df.format(java.sql.Date.valueOf(rangos.get(i)[0])));
			p.put("hasta", df.format(java.sql.Date.valueOf(rangos.get(i)[1])));
			p.put("cobrar", cobrar[i]);
			p.put("pagar", pagar[i]);
			periodos.add(p);
		}

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("hoy", df.format(java.sql.Date.valueOf(hoy)));
		result.put("mensual", mensual);
		result.put("vencidoCobrar", vencidoCobrar);
		result.put("vencidoPagar", vencidoPagar);
		result.put("periodos", periodos);
		result.put("cuotas", cuotas);
		return result;
	}

	private static LocalDate toLocalDate(Date d) {
		if (d instanceof java.sql.Date) {
			return ((java.sql.Date) d).toLocalDate();
		}
		return d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
	}
}
