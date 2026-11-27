package py.com.prestosoftware.controllers;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import py.com.prestosoftware.domain.services.FlujoCajaService;

@RestController
@RequestMapping("/api/flujo-caja")
public class FlujoCajaController {

	private final FlujoCajaService service;

	public FlujoCajaController(FlujoCajaService service) {
		this.service = service;
	}

	/** Flujo de caja proyectado. periodo = SEMANA o MES; cantidad = periodos a proyectar desde hoy. */
	@GetMapping
	public Map<String, Object> getFlujo(@RequestParam(value = "periodo", defaultValue = "SEMANA") String periodo,
			@RequestParam(value = "cantidad", defaultValue = "12") int cantidad) {
		return service.getFlujo("MES".equalsIgnoreCase(periodo), Math.max(1, Math.min(cantidad, 104)));
	}
}
