package com.tamzuri.backend.dto;

/** Resultado de buscar una dirección (geocodificación con OpenStreetMap). */
public record LugarDto(String nombre, double lat, double lng) {}
