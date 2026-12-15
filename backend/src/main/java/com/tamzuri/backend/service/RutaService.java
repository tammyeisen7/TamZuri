package com.tamzuri.backend.service;

import com.tamzuri.backend.config.TamZuriProperties;
import com.tamzuri.backend.dto.*;
import com.tamzuri.backend.model.*;
import com.tamzuri.backend.repository.*;
import com.tamzuri.backend.util.Geo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Lógica principal de TamZuri: iniciar una ruta, recibir el GPS, detectar
 * paradas/desvíos, verificar el PIN, emitir alertas y finalizar.
 */
@Service
@RequiredArgsConstructor
public class RutaService {

    private static final EnumSet<EstadoRuta> EN_CURSO =
            EnumSet.of(EstadoRuta.ACTIVA, EstadoRuta.INCIDENCIA, EstadoRuta.ALERTA);

    private final RutaRepository rutaRepository;
    private final UbicacionRepository ubicacionRepository;
    private final IncidenciaRepository incidenciaRepository;
    private final ContactoRepository contactoRepository;
    private final UsuarioRepository usuarioRepository;
    private final TamZuriProperties props;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    // ------------------------------------------------------------------ iniciar

// 🦄 Parada = 2 min sin moverse más de 40 m; desvío = alejarse 200 m del
// destino respecto a lo más cerca que estuvo
    @Transactional
    public RutaResponse iniciar(IniciarRutaRequest req, Long usuarioId) {
        if (rutaRepository.findFirstByUsuarioIdAndEstadoInOrderByFechaInicioDesc(usuarioId, EN_CURSO).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya tienes una ruta en curso. Finalízala antes de empezar otra");
        }
        ContactoConfianza contacto = contactoRepository.findByIdAndUsuarioId(req.contactoId(), usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contacto no encontrado"));

        LocalDateTime ahora = LocalDateTime.now();
        Ruta r = new Ruta();
        r.setTokenSeguimiento(UUID.randomUUID().toString());
        r.setUsuario(usuarioRepository.getReferenceById(usuarioId));
        r.setContacto(contacto);
        r.setOrigenLat(req.origenLat());
        r.setOrigenLng(req.origenLng());
        r.setDestinoLat(req.destinoLat());
        r.setDestinoLng(req.destinoLng());
        r.setDestinoNombre(req.destinoNombre() == null || req.destinoNombre().isBlank()
                ? "Destino" : req.destinoNombre().trim());
        r.setEstado(EstadoRuta.ACTIVA);
        r.setFechaInicio(ahora);
        r.setUltimaActualizacion(ahora);
        r.setAnclaLat(req.origenLat());
        r.setAnclaLng(req.origenLng());
        r.setAnclaDesde(ahora);
        r.setDistanciaMinima(Geo.distanciaMetros(req.origenLat(), req.origenLng(), req.destinoLat(), req.destinoLng()));
        rutaRepository.save(r);

        // El punto de salida es la primera ubicación del recorrido
        guardarPunto(r, req.origenLat(), req.origenLng(), null, ahora);
        return toResponse(r);
    }

    // ------------------------------------------------------------------ consultas

    @Transactional(readOnly = true)
    public RutaResponse activa(Long usuarioId) {
        return rutaRepository.findFirstByUsuarioIdAndEstadoInOrderByFechaInicioDesc(usuarioId, EN_CURSO)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No tienes ninguna ruta en curso"));
    }

    @Transactional(readOnly = true)
    public RutaResponse obtener(Long id, Long usuarioId) {
        return toResponse(buscar(id, usuarioId));
    }

    @Transactional(readOnly = true)
    public PaginaResponse<RutaResponse> historial(Long usuarioId, int pagina, int tamano) {
        int t = Math.min(Math.max(tamano, 1), 50);
        return PaginaResponse.de(
                rutaRepository.findByUsuarioIdOrderByFechaInicioDesc(usuarioId, PageRequest.of(Math.max(pagina, 0), t)),
                this::toResponse);
    }

    // ------------------------------------------------------------------ GPS

    @Transactional
    public UbicacionResponse registrarUbicacion(Long rutaId, UbicacionRequest req, Long usuarioId) {
        Ruta r = buscar(rutaId, usuarioId);
        if (r.getEstado() == EstadoRuta.FINALIZADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La ruta ya está finalizada");
        }
        LocalDateTime ahora = LocalDateTime.now();
        double lat = req.latitud(), lng = req.longitud();

        // Distancia recorrida desde el punto anterior
        ubicacionRepository.findFirstByRutaIdOrderByTimestampDescIdDesc(r.getId()).ifPresent(ultimo ->
                r.setDistanciaRecorrida(r.getDistanciaRecorrida()
                        + Geo.distanciaMetros(ultimo.getLatitud(), ultimo.getLongitud(), lat, lng)));
        guardarPunto(r, lat, lng, req.precision(), ahora);
        r.setUltimaActualizacion(ahora);

        double distDestino = Geo.distanciaMetros(lat, lng, r.getDestinoLat(), r.getDestinoLng());
        boolean llegada = distDestino <= props.llegadaMetros();

        TipoIncidencia detectada = null;
        if (r.getEstado() == EstadoRuta.ACTIVA && !llegada) {
            detectada = detectarIncidencia(r, lat, lng, distDestino, ahora);
        } else {
            // Mientras hay incidencia/alerta o ya ha llegado no se generan nuevas; solo se actualiza la referencia
            actualizarReferencias(r, lat, lng, distDestino, ahora);
        }

        if (detectada != null) {
            crearIncidencia(r, detectada, EstadoIncidencia.PENDIENTE, lat, lng);
            r.setEstado(EstadoRuta.INCIDENCIA);
            r.setIntentosPin(0);
        }
        rutaRepository.save(r);

        String pendiente = r.getEstado() == EstadoRuta.INCIDENCIA
                ? incidenciaRepository.findFirstByRutaIdAndEstado(r.getId(), EstadoIncidencia.PENDIENTE)
                        .map(i -> i.getTipo().name()).orElse(null)
                : null;
        return new UbicacionResponse(r.getEstado().name(), pendiente, props.cuentaAtrasSegundos(),
                Math.round(distDestino), llegada);
    }

    /**
     * Detecta una PARADA (lleva X minutos en un radio pequeño) o un DESVIO
     * (se ha alejado del destino más de X metros respecto a lo más cerca que ha estado).
     */
    private TipoIncidencia detectarIncidencia(Ruta r, double lat, double lng, double distDestino, LocalDateTime ahora) {
        // --- Parada ---
        double movido = Geo.distanciaMetros(r.getAnclaLat(), r.getAnclaLng(), lat, lng);
        if (movido > props.radioParadaMetros()) {
            r.setAnclaLat(lat);
            r.setAnclaLng(lng);
            r.setAnclaDesde(ahora);
        } else if (Duration.between(r.getAnclaDesde(), ahora).toSeconds() >= props.paradaMinutos() * 60L) {
            r.setAnclaDesde(ahora); // tras resolverla, vuelve a contar desde cero
            return TipoIncidencia.PARADA;
        }

        // --- Desvío ---
        if (distDestino < r.getDistanciaMinima()) {
            r.setDistanciaMinima(distDestino);
        } else if (distDestino - r.getDistanciaMinima() > props.desvioMetros()) {
            r.setDistanciaMinima(distDestino); // nueva referencia para no repetir el aviso
            return TipoIncidencia.DESVIO;
        }
        return null;
    }

    private void actualizarReferencias(Ruta r, double lat, double lng, double distDestino, LocalDateTime ahora) {
        if (Geo.distanciaMetros(r.getAnclaLat(), r.getAnclaLng(), lat, lng) > props.radioParadaMetros()) {
            r.setAnclaLat(lat);
            r.setAnclaLng(lng);
            r.setAnclaDesde(ahora);
        }
        if (distDestino < r.getDistanciaMinima()) r.setDistanciaMinima(distDestino);
    }

    // ------------------------------------------------------------------ PIN

    @Transactional
    public PinResponse verificarPin(Long rutaId, PinRequest req, Long usuarioId) {
        Ruta r = buscar(rutaId, usuarioId);
        if (r.getEstado() == EstadoRuta.FINALIZADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La ruta ya está finalizada");
        }
        if (r.getEstado() == EstadoRuta.ACTIVA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No hay ninguna incidencia pendiente");
        }
        Usuario u = usuarioRepository.findById(usuarioId).orElseThrow();
        LocalDateTime ahora = LocalDateTime.now();

        if (passwordEncoder.matches(req.pin(), u.getPinSeguridad())) {
            // La usuaria está bien: se cierra la incidencia pendiente (si la hay) y la ruta sigue
            incidenciaRepository.findFirstByRutaIdAndEstado(r.getId(), EstadoIncidencia.PENDIENTE).ifPresent(i -> {
                i.setEstado(EstadoIncidencia.RESUELTA);
                i.setFechaResolucion(ahora);
            });
            r.setEstado(EstadoRuta.ACTIVA);
            r.setIntentosPin(0);
            r.setAnclaDesde(ahora);
            rutaRepository.save(r);
            return new PinResponse(true, false, props.intentosPin(), r.getEstado().name());
        }

        // PIN incorrecto
        r.setIntentosPin(r.getIntentosPin() + 1);
        int restantes = props.intentosPin() - r.getIntentosPin();
        if (restantes > 0 || r.getEstado() == EstadoRuta.ALERTA) {
            rutaRepository.save(r);
            return new PinResponse(false, r.getEstado() == EstadoRuta.ALERTA, Math.max(restantes, 0), r.getEstado().name());
        }
        Double[] pos = ultimaPosicion(r);
        enviarAlerta(r, TipoIncidencia.PIN_INCORRECTO, pos[0], pos[1]);
        return new PinResponse(false, true, 0, r.getEstado().name());
    }

    // ------------------------------------------------------------------ alertas

    @Transactional
    public RutaResponse alerta(Long rutaId, AlertaRequest req, Long usuarioId) {
        Ruta r = buscar(rutaId, usuarioId);
        if (r.getEstado() == EstadoRuta.FINALIZADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La ruta ya está finalizada");
        }
        TipoIncidencia tipo = TipoIncidencia.valueOf(req.tipo());
        Double[] pos = req.latitud() != null && req.longitud() != null
                ? new Double[]{req.latitud(), req.longitud()} : ultimaPosicion(r);
        enviarAlerta(r, tipo, pos[0], pos[1]);
        return toResponse(r);
    }

    /**
     * Marca la ruta en ALERTA: cierra la incidencia pendiente (si la hay) como ALERTA_ENVIADA
     * y registra la alerta. El visor web del contacto la muestra en rojo en cuanto refresca.
     */
    void enviarAlerta(Ruta r, TipoIncidencia tipo, Double lat, Double lng) {
        LocalDateTime ahora = LocalDateTime.now();
        incidenciaRepository.findFirstByRutaIdAndEstado(r.getId(), EstadoIncidencia.PENDIENTE).ifPresent(i -> {
            i.setEstado(EstadoIncidencia.ALERTA_ENVIADA);
            i.setFechaResolucion(ahora);
        });
        Incidencia alerta = crearIncidencia(r, tipo, EstadoIncidencia.ALERTA_ENVIADA, lat, lng);
        alerta.setFechaResolucion(ahora);
        r.setEstado(EstadoRuta.ALERTA);
        r.setUltimaActualizacion(ahora);
        rutaRepository.save(r);
    }

    /**
     * Red de seguridad: si la app no responde (sin batería, sin cobertura, apagada a la fuerza),
     * el servidor envía la alerta él mismo cuando la incidencia lleva demasiado tiempo pendiente.
     * Lo llama una tarea programada cada 15 segundos.
     */
    @Transactional
    public int escalarIncidenciasCaducadas() {
        LocalDateTime limite = LocalDateTime.now()
                .minusSeconds(props.cuentaAtrasSegundos() + props.margenServidorSegundos());
        List<Incidencia> caducadas = incidenciaRepository.findByEstadoAndFechaCreacionBefore(EstadoIncidencia.PENDIENTE, limite);
        for (Incidencia i : caducadas) {
            enviarAlerta(i.getRuta(), TipoIncidencia.SIN_RESPUESTA, i.getLatitud(), i.getLongitud());
        }
        return caducadas.size();
    }

    // ------------------------------------------------------------------ finalizar

// 🦄 Privacidad: al terminar se borran las ubicaciones, salvo si hubo alerta
    @Transactional
    public RutaResponse finalizar(Long rutaId, Long usuarioId) {
        Ruta r = buscar(rutaId, usuarioId);
        if (r.getEstado() == EstadoRuta.FINALIZADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La ruta ya está finalizada");
        }
        LocalDateTime ahora = LocalDateTime.now();
        incidenciaRepository.findFirstByRutaIdAndEstado(r.getId(), EstadoIncidencia.PENDIENTE).ifPresent(i -> {
            i.setEstado(EstadoIncidencia.RESUELTA);
            i.setFechaResolucion(ahora);
        });
        boolean huboAlerta = incidenciaRepository.findByRutaIdOrderByFechaCreacionAsc(r.getId()).stream()
                .anyMatch(i -> i.getEstado() == EstadoIncidencia.ALERTA_ENVIADA);

        // RNF-03 Privacidad: al terminar se borra el recorrido GPS. Si hubo alerta se conserva como prueba.
        if (!huboAlerta) {
            ubicacionRepository.borrarPorRuta(r.getId());
        }
        r.setEstado(EstadoRuta.FINALIZADA);
        r.setFechaFin(ahora);
        r.setUltimaActualizacion(ahora);
        rutaRepository.save(r);
        return toResponse(r);
    }

    // ------------------------------------------------------------------ vista pública (contacto)

    @Transactional(readOnly = true)
    public SeguimientoResponse seguimiento(String token) {
        Ruta r = rutaRepository.findByTokenSeguimiento(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enlace de seguimiento no válido"));

        boolean finalizada = r.getEstado() == EstadoRuta.FINALIZADA;
        List<PuntoDto> recorrido = finalizada ? List.of()
                : ubicacionRepository.findByRutaIdOrderByTimestampAsc(r.getId()).stream()
                .map(p -> new PuntoDto(p.getLatitud(), p.getLongitud(), p.getTimestamp()))
                .toList();
        PuntoDto ultima = recorrido.isEmpty() ? null : recorrido.get(recorrido.size() - 1);
        Double distDestino = ultima == null ? null
                : (double) Math.round(Geo.distanciaMetros(ultima.lat(), ultima.lng(), r.getDestinoLat(), r.getDestinoLng()));

        return new SeguimientoResponse(
                r.getUsuario().getNombre(),
                r.getContacto() != null ? r.getContacto().getNombre() : null,
                r.getEstado().name(),
                r.getDestinoNombre(),
                r.getOrigenLat(), r.getOrigenLng(), r.getDestinoLat(), r.getDestinoLng(),
                r.getFechaInicio(), r.getFechaFin(), r.getUltimaActualizacion(),
                ultima, recorrido, incidencias(r), distDestino);
    }

    // ------------------------------------------------------------------ auxiliares

    private Ruta buscar(Long id, Long usuarioId) {
        return rutaRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ruta no encontrada"));
    }

    private void guardarPunto(Ruta r, double lat, double lng, Double precision, LocalDateTime cuando) {
        UbicacionPunto p = new UbicacionPunto();
        p.setRuta(r);
        p.setLatitud(lat);
        p.setLongitud(lng);
        p.setPrecision(precision);
        p.setTimestamp(cuando);
        ubicacionRepository.save(p);
    }

    private Incidencia crearIncidencia(Ruta r, TipoIncidencia tipo, EstadoIncidencia estado, Double lat, Double lng) {
        Incidencia i = new Incidencia();
        i.setRuta(r);
        i.setTipo(tipo);
        i.setEstado(estado);
        i.setLatitud(lat);
        i.setLongitud(lng);
        i.setFechaCreacion(LocalDateTime.now());
        return incidenciaRepository.save(i);
    }

    private Double[] ultimaPosicion(Ruta r) {
        return ubicacionRepository.findFirstByRutaIdOrderByTimestampDescIdDesc(r.getId())
                .map(p -> new Double[]{p.getLatitud(), p.getLongitud()})
                .orElse(new Double[]{r.getOrigenLat(), r.getOrigenLng()});
    }

    private List<IncidenciaDto> incidencias(Ruta r) {
        return incidenciaRepository.findByRutaIdOrderByFechaCreacionAsc(r.getId()).stream()
                .map(i -> new IncidenciaDto(i.getId(), i.getTipo().name(), i.getEstado().name(),
                        i.getLatitud(), i.getLongitud(), i.getFechaCreacion(), i.getFechaResolucion()))
                .toList();
    }

    public String enlace(Ruta r) {
        String base = props.urlPublica().endsWith("/") ? props.urlPublica() : props.urlPublica() + "/";
        return base + "seguimiento/" + r.getTokenSeguimiento();
    }

    private RutaResponse toResponse(Ruta r) {
        String pendiente = r.getEstado() == EstadoRuta.INCIDENCIA
                ? incidenciaRepository.findFirstByRutaIdAndEstado(r.getId(), EstadoIncidencia.PENDIENTE)
                        .map(i -> i.getTipo().name()).orElse(null)
                : null;
        ContactoConfianza c = r.getContacto();
        return new RutaResponse(r.getId(), r.getTokenSeguimiento(), enlace(r), r.getEstado().name(),
                c != null ? c.getId() : null, c != null ? c.getNombre() : null, c != null ? c.getTelefono() : null,
                r.getOrigenLat(), r.getOrigenLng(), r.getDestinoLat(), r.getDestinoLng(), r.getDestinoNombre(),
                r.getFechaInicio(), r.getFechaFin(),
                r.getDistanciaRecorrida() == null ? null : (double) Math.round(r.getDistanciaRecorrida()),
                pendiente, props.cuentaAtrasSegundos());
    }
}
