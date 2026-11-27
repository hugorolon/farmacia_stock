package py.com.prestosoftware.controllers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import py.com.prestosoftware.domain.services.TomaInventarioService;

@RestController
@RequestMapping("/api/tomas-inventario")
public class TomaInventarioController {

	private final TomaInventarioService service;

	public TomaInventarioController(TomaInventarioService service) {
		this.service = service;
	}

	/** Ultimas 200 tomas (cabecera + cantidad de productos y contados). */
	@GetMapping
	public List<Map<String, Object>> listar() {
		return service.listar();
	}

	/** Toma con su detalle. */
	@GetMapping("/{id}")
	public Map<String, Object> obtener(@PathVariable long id) {
		return service.obtener(id);
	}

	/** Crea una toma: {depositoId, usuarioId, obs, filtro, soloConStock}. Devuelve la toma creada. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Map<String, Object> crear(@RequestBody Map<String, Object> body) {
		if (body.get("depositoId") == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "depositoId es obligatorio");
		}
		long id = service.crear(((Number) body.get("depositoId")).longValue(), toLong(body.get("usuarioId")),
				(String) body.get("obs"), (String) body.get("filtro"), Boolean.TRUE.equals(body.get("soloConStock")));
		return service.obtener(id);
	}

	/** Guarda conteos: [{productoId, cantidad}] (cantidad null borra el conteo). */
	@PutMapping("/{id}/conteos")
	public Map<String, Object> guardarConteos(@PathVariable long id, @RequestBody List<Map<String, Object>> conteos) {
		int agregados = service.guardarConteos(id, conteos);
		Map<String, Object> r = new LinkedHashMap<>();
		r.put("guardados", conteos.size());
		r.put("agregados", agregados);
		return r;
	}

	/** Cierra la toma y genera los ajustes de stock por las diferencias. */
	@PostMapping("/{id}/cerrar")
	public Map<String, Object> cerrar(@PathVariable long id,
			@RequestParam(value = "usuarioId", required = false) Long usuarioId) {
		return service.cerrar(id, usuarioId);
	}

	@PostMapping("/{id}/anular")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void anular(@PathVariable long id) {
		service.anular(id);
	}

	private static Long toLong(Object o) {
		return o == null ? null : ((Number) o).longValue();
	}
}
