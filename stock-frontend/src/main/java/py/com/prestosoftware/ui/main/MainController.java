package py.com.prestosoftware.ui.main;

import py.com.prestosoftware.ui.transactions.TomaInventarioPanel;
import py.com.prestosoftware.ui.search.FlujoCajaDialog;
import py.com.prestosoftware.ui.transactions.PedidoCompraPanel;
import py.com.prestosoftware.ui.search.ReposicionDialog;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;

import py.com.prestosoftware.client.AperturaCierreCajaApiClient;
import py.com.prestosoftware.client.CajaApiClient;
import py.com.prestosoftware.client.ClientePaisApiClient;
import py.com.prestosoftware.client.ClienteApiClient;
import py.com.prestosoftware.client.CompraApiClient;
import py.com.prestosoftware.client.CondicionPagoApiClient;
import py.com.prestosoftware.client.ConfiguracionApiClient;
import py.com.prestosoftware.client.CuentaAPagarApiClient;
import py.com.prestosoftware.client.CuentaARecibirApiClient;
import py.com.prestosoftware.client.DepositoApiClient;
import py.com.prestosoftware.client.ItemCuentaAPagarApiClient;
import py.com.prestosoftware.client.ItemCuentaARecibirApiClient;
import py.com.prestosoftware.client.MovimientoCajaApiClient;
import py.com.prestosoftware.client.MovimientoEgresoApiClient;
import py.com.prestosoftware.client.MovimientoIngresoApiClient;
import py.com.prestosoftware.client.MovimientoItemEgresoApiClient;
import py.com.prestosoftware.client.MovimientoItemIngresoApiClient;
import py.com.prestosoftware.client.ProcesoCobroVentasApiClient;
import py.com.prestosoftware.client.ProcesoPagoComprasApiClient;
import py.com.prestosoftware.client.ProcesoPagoProveedoresApiClient;
import py.com.prestosoftware.client.ProductoApiClient;
import py.com.prestosoftware.client.ProveedorApiClient;
import py.com.prestosoftware.client.UsuarioRolApiClient;
import py.com.prestosoftware.client.UsuarioApiClient;
import py.com.prestosoftware.client.VentaApiClient;
import py.com.prestosoftware.client.VentaTemporalApiClient;
import py.com.prestosoftware.domain.validations.CompraValidator;
import py.com.prestosoftware.domain.validations.VentaTemporalValidator;
import py.com.prestosoftware.domain.validations.VentaValidator;
import py.com.prestosoftware.ui.controllers.CajaController;
import py.com.prestosoftware.ui.controllers.CategoriaController;
import py.com.prestosoftware.ui.controllers.CiudadController;
import py.com.prestosoftware.ui.controllers.ClienteController;
import py.com.prestosoftware.ui.controllers.ColorController;
import py.com.prestosoftware.ui.controllers.CondicionPagoController;
import py.com.prestosoftware.ui.controllers.CotizacionController;
import py.com.prestosoftware.ui.controllers.DepartamentoController;
import py.com.prestosoftware.ui.controllers.DepositoController;
import py.com.prestosoftware.ui.controllers.EmpaqueController;
import py.com.prestosoftware.ui.controllers.EmpresaController;
import py.com.prestosoftware.ui.controllers.GrupoController;
import py.com.prestosoftware.ui.controllers.ImpuestoController;
import py.com.prestosoftware.ui.controllers.ListaPrecioController;
import py.com.prestosoftware.ui.controllers.MarcaController;
import py.com.prestosoftware.ui.controllers.MonedaController;
import py.com.prestosoftware.ui.controllers.NcmController;
import py.com.prestosoftware.ui.controllers.PaisController;
import py.com.prestosoftware.ui.controllers.PlanCuentaController;
import py.com.prestosoftware.ui.controllers.ProductoController;
import py.com.prestosoftware.ui.controllers.ProveedorController;
import py.com.prestosoftware.ui.controllers.RolController;
import py.com.prestosoftware.ui.controllers.SubgrupoController;
import py.com.prestosoftware.ui.controllers.TamanhoController;
import py.com.prestosoftware.ui.controllers.UnidadMedidaController;
import py.com.prestosoftware.ui.controllers.UsuarioController;
import py.com.prestosoftware.ui.controllers.UsuarioRolController;
import py.com.prestosoftware.ui.forms.ClienteAddPanel;
import py.com.prestosoftware.ui.forms.ProveedorAddPanel;
import py.com.prestosoftware.ui.reports.InformeAgrupadoIngresoEgresoCajaDialog;
import py.com.prestosoftware.ui.reports.InformeResumenCajaDialog;
import py.com.prestosoftware.ui.reports.InformeStockDeposito;
import py.com.prestosoftware.ui.reports.InformeLotesDialog;
import py.com.prestosoftware.client.LoteApiClient;
import py.com.prestosoftware.ui.reports.UtilidadProductoDialog;
import py.com.prestosoftware.ui.search.CompraDialog;
import py.com.prestosoftware.ui.search.CondicionPagoDialog;
import py.com.prestosoftware.ui.search.ConsultaBoletaDialog;
import py.com.prestosoftware.ui.search.ConsultaCliente;
import py.com.prestosoftware.ui.search.ConsultaFacturacionDelDiaDialog;
import py.com.prestosoftware.ui.search.ConsultaProveedor;
import py.com.prestosoftware.ui.search.ConsultaSaldoDeposito;
import py.com.prestosoftware.ui.search.ConsultaVentasDelDiaDialog;
import py.com.prestosoftware.ui.search.CuentaPagarDialog;
import py.com.prestosoftware.ui.search.CuentaRecibirDialog;
import py.com.prestosoftware.ui.search.DepositoDialog;
import py.com.prestosoftware.ui.search.HistoricoCompraDialog;
import py.com.prestosoftware.ui.search.HistoricoVentaDialog;
import py.com.prestosoftware.ui.search.KardexProductoDialog;
import py.com.prestosoftware.ui.search.MovimientoEgresoDialog;
import py.com.prestosoftware.ui.search.ProductoVistaDialog;
import py.com.prestosoftware.ui.search.VendedorDialog;
import py.com.prestosoftware.ui.shared.AbstractFrameController;
import py.com.prestosoftware.ui.table.ClienteConsultaTableModel;
//import py.com.prestosoftware.ui.shared.CompraPanel;
import py.com.prestosoftware.ui.table.CompraItemTableModel;
import py.com.prestosoftware.ui.table.CompraTableModel;
import py.com.prestosoftware.ui.table.VentaItemTableModel;
import py.com.prestosoftware.ui.table.VentaItemTemporalTableModel;
import py.com.prestosoftware.ui.table.VentaTemporalTableModel;
import py.com.prestosoftware.ui.transactions.AjusteCuentaCreditoPanel;
import py.com.prestosoftware.ui.transactions.AjusteCuentaDebitoPanel;
import py.com.prestosoftware.ui.transactions.AjusteStockPanel;
import py.com.prestosoftware.ui.transactions.AnulacionBoletaPanel;
import py.com.prestosoftware.ui.transactions.AperturaCierrePanel;
import py.com.prestosoftware.ui.transactions.CobroClientePanel;
import py.com.prestosoftware.ui.transactions.CompraLocalPanel;
import py.com.prestosoftware.ui.transactions.ConfiguracionPanel;
import py.com.prestosoftware.ui.transactions.DevolucionPanel;
import py.com.prestosoftware.ui.transactions.EntregaBoletaPanel;
import py.com.prestosoftware.ui.transactions.FacturaLegalPanel;
import py.com.prestosoftware.ui.transactions.LanzamientoCaja;
import py.com.prestosoftware.ui.transactions.MovimientoEgresoPanel;
import py.com.prestosoftware.ui.transactions.MovimientoIngresoPanel;
import py.com.prestosoftware.ui.transactions.PDV;
import py.com.prestosoftware.ui.transactions.PagarProveedorPanel;
import py.com.prestosoftware.ui.transactions.PresupuestoPanel;
import py.com.prestosoftware.ui.transactions.TransferenciaPanel;
import py.com.prestosoftware.ui.transactions.TransformacionPanel;
import py.com.prestosoftware.ui.transactions.VentaPanel;
import py.com.prestosoftware.util.Notifications;

