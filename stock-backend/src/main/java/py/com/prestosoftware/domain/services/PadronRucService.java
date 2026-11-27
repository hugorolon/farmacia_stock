package py.com.prestosoftware.domain.services;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.sql.DataSource;

import org.postgresql.PGConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Padron de RUC de la DNIT (ex SET). Se descarga de la pagina publica "Listado de RUC con sus equivalencias"
 * (diez archivos ruc0.zip..ruc9.zip, lineas "RUC|RAZON SOCIAL|DV|RUC ANTERIOR|ESTADO|") y se guarda en padron_ruc.
 * La carga se hace en una tabla nueva y al final se reemplaza la anterior, asi las consultas siguen funcionando.
 */
@Service
public class PadronRucService {

	private static final Logger LOG = LoggerFactory.getLogger(PadronRucService.class);

	/** Enlaces de la pagina: /documents/.../ruc3.zip/<uuid>?t=... (el uuid cambia en cada publicacion). */
	private static final Pattern ENLACE_ZIP = Pattern.compile("href=\"([^\"]*/ruc(\\d)\\.zip/[^\"]*)\"");
	private static final Pattern ACTUALIZADO = Pattern.compile("Actualizado al ([0-9]{1,2}-[0-9]{1,2}-[0-9]{2,4})");

	public record Contribuyente(String ruc, String dv, String razonSocial, String nombre, String rucAnterior,
			String estado) {
	}

	public record Estado(boolean enEjecucion, String progreso, String error, LocalDateTime ultimaActualizacion,
			Long registros, String fechaDnit) {
	}

	private final DataSource dataSource;
	private final String paginaUrl;
	private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
			.connectTimeout(Duration.ofSeconds(30)).build();

	private volatile boolean enEjecucion;
	private volatile String progreso;
	private volatile String error;

	public PadronRucService(DataSource dataSource,
			@Value("${padron-ruc.pagina:https://www.dnit.gov.py/web/portal-institucional/listado-de-ruc-con-sus-equivalencias}") String paginaUrl) {
		this.dataSource = dataSource;
		this.paginaUrl = paginaUrl;
	}

	// ------------------------------------------------------------------ consulta

