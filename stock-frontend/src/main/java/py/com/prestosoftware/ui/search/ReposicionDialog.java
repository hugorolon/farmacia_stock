package py.com.prestosoftware.ui.search;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import org.springframework.beans.factory.annotation.Autowired;

import py.com.prestosoftware.client.DepositoApiClient;
import py.com.prestosoftware.client.PedidoApiClient;
import py.com.prestosoftware.client.ProductoApiClient;
import py.com.prestosoftware.data.dtos.DepositoDTO;
import py.com.prestosoftware.data.dtos.MonedaDTO;
import py.com.prestosoftware.data.dtos.PedidoDTO;
import py.com.prestosoftware.data.dtos.PedidoDetalleDTO;
import py.com.prestosoftware.data.dtos.ProveedorDTO;
import py.com.prestosoftware.ui.helpers.FormatearValor;
import py.com.prestosoftware.ui.helpers.GlobalVars;
import py.com.prestosoftware.ui.transactions.PedidoCompraPanel;
import py.com.prestosoftware.util.Notifications;

/**
 * Informe de reposicion / sugerencia de compra.
 * Lista los productos sin stock, bajo el stock minimo o con poca cobertura segun lo vendido,
 * con la cantidad sugerida. Los productos marcados se convierten en pedidos de compra, uno por proveedor.
 */
