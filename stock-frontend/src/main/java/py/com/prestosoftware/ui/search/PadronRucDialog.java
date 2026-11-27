package py.com.prestosoftware.ui.search;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import py.com.prestosoftware.client.PadronRucApiClient;
import py.com.prestosoftware.ui.helpers.GlobalVars;
import py.com.prestosoftware.ui.helpers.Tema;

/**
 * CONFIG > ACTUALIZAR PADRON RUC: muestra la ultima actualizacion del padron de la DNIT
 * y permite descargar uno nuevo (lo hace el backend; aca se muestra el avance).
 */
@Component
public class PadronRucDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private final PadronRucApiClient api;
	private final JLabel lblUltima = new JLabel();
	private final JLabel lblRegistros = new JLabel();
	private final JLabel lblFechaDnit = new JLabel();
	private final JLabel lblProgreso = new JLabel(" ");
	private final JProgressBar barra = new JProgressBar();
	private final JButton btnActualizar = new JButton("Actualizar ahora");
	private final Timer timer;

	public PadronRucDialog(PadronRucApiClient api) {
		this.api = api;
		setTitle("PADRON DE RUC (DNIT)");
		setModal(true);
		setDefaultCloseOperation(HIDE_ON_CLOSE);

		JPanel datos = new JPanel(new GridLayout(0, 2, 10, 8));
		datos.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
		datos.add(new JLabel("Ultima actualizacion:"));
		datos.add(lblUltima);
		datos.add(new JLabel("Contribuyentes:"));
		datos.add(lblRegistros);
		datos.add(new JLabel("Datos de la DNIT al:"));
		datos.add(lblFechaDnit);

		JLabel ayuda = new JLabel("<html><div style='width:380px'>Descarga el listado de RUC publicado por la DNIT (unos 40 MB) y lo carga "
				+ "en el sistema. Tarda alrededor de un minuto; mientras tanto se puede seguir trabajando.<br>"
				+ "Tambien se actualiza solo cada mes.</div></html>");
		ayuda.setForeground(Tema.TENUE);

		JPanel avance = new JPanel(new BorderLayout(0, 6));
		avance.setBorder(BorderFactory.createEmptyBorder(0, 16, 8, 16));
		avance.add(ayuda, BorderLayout.NORTH);
		JPanel estadoCarga = new JPanel(new BorderLayout(0, 6));
		estadoCarga.add(barra, BorderLayout.NORTH);
		estadoCarga.add(lblProgreso, BorderLayout.CENTER);
		avance.add(estadoCarga, BorderLayout.CENTER);

		JButton btnCerrar = new JButton("Cerrar");
		btnCerrar.addActionListener(e -> setVisible(false));
		btnActualizar.addActionListener(e -> actualizar());
		Tema.botonPrincipal(btnActualizar);
		JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		botones.add(btnActualizar);
		botones.add(btnCerrar);

		getContentPane().setLayout(new BorderLayout());
		getContentPane().add(datos, BorderLayout.NORTH);
		getContentPane().add(avance, BorderLayout.CENTER);
		getContentPane().add(botones, BorderLayout.SOUTH);
		lblRegistros.setFont(lblRegistros.getFont().deriveFont(Font.BOLD));
		setSize(540, 320);
		setLocationRelativeTo(null);

		// mientras esta abierto y hay una actualizacion en curso, refresca el avance
		timer = new Timer(1500, e -> refrescar());
	}

	public void abrir() {
		refrescar();
		timer.start();
		setVisible(true);
		timer.stop();
	}

	private void actualizar() {
		btnActualizar.setEnabled(false);
		new SwingWorker<String, Void>() {
			@Override
			protected String doInBackground() {
				try {
					api.actualizar(GlobalVars.USER);
					return null;
				} catch (HttpClientErrorException.Conflict e) {
					return null; // ya habia una en curso: se muestra su avance
				} catch (Exception e) {
					return "No se pudo iniciar la actualizacion: " + e.getMessage();
				}
			}

			@Override
			protected void done() {
				try {
					String error = get();
					if (error != null) {
						lblProgreso.setText(error);
						lblProgreso.setForeground(Tema.NEGATIVO);
					}
				} catch (Exception ignored) {
				}
				refrescar();
			}
		}.execute();
	}

	private void refrescar() {
		new SwingWorker<Map<String, Object>, Void>() {
			@Override
			protected Map<String, Object> doInBackground() {
				return api.estado();
			}

			@Override
			protected void done() {
				try {
					mostrar(get());
				} catch (Exception e) {
					lblProgreso.setText("No se pudo consultar el backend.");
					lblProgreso.setForeground(Tema.NEGATIVO);
					btnActualizar.setEnabled(true);
				}
			}
		}.execute();
	}

	private void mostrar(Map<String, Object> e) {
		Object fecha = e.get("ultimaActualizacion");
		lblUltima.setText(fecha == null ? "Nunca" : formatear(fecha.toString()));
		Object reg = e.get("registros");
		lblRegistros.setText(reg == null ? "-" : NumberFormat.getIntegerInstance(new Locale("es", "PY")).format(((Number) reg).longValue()));
		Object dnit = e.get("fechaDnit");
		lblFechaDnit.setText(dnit == null ? "-" : dnit.toString());

		boolean enCurso = Boolean.TRUE.equals(e.get("enEjecucion"));
		barra.setIndeterminate(enCurso);
		btnActualizar.setEnabled(!enCurso);
		Object error = e.get("error");
		Object progreso = e.get("progreso");
		if (error != null) {
			lblProgreso.setText("Error: " + error);
			lblProgreso.setForeground(Tema.NEGATIVO);
		} else if (progreso != null) {
			lblProgreso.setText(progreso.toString());
			lblProgreso.setForeground(enCurso ? Tema.texto() : Tema.POSITIVO);
		} else {
			lblProgreso.setText(" ");
		}
	}

	private static String formatear(String iso) {
		try {
			return LocalDateTime.parse(iso).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
		} catch (Exception ex) {
			return iso;
		}
	}
}
