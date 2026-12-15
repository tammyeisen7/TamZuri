package com.tamzuri.backend.dto;

import java.time.LocalDateTime;

/** Datos de una ruta para la app de la usuaria. */
public record RutaResponse(
        Long id,
        String tokenSeguimiento,
        String enlace,
        String estado,
        Long contactoId,
        String contactoNombre,
        String contactoTelefono,
        double origenLat,
        double origenLng,
        double destinoLat,
        double destinoLng,
        String destinoNombre,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        Double distanciaRecorrida,
        String incidenciaPendiente,
        int segundosCuentaAtras
) {}