	/** Busca por RUC o cedula; acepta "1234567", "1234567-8" o con puntos. */
	public Contribuyente buscar(String texto) {
		String ruc = normalizar(texto);
		if (ruc.isEmpty()) {
			return null;
		}
		String sql = "SELECT ruc, dv, razon_social, ruc_anterior, estado FROM padron_ruc WHERE ruc = ?";
		try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, ruc);
			try (ResultSet rs = ps.executeQuery()) {
				if (!rs.next()) {
					return null;
				}
				String dv = rs.getString(2);
				if (dv == null || dv.isBlank()) {
					dv = String.valueOf(calcularDv(ruc));
				}
				String razon = rs.getString(3);
				return new Contribuyente(rs.getString(1), dv, razon, nombreParaMostrar(razon), rs.getString(4),
						rs.getString(5));
			}
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo consultar el padron de RUC: " + e.getMessage(), e);
		}
	}

	/** "1.234.567-8" -> "1234567" (sin el digito verificador). */
	static String normalizar(String texto) {
		if (texto == null) {
			return "";
		}
		String t = texto.trim().toUpperCase().replace(".", "").replace(" ", "");
		int guion = t.indexOf('-');
		return guion >= 0 ? t.substring(0, guion) : t;
	}

	/** Personas vienen "APELLIDO, NOMBRE": se muestra "NOMBRE APELLIDO". Empresas quedan igual. */
	static String nombreParaMostrar(String razon) {
		if (razon == null) {
			return "";
		}
		int coma = razon.indexOf(',');
		if (coma < 0) {
			return razon.trim();
		}
		String apellido = razon.substring(0, coma).trim();
		String nombre = razon.substring(coma + 1).trim();
		return nombre.isEmpty() ? apellido : nombre + " " + apellido;
	}

	/** Digito verificador del RUC paraguayo (modulo 11, base maxima 11). */
	public static int calcularDv(String ruc) {
		StringBuilder num = new StringBuilder();
		for (char ch : ruc.toUpperCase().toCharArray()) {
			num.append(Character.isDigit(ch) ? String.valueOf(ch) : String.valueOf((int) ch));
		}
		int k = 2, total = 0;
		for (int i = num.length() - 1; i >= 0; i--) {
			if (k > 11) {
				k = 2;
			}
			total += (num.charAt(i) - '0') * k++;
		}
		int resto = total % 11;
		return resto > 1 ? 11 - resto : 0;
	}

	// ------------------------------------------------------------------ actualizacion

	public Estado estado() {
		LocalDateTime fecha = null;
		Long registros = null;
		String fechaDnit = null;
		try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
				ResultSet rs = st.executeQuery("SELECT fecha, registros, fecha_dnit FROM padron_ruc_actualizacion WHERE id = 1")) {
			if (rs.next()) {
				fecha = rs.getTimestamp(1).toLocalDateTime();
				registros = rs.getLong(2);
				fechaDnit = rs.getString(3);
			}
		} catch (Exception e) {
			LOG.warn("No se pudo leer la ultima actualizacion del padron: {}", e.getMessage());
		}
		return new Estado(enEjecucion, progreso, error, fecha, registros, fechaDnit);
	}

	/** Inicia la actualizacion en segundo plano; false si ya hay una en curso. */
	public synchronized boolean iniciar(String usuario) {
		if (enEjecucion) {
			return false;
		}
		enEjecucion = true;
		error = null;
		progreso = "Iniciando...";
		Thread t = new Thread(() -> {
			try {
				actualizar(usuario);
			} catch (Throwable e) {
				// Throwable: un Error (p.ej. falta de memoria) tambien debe verse en la pantalla
				LOG.error("Error al actualizar el padron de RUC", e);
				error = e.getMessage() == null ? e.toString() : e.getMessage();
			} finally {
				enEjecucion = false;
			}
		}, "padron-ruc");
		t.setDaemon(true);
		t.start();
		return true;
	}

	/** Tarea mensual (por defecto el dia 5 a las 03:00). Se desactiva con padron-ruc.cron: "-". */
	@Scheduled(cron = "${padron-ruc.cron:0 0 3 5 * *}")
	public void actualizacionProgramada() {
		LOG.info("Actualizacion programada del padron de RUC");
		iniciar("AUTOMATICO");
	}

	private void actualizar(String usuario) throws Exception {
		progreso = "Leyendo la pagina de la DNIT...";
		String pagina = new String(descargar(paginaUrl), StandardCharsets.UTF_8);
		Map<Integer, String> enlaces = new TreeMap<>();
		Matcher m = ENLACE_ZIP.matcher(pagina);
		while (m.find()) {
			enlaces.putIfAbsent(Integer.parseInt(m.group(2)), URI.create(paginaUrl).resolve(m.group(1).replace("&amp;", "&")).toString());
		}
		if (enlaces.size() != 10) {
			throw new IllegalStateException("La pagina de la DNIT no tiene los 10 archivos ruc0..ruc9.zip (encontrados: "
					+ enlaces.keySet() + "). Puede que haya cambiado el formato de la pagina.");
		}
		Matcher f = ACTUALIZADO.matcher(pagina);
		String fechaDnit = f.find() ? f.group(1) : null;

		try (Connection c = dataSource.getConnection()) {
			c.setAutoCommit(true);
			try (Statement st = c.createStatement()) {
				st.execute("DROP TABLE IF EXISTS padron_ruc_carga");
				st.execute("CREATE UNLOGGED TABLE padron_ruc_carga (ruc varchar(20), dv varchar(2), razon_social varchar(300), "
						+ "ruc_anterior varchar(30), estado varchar(40))");
			}
			var copy = c.unwrap(PGConnection.class).getCopyAPI();
			long total = 0;
			for (Map.Entry<Integer, String> e : enlaces.entrySet()) {
				progreso = "Descargando ruc" + e.getKey() + ".zip (" + (e.getKey() + 1) + " de 10)...";
				String texto = leerZip(descargar(e.getValue()));
				progreso = "Cargando ruc" + e.getKey() + ".zip (" + (e.getKey() + 1) + " de 10)...";
				StringBuilder csv = new StringBuilder(texto.length() + 1024);
				long n = 0;
				for (String linea : texto.split("\r?\n")) {
					String[] p = linea.split("\\|", -1);
					if (p.length > 6) {
						// la razon social trae '|' adentro: los ultimos 4 campos son DV, RUC anterior, estado y ""
						int campos = p.length;
						String razon = String.join(" ", java.util.Arrays.copyOfRange(p, 1, campos - 4));
						p = new String[] { p[0], razon, p[campos - 4], p[campos - 3], p[campos - 2] };
					}
					if (p.length < 5 || p[0].isBlank() || p[1].isBlank()) {
						continue;
					}
					csv.append(campo(p[0].trim(), 20)).append(',')
							.append(campo(p[2].trim(), 2)).append(',')
							.append(campo(corregir(p[1]), 300)).append(',')
							.append(campo(p[3].trim(), 30)).append(',')
							.append(campo(p[4].trim(), 40)).append('\n');
					n++;
				}
				copy.copyIn("COPY padron_ruc_carga (ruc, dv, razon_social, ruc_anterior, estado) FROM STDIN WITH (FORMAT csv)",
						new StringReader(csv.toString()));
				total += n;
				LOG.info("Padron RUC: ruc{}.zip -> {} registros", e.getKey(), n);
			}
			if (total < 100_000) {
				throw new IllegalStateException("Se leyeron solo " + total + " registros; no se reemplaza el padron actual.");
			}

			progreso = "Indexando " + total + " registros...";
			c.setAutoCommit(false);
			try (Statement st = c.createStatement()) {
				st.execute("DROP TABLE IF EXISTS padron_ruc_nuevo");
				st.execute("CREATE TABLE padron_ruc_nuevo AS SELECT DISTINCT ON (ruc) ruc, dv, razon_social, ruc_anterior, estado "
						+ "FROM padron_ruc_carga ORDER BY ruc");
				st.execute("ALTER TABLE padron_ruc_nuevo ALTER COLUMN razon_social SET NOT NULL");
				st.execute("ALTER TABLE padron_ruc_nuevo ADD CONSTRAINT padron_ruc_nuevo_pkey PRIMARY KEY (ruc)");
				st.execute("DROP TABLE IF EXISTS padron_ruc");
				st.execute("ALTER TABLE padron_ruc_nuevo RENAME TO padron_ruc");
				st.execute("ALTER INDEX padron_ruc_nuevo_pkey RENAME TO padron_ruc_pkey");
				st.execute("DROP TABLE padron_ruc_carga");
				long registros;
				try (ResultSet rs = st.executeQuery("SELECT count(*) FROM padron_ruc")) {
					rs.next();
					registros = rs.getLong(1);
				}
				try (PreparedStatement ps = c.prepareStatement(
						"INSERT INTO padron_ruc_actualizacion (id, fecha, registros, fecha_dnit, usuario) VALUES (1, ?, ?, ?, ?) "
								+ "ON CONFLICT (id) DO UPDATE SET fecha = EXCLUDED.fecha, registros = EXCLUDED.registros, "
								+ "fecha_dnit = EXCLUDED.fecha_dnit, usuario = EXCLUDED.usuario")) {
					ps.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now()));
					ps.setLong(2, registros);
					ps.setString(3, fechaDnit);
					ps.setString(4, usuario);
					ps.executeUpdate();
				}
				c.commit();
				progreso = "Listo: " + registros + " contribuyentes.";
				LOG.info("Padron RUC actualizado: {} registros (DNIT al {})", registros, fechaDnit);
			} catch (Exception e) {
				c.rollback();
				throw e;
			} finally {
				c.setAutoCommit(true);
			}
		}
	}

	private byte[] descargar(String url) throws Exception {
		HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5))
				.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)").GET().build();
		HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
		if (resp.statusCode() != 200) {
			throw new IllegalStateException("La DNIT respondio " + resp.statusCode() + " al descargar " + url);
		}
		return resp.body();
	}

	private static String leerZip(byte[] zip) throws Exception {
		try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
			ZipEntry e = z.getNextEntry();
			if (e == null) {
				throw new IllegalStateException("Archivo zip vacio");
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			InputStream in = z;
			in.transferTo(out);
			// el archivo viene en UTF-8; los bytes invalidos quedan como U+FFFD y se corrigen despues
			return out.toString(StandardCharsets.UTF_8);
		}
	}

	/** Campo CSV entre comillas; vacio = NULL. */
	private static String campo(String v, int max) {
		if (v == null || v.isEmpty()) {
			return "";
		}
		if (v.length() > max) {
			v = v.substring(0, max);
		}
		return '"' + v.replace("\"", "\"\"") + '"';
	}

	/**
	 * El archivo de la DNIT trae la Ñ (y la Ü) rotas: "PE�A", "CAÿ��ETE". Cada tramo de caracteres
	 * invalidos se reemplaza por Ñ, o por Ü en "GÜE"/"GÜI". Ademas se quitan espacios dobles.
	 */
	static String corregir(String s) {
		StringBuilder sb = new StringBuilder(s.length());
		int i = 0;
		while (i < s.length()) {
			char ch = s.charAt(i);
			if (sospechoso(ch)) {
				// tramo de caracteres raros, p.ej. "�", "ÿ��" o "Ã¿ÂÑ" (doble codificacion)
				int j = i;
				boolean roto = false;
				while (j < s.length() && sospechoso(s.charAt(j))) {
					roto |= marcaDeRotura(s.charAt(j));
					j++;
				}
				if (!roto) {
					// letras validas (PEÑA, JOÃO): se dejan como estan
					sb.append(s, i, j);
					i = j;
					continue;
				}
				char antes = sb.length() > 0 ? sb.charAt(sb.length() - 1) : ' ';
				char despues = j < s.length() ? s.charAt(j) : ' ';
				sb.append(antes == 'G' && (despues == 'E' || despues == 'I') ? 'Ü' : 'Ñ');
				i = j;
			} else {
				if (!(ch == ' ' && sb.length() > 0 && sb.charAt(sb.length() - 1) == ' ')) {
					sb.append(ch);
				}
				i++;
			}
		}
		return sb.toString().trim();
	}

	/** Caracteres que pueden formar parte de una Ñ/Ü rota. */
	private static boolean sospechoso(char ch) {
		return marcaDeRotura(ch) || ch == 'Ã' || ch == 'Â' || ch == 'Å' || ch == 'Ñ' || ch == 'Ü';
	}

	/** Caracteres que nunca aparecen en un nombre valido: indican texto roto. */
	private static boolean marcaDeRotura(char ch) {
		return ch == '�' || ch == 'ÿ' || ch == '¿' || ch > 'ÿ' || (ch < ' ' && ch != '\t');
	}
}
