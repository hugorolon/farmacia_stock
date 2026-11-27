package py.com.prestosoftware.ui.helpers;

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.WindowEvent;

import javax.swing.JButton;
import javax.swing.UIManager;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;

/**
 * Estilo visual "Unicosoft oscuro": FlatLaf oscuro con los colores de la marca.
 * Se aplica una sola vez al iniciar, antes de crear cualquier ventana.
 * Las pantallas usan los colores de esta clase en lugar de colores fijos (Color.BLACK, Color.WHITE...).
 */
public final class Tema {

	/** Colores de la marca (logo). */
	public static final Color AZUL = new Color(0x2B3A8F);
	public static final Color NARANJA = new Color(0xF5A623);

	/** Colores con significado, legibles sobre fondo oscuro. */
	public static final Color NEGATIVO = new Color(0xFF6B6B);
	public static final Color POSITIVO = new Color(0x5BD17A);
	public static final Color ATENCION = new Color(0xF5A623);
	public static final Color ENLACE = new Color(0x7AA2FF);
	public static final Color TENUE = new Color(0x9A9CA5);
	/** Fondo de celdas editables (antes amarillo claro). */
	public static final Color EDITABLE = new Color(0x3A3726);
	/** Fila alterna de las tablas. */
	public static final Color FILA_ALTERNA = new Color(0x2A2C33);

	public static final String FUENTE = "Segoe UI";

	private static boolean aplicado;

	private Tema() {
	}

	public static synchronized void aplicar() {
		if (aplicado) {
			return;
		}
		aplicado = true;
		try {
			UIManager.put("Component.arc", 8);
			UIManager.put("Button.arc", 10);
			UIManager.put("TextComponent.arc", 6);
			UIManager.put("Component.focusWidth", 1);
			UIManager.put("Component.accentColor", NARANJA);
			UIManager.put("Component.focusColor", NARANJA);
			UIManager.put("Component.focusedBorderColor", NARANJA);
			UIManager.put("TabbedPane.underlineColor", NARANJA);
			UIManager.put("TabbedPane.inactiveUnderlineColor", NARANJA);
			UIManager.put("TitledBorder.titleColor", NARANJA);
			UIManager.put("TableHeader.background", AZUL);
			UIManager.put("TableHeader.foreground", Color.WHITE);
			UIManager.put("TableHeader.height", 30);
			UIManager.put("Table.showHorizontalLines", true);
			UIManager.put("Table.showVerticalLines", false);
			UIManager.put("Table.alternateRowColor", FILA_ALTERNA);
			UIManager.put("Table.rowHeight", 26);
			UIManager.put("defaultFont", new Font(FUENTE, Font.PLAIN, 13));
			// acento de toda la interfaz (combos, selecciones, checks) con el naranja de la marca
			com.formdev.flatlaf.FlatLaf.setGlobalExtraDefaults(java.util.Map.of("@accentColor", "#F5A623"));
			FlatMacDarkLaf.setup();
			instalarDecorador();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/** Color de texto normal del tema (en lugar de Color.BLACK). */
	public static Color texto() {
		Color c = UIManager.getColor("Label.foreground");
		return c == null ? Color.LIGHT_GRAY : c;
	}

	/** Fondo de tablas (en lugar de Color.WHITE). */
	public static Color fondoTabla() {
		Color c = UIManager.getColor("Table.background");
		return c == null ? Color.DARK_GRAY : c;
	}

	/** Fondo de paneles (en lugar de Color.WHITE). */
	public static Color fondoPanel() {
		Color c = UIManager.getColor("Panel.background");
		return c == null ? Color.DARK_GRAY : c;
	}

	/** Boton principal de la pantalla (Guardar, Aceptar...): naranja de la marca. */
	public static void botonPrincipal(JButton b) {
		b.putClientProperty("FlatLaf.style", "background: #F5A623; foreground: #1B1B1F; font: bold");
	}

	/** Al abrir cada ventana, resalta su boton Guardar sin tener que tocar cada pantalla. */
	private static void instalarDecorador() {
		Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
			if (e.getID() == WindowEvent.WINDOW_OPENED && e.getSource() instanceof Window w) {
				decorar(w);
			}
		}, AWTEvent.WINDOW_EVENT_MASK);
	}

	private static void decorar(Container c) {
		for (Component k : c.getComponents()) {
			if (k instanceof JButton b && b.getText() != null) {
				String t = b.getText().trim().toUpperCase();
				if (t.equals("GUARDAR") || t.equals("ACEPTAR")) {
					botonPrincipal(b);
				}
			}
			if (k instanceof Container cc) {
				decorar(cc);
			}
		}
	}
}