@Controller
public class MainController extends AbstractFrameController {

	// Controllers
	@Autowired
	private py.com.prestosoftware.ui.search.PadronRucDialog padronRucDialog;
	@Autowired
	private EmpresaController empresaController;
	@Autowired
	private ClienteController clientController;
	@Autowired
	private CiudadController ciudadController;
	@Autowired
	private DepartamentoController departamentoControler;
	@Autowired
	private PaisController paisController;
	@Autowired
	private ProveedorController proveedorController;
	@Autowired
	private ProductoController productController;
	@Autowired
	private ListaPrecioController listaPrecioController;
	@Autowired
	private CategoriaController categoriaController;
	@Autowired
	private GrupoController grupoController;
	@Autowired
	private SubgrupoController subgrupoController;
	@Autowired
	private NcmController ncmController;
	@Autowired
	private ImpuestoController impuestoController;
	@Autowired
	private MarcaController marcaController;
	@Autowired
	private UnidadMedidaController umedidaController;
	@Autowired
	private ColorController colorController;
	@Autowired
	private TamanhoController tamanhoController;
	@Autowired
	private DepositoController depositoController;
	@Autowired
	private UsuarioController usuarioController;
	@Autowired
	private UsuarioRolController usuarioRolController;
	@Autowired
	private CajaController cajaController;
	@Autowired
	private MonedaController monedaController;
	@Autowired
	private CotizacionController cotizacionController;
	@Autowired
	private PlanCuentaController planCuentaController;
	@Autowired
	private RolController rolController;
	@Autowired
	private EmpaqueController empaqueController;
	@Autowired
	private EntregaBoletaPanel entregaBoletaPanel;
	@Autowired
	private CondicionPagoController condicionPagoController;

