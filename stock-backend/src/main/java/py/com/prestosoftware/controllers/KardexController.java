package py.com.prestosoftware.controllers;

import java.util.Date;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import py.com.prestosoftware.domain.services.KardexService;

@RestController
@RequestMapping("/api/productos")
public class KardexController {

	private final KardexService service;

	public KardexController(KardexService service) {
		this.service = service;
	}

	/** Kardex del producto. desde/hasta opcionales (yyyy-MM-dd); deposito 0 = todos. */
	@GetMapping("/{id}/kardex")
	public Map<String, Object> getKardex(@PathVariable Long id,
			@RequestParam(value = "desde", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date desde,
			@RequestParam(value = "hasta", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date hasta,
			@RequestParam(value = "deposito", defaultValue = "0") long deposito) {
		Map<String, Object> kardex = service.getKardex(id, desde, hasta, deposito);
		if (kardex == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado: " + id);
		}
		return kardex;
	}
}
