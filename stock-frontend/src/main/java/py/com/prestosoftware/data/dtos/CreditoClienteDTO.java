package py.com.prestosoftware.data.dtos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Situacion de credito de un cliente (GET /api/clientes/{id}/credito). */
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreditoClienteDTO {

	private Long clienteId;
	/** null o 0 = sin limite. */
	private Double limiteCredito;
	private Double saldoPendiente;
	private Double saldoVencido;
	private int cuotasVencidas;
	private String vencimientoMasAntiguo;
	/** null cuando no hay limite. */
	private Double disponible;

	public boolean tieneLimite() {
		return limiteCredito != null && limiteCredito > 0;
	}

	public double saldo() {
		return saldoPendiente == null ? 0d : saldoPendiente;
	}

	public Long getClienteId() {
		return clienteId;
	}

	public void setClienteId(Long clienteId) {
		this.clienteId = clienteId;
	}

	public Double getLimiteCredito() {
		return limiteCredito;
	}

	public void setLimiteCredito(Double limiteCredito) {
		this.limiteCredito = limiteCredito;
	}

	public Double getSaldoPendiente() {
		return saldoPendiente;
	}

	public void setSaldoPendiente(Double saldoPendiente) {
		this.saldoPendiente = saldoPendiente;
	}

	public Double getSaldoVencido() {
		return saldoVencido;
	}

	public void setSaldoVencido(Double saldoVencido) {
		this.saldoVencido = saldoVencido;
	}

	public int getCuotasVencidas() {
		return cuotasVencidas;
	}

	public void setCuotasVencidas(int cuotasVencidas) {
		this.cuotasVencidas = cuotasVencidas;
	}

	public String getVencimientoMasAntiguo() {
		return vencimientoMasAntiguo;
	}

	public void setVencimientoMasAntiguo(String vencimientoMasAntiguo) {
		this.vencimientoMasAntiguo = vencimientoMasAntiguo;
	}

	public Double getDisponible() {
		return disponible;
	}

	public void setDisponible(Double disponible) {
		this.disponible = disponible;
	}
}