	// MainForm
	@Autowired
	private MainFrame mainMenuFrame;
	@Autowired
	private LoginForm loginForm;

	// Forms
	@Autowired
	private AperturaCierrePanel movCaja;

	// Transactions
	@Autowired
	private LanzamientoCaja lanzamientoCaja;
	@Autowired
	private PresupuestoPanel presupuestoPanel;
	@Autowired
	private TransferenciaPanel transferenciaPanel;
	@Autowired
	private TransformacionPanel transformacionPanel;
	@Autowired
	private DevolucionPanel devolucionPanel;
	@Autowired
	private AjusteStockPanel ajusteStockPanel;
//	@Autowired
//	private CompraPanel panelCompra;

	@Autowired
	private VentaPanel ventaPanel;
	@Autowired
	private FacturaLegalPanel facturaLegaPanel;
	@Autowired
	private CompraLocalPanel compraLocalPanel;
	@Autowired
	private AjusteCuentaDebitoPanel ajusteCuentaDebitoPanel;
	@Autowired
	private AjusteCuentaCreditoPanel ajusteCuentaCreditoPanel;
	@Autowired
	private AnulacionBoletaPanel anulacionBoletaPanel;
	@Autowired
	private ConfiguracionPanel configPanel;
	@Autowired
	private PDV pdv;

	// Dialogs
	@Autowired
	private CompraDialog compraDialog;
	@Autowired
	private ConsultaBoletaDialog boletaPanel;
	@Autowired
	private ConsultaSaldoDeposito saldoDepositoPanel;
	@Autowired
	private HistoricoCompraDialog historicoCompraDialog;
	@Autowired
	private HistoricoVentaDialog historicoVentaDialog;
	@Autowired
	private CuentaRecibirDialog cuentaRecibirDialog;
	@Autowired
	private CuentaPagarDialog cuentaPagarDialog;
	@Autowired
	private ConsultaProveedor consultaProveedor;
	@Autowired
	private ConsultaCliente consultaCliente;
	@Autowired
	private ProductoVistaDialog productoDialog;
	@Autowired
	private InformeStockDeposito informeStockDeposito;
	@Autowired
	private InformeLotesDialog informeLotesDialog;
	@Autowired
	private LoteApiClient loteApiClient;
		private KardexProductoDialog kardexProductoDialog;
	@Autowired
		private ReposicionDialog reposicionDialog;
	@Autowired
		private FlujoCajaDialog flujoCajaDialog;
	@Autowired
	private TomaInventarioPanel tomaInventarioPanel;
	@Autowired
	private PedidoCompraPanel pedidoCompraPanel;
	@Autowired
	private UtilidadProductoDialog utilidadProductoDialog;
	@Autowired
	private InformeResumenCajaDialog informeResumenCajaDialog;
	@Autowired
	private InformeAgrupadoIngresoEgresoCajaDialog informeAgrupadoIngresoEgresoCajaDialog;
	@Autowired
	private MovimientoIngresoPanel movimientoIngresoPanel;
	@Autowired
	private MovimientoEgresoPanel movimientoEgresoPanel;
	@Autowired
	private MovimientoEgresoDialog movimientoEgresoDialog;
	@Autowired
	private CobroClientePanel cobroClientePanel;
	@Autowired
	private PagarProveedorPanel pagarProveedorPanel;
	@Autowired
	private ProductoVistaDialog productoDialogV;
	@Autowired
	private VentaApiClient ventaService;
	@Autowired
	private VentaTemporalApiClient ventaTemporalService;
	@Autowired
	private ClienteApiClient clienteService;
	@Autowired
	private VentaItemTableModel itemTableModel;
	@Autowired
	private VentaItemTemporalTableModel itemTableModelFacturacion;
	@Autowired
	private ClienteConsultaTableModel consultaClienteTableModel;
	@Autowired
	private VentaTemporalTableModel tableModelVentaTemporal;
	@Autowired
	private CompraItemTableModel compraItemTableModel;
	@Autowired
	private ConsultaProveedor proveedorDialog;
	@Autowired
	private CompraTableModel compraTableModel;
	
	@Autowired
	private ProveedorAddPanel proveedorAddPanel;
	@Autowired
	private CompraApiClient compraService;
	@Autowired
	private ProveedorApiClient proveedorService;
	@Autowired
	private CondicionPagoDialog condicionPagoDialog;
	@Autowired
	private CompraValidator compraValidator;
	
