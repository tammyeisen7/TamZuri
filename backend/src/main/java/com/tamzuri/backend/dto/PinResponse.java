package com.tamzuri.backend.dto;

/** correcto = PIN válido. alertaEnviada = se ha avisado al contacto. intentosRestantes = antes de avisar. */
public record PinResponse(boolean correcto, boolean alertaEnviada, int intentosRestantes, String estadoRuta) {}
