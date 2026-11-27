package py.com.prestosoftware.data.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import py.com.prestosoftware.data.models.Pedido;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, Long> {
	
		@Query("SELECT coalesce(max(id), 0) FROM Pedido e")
	Long getMaxId();

	/** Pedido con proveedor, moneda e items cargados (los LAZY no cargados se serializan como null). */
	@EntityGraph(attributePaths = {"proveedor", "moneda", "items"})
	@Query("SELECT p FROM Pedido p WHERE p.id = ?1")
	Optional<Pedido> findWithItemsById(Long id);

}
