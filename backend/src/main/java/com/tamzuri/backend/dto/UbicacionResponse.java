package com.tamzuri.backend.dto;

/**
 * Respuesta al enviar una ubicación. Si el servidor detecta algo raro,
 * "incidencia" trae el tipo (PARADA / DESVIO) y la app debe pedir el PIN.
 */
public record UbicacionResponse(
        String estadoRuta,
        String incidencia,
        int segundosCuentaAtras,
        double distanciaDestino,
        boolean llegada
) {}
