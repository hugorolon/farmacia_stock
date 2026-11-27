package py.com.prestosoftware.ui.search;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import org.springframework.beans.factory.annotation.Autowired;

import py.com.prestosoftware.client.DepositoApiClient;
import py.com.prestosoftware.client.ProductoApiClient;
import py.com.prestosoftware.data.dtos.DepositoDTO;
import py.com.prestosoftware.data.dtos.ProductoDTO;
import py.com.prestosoftware.ui.helpers.FormatearValor;
import py.com.prestosoftware.util.Notifications;

/**
 * Kardex de producto: movimientos de stock en orden cronologico con saldo corrido,
 * y comparacion del saldo calculado contra el stock actual del sistema.
 */
@org.springframework.stereotype.Component
public class KardexProductoDialog extends JDialog implements ProductoInterfaz {

	private static final long serialVersionUID = 1L;
	private static final String[] COLUMNAS = { "FECHA", "MOVIMIENTO", "NRO.", "REFERENCIA", "DEP.", "ENTRADA",
			"SALIDA", "SALDO", "PRECIO" };

	private final ProductoApiClient productoService;
	private final DepositoApiClient depositoService;
	private final ProductoVistaDialog productoDialog;

	private final JTextField tfProductoId = new JTextField(6);
	private final JTextField tfProducto = new JTextField(28);
	private final JComboBox<Object> cbDeposito = new JComboBox<>();
	private final JTextField tfDesde = new JTextField(9);
	private final JTextField tfHasta = new JTextField(9);

	private final JLabel lblSaldoInicial = valor();
	private final JLabel lblEntradas = valor();
	private final JLabel lblSalidas = valor();
	private final JLabel lblSaldoFinal = valor();
	private final JLabel lblStockActual = valor();
	private final JLabel lblDiferencia = valor();
	private final JLabel lblAviso = new JLabel(" ");

	private final List<Map<String, Object>> movimientos = new ArrayList<>();
	private final Modelo modelo = new Modelo();

