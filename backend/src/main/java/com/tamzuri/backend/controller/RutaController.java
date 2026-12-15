package com.tamzuri.backend.controller;

import com.tamzuri.backend.dto.*;
import com.tamzuri.backend.model.Usuario;
import com.tamzuri.backend.service.RutaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Endpoints de la app Android para gestionar el trayecto. Todos requieren JWT. */
@RestController
@RequestMapping("/api/rutas")
@RequiredArgsConstructor
public class RutaController {

    private final RutaService rutaService;

    /** RF-01 / RF-02: inicia la ruta y devuelve el enlace para compartir. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RutaResponse iniciar(@Valid @RequestBody IniciarRutaRequest req, @AuthenticationPrincipal Usuario u) {
        return rutaService.iniciar(req, u.getId());
    }

    /** Ruta en curso (si la app se cierra y se vuelve a abrir). 404 si no hay ninguna. */
    @GetMapping("/activa")
    public RutaResponse activa(@AuthenticationPrincipal Usuario u) {
        return rutaService.activa(u.getId());
    }

    /** Historial paginado de trayectos: /api/rutas?pagina=0&tamano=10 */
    @GetMapping
    public PaginaResponse<RutaResponse> historial(@RequestParam(defaultValue = "0") int pagina,
                                                  @RequestParam(defaultValue = "10") int tamano,
                                                  @AuthenticationPrincipal Usuario u) {
        return rutaService.historial(u.getId(), pagina, tamano);
    }

    @GetMapping("/{id}")
    public RutaResponse obtener(@PathVariable Long id, @AuthenticationPrincipal Usuario u) {
        return rutaService.obtener(id, u.getId());
    }

    /** RF-03 / RF-05: recibe una posición GPS y devuelve si hay que pedir el PIN. */
    @PostMapping("/{id}/ubicaciones")
    public UbicacionResponse ubicacion(@PathVariable Long id, @Valid @RequestBody UbicacionRequest req,
                                       @AuthenticationPrincipal Usuario u) {
        return rutaService.registrarUbicacion(id, req, u.getId());
    }

    /** RF-06: verificación del PIN ante una incidencia. */
    @PostMapping("/{id}/verificar-pin")
    public PinResponse verificarPin(@PathVariable Long id, @Valid @RequestBody PinRequest req,
                                    @AuthenticationPrincipal Usuario u) {
        return rutaService.verificarPin(id, req, u.getId());
    }

    /** RF-07: alerta por cuenta atrás agotada o botón SOS. */
    @PostMapping("/{id}/alerta")
    public RutaResponse alerta(@PathVariable Long id, @Valid @RequestBody AlertaRequest req,
                               @AuthenticationPrincipal Usuario u) {
        return rutaService.alerta(id, req, u.getId());
    }

    /** RF-08: fin del trayecto. */
    @PostMapping("/{id}/finalizar")
    public RutaResponse finalizar(@PathVariable Long id, @AuthenticationPrincipal Usuario u) {
        return rutaService.finalizar(id, u.getId());
    }
}
