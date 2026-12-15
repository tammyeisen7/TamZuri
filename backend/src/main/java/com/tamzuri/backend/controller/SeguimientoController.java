package com.tamzuri.backend.controller;

import com.tamzuri.backend.dto.SeguimientoResponse;
import com.tamzuri.backend.service.RutaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * API pública para el visor web del contacto (RF-04). No necesita login:
 * el token aleatorio del enlace es la "llave" para ver esa ruta y solo esa.
 */
@RestController
@RequestMapping("/api/seguimiento")
@RequiredArgsConstructor
public class SeguimientoController {

    private final RutaService rutaService;

    @GetMapping("/{token}")
    public SeguimientoResponse ver(@PathVariable String token) {
        return rutaService.seguimiento(token);
    }
}
