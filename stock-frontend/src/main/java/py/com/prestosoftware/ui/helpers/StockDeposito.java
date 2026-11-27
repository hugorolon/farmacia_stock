package py.com.prestosoftware.ui.helpers;

import py.com.prestosoftware.data.dtos.ProductoDTO;

/**
 * Stock de un producto por deposito. El stock real vive en las columnas dep_01..dep_05
 * (depO1..depO5), que son las que mueven ventas y compras y las que usa el kardex.
 */
public final class StockDeposito {

	private StockDeposito() {
	}

	/** Stock del producto en el deposito (1 a 5); 0 si el deposito no es valido o no tiene stock. */
	public static double get(ProductoDTO p, long depositoId) {
		Double v;
		switch ((int) depositoId) {
		case 1: v = p.getDepO1(); break;
		case 2: v = p.getDepO2(); break;
		case 3: v = p.getDepO3(); break;
		case 4: v = p.getDepO4(); break;
		case 5: v = p.getDepO5(); break;
		default: v = null;
		}
		return v == null ? 0d : v;
	}

	/** Suma (o resta, si cantidad es negativa) al stock del deposito. */
	public static void sumar(ProductoDTO p, long depositoId, double cantidad) {
		double nuevo = get(p, depositoId) + cantidad;
		switch ((int) depositoId) {
		case 1: p.setDepO1(nuevo); break;
		case 2: p.setDepO2(nuevo); break;
		case 3: p.setDepO3(nuevo); break;
		case 4: p.setDepO4(nuevo); break;
		case 5: p.setDepO5(nuevo); break;
		default: throw new IllegalArgumentException("Deposito no valido para stock: " + depositoId);
		}
	}

	/** Id de deposito desde un campo de texto; 0 si esta vacio o no es numerico. */
	public static long id(String texto) {
		try {
			return texto == null || texto.trim().isEmpty() ? 0L : Long.parseLong(texto.trim());
		} catch (NumberFormatException e) {
			return 0L;
		}
	}
}
