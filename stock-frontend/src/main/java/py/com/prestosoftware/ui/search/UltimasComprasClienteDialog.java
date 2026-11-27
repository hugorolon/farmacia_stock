package py.com.prestosoftware.ui.search;

import java.awt.BorderLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import py.com.prestosoftware.client.VentaApiClient;
import py.com.prestosoftware.ui.helpers.FormatearValor;
import py.com.prestosoftware.util.Notifications;

/**
 * Consulta (F7) de las ultimas compras de un cliente.
 * Con producto: solo las compras de ese producto. Sin producto: las ultimas compras de todos los productos.
 * Enter, doble clic o "Usar" devuelve la fila elegida (producto y precio); Esc cierra sin elegir.
 */
public class UltimasComprasClienteDialog extends JDialog {

	private static final long serialVersionUID = 1L;
	private static final int LIMITE_PRODUCTO = 10;
	private static final int LIMITE_TODOS = 20;

	// Columnas de la respuesta del backend: [id, fecha, cantidad, precio, situacion, (productoId, producto)]
	private static final int ID = 0, FECHA = 1, CANTIDAD = 2, PRECIO = 3, SITUACION = 4, PRODUCTO_ID = 5, PRODUCTO = 6;

	/** Fila elegida por el usuario. */
	public static class Seleccion {
		public final Long productoId;
		public final Double precio;

		Seleccion(Long productoId, Double precio) {
			this.productoId = productoId;
			this.precio = precio;
		}
	}

	private final VentaApiClient ventaService;
	private final List<Object[]> filas = new ArrayList<>();
	private final Modelo modelo = new Modelo();
	private final JTable table;
	private final JLabel lblTitulo;
	private Long productoFiltro;
	private Seleccion seleccion;

	public UltimasComprasClienteDialog(Window owner, VentaApiClient ventaService) {
		super(owner, "ULTIMAS COMPRAS DEL CLIENTE", ModalityType.APPLICATION_MODAL);
		this.ventaService = ventaService;

		lblTitulo = new JLabel();
		lblTitulo.setBorder(new EmptyBorder(8, 8, 8, 8));
		getContentPane().add(lblTitulo, BorderLayout.NORTH);

		table = new JTable(modelo);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setRowHeight(22);
		table.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					aceptar();
				}
			}
		});
		getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);

		JButton btnUsar = new JButton("Usar");
		btnUsar.setToolTipText("Carga el producto (si no habia) y el precio de la fila elegida");
		btnUsar.addActionListener(e -> aceptar());
		JButton btnCerrar = new JButton("Cerrar");
		btnCerrar.addActionListener(e -> dispose());
		JPanel botonera = new JPanel();
		botonera.add(btnUsar);
		botonera.add(btnCerrar);
		getContentPane().add(botonera, BorderLayout.SOUTH);

		bind(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "usar", this::aceptar);
		bind(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar", this::dispose);

		setLocationRelativeTo(owner);
	}

	/**
	 * Muestra las ultimas compras del cliente; si productoId es null, de todos los productos.
	 * @return la fila elegida, o null si no hay compras o se cerro sin elegir.
	 */
	public Seleccion mostrar(Long clienteId, String cliente, Long productoId, String producto) {
		List<Object[]> datos;
		try {
			datos = productoId == null
					? ventaService.getUltimasComprasCliente(clienteId, LIMITE_TODOS)
					: ventaService.getUltimasComprasCliente(clienteId, productoId, LIMITE_PRODUCTO);
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo consultar las ultimas compras del cliente.");
			return null;
		}
		if (datos.isEmpty()) {
			Notifications.showAlert(productoId == null
					? "El cliente no tiene compras registradas."
					: "El cliente no tiene compras registradas de este producto.");
			return null;
		}

		productoFiltro = productoId;
		filas.clear();
		filas.addAll(datos);
		modelo.fireTableStructureChanged();
		alinearNumeros();

		String titulo = "<html><b>Cliente:</b> " + clienteId + " - " + nvl(cliente);
		titulo += productoId == null
				? "<br><b>Producto:</b> todos (ultimas " + LIMITE_TODOS + " compras)"
				: "<br><b>Producto:</b> " + productoId + " - " + nvl(producto);
		lblTitulo.setText(titulo + "</html>");

		setSize(productoId == null ? 860 : 620, 380);
		setLocationRelativeTo(getOwner());
		table.setRowSelectionInterval(0, 0);
		seleccion = null;
		setVisible(true); // modal: bloquea hasta que se cierre
		return seleccion;
	}

	private boolean todos() {
		return productoFiltro == null;
	}

	private void alinearNumeros() {
		DefaultTableCellRenderer derecha = new DefaultTableCellRenderer();
		derecha.setHorizontalAlignment(JLabel.RIGHT);
		for (int c = 0; c < modelo.getColumnCount(); c++) {
			String col = modelo.getColumnName(c);
			if (col.equals("NRO. VENTA") || col.equals("COD.") || col.equals("CANTIDAD") || col.equals("PRECIO")) {
				table.getColumnModel().getColumn(c).setCellRenderer(derecha);
			}
		}
		if (todos()) {
			table.getColumnModel().getColumn(3).setPreferredWidth(300); // PRODUCTO
		}
	}

	private void aceptar() {
		int row = table.getSelectedRow();
		if (row >= 0) {
			Object[] r = filas.get(row);
			Long productoId = todos() ? toLong(r[PRODUCTO_ID]) : productoFiltro;
			seleccion = new Seleccion(productoId, toDouble(r[PRECIO]));
		}
		dispose();
	}

	private void bind(KeyStroke key, String name, Runnable action) {
		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, name);
		getRootPane().getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				action.run();
			}
		});
	}

	private static String nvl(String s) {
		return s == null ? "" : s;
	}

	private static Double toDouble(Object o) {
		if (o == null) {
			return null;
		}
		return o instanceof Number ? ((Number) o).doubleValue() : Double.valueOf(o.toString());
	}

	private static Long toLong(Object o) {
		if (o == null) {
			return null;
		}
		return o instanceof Number ? ((Number) o).longValue() : Long.valueOf(o.toString());
	}

	private static String numero(Object o) {
		Double d = toDouble(o);
		return d == null ? "" : FormatearValor.doubleAString(d);
	}

	private class Modelo extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		private String[] columnas() {
			return todos()
					? new String[] { "FECHA", "NRO. VENTA", "COD.", "PRODUCTO", "CANTIDAD", "PRECIO", "SITUACION" }
					: new String[] { "FECHA", "NRO. VENTA", "CANTIDAD", "PRECIO", "SITUACION" };
		}

		@Override
		public int getRowCount() {
			return filas.size();
		}

		@Override
		public int getColumnCount() {
			return columnas().length;
		}

		@Override
		public String getColumnName(int column) {
			return columnas()[column];
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			Object[] r = filas.get(rowIndex);
			switch (getColumnName(columnIndex)) {
			case "FECHA":
				return r[FECHA];
			case "NRO. VENTA":
				return r[ID];
			case "COD.":
				return r.length > PRODUCTO_ID ? r[PRODUCTO_ID] : "";
			case "PRODUCTO":
				return r.length > PRODUCTO ? r[PRODUCTO] : "";
			case "CANTIDAD":
				return numero(r[CANTIDAD]);
			case "PRECIO":
				return numero(r[PRECIO]);
			case "SITUACION":
				return r[SITUACION];
			default:
				return "";
			}
		}
	}
}
