package com.tamzuri.backend.service;

import com.tamzuri.backend.dto.*;
import com.tamzuri.backend.model.EstadoRuta;
import com.tamzuri.backend.model.Usuario;
import com.tamzuri.backend.repository.RutaRepository;
import com.tamzuri.backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;

/** Funciones del panel de administración (solo rol ADMIN). */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UsuarioRepository usuarioRepository;
    private final RutaRepository rutaRepository;

    @Transactional(readOnly = true)
    public PaginaResponse<AdminUsuarioResponse> usuarios(String buscar, int pagina, int tamano) {
        var pageable = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamano, 1), 50), Sort.by("id"));
        String q = buscar == null ? "" : buscar.trim();
        var page = q.isEmpty()
                ? usuarioRepository.findAll(pageable)
                : usuarioRepository.findByNombreContainingIgnoreCaseOrEmailContainingIgnoreCase(q, q, pageable);
        return PaginaResponse.de(page, this::toResponse);
    }

    @Transactional
    public AdminUsuarioResponse cambiarActivo(Long id, boolean activo, Usuario admin) {
        if (id.equals(admin.getId()) && !activo) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puedes desactivar tu propia cuenta");
        }
        Usuario u = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        u.setActivo(activo);
        return toResponse(usuarioRepository.save(u));
    }

    @Transactional(readOnly = true)
    public EstadisticasResponse estadisticas() {
        return new EstadisticasResponse(
                usuarioRepository.count(),
                rutaRepository.count(),
                rutaRepository.countByEstadoIn(EnumSet.of(EstadoRuta.ACTIVA, EstadoRuta.INCIDENCIA, EstadoRuta.ALERTA)),
                rutaRepository.countByEstadoIn(EnumSet.of(EstadoRuta.ALERTA)));
    }

    private AdminUsuarioResponse toResponse(Usuario u) {
        return new AdminUsuarioResponse(u.getId(), u.getNombre(), u.getEmail(), u.getTelefono(), u.getRol(),
                u.isActivo(), rutaRepository.countByUsuarioId(u.getId()));
    }
}
