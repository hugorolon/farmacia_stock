package py.com.prestosoftware.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import py.com.prestosoftware.domain.services.ReposicionService;

@RestController
@RequestMapping("/api/productos/reposicion")
public class ReposicionController {

	private final ReposicionService service;

	public ReposicionController(ReposicionService service) {
		this.service = service;
	}

	/** Productos a reponer con la cantidad sugerida. deposito 0 = todos. */
	@GetMapping
	public List<Map<String, Object>> getSugerencias(
			@RequestParam(value = "deposito", defaultValue = "0") long deposito,
			@RequestParam(value = "dias", defaultValue = "90") int dias,
			@RequestParam(value = "cobertura", defaultValue = "30") int cobertura,
			@RequestParam(value = "soloBajoMinimo", defaultValue = "false") boolean soloBajoMinimo) {
		return service.getSugerencias(deposito, Math.max(1, Math.min(dias, 730)),
				Math.max(1, Math.min(cobertura, 365)), soloBajoMinimo);
	}
}
