package com.tamzuri.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PinRequest(
        @NotBlank(message = "Introduce el PIN")
        @Pattern(regexp = "\\d{4}", message = "El PIN debe tener 4 dígitos")
        String pin
) {}