	@Autowired
	public KardexProductoDialog(ProductoApiClient productoService, DepositoApiClient depositoService,
			ProductoVistaDialog productoDialog) {
		this.productoService = productoService;
		this.depositoService = depositoService;
		this.productoDialog = productoDialog;

		setTitle("KARDEX DE PRODUCTO");
		setModal(true);
		setSize(1050, 600);
		getContentPane().setLayout(new BorderLayout());

		// --- filtros ---
		JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
		filtros.add(new JLabel("Producto (F4):"));
		filtros.add(tfProductoId);
		tfProducto.setEditable(false);
		filtros.add(tfProducto);
		filtros.add(new JLabel("Deposito:"));
		filtros.add(cbDeposito);
		filtros.add(new JLabel("Desde:"));
		filtros.add(tfDesde);
		filtros.add(new JLabel("Hasta:"));
		filtros.add(tfHasta);
		JButton btnConsultar = new JButton("Consultar");
		btnConsultar.addActionListener(e -> consultar());
		filtros.add(btnConsultar);
		getContentPane().add(filtros, BorderLayout.NORTH);

		tfProductoId.setToolTipText("Codigo del producto. Enter para cargar, F4 para buscar.");
		tfProductoId.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (e.getKeyCode() == KeyEvent.VK_F4) {
					buscarProducto();
				} else if (e.getKeyCode() == KeyEvent.VK_ENTER) {
					if (tfProductoId.getText().trim().isEmpty()) {
						buscarProducto();
					} else if (cargarProducto(tfProductoId.getText().trim())) {
						consultar();
					}
				}
			}
		});
		KeyAdapter enterConsulta = new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (e.getKeyCode() == KeyEvent.VK_ENTER) {
					consultar();
				}
			}
		};
		tfDesde.addKeyListener(enterConsulta);
		tfHasta.addKeyListener(enterConsulta);
		tfDesde.setToolTipText("dd/mm/aaaa (vacio = desde el primer movimiento)");
		tfHasta.setToolTipText("dd/mm/aaaa (vacio = hasta hoy)");

		// --- tabla ---
		JTable table = new JTable(modelo);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setRowHeight(22);
		DefaultTableCellRenderer derecha = new DefaultTableCellRenderer();
		derecha.setHorizontalAlignment(SwingConstants.RIGHT);
		for (int c : new int[] { 2, 4, 5, 6, 8 }) {
			table.getColumnModel().getColumn(c).setCellRenderer(derecha);
		}
		DefaultTableCellRenderer saldoRenderer = new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable t, Object value, boolean sel, boolean focus,
					int row, int col) {
				Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
				setHorizontalAlignment(SwingConstants.RIGHT);
				setFont(getFont().deriveFont(Font.BOLD));
				Double saldo = num(movimientos.get(row).get("saldo"));
				if (!sel) {
					c.setForeground(saldo != null && saldo < 0 ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.texto());
				}
				return c;
			}
		};
		table.getColumnModel().getColumn(7).setCellRenderer(saldoRenderer);
		table.getColumnModel().getColumn(1).setPreferredWidth(170);
		table.getColumnModel().getColumn(3).setPreferredWidth(220);
		getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);

		// --- totales ---
		JPanel totales = new JPanel(new GridLayout(2, 6, 10, 2));
		totales.setBorder(BorderFactory.createEmptyBorder(6, 8, 0, 8));
		for (String t : new String[] { "Saldo inicial", "Entradas", "Salidas", "Saldo final",
				"Stock actual sistema", "Diferencia" }) {
			JLabel l = new JLabel(t);
			l.setHorizontalAlignment(SwingConstants.RIGHT);
			totales.add(l);
		}
		totales.add(lblSaldoInicial);
		totales.add(lblEntradas);
		totales.add(lblSalidas);
		totales.add(lblSaldoFinal);
		totales.add(lblStockActual);
		totales.add(lblDiferencia);

		JPanel sur = new JPanel(new BorderLayout());
		sur.add(totales, BorderLayout.CENTER);
		lblAviso.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
		sur.add(lblAviso, BorderLayout.SOUTH);
		JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		JButton btnCerrar = new JButton("Cerrar");
		btnCerrar.addActionListener(e -> dispose());
		botones.add(btnCerrar);
		sur.add(botones, BorderLayout.EAST);
		getContentPane().add(sur, BorderLayout.SOUTH);

		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		setLocationRelativeTo(null);
	}

	/** Prepara el dialogo (depositos, fechas por defecto: primer dia del mes hasta hoy) y lo muestra. */
	public void abrir() {
		cbDeposito.removeAllItems();
		cbDeposito.addItem("TODOS");
		try {
			for (DepositoDTO d : depositoService.findAll()) {
				cbDeposito.addItem(d);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy");
		Calendar cal = Calendar.getInstance();
		tfHasta.setText(df.format(cal.getTime()));
		cal.set(Calendar.DAY_OF_MONTH, 1);
		tfDesde.setText(df.format(cal.getTime()));
		limpiar();
		tfProductoId.requestFocusInWindow();
		setVisible(true);
	}

	@Override
	public void getEntity(ProductoDTO producto) {
		if (producto != null) {
			tfProductoId.setText(String.valueOf(producto.getId()));
			tfProducto.setText(producto.getDescripcion());
			consultar();
		}
	}

	private void buscarProducto() {
		productoDialog.setInterfaz(this);
		productoDialog.getProductos();
		productoDialog.limpiaDatosComplementarios();
		productoDialog.setVisible(true);
	}

	private boolean cargarProducto(String id) {
		try {
			Optional<ProductoDTO> p = productoService.findById(Long.valueOf(id));
			if (p.isPresent()) {
				tfProducto.setText(p.get().getDescripcion());
				return true;
			}
		} catch (NumberFormatException e) {
			// cae al aviso
		} catch (Exception e) {
			e.printStackTrace();
		}
		tfProducto.setText("");
		Notifications.showAlert("No existe producto informado. Verifique por favor.!");
		return false;
	}

	private void consultar() {
		String id = tfProductoId.getText().trim();
		if (id.isEmpty()) {
			Notifications.showAlert("Seleccione un producto (F4 para buscar).");
			tfProductoId.requestFocus();
			return;
		}
		Long productoId;
		try {
			productoId = Long.valueOf(id);
		} catch (NumberFormatException e) {
			Notifications.showAlert("Codigo de producto invalido.");
			return;
		}
		String desde, hasta;
		try {
			desde = aIso(tfDesde.getText());
			hasta = aIso(tfHasta.getText());
		} catch (ParseException e) {
			Notifications.showAlert("Fecha invalida. Use el formato dd/mm/aaaa.");
			return;
		}
		Object dep = cbDeposito.getSelectedItem();
		long deposito = dep instanceof DepositoDTO ? ((DepositoDTO) dep).getId() : 0L;

		Map<String, Object> k;
		try {
			k = productoService.getKardex(productoId, desde, hasta, deposito);
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo obtener el kardex del producto.");
			return;
		}
		if (k == null) {
			return;
		}
		tfProducto.setText(String.valueOf(k.get("descripcion")));

		movimientos.clear();
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> movs = (List<Map<String, Object>>) k.get("movimientos");
		if (movs != null) {
			movimientos.addAll(movs);
		}
		modelo.fireTableDataChanged();

		lblSaldoInicial.setText(fmt(num(k.get("saldoInicial"))));
		lblEntradas.setText(fmt(num(k.get("entradas"))));
		lblSalidas.setText(fmt(num(k.get("salidas"))));
		lblSaldoFinal.setText(fmt(num(k.get("saldoFinal"))));
		lblStockActual.setText(fmt(num(k.get("stockActual"))));
		Double dif = num(k.get("diferencia"));
		lblDiferencia.setText(fmt(dif));
		boolean hayDiferencia = dif != null && Math.abs(dif) > 0.0001;
		lblDiferencia.setForeground(hayDiferencia ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.POSITIVO);
		lblAviso.setForeground(hayDiferencia ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : py.com.prestosoftware.ui.helpers.Tema.TENUE);
		lblAviso.setText(hayDiferencia
				? "El stock del sistema no coincide con la suma de todos los movimientos registrados"
						+ " (stock inicial sin documento, o movimientos que no actualizaron el stock)."
				: movimientos.isEmpty() ? "Sin movimientos en el periodo."
						: "El stock del sistema coincide con los movimientos registrados.");
	}

	private void limpiar() {
		tfProductoId.setText("");
		tfProducto.setText("");
		movimientos.clear();
		modelo.fireTableDataChanged();
		for (JLabel l : new JLabel[] { lblSaldoInicial, lblEntradas, lblSalidas, lblSaldoFinal, lblStockActual,
				lblDiferencia }) {
			l.setText("");
		}
		lblAviso.setText(" ");
	}

	/** dd/MM/yyyy -> yyyy-MM-dd; vacio -> null. */
	private static String aIso(String texto) throws ParseException {
		String t = texto == null ? "" : texto.trim();
		if (t.isEmpty()) {
			return null;
		}
		SimpleDateFormat in = new SimpleDateFormat("dd/MM/yyyy");
		in.setLenient(false);
		Date d = in.parse(t);
		return new SimpleDateFormat("yyyy-MM-dd").format(d);
	}

	private static JLabel valor() {
		JLabel l = new JLabel("");
		l.setHorizontalAlignment(SwingConstants.RIGHT);
		l.setFont(l.getFont().deriveFont(Font.BOLD, 14f));
		return l;
	}

	private static Double num(Object o) {
		if (o == null) {
			return null;
		}
		return o instanceof Number ? ((Number) o).doubleValue() : Double.valueOf(o.toString());
	}

	private static String fmt(Double d) {
		return d == null ? "" : FormatearValor.doubleAString(d);
	}

	private class Modelo extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return movimientos.size();
		}

		@Override
		public int getColumnCount() {
			return COLUMNAS.length;
		}

		@Override
		public String getColumnName(int column) {
			return COLUMNAS[column];
		}

		@Override
		public Object getValueAt(int row, int col) {
			Map<String, Object> m = movimientos.get(row);
			switch (col) {
			case 0:
				return m.get("fecha");
			case 1:
				return m.get("tipo");
			case 2:
				return m.get("documento");
			case 3:
				return m.get("referencia");
			case 4:
				return m.get("depositoId");
			case 5: {
				Double v = num(m.get("entrada"));
				return v == null || v == 0 ? "" : fmt(v);
			}
			case 6: {
				Double v = num(m.get("salida"));
				return v == null || v == 0 ? "" : fmt(v);
			}
			case 7:
				return fmt(num(m.get("saldo")));
			case 8:
				return fmt(num(m.get("precio")));
			default:
				return "";
			}
		}
	}
}
