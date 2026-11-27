package py.com.prestosoftware.ui.main;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.lang.reflect.InvocationTargetException;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JWindow;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Ventana de carga que se muestra mientras arranca el contexto de Spring,
 * para que el usuario sepa que la aplicación se está iniciando.
 */
public final class StartupSplash {

	private static final Color FONDO = new Color(33, 64, 105);
	private static final Color TEXTO = Color.WHITE;
	private static final Color TEXTO_SECUNDARIO = new Color(200, 215, 235);

	private JWindow window;
	private JLabel lblEstado;

	private StartupSplash() {
	}

	/** Crea y muestra la ventana de carga. Puede llamarse desde cualquier hilo. */
	public static StartupSplash show() {
		StartupSplash splash = new StartupSplash();
		runOnEdt(splash::build);
		return splash;
	}

	private void build() {
		JLabel lblTitulo = new JLabel("SOFTWARE DE GESTIÓN EMPRESARIAL", SwingConstants.CENTER);
		lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 18));
		lblTitulo.setForeground(TEXTO);

		lblEstado = new JLabel("Iniciando la aplicación, por favor espere...", SwingConstants.CENTER);
		lblEstado.setFont(new Font("Segoe UI", Font.PLAIN, 13));
		lblEstado.setForeground(TEXTO_SECUNDARIO);

		JProgressBar progress = new JProgressBar();
		progress.setIndeterminate(true);
		progress.setPreferredSize(new Dimension(360, 14));
		progress.setBorderPainted(false);

		JPanel textos = new JPanel(new BorderLayout(0, 12));
		textos.setOpaque(false);
		textos.add(lblTitulo, BorderLayout.NORTH);
		textos.add(lblEstado, BorderLayout.CENTER);

		JPanel content = new JPanel(new BorderLayout(0, 24));
		content.setBackground(FONDO);
		content.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(FONDO.darker(), 1),
				BorderFactory.createEmptyBorder(36, 40, 32, 40)));
		content.add(textos, BorderLayout.CENTER);
		content.add(progress, BorderLayout.SOUTH);

		window = new JWindow();
		window.setContentPane(content);
		window.setSize(480, 190);
		window.setLocationRelativeTo(null);
		window.setAlwaysOnTop(true);
		window.setVisible(true);
	}

	/** Actualiza el mensaje que se muestra debajo del título. */
	public void setEstado(String mensaje) {
		SwingUtilities.invokeLater(() -> {
			if (lblEstado != null) {
				lblEstado.setText(mensaje);
			}
		});
	}

	/** Cierra la ventana de carga. */
	public void close() {
		SwingUtilities.invokeLater(() -> {
			if (window != null) {
				window.dispose();
				window = null;
			}
		});
	}

	private static void runOnEdt(Runnable r) {
		if (SwingUtilities.isEventDispatchThread()) {
			r.run();
			return;
		}
		try {
			SwingUtilities.invokeAndWait(r);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (InvocationTargetException e) {
			throw new IllegalStateException("No se pudo mostrar la pantalla de inicio", e.getCause());
		}
	}
}
