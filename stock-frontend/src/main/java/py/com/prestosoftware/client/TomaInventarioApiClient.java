package py.com.prestosoftware.client;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/** Toma de inventario fisica (/api/tomas-inventario). Las respuestas son mapas JSON. */
@Component
public class TomaInventarioApiClient {

    private final RestTemplate restTemplate;
    private final String apiUrl;

    public TomaInventarioApiClient(RestTemplate restTemplate,
            @Value("${app.backend.url:http://localhost:8081}") String backendUrl) {
        this.restTemplate = restTemplate;
        this.apiUrl = backendUrl + "/api/tomas-inventario";
    }

    /** Ultimas tomas: id, fecha, depositoId, situacion, obs, filtro, fechaCierre, productos, contados... */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listar() {
        Map<String, Object>[] rows = restTemplate.getForObject(apiUrl, Map[].class);
        return rows == null ? Collections.emptyList() : Arrays.asList(rows);
    }

    /** Toma con "detalles": [productoId, producto, stockSistema, cantidadContada, costo]. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> obtener(long id) {
        return restTemplate.getForObject(apiUrl + "/{id}", Map.class, id);
    }

    /** Crea la toma (foto del stock del deposito) y la devuelve con su detalle. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> crear(long depositoId, Long usuarioId, String obs, String filtro, boolean soloConStock) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("depositoId", depositoId);
        body.put("usuarioId", usuarioId);
        body.put("obs", obs);
        body.put("filtro", filtro);
        body.put("soloConStock", soloConStock);
        return restTemplate.postForObject(apiUrl, body, Map.class);
    }

    /** Guarda conteos [{productoId, cantidad}] (cantidad null borra el conteo). */
    public void guardarConteos(long id, List<Map<String, Object>> conteos) {
        restTemplate.put(apiUrl + "/{id}/conteos", conteos, id);
    }

    /** Cierra la toma y genera los ajustes. Devuelve el resumen (ajustes, valor sobrante/faltante...). */
    @SuppressWarnings("unchecked")
    public Map<String, Object> cerrar(long id, Long usuarioId) {
        return restTemplate.postForObject(apiUrl + "/{id}/cerrar?usuarioId={u}", null, Map.class, id, usuarioId);
    }

    public void anular(long id) {
        restTemplate.postForObject(apiUrl + "/{id}/anular", null, Void.class, id);
    }
}