	@Autowired
	private ConsultaCliente clientDialog;
	@Autowired
	private ConsultaFacturacionDelDiaDialog consultaFacturacionDelDiaDialog;
	@Autowired
	private VendedorDialog vendedorDialog;
	@Autowired
	private DepositoDialog depositoDialog;
	@Autowired
	private VentaValidator ventaValidator;
	@Autowired
	private VentaTemporalValidator ventaTemporalValidator;
	@Autowired
	private ClientePaisApiClient clientePaisApiClient;
	@Autowired
	private UsuarioApiClient vendedorService;
	@Autowired
	private UsuarioRolApiClient usuarioRolApiClient;
	@Autowired
	private DepositoApiClient depositoService;
	@Autowired
	private ProductoApiClient productoService;
	@Autowired
	private CondicionPagoDialog condicionDialog;
	@Autowired
	private ConsultaSaldoDeposito saldoDeposito;
	@Autowired
	private CondicionPagoApiClient condicionPagoService;
	@Autowired
	private ConfiguracionApiClient configService;
	@Autowired
	private AperturaCierreCajaApiClient movCajaApiClient;
	@Autowired
	private CajaApiClient cajaService;
	@Autowired
	private MovimientoCajaApiClient pagoService;
	@Autowired
	private ConsultaVentasDelDiaDialog consultaVentasDelDiaDialog;
	@Autowired
	private MovimientoIngresoApiClient movimientoIngresoApiClient;
	@Autowired
	private MovimientoEgresoApiClient movimientoEgresoApiClient;
	@Autowired
	private MovimientoItemIngresoApiClient movimientoItemIngresoApiClient;
	@Autowired
	private MovimientoItemEgresoApiClient movimientoItemEgresoApiClient;
	@Autowired
	private ProcesoCobroVentasApiClient procesoCobroVentasService;
	@Autowired
	private CuentaARecibirApiClient cuentaARecibirService;
	@Autowired
	private ItemCuentaARecibirApiClient itemCuentaARecibirApiClient;
	@Autowired
	private ClienteAddPanel clienteAddPanel;
	@Autowired
	private ProcesoPagoComprasApiClient procesoPagoComprasService;
	@Autowired
	private ProcesoPagoProveedoresApiClient procesoPagoProveedoresService;
	@Autowired
	private CuentaAPagarApiClient cuentaAPagarService;
	@Autowired
	private ItemCuentaAPagarApiClient itemCuentaAPagarApiClient;
	@Autowired
	private ProductoController productoController;


	public MainController() {
	}

