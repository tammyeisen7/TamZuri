package com.tamzuri.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 🦄 Cada ruta tiene un token UUID aleatorio; es la "llave" del enlace del contacto

@Entity
@Table(name = "rutas")
@Getter
@Setter
@NoArgsConstructor
public class Ruta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Token aleatorio (UUID) que forma parte del enlace que se comparte con el contacto. */
    @Column(name = "token_seguimiento", nullable = false, unique = true, length = 36)
    private String tokenSeguimiento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    /** Puede quedar a null si la usuaria borra el contacto después del trayecto. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contacto_id")
    private ContactoConfianza contacto;

    @Column(name = "origen_lat", nullable = false)
    private Double origenLat;

    @Column(name = "origen_lng", nullable = false)
    private Double origenLng;

    @Column(name = "destino_lat", nullable = false)
    private Double destinoLat;

    @Column(name = "destino_lng", nullable = false)
    private Double destinoLng;

    @Column(name = "destino_nombre", length = 255)
    private String destinoNombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoRuta estado = EstadoRuta.ACTIVA;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDateTime fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDateTime fechaFin;

    // ---- Datos internos para detectar paradas y desvíos ----

    /** Punto donde la usuaria "está quieta" y desde cuándo. Si se mueve más de X metros, se reinicia. */
    @Column(name = "ancla_lat")
    private Double anclaLat;

    @Column(name = "ancla_lng")
    private Double anclaLng;

    @Column(name = "ancla_desde")
    private LocalDateTime anclaDesde;

    /** Distancia más pequeña al destino conseguida hasta ahora (para detectar desvíos). */
    @Column(name = "distancia_minima")
    private Double distanciaMinima;

    /** Intentos de PIN fallidos en la incidencia actual. */
    @Column(name = "intentos_pin", nullable = false)
    private int intentosPin = 0;

    /** Distancia total recorrida (se guarda al finalizar, aunque se borren los puntos). */
    @Column(name = "distancia_recorrida")
    private Double distanciaRecorrida = 0.0;

    @Column(name = "ultima_actualizacion")
    private LocalDateTime ultimaActualizacion;
}
