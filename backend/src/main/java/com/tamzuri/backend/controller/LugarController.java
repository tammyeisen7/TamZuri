package com.tamzuri.backend.controller;

import com.tamzuri.backend.dto.LugarDto;
import com.tamzuri.backend.service.GeocodingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Buscador de direcciones para elegir el destino en la app. */
@RestController
@RequestMapping("/api/lugares")
@RequiredArgsConstructor
public class LugarController {

    private final GeocodingService geocodingService;

    @GetMapping
    public List<LugarDto> buscar(@RequestParam("q") String q) {
        return geocodingService.buscar(q);
    }
}
