package com.tamzuri.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Lo que ve el contacto en el navegador. No incluye email, teléfono
 * ni ningún dato personal salvo el nombre de la usuaria.
 */
public record SeguimientoResponse(
        String nombreUsuaria,
        String contactoNombre,
        String estado,
        String destinoNombre,
        double origenLat,
        double origenLng,
        double destinoLat,
        double destinoLng,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        LocalDateTime ultimaActualizacion,
        PuntoDto ultimaUbicacion,
        List<PuntoDto> recorrido,
        List<IncidenciaDto> incidencias,
        Double distanciaDestino
) {}
