package py.com.prestosoftware.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Cuando el backend rechaza una operación porque la licencia no permite modificar datos
 * (403 con encabezado X-Licencia), muestra el motivo al usuario. La excepción sigue su curso
 * normal, así que la operación no se completa.
 */
public class LicenciaInterceptor implements ClientHttpRequestInterceptor {

	private static final String HEADER = "X-Licencia";

	private final ObjectMapper mapper = new ObjectMapper();

	@Override
	public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
			throws IOException {
		ClientHttpResponse response = execution.execute(request, body);
		if (response.getStatusCode().value() == HttpStatus.FORBIDDEN.value()
				&& response.getHeaders().containsKey(HEADER)) {
			mostrar(leerMensaje(response));
		}
		return response;
	}

	private String leerMensaje(ClientHttpResponse response) {
		try {
			byte[] bytes = response.getBody().readAllBytes();
			String mensaje = mapper.readTree(new String(bytes, StandardCharsets.UTF_8)).path("message").asText();
			if (!mensaje.isBlank()) {
				return mensaje;
			}
		} catch (IOException | RuntimeException e) {
			// mensaje genérico
		}
		return "La licencia del sistema no permite registrar cambios. Contacte a su proveedor.";
	}

	private static void mostrar(String mensaje) {
		Runnable aviso = () -> JOptionPane.showMessageDialog(null,
				"No se guardaron los cambios.\n\n" + mensaje,
				"Licencia", JOptionPane.WARNING_MESSAGE);
		if (SwingUtilities.isEventDispatchThread()) {
			aviso.run();
		} else {
			SwingUtilities.invokeLater(aviso);
		}
	}
}
