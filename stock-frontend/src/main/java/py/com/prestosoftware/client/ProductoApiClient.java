package py.com.prestosoftware.client;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import py.com.prestosoftware.data.dtos.GrupoDTO;
import py.com.prestosoftware.data.dtos.ProductoDTO;
import py.com.prestosoftware.data.dtos.SubgrupoDTO;

@Component
public class ProductoApiClient {

    private final RestTemplate restTemplate;
    private final String apiUrl;

    public ProductoApiClient(RestTemplate restTemplate,
            @Value("${app.backend.url:http://localhost:8081}") String backendUrl) {
        this.restTemplate = restTemplate;
        this.apiUrl = backendUrl + "/api/productos";
    }

    public List<ProductoDTO> findAll() {
        ProductoDTO[] entities = restTemplate.getForObject(apiUrl, ProductoDTO[].class);
        return entities == null ? Collections.emptyList() : Arrays.asList(entities);
    }

    public java.util.Optional<ProductoDTO> findById(Long id) {
        try {
            return java.util.Optional.ofNullable(restTemplate.getForObject(apiUrl + "/" + id, ProductoDTO.class));
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            return java.util.Optional.empty(); // no existe el registro
        }
    }

    public long count() {
        Long count = restTemplate.getForObject(apiUrl + "/count", Long.class);
        return count == null ? 0 : count;
    }

    public List<ProductoDTO> getProductoByGrupo(GrupoDTO grupo) {
        if (grupo == null) {
            return Collections.emptyList();
        }
        return findAll().stream()
                .filter(producto -> producto.getGrupo() != null
                        && producto.getGrupo().getId().equals(grupo.getId()))
                .collect(Collectors.toList());
    }

    public java.util.List<ProductoDTO> findByNombre(String nombre) {
        String normalized = nombre == null ? "" : nombre;
        return findAll().stream().filter(entity -> FrontendApiClientSupport.nombreContains(entity, normalized)).collect(Collectors.toList());
    }

    public long getRowCount() { return count(); }
    public long getRowMax() { return count(); }
    public long getRoxMax() { return count(); }
    public java.util.List<ProductoDTO> findAllByNombre() { return findAll(); }
    public java.util.List<ProductoDTO> getProductoBySubrupo(SubgrupoDTO subgrupo) { return findAll(); }
    public void updateStock(ProductoDTO producto) {
        if (producto != null) {
            save(producto);
        }
    }
    public void updateStock(List<ProductoDTO> productos) {
        if (productos != null) {
            productos.forEach(this::save);
        }
    }

    public ProductoDTO save(ProductoDTO entity) {
        return restTemplate.postForObject(apiUrl, entity, ProductoDTO.class);
    }

        /**
     * Guarda solo los datos de la ficha del producto (descripcion, precios, clasificacion, stock minimo...)
     * sobre el producto guardado; el stock por deposito y los demas campos no se tocan.
     */
    public ProductoDTO updateFicha(Long id, ProductoDTO ficha) {
        return restTemplate.exchange(apiUrl + "/" + id + "/ficha",
                org.springframework.http.HttpMethod.PUT, new org.springframework.http.HttpEntity<>(ficha), ProductoDTO.class).getBody();
    }

    public ProductoDTO update(Long id, ProductoDTO entity) {
        entity.setId(id);
        return restTemplate.exchange(apiUrl + "/" + id,
                org.springframework.http.HttpMethod.PUT, new org.springframework.http.HttpEntity<>(entity), ProductoDTO.class).getBody();
    }

    public void remove(Long id) {
        restTemplate.delete(apiUrl + "/" + id);
    }

    public void activarLote(Long id) {
        restTemplate.put(apiUrl + "/" + id + "/lote/activar", null);
    }

    public void inactivarLote(Long id) {
        restTemplate.put(apiUrl + "/" + id + "/lote/inactivar", null);
    }

    public java.util.Optional<ProductoDTO> findByFilter(String filter) { return findAll().stream().filter(x -> filter.equals(x.getDescripcion())).findFirst(); }
    public java.util.Optional<ProductoDTO> findByReferencia(String referencia) { return findAll().stream().filter(x -> referencia.equals(x.getReferencia())).findFirst(); }
    public ProductoDTO findProductByFilter(String filter) { return findByFilter(filter).orElse(null); }
    public ProductoDTO getStockDepositoByProductoId(Long productoId) { return findById(productoId).orElse(null); }

    /**
     * Kardex del producto. desde/hasta en yyyy-MM-dd (null = sin limite); deposito 0 = todos.
     * Devuelve saldoInicial, entradas, salidas, saldoFinal, saldoCalculado, stockActual, diferencia y movimientos.
     */
    @SuppressWarnings("unchecked")
    public java.util.Map<String, Object> getKardex(Long productoId, String desde, String hasta, long deposito) {
        org.springframework.web.util.UriComponentsBuilder b = org.springframework.web.util.UriComponentsBuilder
                .fromHttpUrl(apiUrl + "/" + productoId + "/kardex").queryParam("deposito", deposito);
        if (desde != null) b.queryParam("desde", desde);
        if (hasta != null) b.queryParam("hasta", hasta);
        return restTemplate.getForObject(b.build().encode().toUri(), java.util.Map.class);
    }

    /**
     * Productos a reponer con la cantidad sugerida (deposito 0 = todos).
     * Cada fila: productoId, descripcion, stock, stockMinimo, vendido, promedioDiario, coberturaDias,
     * sugerido, motivo, proveedorId, proveedor, costo, ultimaCompra.
     */
    @SuppressWarnings("unchecked")
    public java.util.List<java.util.Map<String, Object>> getReposicion(long deposito, int dias, int cobertura,
            boolean soloBajoMinimo) {
        java.util.Map<String, Object>[] rows = restTemplate.getForObject(apiUrl
                + "/reposicion?deposito={d}&dias={n}&cobertura={c}&soloBajoMinimo={s}",
                java.util.Map[].class, deposito, dias, cobertura, soloBajoMinimo);
        return rows == null ? java.util.Collections.emptyList() : java.util.Arrays.asList(rows);
    }
}
