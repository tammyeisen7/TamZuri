package com.tamzuri.backend.dto;

import jakarta.validation.constraints.*;

public record IniciarRutaRequest(
        @NotNull(message = "Elige un contacto de confianza")
        Long contactoId,

        @NotNull(message = "Falta la latitud de origen")
        @DecimalMin(value = "-90", message = "Latitud de origen no válida")
        @DecimalMax(value = "90", message = "Latitud de origen no válida")
        Double origenLat,

        @NotNull(message = "Falta la longitud de origen")
        @DecimalMin(value = "-180", message = "Longitud de origen no válida")
        @DecimalMax(value = "180", message = "Longitud de origen no válida")
        Double origenLng,

        @NotNull(message = "Elige un destino")
        @DecimalMin(value = "-90", message = "Latitud de destino no válida")
        @DecimalMax(value = "90", message = "Latitud de destino no válida")
        Double destinoLat,

        @NotNull(message = "Elige un destino")
        @DecimalMin(value = "-180", message = "Longitud de destino no válida")
        @DecimalMax(value = "180", message = "Longitud de destino no válida")
        Double destinoLng,

        @Size(max = 255, message = "El nombre del destino es demasiado largo")
        String destinoNombre
) {}
