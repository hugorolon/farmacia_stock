package py.com.prestosoftware.licencia;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/licencia")
public class LicenciaController {

	private final LicenciaService licenciaService;

	public LicenciaController(LicenciaService licenciaService) {
		this.licenciaService = licenciaService;
	}

	@GetMapping("/estado")
	public EstadoLicencia estado() {
		return licenciaService.estado();
	}
}
