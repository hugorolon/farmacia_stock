package py.com.prestosoftware.data.repository;


import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import py.com.prestosoftware.data.models.CuentaARecibir;


@Repository
public interface CuentaARecibirRepository extends JpaRepository<CuentaARecibir, Long> {
	
	CuentaARecibir findByCarProceso(Integer id);
	
	@Query("SELECT coalesce(max(id), 0) FROM CuentaARecibir e")
	Long getMaxId();
	
	@Modifying
	@Transactional
	@Query(value = "UPDATE public.cuenta_a_recibir SET car_situacion=1 WHERE car_numero=?1", nativeQuery = true)
	void cambiaEstadoSituacionInactivo(Long cclNumero);
	
	@Modifying
	@Transactional
	@Query(value = "UPDATE public.cuenta_a_recibir SET car_situacion=0 WHERE car_numero=?1", nativeQuery = true)
	void cambiaEstadoSituacionActivo(Long cclNumero);
	
	//@Query(value = "SELECT c FROM cuenta_clientes c GROUP BY c.cliente", nativeQuery = true)
	//List<CuentaARecibir> findByClienteAndSituacionAndCreditoIsNullOrderByVencimientoAsc(Cliente cliente, String situacion);

//	@Query(value = "SELECT * FROM cuentas_a_recibir car WHERE car.descripcion) LIKE %:filter% OR upper(p.referencia) LIKE %:filter% ORDER BY p.id", nativeQuery = true)
//	List<CuentaARecibir> findProductsByFilter(String filter);

	/**
	 * Resumen de la deuda de un cliente en cuotas pendientes (monto de la cuota menos lo cobrado),
	 * sin ventas anuladas: [saldo pendiente, saldo vencido, cantidad de cuotas vencidas, vencimiento mas antiguo].
	 */
	@Query(value = "SELECT COALESCE(SUM(t.pendiente), 0),"
			+ " COALESCE(SUM(CASE WHEN t.vence < CURRENT_DATE THEN t.pendiente ELSE 0 END), 0),"
			+ " COUNT(CASE WHEN t.vence < CURRENT_DATE THEN 1 END),"
			+ " to_char(MIN(CASE WHEN t.vence < CURRENT_DATE THEN t.vence END), 'DD/MM/YYYY')"
			+ " FROM (SELECT ica.ica_vencimiento AS vence,"
			+ "   ica.ica_monto - COALESCE(cob.cobrado, 0) AS pendiente"
			+ "   FROM cuenta_a_recibir car"
			+ "   JOIN item_cuenta_a_recibir ica ON ica.ica_cuenta = car.car_numero"
			+ "   LEFT JOIN ventas v ON v.id = car.car_proceso"
			// cobros sumados una sola vez: sin indice en icl_secuencia_cuenta, una subconsulta por cuota tardaba >30s
			+ "   LEFT JOIN (SELECT icl_secuencia_cuenta, SUM(icl_monto) AS cobrado"
			+ "     FROM item_cobro_clientes GROUP BY icl_secuencia_cuenta) cob"
			+ "     ON cob.icl_secuencia_cuenta = ica.ica_secuencia"
			+ "   WHERE car.car_entidad = ?1 AND car.car_tipoentidad = 2"
			+ "   AND car.car_situacion = 0 AND ica.ica_situacion = 0"
			+ "   AND COALESCE(v.situacion, '') <> 'ANULADO') t"
			+ " WHERE t.pendiente > 0", nativeQuery = true)
	List<Object[]> getResumenCreditoCliente(Long clienteId);
}
