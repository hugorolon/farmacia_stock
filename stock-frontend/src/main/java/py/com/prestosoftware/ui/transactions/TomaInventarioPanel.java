package py.com.prestosoftware.ui.transactions;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.HttpStatusCodeException;

import py.com.prestosoftware.client.DepositoApiClient;
import py.com.prestosoftware.client.ProductoApiClient;
import py.com.prestosoftware.client.TomaInventarioApiClient;
import py.com.prestosoftware.data.dtos.DepositoDTO;
import py.com.prestosoftware.data.dtos.ProductoDTO;
import py.com.prestosoftware.ui.helpers.FormatearValor;
import py.com.prestosoftware.ui.helpers.GlobalVars;
import py.com.prestosoftware.util.Notifications;

/**
 * Toma de inventario fisica.
 * Nueva toma (foto del stock del deposito) -> cargar conteos (por codigo o en la grilla) -> guardar
 * (se puede seguir otro dia) -> cerrar: genera los ajustes de ENTRADA/SALIDA por las diferencias.
 */
@org.springframework.stereotype.Component
public class TomaInventarioPanel extends JFrame {

	private static final long serialVersionUID = 1L;
	private static final int C_COD = 0, C_PRODUCTO = 1, C_SISTEMA = 2, C_CONTADO = 3, C_DIF = 4, C_COSTO = 5,
			C_VALOR = 6;
	private static final String[] COLUMNAS = { "COD.", "PRODUCTO", "STOCK SISTEMA", "CONTADO", "DIFERENCIA",
			"COSTO", "VALOR DIF." };
	private static final String VER_TODOS = "TODOS", VER_SIN_CONTAR = "SIN CONTAR", VER_CONTADOS = "CONTADOS",
			VER_DIFERENCIA = "CON DIFERENCIA";

	private final TomaInventarioApiClient service;
	private final DepositoApiClient depositoService;
	private final ProductoApiClient productoService;

	/** Una linea de la toma. stockSistema null = agregado ahora (la foto la toma el backend al guardar). */
	private static class Item {
		long productoId;
		String producto;
		Double stockSistema;
		Double contado;
		Double costo;
		boolean modificado;

		Double diferencia() {
			return contado == null || stockSistema == null ? null : contado - stockSistema;
		}
	}

	private final List<Item> items = new ArrayList<>();
	private final List<Item> visibles = new ArrayList<>();
	private Map<String, Object> toma; // cabecera de la toma abierta en pantalla

	private final JComboBox<Object> cbTomas = new JComboBox<>();
	private final JLabel lblCabecera = new JLabel(" ");
	private final JTextField tfCodigo = new JTextField(8);
	private final JLabel lblProducto = new JLabel(" ");
	private final JTextField tfCantidad = new JTextField(8);
	private final JComboBox<String> cbVer = new JComboBox<>(
			new String[] { VER_TODOS, VER_SIN_CONTAR, VER_CONTADOS, VER_DIFERENCIA });
	private final JTextField tfBuscar = new JTextField(16);
	private final JCheckBox chCiegas = new JCheckBox("Conteo a ciegas (ocultar stock del sistema)");
	private final JLabel lblTotales = new JLabel(" ");
	private final JButton btnGuardar = new JButton("Guardar conteos");
	private final JButton btnCerrar = new JButton("Cerrar toma y ajustar stock");
		private final JButton btnAnular = new JButton("Anular toma");
	private final JButton btnImprimir = new JButton("Imprimir / PDF...");
	private net.sf.jasperreports.engine.JasperReport reporte; // compilado una vez

	private final Modelo modelo = new Modelo();
	private final JTable table = new JTable(modelo);
	private Item itemCodigo; // producto ubicado con el campo codigo

