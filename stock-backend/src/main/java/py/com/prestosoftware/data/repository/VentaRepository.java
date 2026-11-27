package py.com.prestosoftware.data.repository;

import py.com.prestosoftware.ui.viewmodel.ConsultaNota;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import py.com.prestosoftware.data.models.Caja;
import py.com.prestosoftware.data.models.Cliente;
import py.com.prestosoftware.data.models.Venta;

@Repository
public interface VentaRepository extends JpaRepository<Venta, Long> {

	@EntityGraph(attributePaths = {"cliente", "empresa", "vendedor", "caja", "deposito", "items"})
	@Query("SELECT v FROM Venta v WHERE v.id = ?1")
	Optional<Venta> findWithRelationsById(Long id);

	List<Venta> findByCajaAndFechaAndSituacionOrderByIdAsc(Caja caja, Date fecha, String situacion);
	
	List<Venta> findByFechaAndSituacionOrderByIdAsc(Date fecha, String situacion);

	List<Venta> findBySituacionOrderByVencimientoDesc(String situacion);
	
	List<Venta> findByClienteAndSituacionOrderByVencimientoDesc(Cliente c, String situacion);
	
	List<Venta> findByClienteNombre(String filter);
	
	List<Venta> findByCliente(Cliente cliente);
	
	List<Venta> findByClienteAndFechaBetween(Cliente cliente, Date fechaIni, Date fechaFin);
	
	List<Venta> findByFechaBetween(Date fechaIni, Date fechaFin);
	
	Optional<Venta> findByIdAndSituacion(Long id, String situacion);

	Optional<Venta> findByIdAndCliente(Long id, Cliente cliente);
	
	@Query("SELECT coalesce(max(id), 0) FROM Venta e")
	Long getMaxId();

	@Query(value = "SELECT v.id, v.fecha, v.cliente_nombre, v.total_general, "
			+ "v.condicion, v.situacion FROM ventas v ORDER BY v.id DESC",
			nativeQuery = true)
	List<Object[]> findSummaryRows();
	
	
	@Query(value="SELECT GREATEST((SELECT MAX(timbrado) FROM Ventas_Temporales),(SELECT MAX(timbrado) FROM Ventas)) AS mayor", nativeQuery = true)
	Long getMaxNroTimbrado();
	
	@Query(value =  "SELECT v.operacion, v.id, v.fecha, v.cliente_id, v.cliente_nombre, v.vendedor_id, v.deposito_id, 0 AS precio"
			+ " FROM ventas v WHERE v.fecha = ?1 ORDER BY v.id ASC", nativeQuery = true)
	List<ConsultaNota> getVentasDelDia(Date fecha);
	
	@Modifying
	@Transactional
	@Query(value =  "update ventas v set timbrado=?2, comprobante=?2 WHERE v.id = ?1", nativeQuery = true)
	void saveTimbrado(Long ventaId, Long nroTimbrado);
	
	@Query(value =  "SELECT * "
			+ " FROM ventas v WHERE v.fecha between ?1 and ?2 and v.situacion= ?3 and condicion= ?4 ORDER BY v.id ASC", nativeQuery = true)
	List<Venta> getVentasFiltro(Date fechaIni, Date fechaFin, String situacion, int forma);
	
	@Query(value =  "SELECT * "
			+ " FROM ventas v WHERE v.fecha between ?1 and ?2 and v.situacion= ?3 ORDER BY v.id ASC", nativeQuery = true)
	List<Venta> getVentasFiltroSinForma(Date fechaIni, Date fechaFin, String situacion);
	
	@Query(value =  "SELECT * "
			+ " FROM ventas v WHERE v.fecha between ?1 and ?2 and condicion= ?3 ORDER BY v.id ASC", nativeQuery = true)
	List<Venta> getVentasFiltroSinSituacion(Date fechaIni, Date fechaFin,  int forma);
	
	@Query(value =  "SELECT * "
			+ " FROM ventas v WHERE v.fecha between ?1 and ?2 ORDER BY v.id ASC", nativeQuery = true)
	List<Venta> getVentasFiltroSinSituacionSinForma(Date fechaIni, Date fechaFin);
	
	@Query(value =  "SELECT venta_id, cantidad, precio, producto, producto_id, subtotal, v.id,  iva, descripcion_fiscal "
			+ "	FROM public.venta_detalles v, productos p WHERE p.id=v.producto_id and v.venta_id = ?1 ORDER BY v.id ASC", nativeQuery = true)
	List<Object[]> getVentaDetallesByVentaId(Long ventaId);

	/** Ultimas compras de un producto hechas por un cliente: [id, fecha dd/mm/yyyy, cantidad, precio, situacion]. */
	@Query(value = "SELECT v.id, to_char(v.fecha, 'DD/MM/YYYY') AS fecha, vd.cantidad, vd.precio, v.situacion"
			+ " FROM ventas v JOIN venta_detalles vd ON v.id = vd.venta_id"
			+ " WHERE v.cliente_id = ?1 AND vd.producto_id = ?2 AND COALESCE(v.situacion, '') <> 'ANULADO'"
			+ " ORDER BY v.fecha DESC, v.id DESC LIMIT ?3", nativeQuery = true)
	List<Object[]> getUltimasComprasCliente(Long clienteId, Long productoId, int limite);

	/** Ultimas compras de un cliente, todos los productos: [id, fecha dd/mm/yyyy, cantidad, precio, situacion, producto_id, producto]. */
	@Query(value = "SELECT v.id, to_char(v.fecha, 'DD/MM/YYYY') AS fecha, vd.cantidad, vd.precio, v.situacion,"
			+ " vd.producto_id, vd.producto"
			+ " FROM ventas v JOIN venta_detalles vd ON v.id = vd.venta_id"
			+ " WHERE v.cliente_id = ?1 AND COALESCE(v.situacion, '') <> 'ANULADO'"
			+ " ORDER BY v.fecha DESC, v.id DESC LIMIT ?2", nativeQuery = true)
	List<Object[]> getUltimasComprasCliente(Long clienteId, int limite);

}
