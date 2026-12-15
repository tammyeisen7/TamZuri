package com.tamzuri.backend.service;

import com.tamzuri.backend.dto.LugarDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Convierte un texto ("Calle Mayor 3, Alcázar") en coordenadas usando Nominatim,
 * el buscador gratuito de OpenStreetMap (misma fuente que los mapas de Leaflet).
 * Se hace desde el servidor para poder enviar el User-Agent que exige su política de uso
 * y para no depender de Google Play Services en el móvil.
 */
@Service
public class GeocodingService {

    private final RestClient client = RestClient.builder()
            .baseUrl("https://nominatim.openstreetmap.org")
            .defaultHeader("User-Agent", "TamZuri/1.0 (proyecto DAM IES Juan Bosco)")
            .defaultHeader("Accept-Language", "es")
            .build();

    @SuppressWarnings("unchecked")
    public List<LugarDto> buscar(String texto) {
        if (texto == null || texto.trim().length() < 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe al menos 3 letras para buscar");
        }
        try {
            List<Map<String, Object>> res = client.get()
                    .uri(u -> u.path("/search")
                            .queryParam("q", texto.trim())
                            .queryParam("format", "json")
                            .queryParam("limit", 5)
                            .queryParam("countrycodes", "es")
                            .build())
                    .retrieve()
                    .body(List.class);
            if (res == null) return List.of();
            return res.stream()
                    .map(m -> new LugarDto((String) m.get("display_name"),
                            Double.parseDouble(m.get("lat").toString()),
                            Double.parseDouble(m.get("lon").toString())))
                    .toList();
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se ha podido buscar la dirección. Comprueba la conexión o introduce las coordenadas");
        }
    }
}
