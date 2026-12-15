package com.tamzuri.backend.config;

import com.tamzuri.backend.service.RutaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Cada 15 s revisa si hay incidencias sin responder que haya que convertir en alerta. */

// 🦄 Si el móvil se queda sin batería, el servidor envía la alerta solo

@Component
@RequiredArgsConstructor
@Slf4j
public class TareasProgramadas {

    private final RutaService rutaService;

    @Scheduled(fixedDelay = 15000, initialDelay = 15000)
    public void revisarIncidencias() {
        int n = rutaService.escalarIncidenciasCaducadas();
        if (n > 0) log.warn("Se han enviado {} alerta(s) por incidencias sin respuesta", n);
    }
}
