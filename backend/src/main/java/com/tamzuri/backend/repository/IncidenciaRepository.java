package com.tamzuri.backend.repository;

import com.tamzuri.backend.model.EstadoIncidencia;
import com.tamzuri.backend.model.Incidencia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IncidenciaRepository extends JpaRepository<Incidencia, Long> {

    List<Incidencia> findByRutaIdOrderByFechaCreacionAsc(Long rutaId);

    Optional<Incidencia> findFirstByRutaIdAndEstado(Long rutaId, EstadoIncidencia estado);

    List<Incidencia> findByEstadoAndFechaCreacionBefore(EstadoIncidencia estado, LocalDateTime limite);

    boolean existsByRutaIdAndEstado(Long rutaId, EstadoIncidencia estado);
}
