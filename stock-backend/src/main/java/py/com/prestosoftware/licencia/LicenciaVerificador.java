package py.com.prestosoftware.licencia;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.util.Base64;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Verifica la firma Ed25519 de un archivo de licencia y lo decodifica.
 *
 * Formato del archivo: {@code base64url(json) + "." + base64url(firma)}, generado con
 * license-tool/GeneradorLicencia.java. Solo quien tiene la clave privada puede emitir licencias.
 */
final class LicenciaVerificador {

	/** Clave pública que corresponde a license-tool/claves/privada.key. */
	private static final String CLAVE_PUBLICA = "MCowBQYDK2VwAyEApTYWYIiFaqajdQuth6aB/nJLBHh9nSm0bWs8N8Tn+FE=";

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private LicenciaVerificador() {
	}

	/**
	 * @throws LicenciaInvalidaException si el formato es incorrecto o la firma no coincide
	 */
	static Licencia verificar(String contenido) {
		String texto = contenido.trim();
		int punto = texto.indexOf('.');
		if (punto <= 0 || punto == texto.length() - 1) {
			throw new LicenciaInvalidaException("formato de licencia incorrecto");
		}
		try {
			Base64.Decoder dec = Base64.getUrlDecoder();
			byte[] payload = dec.decode(texto.substring(0, punto));
			byte[] firma = dec.decode(texto.substring(punto + 1));

			Signature sig = Signature.getInstance("Ed25519");
			sig.initVerify(clavePublica());
			sig.update(payload);
			if (!sig.verify(firma)) {
				throw new LicenciaInvalidaException("la firma de la licencia no es válida");
			}

			JsonNode json = MAPPER.readTree(new String(payload, StandardCharsets.UTF_8));
			String maquina = json.path("maquina").asText("");
			return new Licencia(
					json.path("cliente").asText(""),
					LocalDate.parse(json.path("emitida").asText()),
					LocalDate.parse(json.path("vence").asText()),
					maquina.isBlank() ? null : maquina.trim(),
					json.path("diasAviso").asInt(15));
		} catch (LicenciaInvalidaException e) {
			throw e;
		} catch (GeneralSecurityException | IllegalArgumentException | java.io.IOException
				| java.time.format.DateTimeParseException e) {
			throw new LicenciaInvalidaException("licencia dañada o adulterada");
		}
	}

	private static PublicKey clavePublica() throws GeneralSecurityException {
		byte[] der = Base64.getDecoder().decode(CLAVE_PUBLICA);
		return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der));
	}

	static final class LicenciaInvalidaException extends RuntimeException {
		private static final long serialVersionUID = 1L;

		LicenciaInvalidaException(String mensaje) {
			super(mensaje);
		}
	}
}
