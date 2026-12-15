package com.tamzuri.backend.dto;

import jakarta.validation.constraints.NotNull;

public record ActivoRequest(@NotNull(message = "Indica si la cuenta queda activa") Boolean activo) {}