@org.springframework.stereotype.Component
public class ReposicionDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private static final int C_PEDIR = 0, C_COD = 1, C_PRODUCTO = 2, C_STOCK = 3, C_MINIMO = 4, C_VENDIDO = 5,
			C_COBERTURA = 6, C_SUGERIDO = 7, C_CANTIDAD = 8, C_MOTIVO = 9, C_PROVEEDOR = 10, C_COSTO = 11,
			C_ULT_COMPRA = 12;
	private static final String[] COLUMNAS = { "PEDIR", "COD.", "PRODUCTO", "STOCK", "MINIMO", "VENDIDO",
			"COBERT. (DIAS)", "SUGERIDO", "A PEDIR", "MOTIVO", "PROVEEDOR", "ULT. COSTO", "ULT. COMPRA" };

	private final ProductoApiClient productoService;
	private final DepositoApiClient depositoService;
	private final PedidoApiClient pedidoService;
	private final PedidoCompraPanel pedidoPanel;

	private final JComboBox<Object> cbDeposito = new JComboBox<>();
	private final JSpinner spDias = new JSpinner(new SpinnerNumberModel(90, 1, 730, 15));
	private final JSpinner spCobertura = new JSpinner(new SpinnerNumberModel(30, 1, 365, 5));
	private final JCheckBox chSoloMinimo = new JCheckBox("Solo bajo stock minimo");
	private final JLabel lblResumen = new JLabel(" ");

	/** Una fila del informe + lo que el usuario edita (marcado y cantidad a pedir). */
	private static class Fila {
		Map<String, Object> datos;
		boolean pedir;
		Double cantidad;
	}

	private final List<Fila> filas = new ArrayList<>();
	private final Modelo modelo = new Modelo();
	private final JTable table = new JTable(modelo);

	@Autowired
	public ReposicionDialog(ProductoApiClient productoService, DepositoApiClient depositoService,
			PedidoApiClient pedidoService, PedidoCompraPanel pedidoPanel) {
		this.productoService = productoService;
		this.depositoService = depositoService;
		this.pedidoService = pedidoService;
		this.pedidoPanel = pedidoPanel;

		setTitle("REPOSICION - SUGERENCIA DE COMPRA");
		setModal(true);
		setSize(1200, 620);
		getContentPane().setLayout(new BorderLayout());

		JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
		filtros.add(new JLabel("Deposito:"));
		filtros.add(cbDeposito);
		filtros.add(new JLabel("Analizar ventas de los ultimos"));
		filtros.add(spDias);
		filtros.add(new JLabel("dias.  Cubrir"));
		filtros.add(spCobertura);
		filtros.add(new JLabel("dias de venta."));
		filtros.add(chSoloMinimo);
		JButton btnConsultar = new JButton("Consultar");
		btnConsultar.addActionListener(e -> consultar());
		filtros.add(btnConsultar);
		getContentPane().add(filtros, BorderLayout.NORTH);

		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setRowHeight(22);
		table.setAutoCreateRowSorter(true);
		DefaultTableCellRenderer derecha = new DefaultTableCellRenderer();
		derecha.setHorizontalAlignment(SwingConstants.RIGHT);
		for (int c : new int[] { C_COD, C_STOCK, C_MINIMO, C_VENDIDO, C_COBERTURA, C_SUGERIDO, C_CANTIDAD, C_COSTO }) {
			table.getColumnModel().getColumn(c).setCellRenderer(derecha);
		}
		table.getColumnModel().getColumn(C_MOTIVO).setCellRenderer(new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable t, Object value, boolean sel, boolean focus,
					int row, int col) {
				Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
				if (!sel) {
					c.setForeground("SIN STOCK".equals(value) ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO
							: "BAJO MINIMO".equals(value) ? py.com.prestosoftware.ui.helpers.Tema.ATENCION : py.com.prestosoftware.ui.helpers.Tema.texto());
				}
				return c;
			}
		});
		table.getColumnModel().getColumn(C_PEDIR).setPreferredWidth(45);
		table.getColumnModel().getColumn(C_PRODUCTO).setPreferredWidth(260);
		table.getColumnModel().getColumn(C_PROVEEDOR).setPreferredWidth(160);
		getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);

		JPanel sur = new JPanel(new BorderLayout());
		lblResumen.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
		sur.add(lblResumen, BorderLayout.CENTER);
		JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		JButton btnMarcar = new JButton("Marcar todos");
		btnMarcar.addActionListener(e -> marcarTodos(true));
		JButton btnDesmarcar = new JButton("Desmarcar todos");
		btnDesmarcar.addActionListener(e -> marcarTodos(false));
		JButton btnGenerar = new JButton("Generar pedidos");
		btnGenerar.setToolTipText("Crea un pedido de compra por proveedor con los productos marcados");
		btnGenerar.addActionListener(e -> generarPedidos());
		JButton btnCerrar = new JButton("Cerrar");
		btnCerrar.addActionListener(e -> dispose());
		botones.add(btnMarcar);
		botones.add(btnDesmarcar);
		botones.add(btnGenerar);
		botones.add(btnCerrar);
		sur.add(botones, BorderLayout.EAST);
		getContentPane().add(sur, BorderLayout.SOUTH);

		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		setLocationRelativeTo(null);
	}

	/** Carga los depositos, consulta con los filtros por defecto y muestra el dialogo. */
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
		consultar();
		setVisible(true);
	}

	private void consultar() {
		Object dep = cbDeposito.getSelectedItem();
		long deposito = dep instanceof DepositoDTO ? ((DepositoDTO) dep).getId() : 0L;
		List<Map<String, Object>> datos;
		try {
			datos = productoService.getReposicion(deposito, (Integer) spDias.getValue(),
					(Integer) spCobertura.getValue(), chSoloMinimo.isSelected());
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo obtener el informe de reposicion.");
			return;
		}
		filas.clear();
		for (Map<String, Object> d : datos) {
			Fila f = new Fila();
			f.datos = d;
			f.cantidad = num(d.get("sugerido"));
			// por defecto se marca lo urgente (sin stock o bajo minimo) que tiene proveedor
			f.pedir = !"POCA COBERTURA".equals(d.get("motivo")) && d.get("proveedorId") != null;
			filas.add(f);
		}
		modelo.fireTableDataChanged();
		actualizarResumen();
	}

	private void marcarTodos(boolean valor) {
		for (Fila f : filas) {
			f.pedir = valor;
		}
		modelo.fireTableDataChanged();
		actualizarResumen();
	}

	private void actualizarResumen() {
		long sinStock = filas.stream().filter(f -> "SIN STOCK".equals(f.datos.get("motivo"))).count();
		long bajoMin = filas.stream().filter(f -> "BAJO MINIMO".equals(f.datos.get("motivo"))).count();
		long marcados = filas.stream().filter(f -> f.pedir).count();
		double total = filas.stream().filter(f -> f.pedir)
				.mapToDouble(f -> nvl(f.cantidad) * nvl(num(f.datos.get("costo")))).sum();
		lblResumen.setText(filas.size() + " productos a reponer (" + sinStock + " sin stock, " + bajoMin
				+ " bajo minimo).  Marcados: " + marcados + "  -  Total estimado: " + FormatearValor.doubleAString(total));
	}

	/** Un pedido de compra (PENDIENTE) por proveedor con los productos marcados. */
	private void generarPedidos() {
		if (table.isEditing()) {
			table.getCellEditor().stopCellEditing();
		}
		Map<Long, List<Fila>> porProveedor = new LinkedHashMap<>();
		int sinProveedor = 0;
		for (Fila f : filas) {
			if (!f.pedir || nvl(f.cantidad) <= 0) {
				continue;
			}
			Object prov = f.datos.get("proveedorId");
			if (prov == null) {
				sinProveedor++;
				continue;
			}
			porProveedor.computeIfAbsent(((Number) prov).longValue(), k -> new ArrayList<>()).add(f);
		}
		if (porProveedor.isEmpty()) {
			Notifications.showAlert(sinProveedor > 0
					? "Los productos marcados no tienen proveedor (nunca se compraron ni tienen proveedor en la ficha)."
					: "Marque los productos a pedir (columna PEDIR) con una cantidad mayor a 0.");
			return;
		}

		String confirmacion = "Se generaran " + porProveedor.size() + " pedido(s) de compra, uno por proveedor."
				+ (sinProveedor > 0 ? "\n" + sinProveedor + " producto(s) marcados sin proveedor quedan afuera." : "")
				+ "\n\nDesea continuar?";
		if (JOptionPane.showConfirmDialog(this, confirmacion, "GENERAR PEDIDOS",
				JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return;
		}

		StringBuilder resultado = new StringBuilder();
		List<Long> creados = new ArrayList<>();
		for (Map.Entry<Long, List<Fila>> e : porProveedor.entrySet()) {
			List<Fila> items = e.getValue();
			String proveedor = String.valueOf(items.get(0).datos.get("proveedor"));
			try {
				PedidoDTO p = armarPedido(e.getKey(), items);
				PedidoDTO guardado = pedidoService.save(p);
				Long id = guardado != null ? guardado.getId() : null;
				creados.add(id);
				for (Fila f : items) {
					f.pedir = false; // ya pedido
				}
				resultado.append("Pedido ").append(id == null ? "?" : id).append(" - ").append(proveedor)
						.append(": ").append(items.size()).append(" producto(s)\n");
			} catch (Exception ex) {
				ex.printStackTrace();
				resultado.append("ERROR - ").append(proveedor).append(": no se pudo guardar el pedido\n");
			}
		}
		modelo.fireTableDataChanged();
		actualizarResumen();

		Long primero = creados.stream().filter(x -> x != null).findFirst().orElse(null);
		String mensaje = "Pedidos generados (situacion PENDIENTE):\n\n" + resultado;
		if (primero == null) {
			JOptionPane.showMessageDialog(this, mensaje, "GENERAR PEDIDOS", JOptionPane.WARNING_MESSAGE);
			return;
		}
		int abrir = JOptionPane.showConfirmDialog(this,
				mensaje + "\nSe pueden revisar en MOVIMIENTOS > PEDIDOS DE COMPRA.\n\nAbrir el pedido " + primero + "?",
				"GENERAR PEDIDOS", JOptionPane.YES_NO_OPTION);
		if (abrir == JOptionPane.YES_OPTION) {
			dispose();
			pedidoPanel.abrirPedido(primero);
			pedidoPanel.setVisible(true);
		}
	}

	private static PedidoDTO armarPedido(Long proveedorId, List<Fila> filas) {
		PedidoDTO p = new PedidoDTO();
		p.setFecha(new Date());
		p.setProveedor(new ProveedorDTO(proveedorId));
		p.setMoneda(new MonedaDTO(GlobalVars.BASE_MONEDA_ID));
		p.setComprobante("REPOSICION");
		p.setSituacion("PENDIENTE");
		p.setObs("Generado desde el informe de reposicion");

		double totalItems = 0, total = 0;
		List<PedidoDetalleDTO> items = new ArrayList<>();
		for (Fila f : filas) {
			double cant = nvl(f.cantidad);
			double precio = nvl(num(f.datos.get("costo")));
			PedidoDetalleDTO d = new PedidoDetalleDTO();
			d.setProductoId(((Number) f.datos.get("productoId")).longValue());
			d.setProducto(String.valueOf(f.datos.get("descripcion")));
			d.setCantidad(cant);
			d.setPrecio(precio);
			d.setSubtotal(cant * precio);
			items.add(d);
			totalItems += cant;
			total += cant * precio;
		}
		p.setItems(items);
		p.setTotalItem(totalItems);
		p.setTotalGeneral(total);
		return p;
	}

	private static Double num(Object o) {
		if (o == null) {
			return null;
		}
		return o instanceof Number ? ((Number) o).doubleValue() : Double.valueOf(o.toString());
	}

	private static double nvl(Double d) {
		return d == null ? 0d : d;
	}

	private static String fmt(Object o) {
		Double d = num(o);
		return d == null ? "" : FormatearValor.doubleAString(d);
	}

	private class Modelo extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return filas.size();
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
		public Class<?> getColumnClass(int column) {
			return column == C_PEDIR ? Boolean.class : column == C_COD ? Long.class : Object.class;
		}

		@Override
		public boolean isCellEditable(int row, int column) {
			return column == C_PEDIR || column == C_CANTIDAD;
		}

		@Override
		public void setValueAt(Object value, int row, int column) {
			Fila f = filas.get(row);
			if (column == C_PEDIR) {
				f.pedir = Boolean.TRUE.equals(value);
			} else if (column == C_CANTIDAD) {
				try {
					Double v = FormatearValor.stringToDouble(String.valueOf(value));
					f.cantidad = v == null || v < 0 ? 0d : v;
				} catch (Exception e) {
					Notifications.showAlert("Cantidad invalida.");
				}
			}
			fireTableRowsUpdated(row, row);
			actualizarResumen();
		}

		@Override
		public Object getValueAt(int row, int col) {
			Fila f = filas.get(row);
			Map<String, Object> d = f.datos;
			switch (col) {
			case C_PEDIR:
				return f.pedir;
			case C_COD:
				return d.get("productoId") == null ? null : ((Number) d.get("productoId")).longValue();
			case C_PRODUCTO:
				return d.get("descripcion");
			case C_STOCK:
				return fmt(d.get("stock"));
			case C_MINIMO:
				return fmt(d.get("stockMinimo"));
			case C_VENDIDO:
				return fmt(d.get("vendido"));
			case C_COBERTURA: {
				Double c = num(d.get("coberturaDias"));
				return c == null ? "" : String.valueOf(Math.round(c));
			}
			case C_SUGERIDO:
				return fmt(d.get("sugerido"));
			case C_CANTIDAD:
				return fmt(f.cantidad);
			case C_MOTIVO:
				return d.get("motivo");
			case C_PROVEEDOR:
				return d.get("proveedor") == null ? "(sin proveedor)" : d.get("proveedor");
			case C_COSTO:
				return fmt(d.get("costo"));
			case C_ULT_COMPRA:
				return d.get("ultimaCompra");
			default:
				return "";
			}
		}
	}
}
