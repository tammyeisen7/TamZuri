package com.tamzuri.backend.repository;

import com.tamzuri.backend.model.EstadoRuta;
import com.tamzuri.backend.model.Ruta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface RutaRepository extends JpaRepository<Ruta, Long> {

    Optional<Ruta> findByTokenSeguimiento(String token);

    Optional<Ruta> findByIdAndUsuarioId(Long id, Long usuarioId);

    Page<Ruta> findByUsuarioIdOrderByFechaInicioDesc(Long usuarioId, Pageable pageable);

    Optional<Ruta> findFirstByUsuarioIdAndEstadoInOrderByFechaInicioDesc(Long usuarioId, Collection<EstadoRuta> estados);

    long countByEstadoIn(Collection<EstadoRuta> estados);

    long countByUsuarioId(Long usuarioId);

    /** Si se borra un contacto, sus rutas antiguas se quedan sin contacto (no se borran). */
    @Modifying
    @Query("update Ruta r set r.contacto = null where r.contacto.id = :contactoId")
    void desvincularContacto(@Param("contactoId") Long contactoId);
}
