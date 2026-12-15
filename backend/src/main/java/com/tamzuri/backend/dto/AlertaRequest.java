package com.tamzuri.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** La app envía una alerta: SIN_RESPUESTA (cuenta atrás agotada) o SOS (botón de emergencia). */
public record AlertaRequest(
        @NotBlank(message = "Indica el tipo de alerta")
        @Pattern(regexp = "SIN_RESPUESTA|SOS", message = "Tipo de alerta no válido (SIN_RESPUESTA o SOS)")
        String tipo,
        Double latitud,
        Double longitud
) {}
