package com.tamzuri.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record UbicacionRequest(
        @NotNull(message = "Falta la latitud")
        @DecimalMin(value = "-90", message = "Latitud no válida")
        @DecimalMax(value = "90", message = "Latitud no válida")
        Double latitud,

        @NotNull(message = "Falta la longitud")
        @DecimalMin(value = "-180", message = "Longitud no válida")
        @DecimalMax(value = "180", message = "Longitud no válida")
        Double longitud,

        Double precision
) {}
