package py.com.prestosoftware.licencia;

import java.time.LocalDate;

/**
 * Estado de la licencia que se expone en GET /api/licencia/estado.
 */
public record EstadoLicencia(
		Tipo estado,
		String mensaje,
		String cliente,
		LocalDate vence,
		Long diasRestantes,
		boolean permiteEscritura,
		String maquinaId) {

	public enum Tipo {
		/** Licencia vigente. */
		VALIDA(true),
		/** Vigente, pero dentro del período de aviso. */
		POR_VENCER(true),
		/** Pasó la fecha de vencimiento: solo lectura. */
		VENCIDA(false),
		/** La fecha del sistema es anterior a la última fecha registrada. */
		RELOJ_ATRASADO(false),
		/** No existe el archivo de licencia. */
		NO_ENCONTRADA(false),
		/** El archivo existe pero la firma no es válida o está dañado. */
		INVALIDA(false),
		/** La licencia está atada a otra máquina. */
		OTRA_MAQUINA(false);

		private final boolean permiteEscritura;

		Tipo(boolean permiteEscritura) {
			this.permiteEscritura = permiteEscritura;
		}

		public boolean permiteEscritura() {
			return permiteEscritura;
		}
	}
}
