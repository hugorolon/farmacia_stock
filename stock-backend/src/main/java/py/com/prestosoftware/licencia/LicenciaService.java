package py.com.prestosoftware.licencia;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import py.com.prestosoftware.licencia.EstadoLicencia.Tipo;
import py.com.prestosoftware.licencia.LicenciaVerificador.LicenciaInvalidaException;

/**
 * Lee y valida el archivo de licencia y calcula su estado.
 *
 * Además registra en la base de datos la última fecha en que se usó el sistema, para detectar
 * que alguien atrasó el reloj de Windows para seguir usando una licencia vencida.
 */
@Service
public class LicenciaService {

	private static final Logger LOGGER = LoggerFactory.getLogger(LicenciaService.class);

	/** Tolerancia para pequeños ajustes de reloj o de zona horaria. */
	private static final long TOLERANCIA_RELOJ_DIAS = 1;

	private static final byte[] CLAVE_CONTROL = "unicosoft-licencia-control-v1".getBytes(StandardCharsets.UTF_8);

	private final JdbcTemplate jdbc;
	private final Path archivo;

	private String maquinaId;

	// Caché de la licencia leída: se vuelve a leer si cambia el archivo.
	private FileTime archivoModificado;
	private Licencia licencia;
	private Tipo errorLectura;
	private String detalleError;

	// Control de reloj: se consulta la base a lo sumo una vez por día.
	private LocalDate ultimoControl;
	private boolean relojAtrasado;

	public LicenciaService(JdbcTemplate jdbc,
			@Value("${app.licencia.archivo:licencia.lic}") String archivo) {
		this.jdbc = jdbc;
		this.archivo = Paths.get(archivo).toAbsolutePath();
	}

	@PostConstruct
	void iniciar() {
		maquinaId = MaquinaId.obtener();
		crearTablaControl();
		EstadoLicencia estado = estado();
		LOGGER.info("Licencia: archivo={}, estado={}, vence={}, máquina={}",
				archivo, estado.estado(), estado.vence(), maquinaId);
		if (!estado.permiteEscritura()) {
			LOGGER.warn("Licencia (modo solo lectura): {}", estado.mensaje());
		}
	}

	public boolean permiteEscritura() {
		return estado().permiteEscritura();
	}

	public synchronized EstadoLicencia estado() {
		cargarLicencia();
		if (licencia == null) {
			return new EstadoLicencia(errorLectura, detalleError, null, null, null, false, maquinaId);
		}

		LocalDate hoy = LocalDate.now();
		if (licencia.maquina() != null && !licencia.maquina().equalsIgnoreCase(maquinaId)) {
			return crear(Tipo.OTRA_MAQUINA,
					"La licencia no corresponde a este equipo (ID de equipo: " + maquinaId + ").", hoy);
		}
		if (verificarReloj(hoy)) {
			return crear(Tipo.RELOJ_ATRASADO,
					"La fecha del sistema es anterior a la última fecha de uso registrada. Corrija la fecha de Windows.",
					hoy);
		}

		long dias = ChronoUnit.DAYS.between(hoy, licencia.vence());
		if (dias < 0) {
			return crear(Tipo.VENCIDA, "La licencia venció el " + licencia.vence()
					+ ". El sistema está en modo solo lectura. Contacte a su proveedor para renovarla.", hoy);
		}
		if (dias <= licencia.diasAviso()) {
			String cuando = dias == 0 ? "hoy" : dias == 1 ? "mañana" : "en " + dias + " días";
			return crear(Tipo.POR_VENCER, "La licencia vence " + cuando + " (" + licencia.vence()
					+ "). Contacte a su proveedor para renovarla.", hoy);
		}
		return crear(Tipo.VALIDA, "Licencia vigente hasta el " + licencia.vence() + ".", hoy);
	}

	private EstadoLicencia crear(Tipo tipo, String mensaje, LocalDate hoy) {
		return new EstadoLicencia(tipo, mensaje, licencia.cliente(), licencia.vence(),
				ChronoUnit.DAYS.between(hoy, licencia.vence()), tipo.permiteEscritura(), maquinaId);
	}

