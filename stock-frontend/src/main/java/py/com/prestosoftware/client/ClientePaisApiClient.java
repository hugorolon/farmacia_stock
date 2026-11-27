package py.com.prestosoftware.client;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import py.com.prestosoftware.data.dtos.ClientePaisDTO;

@Component
public class ClientePaisApiClient {

    private final RestTemplate restTemplate;
    private final String apiUrl;
    private final String padronUrl;

    public ClientePaisApiClient(RestTemplate restTemplate,
            @Value("${app.backend.url:http://localhost:8081}") String backendUrl) {
        this.restTemplate = restTemplate;
        this.apiUrl = backendUrl + "/api/cliente-pais";
        this.padronUrl = backendUrl + "/api/padron-ruc";
    }

    public List<ClientePaisDTO> findAll() {
        ClientePaisDTO[] entities = restTemplate.getForObject(apiUrl, ClientePaisDTO[].class);
        return entities == null ? Collections.emptyList() : Arrays.asList(entities);
    }

    public java.util.Optional<ClientePaisDTO> findById(Long id) {
        try {
            return java.util.Optional.ofNullable(restTemplate.getForObject(apiUrl + "/" + id, ClientePaisDTO.class));
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            return java.util.Optional.empty(); // no existe el registro
        }
    }

    public long count() {
        Long count = restTemplate.getForObject(apiUrl + "/count", Long.class);
        return count == null ? 0 : count;
    }

    public ClientePaisDTO save(ClientePaisDTO entity) {
        return restTemplate.postForObject(apiUrl, entity, ClientePaisDTO.class);
    }

    public ClientePaisDTO update(Long id, ClientePaisDTO entity) {
        entity.setId(id);
        return restTemplate.exchange(apiUrl + "/" + id,
                org.springframework.http.HttpMethod.PUT, new org.springframework.http.HttpEntity<>(entity), ClientePaisDTO.class).getBody();
    }

    public void remove(Long id) {
        restTemplate.delete(apiUrl + "/" + id);
    }

    /**
     * Busca el RUC/CI en el padron de la DNIT (backend /api/padron-ruc); null si no esta.
     * Antes descargaba toda la tabla clientes_pais (mas de un millon de filas) y filtraba aca.
     */
    @SuppressWarnings("unchecked")
    public ClientePaisDTO findByRuc(String ruc) {
        if (ruc == null || ruc.isBlank()) {
            return null;
        }
        java.util.Map<String, Object> c;
        try {
            c = restTemplate.getForObject(padronUrl + "/{ruc}", java.util.Map.class, ruc.trim());
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            return null;
        }
        if (c == null) {
            return null;
        }
        ClientePaisDTO dto = new ClientePaisDTO();
        dto.setCiruc((String) c.get("ruc"));
        dto.setDvruc((String) c.get("dv"));
        // "NOMBRE APELLIDO" para personas; la razon social tal cual para empresas
        dto.setRazonSocial((String) c.get("nombre"));
        dto.setNombre((String) c.get("nombre"));
        dto.setEstado((String) c.get("estado"));
        return dto;
    }

    /** Aviso si el RUC no esta ACTIVO en la DNIT (null si esta activo o no se sabe). */
    public static String avisoEstado(ClientePaisDTO c) {
        if (c == null || c.getEstado() == null || c.getEstado().equalsIgnoreCase("ACTIVO")) {
            return null;
        }
        return "Atencion: el RUC " + c.getCiruc() + "-" + c.getDvruc() + " figura como " + c.getEstado()
                + " en la DNIT.";
    }
}
