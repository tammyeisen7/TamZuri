package com.tamzuri.backend.dto;

public record AdminUsuarioResponse(Long id, String nombre, String email, String telefono, String rol,
                                   boolean activo, long numRutas) {}