	private void cargarLicencia() {
		FileTime modificado;
		try {
			modificado = Files.getLastModifiedTime(archivo);
		} catch (IOException e) {
			licencia = null;
			archivoModificado = null;
			errorLectura = Tipo.NO_ENCONTRADA;
			detalleError = "No se encontró el archivo de licencia (" + archivo
					+ "). El sistema está en modo solo lectura.";
			return;
		}
		if (modificado.equals(archivoModificado)) {
			return; // sin cambios desde la última lectura
		}
		archivoModificado = modificado;
		try {
			licencia = LicenciaVerificador.verificar(Files.readString(archivo, StandardCharsets.UTF_8));
			errorLectura = null;
			detalleError = null;
			ultimoControl = null; // re-evaluar el reloj con la licencia nueva
		} catch (IOException | LicenciaInvalidaException e) {
			licencia = null;
			errorLectura = Tipo.INVALIDA;
			detalleError = "El archivo de licencia no es válido: " + e.getMessage()
					+ ". El sistema está en modo solo lectura.";
		}
	}

	// ---------------------------------------------------------------- control de reloj

	private void crearTablaControl() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS licencia_control ("
					+ " id integer PRIMARY KEY,"
					+ " ultima_fecha date NOT NULL,"
					+ " control varchar(64) NOT NULL)");
		} catch (DataAccessException e) {
			LOGGER.warn("Licencia: no se pudo crear la tabla licencia_control: {}", e.getMessage());
		}
	}

	/** @return true si el reloj del sistema fue atrasado respecto de la última fecha registrada. */
	private boolean verificarReloj(LocalDate hoy) {
		if (hoy.equals(ultimoControl)) {
			return relojAtrasado;
		}
		try {
			List<LocalDate[]> filas = jdbc.query(
					"SELECT ultima_fecha, control FROM licencia_control WHERE id = 1",
					(rs, i) -> {
						LocalDate fecha = rs.getObject("ultima_fecha", LocalDate.class);
						return controlValido(fecha, rs.getString("control")) ? new LocalDate[] { fecha }
								: new LocalDate[] { null };
					});
			LocalDate registrada = filas.isEmpty() ? null : filas.get(0)[0];
			if (!filas.isEmpty() && registrada == null) {
				LOGGER.warn("Licencia: el registro de control fue modificado manualmente; se reinicia.");
			}

			relojAtrasado = registrada != null && hoy.isBefore(registrada.minusDays(TOLERANCIA_RELOJ_DIAS));
			if (!relojAtrasado && (registrada == null || hoy.isAfter(registrada))) {
				guardarFecha(hoy, filas.isEmpty());
			}
		} catch (DataAccessException e) {
			// Si la base no responde no bloqueamos por esto; el resto del sistema fallará igual.
			LOGGER.warn("Licencia: no se pudo verificar la fecha de último uso: {}", e.getMessage());
			relojAtrasado = false;
		}
		ultimoControl = hoy;
		return relojAtrasado;
	}

	private void guardarFecha(LocalDate fecha, boolean insertar) {
		String control = control(fecha);
		if (insertar) {
			jdbc.update("INSERT INTO licencia_control (id, ultima_fecha, control) VALUES (1, ?, ?)", fecha, control);
		} else {
			jdbc.update("UPDATE licencia_control SET ultima_fecha = ?, control = ? WHERE id = 1", fecha, control);
		}
	}

	private static boolean controlValido(LocalDate fecha, String control) {
		return fecha != null && control(fecha).equals(control);
	}

	private static String control(LocalDate fecha) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(CLAVE_CONTROL, "HmacSHA256"));
			return HexFormat.of().formatHex(mac.doFinal(fecha.toString().getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---------------------------------------------------------------- identificador de equipo

	/** Identificador estable del equipo (MachineGuid de Windows o /etc/machine-id en Linux). */
	static final class MaquinaId {

		private MaquinaId() {
		}

		static String obtener() {
			try {
				if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
					return leerMachineGuidWindows();
				}
				Path p = Paths.get("/etc/machine-id");
				if (Files.exists(p)) {
					return Files.readString(p).trim();
				}
			} catch (IOException e) {
				LOGGER.warn("Licencia: no se pudo obtener el ID del equipo: {}", e.getMessage());
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			return "desconocido";
		}

		private static String leerMachineGuidWindows() throws IOException, InterruptedException {
			Process p = new ProcessBuilder("reg", "query", "HKLM\\SOFTWARE\\Microsoft\\Cryptography",
					"/v", "MachineGuid").redirectErrorStream(true).start();
			String resultado = "desconocido";
			try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
				String linea;
				while ((linea = r.readLine()) != null) {
					if (linea.contains("MachineGuid")) {
						String[] partes = linea.trim().split("\\s+");
						resultado = partes[partes.length - 1];
					}
				}
			}
			p.waitFor(5, TimeUnit.SECONDS);
			return resultado;
		}
	}
}
