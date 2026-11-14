package com.tamzuri.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Introduce tu correo electrónico")
        @Email(message = "El correo electrónico no es válido")
        String email,

        @NotBlank(message = "Introduce tu contraseña")
        String password
) {}
