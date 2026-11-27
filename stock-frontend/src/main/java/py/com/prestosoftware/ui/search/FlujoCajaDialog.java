package py.com.prestosoftware.ui.search;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import org.springframework.beans.factory.annotation.Autowired;

import py.com.prestosoftware.client.FlujoCajaApiClient;
import py.com.prestosoftware.ui.helpers.FormatearValor;
import py.com.prestosoftware.util.Notifications;

/**
 * Flujo de caja proyectado: lo que se va a cobrar (cuotas de clientes) y pagar (cuotas a proveedores)
 * por semana o mes, con el saldo proyectado a partir del saldo disponible hoy.
 * Lo vencido se muestra en una fila aparte; opcionalmente se suma al primer periodo.
 * Seleccionando una fila se ve el detalle de cuotas abajo.
 */
@org.springframework.stereotype.Component
public class FlujoCajaDialog extends JDialog {

	private static final long serialVersionUID = 1L;
	private static final int FILA_VENCIDO = -1;

	private final FlujoCajaApiClient service;

	private final JComboBox<String> cbPeriodo = new JComboBox<>(new String[] { "SEMANAL", "MENSUAL" });
	private final JSpinner spCantidad = new JSpinner(new SpinnerNumberModel(12, 1, 104, 1));
	private final JTextField tfSaldoInicial = new JTextField("0", 12);
	private final JCheckBox chVencido = new JCheckBox("Sumar lo vencido al primer periodo");

	private final JLabel lblCobrar = valor();
	private final JLabel lblPagar = valor();
	private final JLabel lblNeto = valor();
	private final JLabel lblSaldoFinal = valor();
	private final JLabel lblSaldoMinimo = valor();
	private final JLabel lblDetalle = new JLabel(" ");

	/** Fila del resumen: periodo (-1 = vencido), rango, cobrar, pagar, saldo acumulado. */
	private static class Fila {
		int periodo;
		String rango;
		double cobrar, pagar, saldo;
		boolean informativa; // vencido sin sumar: no afecta el saldo
	}

	private final List<Fila> filas = new ArrayList<>();
	private List<Map<String, Object>> cuotas = new ArrayList<>();
	private final List<Map<String, Object>> detalle = new ArrayList<>();
	private final ResumenModel resumenModel = new ResumenModel();
	private final DetalleModel detalleModel = new DetalleModel();
	private final JTable tbResumen = new JTable(resumenModel);
	private final JTable tbDetalle = new JTable(detalleModel);

