package py.com.prestosoftware.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import py.com.prestosoftware.domain.services.PadronRucService;
import py.com.prestosoftware.domain.services.PadronRucService.Contribuyente;
import py.com.prestosoftware.domain.services.PadronRucService.Estado;

/** Padron de RUC de la DNIT: consulta por RUC y actualizacion desde la pagina de la DNIT. */
@RestController
@RequestMapping("/api/padron-ruc")
public class PadronRucController {

	private final PadronRucService service;

	public PadronRucController(PadronRucService service) {
		this.service = service;
	}

	/** Estado de la ultima actualizacion y de la que esta en curso. */
	@GetMapping("/estado")
	public Estado estado() {
		return service.estado();
	}

	/** Inicia la descarga y carga del padron en segundo plano (409 si ya hay una en curso). */
	@PostMapping("/actualizar")
	public Estado actualizar(@RequestParam(required = false) String usuario) {
		if (!service.iniciar(usuario)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay una actualizacion del padron en curso");
		}
		return service.estado();
	}

	/** Contribuyente por RUC o cedula (acepta con guion y digito verificador). 404 si no esta en el padron. */
	@GetMapping("/{ruc}")
	public Contribuyente buscar(@PathVariable String ruc) {
		Contribuyente c = service.buscar(ruc);
		if (c == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "RUC no encontrado en el padron de la DNIT: " + ruc);
		}
		return c;
	}
}
