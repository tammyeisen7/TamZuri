package com.tamzuri.backend.dto;

import java.time.LocalDateTime;

public record PuntoDto(double lat, double lng, LocalDateTime timestamp) {}
