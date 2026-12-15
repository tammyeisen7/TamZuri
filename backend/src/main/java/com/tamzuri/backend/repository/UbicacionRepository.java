package com.tamzuri.backend.repository;

import com.tamzuri.backend.model.UbicacionPunto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UbicacionRepository extends JpaRepository<UbicacionPunto, Long> {

    List<UbicacionPunto> findByRutaIdOrderByTimestampAsc(Long rutaId);

    Optional<UbicacionPunto> findFirstByRutaIdOrderByTimestampDescIdDesc(Long rutaId);

    long countByRutaId(Long rutaId);

    @Modifying
    @Query("delete from UbicacionPunto u where u.ruta.id = :rutaId")
    void borrarPorRuta(@Param("rutaId") Long rutaId);
}
