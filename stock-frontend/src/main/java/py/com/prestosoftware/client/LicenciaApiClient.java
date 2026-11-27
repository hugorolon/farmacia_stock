package py.com.prestosoftware.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Component
public class LicenciaApiClient {

	private final RestTemplate restTemplate;
	private final String apiUrl;

	public LicenciaApiClient(RestTemplate restTemplate,
			@Value("${app.backend.url:http://localhost:8081}") String backendUrl) {
		this.restTemplate = restTemplate;
		this.apiUrl = backendUrl + "/api/licencia";
	}

	public EstadoLicencia estado() {
		return restTemplate.getForObject(apiUrl + "/estado", EstadoLicencia.class);
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record EstadoLicencia(String estado, String mensaje, String cliente, String vence,
			Long diasRestantes, boolean permiteEscritura, String maquinaId) {

		public boolean esValida() {
			return "VALIDA".equals(estado);
		}
	}
}