	@Autowired
	public FlujoCajaDialog(FlujoCajaApiClient service) {
		this.service = service;

		setTitle("FLUJO DE CAJA PROYECTADO");
		setModal(true);
		setSize(1000, 680);
		getContentPane().setLayout(new BorderLayout());

		JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
		filtros.add(new JLabel("Periodos:"));
		filtros.add(cbPeriodo);
		filtros.add(new JLabel("Cantidad:"));
		filtros.add(spCantidad);
		filtros.add(new JLabel("Saldo disponible hoy (caja + bancos):"));
		tfSaldoInicial.setHorizontalAlignment(SwingConstants.RIGHT);
		filtros.add(tfSaldoInicial);
		filtros.add(chVencido);
		JButton btnConsultar = new JButton("Consultar");
		btnConsultar.addActionListener(e -> consultar());
		filtros.add(btnConsultar);
		getContentPane().add(filtros, BorderLayout.NORTH);

		cbPeriodo.addActionListener(e -> spCantidad.setValue("MENSUAL".equals(cbPeriodo.getSelectedItem()) ? 6 : 12));
		tfSaldoInicial.addActionListener(e -> recalcular());
		chVencido.addActionListener(e -> recalcular());

		// --- resumen por periodo ---
		tbResumen.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		tbResumen.setRowHeight(24);
		DefaultTableCellRenderer monto = new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable t, Object value, boolean sel, boolean focus,
					int row, int col) {
				Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
				setHorizontalAlignment(col == 0 ? SwingConstants.LEFT : SwingConstants.RIGHT);
				Fila f = filas.get(row);
				setFont(getFont().deriveFont(col == 4 ? Font.BOLD : Font.PLAIN));
				if (!sel) {
					Color color = py.com.prestosoftware.ui.helpers.Tema.texto();
					if (f.periodo == FILA_VENCIDO) {
						color = f.informativa ? py.com.prestosoftware.ui.helpers.Tema.TENUE : py.com.prestosoftware.ui.helpers.Tema.ATENCION;
					}
					if (col == 3) {
						color = f.cobrar - f.pagar < 0 ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.POSITIVO;
					}
					if (col == 4 && !f.informativa) {
						color = f.saldo < 0 ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.texto();
					}
					c.setForeground(color);
				}
				return c;
			}
		};
		for (int c = 0; c < resumenModel.getColumnCount(); c++) {
			tbResumen.getColumnModel().getColumn(c).setCellRenderer(monto);
		}
		tbResumen.getColumnModel().getColumn(0).setPreferredWidth(230);
		tbResumen.getSelectionModel().addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting()) {
				mostrarDetalle();
			}
		});

		// --- detalle de cuotas ---
		tbDetalle.setRowHeight(20);
		DefaultTableCellRenderer derecha = new DefaultTableCellRenderer();
		derecha.setHorizontalAlignment(SwingConstants.RIGHT);
		tbDetalle.getColumnModel().getColumn(2).setCellRenderer(derecha);
		tbDetalle.getColumnModel().getColumn(5).setCellRenderer(derecha);
		tbDetalle.getColumnModel().getColumn(3).setPreferredWidth(260);
		tbDetalle.getColumnModel().getColumn(4).setPreferredWidth(180);
		JPanel pnlDetalle = new JPanel(new BorderLayout());
		lblDetalle.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
		pnlDetalle.add(lblDetalle, BorderLayout.NORTH);
		pnlDetalle.add(new JScrollPane(tbDetalle), BorderLayout.CENTER);

		JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(tbResumen), pnlDetalle);
		split.setResizeWeight(0.55);
		getContentPane().add(split, BorderLayout.CENTER);

		// --- totales ---
		JPanel totales = new JPanel(new GridLayout(2, 5, 10, 2));
		totales.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		for (String t : new String[] { "Total a cobrar", "Total a pagar", "Neto del periodo", "Saldo final proyectado",
				"Saldo mas bajo" }) {
			JLabel l = new JLabel(t);
			l.setHorizontalAlignment(SwingConstants.RIGHT);
			totales.add(l);
		}
		totales.add(lblCobrar);
		totales.add(lblPagar);
		totales.add(lblNeto);
		totales.add(lblSaldoFinal);
		totales.add(lblSaldoMinimo);
		JPanel sur = new JPanel(new BorderLayout());
		sur.add(totales, BorderLayout.CENTER);
		JButton btnCerrar = new JButton("Cerrar");
		btnCerrar.addActionListener(e -> dispose());
		JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		botones.add(btnCerrar);
		sur.add(botones, BorderLayout.EAST);
		getContentPane().add(sur, BorderLayout.SOUTH);

		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		setLocationRelativeTo(null);
	}

	public void abrir() {
		consultar();
		setVisible(true);
	}

	private Map<String, Object> ultimo;

	private void consultar() {
		boolean mensual = "MENSUAL".equals(cbPeriodo.getSelectedItem());
		try {
			ultimo = service.getFlujo(mensual, (Integer) spCantidad.getValue());
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo obtener el flujo de caja.");
			return;
		}
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> c = (List<Map<String, Object>>) ultimo.get("cuotas");
		cuotas = c == null ? new ArrayList<>() : c;
		recalcular();
	}

	/** Arma las filas y el saldo acumulado; no vuelve a consultar al backend. */
	private void recalcular() {
		if (ultimo == null) {
			return;
		}
		double saldo;
		try {
			String t = tfSaldoInicial.getText().trim();
			saldo = t.isEmpty() ? 0d : FormatearValor.stringToDouble(t);
		} catch (Exception e) {
			Notifications.showAlert("Saldo disponible invalido.");
			return;
		}
		boolean sumarVencido = chVencido.isSelected();

		filas.clear();
		Fila venc = new Fila();
		venc.periodo = FILA_VENCIDO;
		venc.rango = "VENCIDO (antes del " + ultimo.get("hoy") + ")" + (sumarVencido ? "" : "  - no suma");
		venc.cobrar = num(ultimo.get("vencidoCobrar"));
		venc.pagar = num(ultimo.get("vencidoPagar"));
		venc.informativa = !sumarVencido;
		if (sumarVencido) {
			saldo += venc.cobrar - venc.pagar;
		}
		venc.saldo = saldo;
		filas.add(venc);

		double totalCobrar = sumarVencido ? venc.cobrar : 0, totalPagar = sumarVencido ? venc.pagar : 0;
		double minimo = saldo;
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> periodos = (List<Map<String, Object>>) ultimo.get("periodos");
		for (Map<String, Object> p : periodos) {
			Fila f = new Fila();
			f.periodo = ((Number) p.get("periodo")).intValue();
			f.rango = p.get("desde") + "  al  " + p.get("hasta");
			f.cobrar = num(p.get("cobrar"));
			f.pagar = num(p.get("pagar"));
			saldo += f.cobrar - f.pagar;
			f.saldo = saldo;
			minimo = Math.min(minimo, saldo);
			totalCobrar += f.cobrar;
			totalPagar += f.pagar;
			filas.add(f);
		}
		resumenModel.fireTableDataChanged();

		lblCobrar.setText(fmt(totalCobrar));
		lblPagar.setText(fmt(totalPagar));
		lblNeto.setText(fmt(totalCobrar - totalPagar));
		lblNeto.setForeground(totalCobrar - totalPagar < 0 ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.POSITIVO);
		lblSaldoFinal.setText(fmt(saldo));
		lblSaldoFinal.setForeground(saldo < 0 ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.texto());
		lblSaldoMinimo.setText(fmt(minimo));
		lblSaldoMinimo.setForeground(minimo < 0 ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.texto());

		if (!filas.isEmpty()) {
			tbResumen.setRowSelectionInterval(filas.size() > 1 ? 1 : 0, filas.size() > 1 ? 1 : 0);
		}
	}

	private void mostrarDetalle() {
		detalle.clear();
		int row = tbResumen.getSelectedRow();
		if (row >= 0 && row < filas.size()) {
			Fila f = filas.get(row);
			for (Map<String, Object> c : cuotas) {
				if (((Number) c.get("periodo")).intValue() == f.periodo) {
					detalle.add(c);
				}
			}
			lblDetalle.setText("Detalle: " + f.rango + "  -  " + detalle.size() + " cuota(s)");
		}
		detalleModel.fireTableDataChanged();
	}

	private static JLabel valor() {
		JLabel l = new JLabel("");
		l.setHorizontalAlignment(SwingConstants.RIGHT);
		l.setFont(l.getFont().deriveFont(Font.BOLD, 14f));
		return l;
	}

	private static double num(Object o) {
		return o == null ? 0d : o instanceof Number ? ((Number) o).doubleValue() : Double.parseDouble(o.toString());
	}

	private static String fmt(double d) {
		return FormatearValor.doubleAString(d);
	}

	private class ResumenModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private final String[] cols = { "PERIODO", "A COBRAR", "A PAGAR", "NETO", "SALDO PROYECTADO" };

		@Override
		public int getRowCount() {
			return filas.size();
		}

		@Override
		public int getColumnCount() {
			return cols.length;
		}

		@Override
		public String getColumnName(int c) {
			return cols[c];
		}

		@Override
		public Object getValueAt(int row, int col) {
			Fila f = filas.get(row);
			switch (col) {
			case 0:
				return f.rango;
			case 1:
				return fmt(f.cobrar);
			case 2:
				return fmt(f.pagar);
			case 3:
				return fmt(f.cobrar - f.pagar);
			case 4:
				return f.informativa ? "" : fmt(f.saldo);
			default:
				return "";
			}
		}
	}

	private class DetalleModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private final String[] cols = { "TIPO", "VENCIMIENTO", "DIAS VENC.", "CLIENTE / PROVEEDOR", "DOCUMENTO", "SALDO" };

		@Override
		public int getRowCount() {
			return detalle.size();
		}

		@Override
		public int getColumnCount() {
			return cols.length;
		}

		@Override
		public String getColumnName(int c) {
			return cols[c];
		}

		@Override
		public Object getValueAt(int row, int col) {
			Map<String, Object> c = detalle.get(row);
			switch (col) {
			case 0:
				return "COBRAR".equals(c.get("tipo")) ? "A COBRAR" : "A PAGAR";
			case 1:
				return c.get("vencimiento");
			case 2: {
				int d = (int) num(c.get("diasVencido"));
				return d > 0 ? String.valueOf(d) : "";
			}
			case 3:
				return c.get("entidad");
			case 4:
				return c.get("documento");
			case 5:
				return fmt(num(c.get("saldo")));
			default:
				return "";
			}
		}
	}
}
