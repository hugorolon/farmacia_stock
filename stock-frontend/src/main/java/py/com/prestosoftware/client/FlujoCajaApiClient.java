package py.com.prestosoftware.client;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class FlujoCajaApiClient {

    private final RestTemplate restTemplate;
    private final String apiUrl;

    public FlujoCajaApiClient(RestTemplate restTemplate,
            @Value("${app.backend.url:http://localhost:8081}") String backendUrl) {
        this.restTemplate = restTemplate;
        this.apiUrl = backendUrl + "/api/flujo-caja";
    }

    /**
     * Flujo de caja proyectado: hoy, vencidoCobrar, vencidoPagar,
     * periodos [periodo, desde, hasta, cobrar, pagar] y cuotas [periodo (-1 = vencido), tipo, vencimiento,
     * diasVencido, entidadId, entidad, documento, saldo].
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getFlujo(boolean mensual, int cantidad) {
        return restTemplate.getForObject(apiUrl + "?periodo={p}&cantidad={c}", Map.class,
                mensual ? "MES" : "SEMANA", cantidad);
    }
}
