package com.tamzuri.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "ubicaciones", indexes = @Index(name = "idx_ubicacion_ruta", columnList = "ruta_id"))
@Getter
@Setter
@NoArgsConstructor
public class UbicacionPunto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ruta_id", nullable = false)
    private Ruta ruta;

    @Column(nullable = false)
    private Double latitud;

    @Column(nullable = false)
    private Double longitud;

    /** Precisión del GPS en metros (opcional). */
    @Column(name = "precision_metros")
    private Double precision;

    @Column(nullable = false)
    private LocalDateTime timestamp;
}