	public void prepareAndOpenFrame() {
//		registerAction(mainMenuFrame.getBtnClientes(), (e) -> openConsultaCliente());
//		registerAction(mainMenuFrame.getBtnProveedores(), (e) -> openConsultaProveedor());
//		registerAction(mainMenuFrame.getBtnProductos(), (e) -> openSaldoDeposito());
		registerAction(mainMenuFrame.getBtnVentas(), (e) -> openVenta());
		registerAction(mainMenuFrame.getBtnCompras(), (e) -> openCompraLocal());
	//	registerAction(mainMenuFrame.getBtnPDV(), (e) -> openPDV());
	//	registerAction(mainMenuFrame.getBtnLanzamientos(), (e) -> openLanzamientoCaja());

//		registerOpenMenu(mainMenuFrame.getMnuConsultaClientes(), (e) -> openConsultaCliente());
//		registerOpenMenu(mainMenuFrame.getMnuConsultaProveedor(), (e) -> openConsultaProveedor());
		registerOpenMenu(mainMenuFrame.getMnuCiudad(), (e) -> openCiudad());
		registerOpenMenu(mainMenuFrame.getMnuDepartamento(), (e) -> openDepartamento());
		registerOpenMenu(mainMenuFrame.getMnuPais(), (e) -> openPais());
		registerOpenMenu(mainMenuFrame.getMnuCliente(), (e) -> openCliente());
		registerOpenMenu(mainMenuFrame.getMnuProveedor(), (e) -> openProveedor());
		registerOpenMenu(mainMenuFrame.getMnuMercaderia(), (e) -> openMercaderia());
		registerOpenMenu(mainMenuFrame.getMnuListaPrecio(), (e) -> openListaPrecio());
		//registerOpenMenu(mainMenuFrame.getMnuCategoria(), (e) -> openCategoria());
		//registerOpenMenu(mainMenuFrame.getMnuGrupo(), (e) -> openGrupo());
		//registerOpenMenu(mainMenuFrame.getMnuNcm(), (e) -> openNcm());
		registerOpenMenu(mainMenuFrame.getMnuImpuesto(), (e) -> openImpuesto());
		registerOpenMenu(mainMenuFrame.getMnuMarca(), (e) -> openMarca());
		//registerOpenMenu(mainMenuFrame.getMnuUnidadMedida(), (e) -> openUnidadMedida());
		//registerOpenMenu(mainMenuFrame.getMnuTamanhos(), (e) -> openTamanho());
		//registerOpenMenu(mainMenuFrame.getMnuColores(), (e) -> openColor());
//		registerOpenMenu(mainMenuFrame.getMnuEmpresa(), (e) -> openEmpresa());
		//registerOpenMenu(mainMenuFrame.getMnuDeposito(), (e) -> openDeposito());
		registerOpenMenu(mainMenuFrame.getMnuUsuario(), (e) -> openUsuario());
		registerOpenMenu(mainMenuFrame.getMnuUsuarioRol(), (e) -> openUsuarioRol());
//		registerOpenMenu(mainMenuFrame.getMnuCaja(), (e) -> openCaja());
//		registerOpenMenu(mainMenuFrame.getMnuAperturaCaja(), (e) -> openAperturaCierreCaja(1));
//		registerOpenMenu(mainMenuFrame.getMnuCierreCaja(), (e) -> openAperturaCierreCaja(2));
//		registerOpenMenu(mainMenuFrame.getMnuLanzamiento(), (e) -> openLanzamientoCaja());
		registerOpenMenu(mainMenuFrame.getMnuVenta(), (e) -> openVenta());
		registerOpenMenu(mainMenuFrame.getMnuCompra(), (e) -> openCompraLocal());
		registerOpenMenu(mainMenuFrame.getMnuPresupuesto(), (e) -> openPresupuesto());
//		registerOpenMenu(mainMenuFrame.getMnuTransferencia(), (e) -> openTransferencia());
		registerOpenMenu(mainMenuFrame.getMnuTransformacion(), (e) -> openTransformacion());
		registerOpenMenu(mainMenuFrame.getMnuFacturacion(), (e) -> openFacturacion());
		registerOpenMenu(mainMenuFrame.getMnuDevolucionCompra(), (e) -> openDevolucionCompra());
		registerOpenMenu(mainMenuFrame.getMnuDevolucionVenta(), (e) -> openDevolucionVenta());
//		registerOpenMenu(mainMenuFrame.getMnuMoneda(), (e) -> openMoneda());
//		registerOpenMenu(mainMenuFrame.getMnuCotizacion(), (e) -> openCotizacion());
//		registerOpenMenu(mainMenuFrame.getMnuPlanDeCuenta(), (e) -> openPlanCuenta());
		//registerOpenMenu(mainMenuFrame.getMnuSubgrupo(), (e) -> openSubgrupo());
		registerOpenMenu(mainMenuFrame.getMnuRol(), (e) -> openRol());
//		registerOpenMenu(mainMenuFrame.getMnuBoleta(), (e) -> openConsultaBoleta());
//		registerOpenMenu(mainMenuFrame.getMnuSaldoDeposito(), (e) -> openSaldoDeposito());
//		registerOpenMenu(mainMenuFrame.getMnuSaldoStock(), (e) -> openSaldoStock());
		
		registerOpenMenu(mainMenuFrame.getMnuInfStockPorDeposito(), (e) -> openInformeStockDeposito());
		registerOpenMenu(mainMenuFrame.getMnuInfLotesVencimientos(), (e) -> openInformeLotes());
				registerOpenMenu(mainMenuFrame.getMnuInfKardexProducto(), (e) -> kardexProductoDialog.abrir());
				registerOpenMenu(mainMenuFrame.getMnuInfReposicion(), (e) -> reposicionDialog.abrir());
				registerOpenMenu(mainMenuFrame.getMnuInfFlujoCaja(), (e) -> flujoCajaDialog.abrir());
		registerOpenMenu(mainMenuFrame.getMnuTomaInventario(), (e) -> tomaInventarioPanel.abrir());
		registerOpenMenu(mainMenuFrame.getMnuPedidoCompra(), (e) -> {
			pedidoCompraPanel.clearForm();
			pedidoCompraPanel.newCompra();
			pedidoCompraPanel.setVisible(true);
		});
		registerOpenMenu(mainMenuFrame.getMnuInfCuentaARecibirVencimientoCliente(), (e) -> openVencimientoCuentaARecibir());
		registerOpenMenu(mainMenuFrame.getMnuInfCuentaAPagarVencimientoProveedor(), (e) -> openVencimientoCuentaAPagar());
		registerOpenMenu(mainMenuFrame.getMnuInfResumenUtilidadProducto(), (e) -> openUtilidadProducto());
		registerOpenMenu(mainMenuFrame.getMnuInfResumenCajas(), (e) -> openInformeResumenCaja());
		registerOpenMenu(mainMenuFrame.getMnuInfResumenAgrupadoCajas(), (e) -> openInformeAgrupadoIngresoEgresoCaja());
		registerOpenMenu(mainMenuFrame.getMnuMovCajaIngreso(), (e) -> openCajaMovimientoIngreso());
		registerOpenMenu(mainMenuFrame.getMnuMovCajaEgreso(), (e) -> openCajaMovimientoEgreso());
		registerOpenMenu(mainMenuFrame.getMnuMovCuentaARecibirCobroCliente(), (e) -> openCobroCliente());
		registerOpenMenu(mainMenuFrame.getMnuMovCuentaAPagarPagoProveedor(), (e) -> openPagarProveedor());
		registerOpenMenu(mainMenuFrame.getMnuComprasPorDeposito(), (e) -> openHistoricoCompras());
		registerOpenMenu(mainMenuFrame.getMnuVentasPorDeposito(), (e) -> openHistoricoVentas());
		registerOpenMenu(mainMenuFrame.getMnuAjusteEntrada(), (e) -> openAjusteEntrada());
		registerOpenMenu(mainMenuFrame.getMnuAjusteSalida(), (e) -> openAjusteSalida());
//		registerOpenMenu(mainMenuFrame.getMnuDevolucionVenta(), (e) -> openDevolucionVenta());
//		registerOpenMenu(mainMenuFrame.getMnuDevolucionCompra(), (e) -> openDevolucionCompra());

//		registerOpenMenu(mainMenuFrame.getMnuDebitoCliente(), (e) -> openCuentaDebitoCliente());
//		registerOpenMenu(mainMenuFrame.getMnuDebitoProveedor(), (e) -> openCuentaDebitoProveedor());
//		registerOpenMenu(mainMenuFrame.getMnuCreditoCliente(), (e) -> openCuentaCreditoCliente());
//		registerOpenMenu(mainMenuFrame.getMnuCreditoProveedor(), (e) -> openCuentaCreditoProveedor());

//		registerOpenMenu(mainMenuFrame.getMnuAnularBoleta(), (e) -> openAnulacionBoleta());
//		registerOpenMenu(mainMenuFrame.getMnuEmpaque(), (e) -> openEntregaBoletaPanel());

//		registerOpenMenu(mainMenuFrame.getMnuPDV(), (e) -> openPDV());
		registerOpenMenu(mainMenuFrame.getMnuConfig(), (e) -> openConfigPanel());
		registerOpenMenu(mainMenuFrame.getMnuPadronRuc(), (e) -> padronRucDialog.abrir());
//		registerOpenMenu(mainMenuFrame.getMnuEmpaque_2(), (e) -> openEmpaque());
		// SALIR es un JMenu en la barra: no dispara ActionListener, y el menu se queda con el mouseReleased.
		// Se usa mousePressed, se cierra el menu abierto y despues se valida.
		mainMenuFrame.getMntmSalir().addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mousePressed(java.awt.event.MouseEvent e) {
				if (javax.swing.SwingUtilities.isLeftMouseButton(e)) {
					javax.swing.SwingUtilities.invokeLater(() -> {
						javax.swing.MenuSelectionManager.defaultManager().clearSelectedPath();
						closeSystem();
					});
				}
			}
		});
		// Ctrl+X en la ventana principal: misma validacion de pendientes que el menu SALIR
		javax.swing.JRootPane raiz = mainMenuFrame.getRootPane();
		raiz.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).put(
				javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_X, java.awt.event.InputEvent.CTRL_DOWN_MASK), "salirSistema");
		raiz.getActionMap().put("salirSistema", new javax.swing.AbstractAction() {
			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				closeSystem();
			}
		});
