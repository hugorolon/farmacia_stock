package py.com.prestosoftware.client;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/** Padron de RUC de la DNIT en el backend: estado de la ultima actualizacion y descarga de uno nuevo. */
@Component
public class PadronRucApiClient {

	private final RestTemplate restTemplate;
	private final String apiUrl;

	public PadronRucApiClient(RestTemplate restTemplate,
			@Value("${app.backend.url:http://localhost:8081}") String backendUrl) {
		this.restTemplate = restTemplate;
		this.apiUrl = backendUrl + "/api/padron-ruc";
	}

	/** {enEjecucion, progreso, error, ultimaActualizacion, registros, fechaDnit} */
	@SuppressWarnings("unchecked")
	public Map<String, Object> estado() {
		return restTemplate.getForObject(apiUrl + "/estado", Map.class);
	}

	/** Inicia la actualizacion en el backend (lanza HttpClientErrorException.Conflict si ya hay una en curso). */
	@SuppressWarnings("unchecked")
	public Map<String, Object> actualizar(String usuario) {
		return restTemplate.postForObject(apiUrl + "/actualizar?usuario={u}", null, Map.class, usuario);
	}
}
