package py.com.prestosoftware.controllers;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.orm.ObjectRetrievalFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Devuelve 400 con un mensaje legible cuando una relación enviada por el cliente
 * referencia un registro inexistente (ver SafeJpaRepository), en lugar de un 500 genérico.
 */
@RestControllerAdvice
public class RestExceptionHandler {

	@ExceptionHandler({ EntityNotFoundException.class, ObjectRetrievalFailureException.class })
	public ResponseEntity<Map<String, Object>> handleEntityNotFound(RuntimeException ex,
			HttpServletRequest request) {
		// Spring traduce EntityNotFoundException a JpaObjectRetrievalFailureException: usar la causa original.
		Throwable cause = ex instanceof EntityNotFoundException || ex.getCause() == null ? ex : ex.getCause();
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("timestamp", OffsetDateTime.now().toString());
		body.put("status", HttpStatus.BAD_REQUEST.value());
		body.put("error", HttpStatus.BAD_REQUEST.getReasonPhrase());
		body.put("message", cause.getMessage());
		body.put("path", request.getRequestURI());
		return ResponseEntity.badRequest().body(body);
	}

	/**
	 * Incluye el motivo ("reason") de los ResponseStatusException en la respuesta. Spring Boot por defecto
	 * no lo envia (server.error.include-message=never) y el cliente solo veia "400 Bad Request".
	 */
	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Map<String, Object>> handleResponseStatus(ResponseStatusException ex,
			HttpServletRequest request) {
		HttpStatusCode status = ex.getStatusCode();
		HttpStatus known = HttpStatus.resolve(status.value());
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("timestamp", OffsetDateTime.now().toString());
		body.put("status", status.value());
		body.put("error", known != null ? known.getReasonPhrase() : String.valueOf(status.value()));
		body.put("message", ex.getReason() != null ? ex.getReason() : (known != null ? known.getReasonPhrase() : ""));
		body.put("path", request.getRequestURI());
		return ResponseEntity.status(status).body(body);
	}
}