//		registerOpenMenu(mainMenuFrame.getMnuCondicionDePago(), (e) -> openCondicionPago());

		openLoginForm();
	}

	private void openHistoricoCompras() {
		historicoCompraDialog.setVisible(true);
	}

	private void openHistoricoVentas() {
		historicoVentaDialog.setVisible(true);
	}
	
	private void openCondicionPago() {
		condicionPagoController.prepareAndOpenFrame();
	}

	private void openConfigPanel() {
		configPanel.loadInitial();
		configPanel.setVisible(true);
	}

	private void openPDV() {
		pdv.setVisible(true);
		pdv.getAperturaCaja();
	}

	public void openEntregaBoletaPanel() {
		entregaBoletaPanel.setVisible(true);
		entregaBoletaPanel.getNotasPagadas();
	}

	public void openAnulacionBoleta() {
		anulacionBoletaPanel.setVisible(true);
		anulacionBoletaPanel.getNotasPendientes();
	}

	public void openCuentaDebitoCliente() {
		ajusteCuentaDebitoPanel.setVisible(true);
		ajusteCuentaDebitoPanel.setTipoCuenta("CLIENTE");
		ajusteCuentaDebitoPanel.newAjusteCuenta();
	}

	public void openCuentaDebitoProveedor() {
		ajusteCuentaDebitoPanel.setVisible(true);
		ajusteCuentaDebitoPanel.setTipoCuenta("PROVEEDOR");
		ajusteCuentaDebitoPanel.newAjusteCuenta();
	}

	public void openCuentaCreditoCliente() {
		ajusteCuentaCreditoPanel.setVisible(true);
		ajusteCuentaCreditoPanel.setTipoCuenta("CLIENTE");
		ajusteCuentaCreditoPanel.newAjuste();
	}

	public void openCuentaCreditoProveedor() {
		ajusteCuentaCreditoPanel.setVisible(true);
		ajusteCuentaCreditoPanel.setTipoCuenta("PROVEEDOR");
		ajusteCuentaCreditoPanel.newAjuste();
	}

		public void openAjusteEntrada() {
		ajusteStockPanel.clearForm();
		ajusteStockPanel.setTipoAjuste("ENTRADA");
		ajusteStockPanel.validatePrecioCosto("ENTRADA");
		ajusteStockPanel.newAjuste();
		ajusteStockPanel.setVisible(true);
	}

		public void openAjusteSalida() {
		ajusteStockPanel.clearForm();
		ajusteStockPanel.setTipoAjuste("SALIDA");
		ajusteStockPanel.validatePrecioCosto("SALIDA");
		ajusteStockPanel.newAjuste();
		ajusteStockPanel.setVisible(true);
	}

	private void openConsultaCliente() {
		consultaCliente.getClientes("");
		consultaCliente.setVisible(true);
	}

	private void openConsultaProveedor() {
		consultaProveedor.setVisible(true);
	}

	private void openSaldoStock() {
		productoDialog.setVisible(true);
	}

	private void openLoginForm() {
		loginForm.setVisible(true);
	}

	private void openSaldoDeposito() {
		saldoDepositoPanel.setVisible(true);

	}
	
	private void openInformeStockDeposito() {
		informeStockDeposito.setVisible(true);
	}

	private void openInformeLotes() {
		informeLotesDialog.inicializar();
		informeLotesDialog.setVisible(true);
	}
	
	private void openVencimientoCuentaARecibir() {
		cuentaRecibirDialog.setVisible(true);
	}
	
	private void openVencimientoCuentaAPagar() {
		cuentaPagarDialog.setVisible(true);
	}

	private void openUtilidadProducto() {
		utilidadProductoDialog.setVisible(true);
	}
	
	private void openInformeResumenCaja() {
		informeResumenCajaDialog.setVisible(true);
	}
	
	private void openInformeAgrupadoIngresoEgresoCaja() {
		informeAgrupadoIngresoEgresoCajaDialog.setVisible(true);
	}
	
	private void openCajaMovimientoIngreso() {
		movimientoIngresoPanel.setVisible(true);
		movimientoIngresoPanel.newMov();
	}
	
	private void openCajaMovimientoEgreso() {
		movimientoEgresoPanel.setVisible(true);
		movimientoEgresoPanel.newMov();
	}
	
	private void openConsultaBoleta() {
		boletaPanel.getNotasPendientes();
		boletaPanel.setVisible(true);
	}

	private void openRol() {
		rolController.prepareAndOpenFrame();
	}

	private void openPlanCuenta() {
		planCuentaController.prepareAndOpenFrame();
	}

	private void openEmpaque() {
		empaqueController.prepareAndOpenFrame();
	}

	private void openSubgrupo() {
		subgrupoController.prepareAndOpenFrame();
	}

	private void openCotizacion() {
		cotizacionController.prepareAndOpenFrame();
	}

	private void openMoneda() {
		monedaController.prepareAndOpenFrame();
	}

	private void openCompra() {
		//panelCompra.setVisible(true);
	}

	private void openPresupuesto() {
		presupuestoPanel.setVisible(true);
		presupuestoPanel.getConfig();
		presupuestoPanel.newPresupuesto();
	}

	private void openTransferencia() {
		transferenciaPanel.setVisible(true);
		transferenciaPanel.newTransf();
	}
	
	private void openTransformacion() {
		transformacionPanel.setVisible(true);
		transformacionPanel.newTransf();
	}

	private void openFacturacion() {
		itemTableModelFacturacion= new VentaItemTemporalTableModel();
		consultaClienteTableModel = new ClienteConsultaTableModel();
		tableModelVentaTemporal = new VentaTemporalTableModel();
		clientDialog = new ConsultaCliente(clienteService, consultaClienteTableModel);
		consultaFacturacionDelDiaDialog = new ConsultaFacturacionDelDiaDialog(ventaTemporalService, tableModelVentaTemporal);
		facturaLegaPanel = new FacturaLegalPanel(itemTableModelFacturacion, clientDialog, depositoDialog,  productoDialog, ventaTemporalValidator, 
				ventaTemporalService, clienteService, clientePaisApiClient, productoService,   saldoDeposito,
				 consultaFacturacionDelDiaDialog, clienteAddPanel);
		facturaLegaPanel.setVisible(true);
		facturaLegaPanel.newVenta();
	}

	private void openDevolucionVenta() {
		devolucionPanel.setVisible(true);
		devolucionPanel.setTypeDevolucion("VENTA");
		devolucionPanel.updateView();
		devolucionPanel.newDevolucion();
	}

	private void openDevolucionCompra() {
		devolucionPanel.setVisible(true);
		devolucionPanel.setTypeDevolucion("COMPRA");
		devolucionPanel.updateView();
		devolucionPanel.newDevolucion();
	}

	private void openLanzamientoCaja() {
		lanzamientoCaja.clearForm();
		lanzamientoCaja.setVisible(true);
	}

	private void openDeposito() {
		depositoController.prepareAndOpenFrame();
	}

	private void openNcm() {
		ncmController.prepareAndOpenFrame();
	}

	private void openUsuario() {
		usuarioController.prepareAndOpenFrame();
	}

	private void openUsuarioRol() {
		usuarioRolController.prepareAndOpenFrame();
	}

	private void openCaja() {
		cajaController.prepareAndOpenFrame();
	}

	private void openMercaderia() {
		//productController.addNewProduct();
		productController.prepareAndOpenFrame();
		productController.setOrigen("MENU");
	}

	private void openCliente() {
		clientController.addNewCliente();
		clientController.prepareAndOpenFrame();
	}

	private void openCiudad() {
		ciudadController.prepareAndOpenFrame();
	}

	private void openDepartamento() {
		departamentoControler.prepareAndOpenFrame();
	}

	private void openPais() {
		paisController.prepareAndOpenFrame();
	}

	private void openListaPrecio() {
		listaPrecioController.prepareAndOpenFrame();
	}

	private void openCategoria() {
		categoriaController.prepareAndOpenFrame();
	}

	private void openGrupo() {
		grupoController.prepareAndOpenFrame();
	}

	private void openMarca() {
		marcaController.setOrigen("MENU");
		marcaController.prepareAndOpenFrame();
	}

	private void openUnidadMedida() {
		umedidaController.prepareAndOpenFrame();
	}

	private void openTamanho() {
		tamanhoController.prepareAndOpenFrame();
	}

	private void openImpuesto() {
		impuestoController.prepareAndOpenFrame();
	}

	private void openProveedor() {
		//proveedorController.addNewProveedor();
		proveedorController.prepareAndOpenFrame();
	}

	private void openColor() {
		colorController.prepareAndOpenFrame();
	}

	private void openEmpresa() {
		empresaController.prepareAndOpenFrame();
	}

	private void openVenta() {
		//inicializaVenta();
		itemTableModel= new VentaItemTableModel();
		ventaPanel = new VentaPanel(itemTableModel, clientDialog, vendedorDialog, depositoDialog, productoDialogV, ventaValidator, ventaService, clienteService, clientePaisApiClient, vendedorService, usuarioRolApiClient, depositoService, productoService, condicionDialog, saldoDeposito, condicionPagoService, configService, movCajaApiClient, cajaService, pagoService, consultaVentasDelDiaDialog, movimientoIngresoApiClient, movimientoEgresoApiClient, movimientoItemIngresoApiClient, movimientoItemEgresoApiClient, procesoCobroVentasService, cuentaARecibirService, itemCuentaARecibirApiClient, clienteAddPanel, productoController, loteApiClient);
		ventaPanel.clearForm();
		ventaPanel.getConfig();
		ventaPanel.setVisible(true);
		ventaPanel.vistaPrecioCompra();
		//ventaPanel.vistaDescuentoItem();
		
		ventaPanel.getTfClienteID().requestFocus();
	}
	
	private void closeSystem() {
		// ventaPanel es null si todavia no se abrio la pantalla de ventas
		if (ventaPanel == null || !ventaPanel.isVisible())
			System.exit(0);
		else
			Notifications.showAlert("Existen ventas pendientes!");
	}
	

	private void openCompraLocal() {
		compraItemTableModel= new CompraItemTableModel();
		compraDialog = new CompraDialog(compraService, compraTableModel);
		compraLocalPanel = new CompraLocalPanel(compraItemTableModel, proveedorDialog, proveedorAddPanel, compraDialog, productoDialog, 
				compraService, proveedorService, compraValidator, productoService, 
				 condicionPagoDialog, condicionPagoService, configService, movCajaApiClient, cajaService, pagoService, 
				 	movimientoIngresoApiClient,	movimientoItemIngresoApiClient, movimientoEgresoApiClient, movimientoItemEgresoApiClient, procesoPagoComprasService,
					procesoPagoProveedoresService, cuentaAPagarService, itemCuentaAPagarApiClient, productoController, loteApiClient);
		compraLocalPanel.getConfig();
		compraLocalPanel.clearForm();
		compraLocalPanel.newCompra();
		compraLocalPanel.setVisible(true);
		compraLocalPanel.getTfProveedorID().requestFocus();
	}

	private void openAperturaCierreCaja(int tipo) {
		movCaja.setTipoMov(tipo);
		movCaja.setVisible(true);
	}

	private void openCobroCliente() {
		cobroClientePanel.setVisible(true);
		cobroClientePanel.newMov();
	}
	
	private void openPagarProveedor() {
		pagarProveedorPanel.setVisible(true);
		pagarProveedorPanel.newMov();
	}
	
	
}