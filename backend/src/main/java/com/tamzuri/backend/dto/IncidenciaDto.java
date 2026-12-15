package com.tamzuri.backend.dto;

import java.time.LocalDateTime;

public record IncidenciaDto(Long id, String tipo, String estado, Double lat, Double lng,
                            LocalDateTime fechaCreacion, LocalDateTime fechaResolucion) {}
