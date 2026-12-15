package com.tamzuri.backend.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Sirve las páginas web estáticas (carpeta resources/static). */
@Controller
public class WebController {

    /** Enlace que recibe el contacto: /seguimiento/{token} -> página del mapa. */
    @GetMapping("/seguimiento/{token}")
    public String seguimiento(@PathVariable String token) {
        return "forward:/seguimiento.html";
    }

    @GetMapping("/admin")
    public String admin() {
        return "forward:/admin.html";
    }
}
