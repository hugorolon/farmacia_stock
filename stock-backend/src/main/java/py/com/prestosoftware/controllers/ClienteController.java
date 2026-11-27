package py.com.prestosoftware.controllers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import jakarta.persistence.EntityManager;
import org.springframework.beans.BeanUtils;
import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import py.com.prestosoftware.data.models.Ciudad;
import py.com.prestosoftware.data.models.Cliente;
import py.com.prestosoftware.data.models.Departamento;
import py.com.prestosoftware.data.models.Empresa;
import py.com.prestosoftware.data.models.Pais;
import py.com.prestosoftware.data.repository.ClienteRepository;
import py.com.prestosoftware.data.repository.CuentaARecibirRepository;
import py.com.prestosoftware.domain.services.ClienteService;

@RestController
@RequestMapping("/api/clientes")
public class ClienteController {

    private final ClienteService service;
    private final ClienteRepository repository;
    private final EntityManager entityManager;
    private final CuentaARecibirRepository cuentaARecibirRepository;

    public ClienteController(ClienteService service, ClienteRepository repository, EntityManager entityManager,
            CuentaARecibirRepository cuentaARecibirRepository) {
        this.service = service;
        this.repository = repository;
        this.entityManager = entityManager;
        this.cuentaARecibirRepository = cuentaARecibirRepository;
    }

    /**
     * Situacion de credito del cliente, calculada de las cuotas pendientes (cuentas a recibir menos cobros).
     * limiteCredito null o 0 significa sin limite.
     */
    @GetMapping("/{id}/credito")
    public Map<String, Object> getCredito(@PathVariable Long id) {
        Cliente cliente = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado: " + id));
        List<Object[]> rows = cuentaARecibirRepository.getResumenCreditoCliente(id);
        Object[] r = rows.isEmpty() ? new Object[] { 0, 0, 0, null } : rows.get(0);
        double saldo = toDouble(r[0]);
        Double limite = cliente.getLimiteCredito();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("clienteId", id);
        result.put("limiteCredito", limite);
        result.put("saldoPendiente", saldo);
        result.put("saldoVencido", toDouble(r[1]));
        result.put("cuotasVencidas", (int) toDouble(r[2]));
        result.put("vencimientoMasAntiguo", r[3]);
        result.put("disponible", limite == null || limite <= 0 ? null : limite - saldo);
        return result;
    }

    private static double toDouble(Object o) {
        return o == null ? 0d : ((Number) o).doubleValue();
    }

    @GetMapping
    public List<Cliente> findAll() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Cliente findById(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado: " + id));
    }

    /** Próximo id sugerido (máximo + 1), solo para mostrar en el formulario. */
    @GetMapping("/next-id")
    public long nextId() {
        Long max = repository.getMaxId();
        return (max == null ? 0 : max) + 1;
    }

    @GetMapping("/count")
    public long count() {
        return repository.count();
    }

    @PostMapping
    @Transactional 
    public ResponseEntity<Cliente> save(@RequestBody Cliente entity) throws Exception {
        //return ResponseEntity.status(HttpStatus.CREATED).body(service.save(entity));
         resolveAssociations(entity);
        if (entity.getId() != null) {
            Cliente existing = repository.findById(entity.getId()).orElse(null);
            if (existing != null) {
                BeanUtils.copyProperties(entity, existing, "id");
                service.save(existing);
                return ResponseEntity.ok(existing);
            }
        }

        entity.setId(null);
        service.save(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(entity);
    }

    @PutMapping("/{id}")
    public Cliente update(@PathVariable Long id, @RequestBody Cliente entity) {
        repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado: " + id));
        entity.setId(id);
        return repository.save(entity);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id) {
        Cliente entity = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado: " + id));
        repository.delete(entity);
    }

    private void resolveAssociations(Cliente cliente) {
        cliente.setCiudad(resolveReference(
                cliente.getCiudad(), Ciudad::getId, Ciudad::getNombre, Ciudad.class, "ciudad"));
        cliente.setDepartamento(resolveReference(
                cliente.getDepartamento(), Departamento::getId, Departamento::getNombre,
                Departamento.class, "departamento"));
        cliente.setPais(resolveReference(
                cliente.getPais(), Pais::getId, Pais::getNombre, Pais.class, "país"));
        cliente.setEmpresa(resolveReference(
                cliente.getEmpresa(), Empresa::getId, Empresa::getNombre, Empresa.class, "empresa"));
    }

    private <T> T resolveReference(T reference, Function<T, Long> idGetter,
            Function<T, String> nameGetter, Class<T> type, String relationship) {
        if (reference == null) {
            return null;
        }

        Long id = idGetter.apply(reference);
        if (id == null) {
            if (nameGetter.apply(reference) == null || nameGetter.apply(reference).isBlank()) {
                return null;
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La relación " + relationship + " debe incluir un ID existente");
        }

        T persistedReference = entityManager.find(type, id);
        if (persistedReference == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    relationship + " no encontrado: " + id);
        }
        return persistedReference;
    }
}