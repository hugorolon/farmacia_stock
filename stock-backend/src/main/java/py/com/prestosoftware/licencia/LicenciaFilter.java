package py.com.prestosoftware.licencia;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Modo solo lectura: si la licencia no es válida rechaza con 403 toda operación que modifica
 * datos (POST, PUT, DELETE, PATCH). Las consultas (GET) siguen funcionando.
 */
@Component
public class LicenciaFilter extends OncePerRequestFilter {

	/** Encabezado que el frontend usa para reconocer el rechazo por licencia. */
	public static final String HEADER = "X-Licencia";

	private static final Set<String> METODOS_LECTURA = Set.of("GET", "HEAD", "OPTIONS");

	private final LicenciaService licenciaService;
	private final ObjectMapper mapper = new ObjectMapper();

	public LicenciaFilter(LicenciaService licenciaService) {
		this.licenciaService = licenciaService;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String uri = request.getRequestURI();
		return METODOS_LECTURA.contains(request.getMethod())
				|| !uri.startsWith("/api/")
				|| uri.startsWith("/api/licencia");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		EstadoLicencia estado = licenciaService.estado();
		if (estado.permiteEscritura()) {
			chain.doFilter(request, response);
			return;
		}
		response.setStatus(HttpStatus.FORBIDDEN.value());
		response.setHeader(HEADER, estado.estado().name());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		mapper.writeValue(response.getOutputStream(), java.util.Map.of(
				"status", HttpStatus.FORBIDDEN.value(),
				"error", "Licencia",
				"message", estado.mensaje(),
				"path", request.getRequestURI()));
	}
}
