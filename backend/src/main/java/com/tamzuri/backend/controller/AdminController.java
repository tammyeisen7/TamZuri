package com.tamzuri.backend.controller;

import com.tamzuri.backend.dto.*;
import com.tamzuri.backend.model.Usuario;
import com.tamzuri.backend.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Solo accesible con rol ADMIN (ver SecurityConfig). Un USER recibe 403. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    /** /api/admin/usuarios?buscar=ana&pagina=0&tamano=10 */
    @GetMapping("/usuarios")
    public PaginaResponse<AdminUsuarioResponse> usuarios(@RequestParam(required = false) String buscar,
                                                         @RequestParam(defaultValue = "0") int pagina,
                                                         @RequestParam(defaultValue = "10") int tamano) {
        return adminService.usuarios(buscar, pagina, tamano);
    }

    /** Activar / desactivar una cuenta. Al desactivarla, sus tokens dejan de valer al momento. */
    @PatchMapping("/usuarios/{id}/activo")
    public AdminUsuarioResponse activo(@PathVariable Long id, @Valid @RequestBody ActivoRequest req,
                                       @AuthenticationPrincipal Usuario admin) {
        return adminService.cambiarActivo(id, req.activo(), admin);
    }

    @GetMapping("/estadisticas")
    public EstadisticasResponse estadisticas() {
        return adminService.estadisticas();
    }
}