	@Autowired
	public TomaInventarioPanel(TomaInventarioApiClient service, DepositoApiClient depositoService,
			ProductoApiClient productoService) {
		this.service = service;
		this.depositoService = depositoService;
		this.productoService = productoService;

		setTitle("TOMA DE INVENTARIO");
		setSize(1100, 680);
		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				if (confirmarDescartar()) {
					dispose();
				}
			}
		});
		getContentPane().setLayout(new BorderLayout());

		// --- seleccion de toma ---
		JPanel norte = new JPanel(new GridLayout(3, 1));
		JPanel pnlToma = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		pnlToma.add(new JLabel("Toma:"));
		cbTomas.setPrototypeDisplayValue("#0000 - 00/00/0000 00:00 - DEP 0 - ABIERTA - 0000/0000 contados");
		pnlToma.add(cbTomas);
		JButton btnAbrir = new JButton("Abrir");
		btnAbrir.addActionListener(e -> abrirSeleccionada());
		pnlToma.add(btnAbrir);
		JButton btnNueva = new JButton("Nueva toma...");
		btnNueva.addActionListener(e -> nuevaToma());
		pnlToma.add(btnNueva);
		norte.add(pnlToma);
		lblCabecera.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
		lblCabecera.setFont(lblCabecera.getFont().deriveFont(Font.BOLD));
		norte.add(lblCabecera);

		// --- carga rapida por codigo + filtros ---
		JPanel pnlCarga = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		pnlCarga.add(new JLabel("Codigo:"));
		tfCodigo.setToolTipText("Codigo del producto + Enter; luego la cantidad + Enter");
		pnlCarga.add(tfCodigo);
		lblProducto.setPreferredSize(new java.awt.Dimension(260, 20));
		pnlCarga.add(lblProducto);
		pnlCarga.add(new JLabel("Cantidad:"));
		tfCantidad.setHorizontalAlignment(SwingConstants.RIGHT);
		pnlCarga.add(tfCantidad);
		pnlCarga.add(new JLabel("   Ver:"));
		pnlCarga.add(cbVer);
		pnlCarga.add(new JLabel("Buscar:"));
		pnlCarga.add(tfBuscar);
		pnlCarga.add(chCiegas);
		norte.add(pnlCarga);
		getContentPane().add(norte, BorderLayout.NORTH);

		tfCodigo.addActionListener(e -> ubicarCodigo());
		tfCantidad.addActionListener(e -> cargarCantidad());
		cbVer.addActionListener(e -> filtrar());
		tfBuscar.addActionListener(e -> filtrar());
		chCiegas.addActionListener(e -> {
			modelo.fireTableDataChanged();
			actualizarTotales(); // a ciegas tampoco se muestran diferencias ni valores en los totales
		});

		// --- grilla ---
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setRowHeight(22);
		table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
		DefaultTableCellRenderer render = new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable t, Object value, boolean sel, boolean focus,
					int row, int col) {
				Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
				setHorizontalAlignment(col == C_PRODUCTO ? SwingConstants.LEFT : SwingConstants.RIGHT);
				Item it = visibles.get(row);
				setFont(getFont().deriveFont(col == C_CONTADO || it.modificado ? Font.BOLD : Font.PLAIN));
				if (!sel) {
					Color color = py.com.prestosoftware.ui.helpers.Tema.texto();
					Double dif = it.diferencia();
					if ((col == C_DIF || col == C_VALOR) && dif != null && !chCiegas.isSelected()) {
						color = dif < 0 ? py.com.prestosoftware.ui.helpers.Tema.NEGATIVO : dif > 0 ? py.com.prestosoftware.ui.helpers.Tema.POSITIVO : py.com.prestosoftware.ui.helpers.Tema.TENUE;
					}
					c.setForeground(color);
					c.setBackground(col == C_CONTADO && isAbierta() ? py.com.prestosoftware.ui.helpers.Tema.EDITABLE : py.com.prestosoftware.ui.helpers.Tema.fondoTabla());
				}
				return c;
			}
		};
		for (int c = 0; c < COLUMNAS.length; c++) {
			table.getColumnModel().getColumn(c).setCellRenderer(render);
		}
		table.getColumnModel().getColumn(C_PRODUCTO).setPreferredWidth(360);
		getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);

		// --- totales y botones ---
		JPanel sur = new JPanel(new BorderLayout());
		lblTotales.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
		sur.add(lblTotales, BorderLayout.CENTER);
		JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		btnGuardar.addActionListener(e -> guardar(true));
		btnCerrar.addActionListener(e -> cerrarToma());
		btnAnular.addActionListener(e -> anularToma());
		JButton btnSalir = new JButton("Salir");
		btnSalir.addActionListener(e -> {
			if (confirmarDescartar()) {
				dispose();
			}
		});
				btnImprimir.addActionListener(e -> imprimir());
		botones.add(btnImprimir);
		botones.add(btnGuardar);
		botones.add(btnCerrar);
		botones.add(btnAnular);
		botones.add(btnSalir);
		sur.add(botones, BorderLayout.EAST);
		getContentPane().add(sur, BorderLayout.SOUTH);

		setLocationRelativeTo(null);
		mostrar(null);
	}

	/** Abre la pantalla: carga la lista de tomas y abre la ultima ABIERTA si hay. */
	public void abrir() {
		cargarLista(null);
		Object primera = cbTomas.getItemCount() > 0 ? cbTomas.getItemAt(0) : null;
		if (primera instanceof Opcion && "ABIERTA".equals(((Opcion) primera).toma.get("situacion"))) {
			abrirToma(((Opcion) primera).id);
		} else {
			mostrar(null);
		}
		setVisible(true);
		tfCodigo.requestFocusInWindow();
	}

	// ------------------------------------------------------------------ tomas

	/** Item del combo de tomas. */
	private static class Opcion {
		final long id;
		final Map<String, Object> toma;

		Opcion(Map<String, Object> toma) {
			this.toma = toma;
			this.id = ((Number) toma.get("id")).longValue();
		}

		@Override
		public String toString() {
			return "#" + id + " - " + toma.get("fecha") + " - DEP " + toma.get("depositoId") + " - "
					+ toma.get("situacion") + " - " + toma.get("contados") + "/" + toma.get("productos") + " contados";
		}
	}

	private void cargarLista(Long seleccionar) {
		cbTomas.removeAllItems();
		try {
			for (Map<String, Object> t : service.listar()) {
				Opcion o = new Opcion(t);
				cbTomas.addItem(o);
				if (seleccionar != null && o.id == seleccionar) {
					cbTomas.setSelectedItem(o);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo obtener la lista de tomas de inventario.");
		}
	}

	private void abrirSeleccionada() {
		Object o = cbTomas.getSelectedItem();
		if (o instanceof Opcion && confirmarDescartar()) {
			abrirToma(((Opcion) o).id);
		}
	}

	private void abrirToma(long id) {
		Map<String, Object> t;
		try {
			t = service.obtener(id);
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo abrir la toma " + id);
			return;
		}
		mostrar(t);
	}

	/** Muestra una toma (o ninguna si t es null). */
	private void mostrar(Map<String, Object> t) {
		toma = t;
		items.clear();
		if (t != null) {
			@SuppressWarnings("unchecked")
			List<Map<String, Object>> det = (List<Map<String, Object>>) t.get("detalles");
			for (Map<String, Object> d : det) {
				Item it = new Item();
				it.productoId = ((Number) d.get("productoId")).longValue();
				it.producto = (String) d.get("producto");
				it.stockSistema = num(d.get("stockSistema"));
				it.contado = num(d.get("cantidadContada"));
				it.costo = num(d.get("costo"));
				items.add(it);
			}
			String cab = "Toma #" + t.get("id") + "  -  Deposito " + t.get("depositoId") + "  -  " + t.get("situacion")
					+ "  -  creada " + t.get("fecha") + "  -  " + t.get("filtro")
					+ (t.get("obs") == null || String.valueOf(t.get("obs")).isEmpty() ? "" : "  -  " + t.get("obs"));
			if ("CERRADA".equals(t.get("situacion"))) {
				cab += "  -  cerrada " + t.get("fechaCierre") + " (ajustes: entrada "
						+ nvlTxt(t.get("ajusteEntradaId")) + ", salida " + nvlTxt(t.get("ajusteSalidaId")) + ")";
			}
			lblCabecera.setText(cab);
		} else {
			lblCabecera.setText("Abra una toma existente o cree una nueva.");
		}
				boolean abierta = isAbierta();
		btnImprimir.setEnabled(t != null);
		btnGuardar.setEnabled(abierta);
		btnCerrar.setEnabled(abierta);
		btnAnular.setEnabled(abierta);
		tfCodigo.setEnabled(abierta);
		tfCantidad.setEnabled(abierta);
		itemCodigo = null;
		lblProducto.setText(" ");
		filtrar();
	}

	private boolean isAbierta() {
		return toma != null && "ABIERTA".equals(toma.get("situacion"));
	}

	private long tomaId() {
		return ((Number) toma.get("id")).longValue();
	}

	private void nuevaToma() {
		if (!confirmarDescartar()) {
			return;
		}
		JComboBox<DepositoDTO> cbDep = new JComboBox<>();
		try {
			for (DepositoDTO d : depositoService.findAll()) {
				if (d.getId() != null && d.getId() >= 1 && d.getId() <= 5) {
					cbDep.addItem(d); // el producto solo tiene stock para los depositos 1 a 5
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		JTextField tfFiltro = new JTextField(20);
		JCheckBox chStock = new JCheckBox("Solo productos con stock en el deposito");
		JTextField tfObs = new JTextField(20);
		JPanel p = new JPanel(new GridLayout(0, 1, 2, 2));
		p.add(new JLabel("Deposito:"));
		p.add(cbDep);
		p.add(new JLabel("La descripcion contiene (vacio = todos los productos):"));
		p.add(tfFiltro);
		p.add(chStock);
		p.add(new JLabel("Observacion:"));
		p.add(tfObs);
		if (JOptionPane.showConfirmDialog(this, p, "NUEVA TOMA DE INVENTARIO", JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION || cbDep.getSelectedItem() == null) {
			return;
		}
		try {
			Map<String, Object> t = service.crear(((DepositoDTO) cbDep.getSelectedItem()).getId(), GlobalVars.USER_ID,
					tfObs.getText().trim(), tfFiltro.getText().trim(), chStock.isSelected());
			cargarLista(((Number) t.get("id")).longValue());
			mostrar(t);
			Notifications.showAlert("Toma #" + t.get("id") + " creada con " + t.get("productos")
					+ " productos. Se guardo el stock del sistema de este momento.");
			tfCodigo.requestFocusInWindow();
		} catch (HttpStatusCodeException e) {
			Notifications.showAlert(mensajeError(e));
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo crear la toma de inventario.");
		}
	}

	// ------------------------------------------------------------------ carga de conteos

	private void ubicarCodigo() {
		if (!isAbierta()) {
			return;
		}
		String txt = tfCodigo.getText().trim();
		if (txt.isEmpty()) {
			return;
		}
		long id;
		try {
			id = Long.parseLong(txt);
		} catch (NumberFormatException e) {
			Notifications.showAlert("Codigo invalido.");
			return;
		}
		Item it = items.stream().filter(x -> x.productoId == id).findFirst().orElse(null);
		if (it == null) {
			Optional<ProductoDTO> p = productoService.findById(id);
			if (!p.isPresent()) {
				Notifications.showAlert("No existe el producto " + id);
				tfCodigo.selectAll();
				return;
			}
			if (JOptionPane.showConfirmDialog(this, "El producto " + id + " - " + p.get().getDescripcion()
					+ "\nno esta en esta toma. Agregarlo?", "AGREGAR PRODUCTO", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
				return;
			}
			it = new Item();
			it.productoId = id;
			it.producto = p.get().getDescripcion();
			items.add(it);
			filtrar();
		}
		itemCodigo = it;
		lblProducto.setText(it.producto + (it.contado == null ? "" : "  (contado: " + fmt(it.contado) + ")"));
		seleccionar(it);
		tfCantidad.setText(it.contado == null ? "" : fmt(it.contado));
		tfCantidad.requestFocus();
		tfCantidad.selectAll();
	}

	private void cargarCantidad() {
		if (itemCodigo == null) {
			tfCodigo.requestFocus();
			return;
		}
		Double cant = parseCantidad(tfCantidad.getText());
		if (cant == null && !tfCantidad.getText().trim().isEmpty()) {
			return; // invalida: ya se aviso
		}
		itemCodigo.contado = cant;
		itemCodigo.modificado = true;
		modelo.fireTableDataChanged();
		actualizarTotales();
		itemCodigo = null;
		lblProducto.setText(" ");
		tfCantidad.setText("");
		tfCodigo.setText("");
		tfCodigo.requestFocus();
	}

	private void seleccionar(Item it) {
		int row = visibles.indexOf(it);
		if (row < 0) {
			cbVer.setSelectedItem(VER_TODOS);
			tfBuscar.setText("");
			filtrar();
			row = visibles.indexOf(it);
		}
		if (row >= 0) {
			table.setRowSelectionInterval(row, row);
			table.scrollRectToVisible(table.getCellRect(row, 0, true));
		}
	}

	private Double parseCantidad(String txt) {
		String t = txt == null ? "" : txt.trim();
		if (t.isEmpty()) {
			return null;
		}
		try {
			Double v = FormatearValor.stringToDouble(t);
			if (v == null || v < 0) {
				Notifications.showAlert("La cantidad no puede ser negativa.");
				return null;
			}
			return v;
		} catch (Exception e) {
			Notifications.showAlert("Cantidad invalida: " + t);
			return null;
		}
	}

	// ------------------------------------------------------------------ guardar / cerrar / anular

	private long pendientes() {
		return items.stream().filter(i -> i.modificado).count();
	}

	/** Envia los conteos modificados. @return true si no quedo nada pendiente. */
	private boolean guardar(boolean avisar) {
		if (!isAbierta()) {
			return true;
		}
		if (table.isEditing()) {
			table.getCellEditor().stopCellEditing();
		}
		List<Map<String, Object>> conteos = new ArrayList<>();
		for (Item i : items) {
			if (i.modificado) {
				Map<String, Object> c = new LinkedHashMap<>();
				c.put("productoId", i.productoId);
				c.put("cantidad", i.contado);
				conteos.add(c);
			}
		}
		if (conteos.isEmpty()) {
			if (avisar) {
				Notifications.showAlert("No hay conteos nuevos para guardar.");
			}
			return true;
		}
		try {
			service.guardarConteos(tomaId(), conteos);
		} catch (HttpStatusCodeException e) {
			Notifications.showAlert(mensajeError(e));
			return false;
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudieron guardar los conteos. Intente nuevamente.");
			return false;
		}
		long id = tomaId();
		cargarLista(id);
		abrirToma(id); // recarga: los productos agregados ya traen su stock del sistema
		if (avisar) {
			Notifications.showAlert(conteos.size() + " conteo(s) guardado(s).");
		}
		return true;
	}

	private void cerrarToma() {
		if (!guardar(false)) {
			return;
		}
		long contados = items.stream().filter(i -> i.contado != null).count();
		long sinContar = items.size() - contados;
		long conDif = items.stream().filter(i -> i.diferencia() != null && Math.abs(i.diferencia()) > 1e-9).count();
		double[] valores = valores();
		String msg = "Cerrar la toma #" + tomaId() + " del deposito " + toma.get("depositoId") + "?\n\n"
				+ "Productos contados: " + contados + " de " + items.size() + "\n"
				+ "Con diferencia: " + conDif + "\n"
				+ "Valor sobrante: " + fmt(valores[0]) + "   Valor faltante: " + fmt(valores[1]) + "\n\n"
				+ "Se generaran los ajustes de stock por las diferencias y la toma ya no se podra modificar."
				+ (sinContar > 0 ? "\nLos " + sinContar + " productos SIN CONTAR no se ajustan." : "");
		if (JOptionPane.showConfirmDialog(this, msg, "CERRAR TOMA DE INVENTARIO", JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
			return;
		}
		try {
			Map<String, Object> r = service.cerrar(tomaId(), GlobalVars.USER_ID);
			long id = tomaId();
			cargarLista(id);
			abrirToma(id);
			JOptionPane.showMessageDialog(this, "Toma #" + id + " cerrada.\n\n"
					+ "Productos ajustados: " + r.get("productosAjustados") + "\n"
					+ "Ajuste de ENTRADA: " + nvlTxt(r.get("ajusteEntradaId")) + "   (sobrante " + fmt(num(r.get("valorSobrante"))) + ")\n"
					+ "Ajuste de SALIDA: " + nvlTxt(r.get("ajusteSalidaId")) + "   (faltante " + fmt(num(r.get("valorFaltante"))) + ")\n\n"
					+ "Los ajustes se ven en el kardex de cada producto.", "TOMA CERRADA", JOptionPane.INFORMATION_MESSAGE);
		} catch (HttpStatusCodeException e) {
			Notifications.showAlert(mensajeError(e));
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo cerrar la toma. No se modifico el stock.");
		}
	}

	private void anularToma() {
		if (JOptionPane.showConfirmDialog(this, "Anular la toma #" + tomaId() + "? No se modifica el stock.",
				"ANULAR TOMA", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return;
		}
		try {
			service.anular(tomaId());
			long id = tomaId();
			for (Item i : items) {
				i.modificado = false;
			}
			cargarLista(id);
			abrirToma(id);
		} catch (HttpStatusCodeException e) {
			Notifications.showAlert(mensajeError(e));
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo anular la toma.");
		}
	}

	/** true si no hay cambios sin guardar, o el usuario acepta descartarlos / los guarda. */
	private boolean confirmarDescartar() {
		long n = pendientes();
		if (n == 0 || !isAbierta()) {
			return true;
		}
		int r = JOptionPane.showConfirmDialog(this, "Hay " + n + " conteo(s) sin guardar. Guardarlos?",
				"CONTEOS SIN GUARDAR", JOptionPane.YES_NO_CANCEL_OPTION);
		if (r == JOptionPane.YES_OPTION) {
			return guardar(false);
		}
		return r == JOptionPane.NO_OPTION;
	}

		// ------------------------------------------------------------------ impresion

	/**
	 * Planilla para contar (CONTADO en blanco, para anotar a mano) o informe con lo contado y las
	 * diferencias. Se imprime lo que muestra la grilla (filtros Ver/Buscar) o toda la toma.
	 * El visor permite imprimir; "Guardar PDF" lo exporta directo y lo abre.
	 */
	private void imprimir() {
		if (toma == null) {
			return;
		}
		javax.swing.JRadioButton rbPlanilla = new javax.swing.JRadioButton("Planilla para contar (columna CONTADO en blanco)", true);
		javax.swing.JRadioButton rbDiferencias = new javax.swing.JRadioButton("Con lo contado y las diferencias");
		javax.swing.ButtonGroup grupo = new javax.swing.ButtonGroup();
		grupo.add(rbPlanilla);
		grupo.add(rbDiferencias);
		JCheckBox chSistema = new JCheckBox("Mostrar el stock del sistema", !chCiegas.isSelected());
		boolean hayFiltro = visibles.size() != items.size();
		JCheckBox chVista = new JCheckBox("Solo lo que muestra la grilla (" + visibles.size() + " de " + items.size()
				+ " productos)", hayFiltro);
		chVista.setEnabled(hayFiltro);
		JComboBox<String> cbDestino = new JComboBox<>(new String[] { "Ver e imprimir", "Guardar PDF" });
		JPanel op = new JPanel(new GridLayout(0, 1, 2, 2));
		op.add(rbPlanilla);
		op.add(rbDiferencias);
		op.add(chSistema);
		op.add(chVista);
		op.add(cbDestino);
		if (JOptionPane.showConfirmDialog(this, op, "IMPRIMIR TOMA #" + tomaId(), JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		boolean planilla = rbPlanilla.isSelected();
		boolean sistema = chSistema.isSelected();
		List<Item> lista = chVista.isSelected() ? new ArrayList<>(visibles) : new ArrayList<>(items);
		try {
			net.sf.jasperreports.engine.JasperPrint jp = llenarReporte(lista, planilla, sistema);
			if ("Guardar PDF".equals(cbDestino.getSelectedItem())) {
				guardarPdf(jp);
			} else {
				JFrame visor = new JFrame("Toma de inventario #" + tomaId());
				visor.setSize(900, 700);
				visor.getContentPane().add(new net.sf.jasperreports.swing.JRViewer(jp));
				visor.setLocationRelativeTo(this);
				visor.setVisible(true);
			}
		} catch (Exception e) {
			e.printStackTrace();
			Notifications.showAlert("No se pudo generar la impresion: " + e.getMessage());
		}
	}

	/** Llena el reporte tomaInventario.jrxml con las lineas dadas (sin consultar la base). */
	net.sf.jasperreports.engine.JasperPrint llenarReporte(List<Item> lista, boolean planilla, boolean sistema)
			throws Exception {
		if (reporte == null) {
			java.io.File jrxml = new java.io.File(py.com.prestosoftware.util.ReportesPath.resolver(), "tomaInventario.jrxml");
			reporte = net.sf.jasperreports.engine.JasperCompileManager.compileReport(jrxml.getAbsolutePath());
		}
		boolean diferencias = !planilla && sistema; // la diferencia revela el stock del sistema
		List<Map<String, ?>> filas = new ArrayList<>();
		long contados = 0, conDif = 0;
		double sob = 0, fal = 0;
		for (Item i : lista) {
			Map<String, Object> f = new LinkedHashMap<>();
			f.put("codigo", String.valueOf(i.productoId));
			f.put("producto", i.producto);
			f.put("sistema", i.stockSistema == null ? "(nuevo)" : fmt(i.stockSistema));
			f.put("contado", planilla ? null : fmt(i.contado));
			Double dif = i.diferencia();
			f.put("diferencia", dif == null ? null : fmt(dif));
			double valor = dif == null ? 0 : dif * (i.costo == null ? 0 : i.costo);
			f.put("valor", dif == null ? null : fmt(valor));
			filas.add(f);
			if (i.contado != null) {
				contados++;
			}
			if (dif != null && Math.abs(dif) > 1e-9) {
				conDif++;
				if (valor > 0) {
					sob += valor;
				} else {
					fal -= valor;
				}
			}
		}

		Map<String, Object> par = new java.util.HashMap<>();
		par.put("TITULO", planilla ? "PLANILLA DE TOMA DE INVENTARIO" : "TOMA DE INVENTARIO - CONTEO Y DIFERENCIAS");
		par.put("SUBTITULO", "Toma #" + toma.get("id") + "  -  Deposito " + toma.get("depositoId") + "  -  "
				+ toma.get("situacion") + "  -  creada " + toma.get("fecha"));
		String vista = lista.size() == items.size() ? "" : "   |   Vista: " + cbVer.getSelectedItem()
				+ (tfBuscar.getText().trim().isEmpty() ? "" : ", buscar '" + tfBuscar.getText().trim() + "'");
		par.put("FILTRO", "Productos: " + toma.get("filtro") + vista
				+ (toma.get("obs") == null || String.valueOf(toma.get("obs")).isEmpty() ? "" : "   |   Obs.: " + toma.get("obs")));
		par.put("MOSTRAR_SISTEMA", sistema);
		par.put("MOSTRAR_DIFERENCIA", diferencias);
		par.put("TOTALES", planilla
				? lista.size() + " productos. Anotar en CONTADO la cantidad fisica de cada producto (dejar 0 si no hay)."
				: "Productos: " + lista.size() + "   Contados: " + contados + "   Sin contar: " + (lista.size() - contados)
						+ (diferencias ? "   Con diferencia: " + conDif + "   Sobrante: " + fmt(sob) + "   Faltante: " + fmt(fal) : ""));
		par.put("IMPRESO", new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(new java.util.Date()));
		return net.sf.jasperreports.engine.JasperFillManager.fillReport(reporte, par,
				new net.sf.jasperreports.engine.data.JRMapCollectionDataSource(filas));
	}

	private void guardarPdf(net.sf.jasperreports.engine.JasperPrint jp) throws Exception {
		javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
		fc.setSelectedFile(new java.io.File("toma-inventario-" + tomaId() + ".pdf"));
		fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PDF", "pdf"));
		if (fc.showSaveDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) {
			return;
		}
		java.io.File archivo = fc.getSelectedFile();
		if (!archivo.getName().toLowerCase().endsWith(".pdf")) {
			archivo = new java.io.File(archivo.getParentFile(), archivo.getName() + ".pdf");
		}
		net.sf.jasperreports.engine.JasperExportManager.exportReportToPdfFile(jp, archivo.getAbsolutePath());
		try {
			java.awt.Desktop.getDesktop().open(archivo);
		} catch (Exception e) {
			Notifications.showAlert("PDF guardado en: " + archivo.getAbsolutePath());
		}
	}

	// ------------------------------------------------------------------ vista

	private void filtrar() {
		String ver = (String) cbVer.getSelectedItem();
		String texto = tfBuscar.getText().trim().toUpperCase();
		visibles.clear();
		for (Item i : items) {
			Double dif = i.diferencia();
			boolean ok = VER_TODOS.equals(ver)
					|| (VER_SIN_CONTAR.equals(ver) && i.contado == null)
					|| (VER_CONTADOS.equals(ver) && i.contado != null)
					|| (VER_DIFERENCIA.equals(ver) && dif != null && Math.abs(dif) > 1e-9);
			if (ok && !texto.isEmpty()) {
				ok = String.valueOf(i.productoId).equals(texto)
						|| (i.producto != null && i.producto.toUpperCase().contains(texto));
			}
			if (ok) {
				visibles.add(i);
			}
		}
		modelo.fireTableDataChanged();
		actualizarTotales();
	}

	/** [valor sobrante, valor faltante] de lo contado. */
	private double[] valores() {
		double sob = 0, fal = 0;
		for (Item i : items) {
			Double dif = i.diferencia();
			if (dif != null) {
				double v = dif * (i.costo == null ? 0 : i.costo);
				if (v > 0) {
					sob += v;
				} else {
					fal -= v;
				}
			}
		}
		return new double[] { sob, fal };
	}

	private void actualizarTotales() {
		if (toma == null) {
			lblTotales.setText(" ");
			return;
		}
		long contados = items.stream().filter(i -> i.contado != null).count();
		long conDif = items.stream().filter(i -> i.diferencia() != null && Math.abs(i.diferencia()) > 1e-9).count();
		long n = pendientes();
		String txt = "Productos: " + items.size() + "   Contados: " + contados + "   Sin contar: " + (items.size() - contados);
		if (!chCiegas.isSelected()) {
			double[] v = valores();
			txt += "   Con diferencia: " + conDif + "   Sobrante: " + fmt(v[0]) + "   Faltante: " + fmt(v[1]);
		}
		txt += n > 0 ? "      (" + n + " sin guardar)" : "";
		lblTotales.setText(txt);
		lblTotales.setForeground(n > 0 ? py.com.prestosoftware.ui.helpers.Tema.ATENCION : py.com.prestosoftware.ui.helpers.Tema.texto());
	}

	private static Double num(Object o) {
		return o == null ? null : o instanceof Number ? ((Number) o).doubleValue() : Double.valueOf(o.toString());
	}

	private static String fmt(Double d) {
		return d == null ? "" : FormatearValor.doubleAString(d);
	}

	private static String nvlTxt(Object o) {
		return o == null ? "-" : String.valueOf(o);
	}

	/** Motivo que envia el backend en "message"; si no viene, el codigo de error. */
	private static String mensajeError(HttpStatusCodeException e) {
		try {
			com.fasterxml.jackson.databind.JsonNode n = new com.fasterxml.jackson.databind.ObjectMapper()
					.readTree(e.getResponseBodyAsString());
			String msg = n == null ? null : n.path("message").asText(null);
			if (msg != null && !msg.isBlank()) {
				return msg;
			}
		} catch (Exception ignorada) {
			// cuerpo que no es JSON: se usa el codigo
		}
		return "Error " + e.getStatusCode().value() + " en el servidor.";
	}

	private class Modelo extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return visibles.size();
		}

		@Override
		public int getColumnCount() {
			return COLUMNAS.length;
		}

		@Override
		public String getColumnName(int c) {
			return COLUMNAS[c];
		}

		@Override
		public boolean isCellEditable(int row, int col) {
			return col == C_CONTADO && isAbierta();
		}

		@Override
		public void setValueAt(Object value, int row, int col) {
			Item it = visibles.get(row);
			String txt = value == null ? "" : value.toString();
			Double cant = parseCantidad(txt);
			if (cant == null && !txt.trim().isEmpty()) {
				return;
			}
			it.contado = cant;
			it.modificado = true;
			fireTableRowsUpdated(row, row);
			actualizarTotales();
		}

		@Override
		public Object getValueAt(int row, int col) {
			Item it = visibles.get(row);
			boolean ciegas = chCiegas.isSelected();
			switch (col) {
			case C_COD:
				return it.productoId;
			case C_PRODUCTO:
				return it.producto;
			case C_SISTEMA:
				return ciegas ? "***" : it.stockSistema == null ? "(nuevo)" : fmt(it.stockSistema);
			case C_CONTADO:
				return fmt(it.contado);
			case C_DIF:
				return ciegas ? "" : fmt(it.diferencia());
			case C_COSTO:
				return fmt(it.costo);
			case C_VALOR: {
				Double dif = it.diferencia();
				return ciegas || dif == null ? "" : fmt(dif * (it.costo == null ? 0 : it.costo));
			}
			default:
				return "";
			}
		}
	}
}
