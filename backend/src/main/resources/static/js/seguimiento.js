/*
 * Visor web del contacto de confianza (RF-04).
 * Lee el token de la URL (/seguimiento/{token}), consulta la API pública cada 5 s
 * y pinta la posición, el recorrido, el destino y los avisos.
 */
(function () {
    'use strict';

    const INTERVALO_MS = 5000;
    const SIN_SENAL_MS = 2 * 60 * 1000; // si no llega posición en 2 min, se avisa

    const token = location.pathname.split('/').filter(Boolean).pop();
    const $ = (id) => document.getElementById(id);

    const TEXTO_TIPO = {
        PARADA: 'Parada prolongada detectada',
        DESVIO: 'Se ha desviado del camino',
        SIN_RESPUESTA: 'No ha respondido a la comprobación',
        PIN_INCORRECTO: 'PIN de seguridad incorrecto',
        SOS: 'Ha pulsado el botón de emergencia'
    };
    const TEXTO_ESTADO_INC = {
        PENDIENTE: 'Comprobando…',
        RESUELTA: 'Confirmó que está bien',
        ALERTA_ENVIADA: 'ALERTA'
    };

    // ---------- Mapa ----------
    const mapa = L.map('mapa', { zoomControl: true }).setView([40.4168, -3.7038], 6);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19,
        attribution: '&copy; colaboradores de OpenStreetMap'
    }).addTo(mapa);

    const icono = (clase) => L.divIcon({ className: 'marcador ' + clase, iconSize: [22, 22], iconAnchor: [11, 11] });
    let marcadorActual = null, marcadorDestino = null, marcadorOrigen = null, linea = null;
    let encuadrado = false;
    let ultimoEstado = null;
    let alertasVistas = 0;
    let ultimoEstadoMapa = null;

    // ---------- Utilidades ----------
    const fecha = (iso) => iso ? new Date(iso) : null;
    const hora = (iso) => iso ? fecha(iso).toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' }) : '—';
    const fechaHora = (iso) => iso ? fecha(iso).toLocaleString('es-ES', {
        day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' }) : '—';
    const metros = (m) => m == null ? '—' : (m >= 1000 ? (m / 1000).toFixed(1) + ' km' : Math.round(m) + ' m');
    const hace = (iso) => {
        if (!iso) return '—';
        const s = Math.max(0, Math.round((Date.now() - fecha(iso)) / 1000));
        if (s < 60) return 'hace ' + s + ' s';
        const m = Math.round(s / 60);
        return m < 60 ? 'hace ' + m + ' min' : hora(iso);
    };

    function pintarEstado(clase, titulo, texto) {
        $('estado').className = 'estado estado--' + clase;
        $('estadoTitulo').textContent = titulo;
        $('estadoTexto').textContent = texto || '';
    }

    /** Tres pitidos generados con Web Audio (no hace falta ningún fichero de sonido). */
    function pitido() {
        try {
            const ctx = new (window.AudioContext || window.webkitAudioContext)();
            [0, 0.5, 1].forEach(t => {
                const osc = ctx.createOscillator(), vol = ctx.createGain();
                osc.type = 'square';
                osc.frequency.value = 880;
                vol.gain.value = 0.15;
                osc.connect(vol).connect(ctx.destination);
                osc.start(ctx.currentTime + t);
                osc.stop(ctx.currentTime + t + 0.3);
            });
        } catch (e) { /* el navegador no permite sonido sin interacción previa */ }
    }

    function avisarAlerta(datos) {
        // Sonido + vibración + notificación del navegador (si el contacto lo permitió)
        pitido();
        if (navigator.vibrate) navigator.vibrate([400, 200, 400, 200, 400]);
        if ('Notification' in window && Notification.permission === 'granted') {
            new Notification('⚠️ Alerta TamZuri', { body: datos.nombreUsuaria + ' puede necesitar ayuda.' });
        }
        document.title = '⚠️ ALERTA · TamZuri';
    }

    // ---------- Pintado ----------
    function pintar(d) {
        const nombre = d.nombreUsuaria;
        const alertas = d.incidencias.filter(i => i.estado === 'ALERTA_ENVIADA');
        const pendiente = d.incidencias.find(i => i.estado === 'PENDIENTE');
        const ultimaAlerta = alertas[alertas.length - 1];

        switch (d.estado) {
            case 'ACTIVA': {
                const sinSenal = d.ultimaUbicacion && (Date.now() - fecha(d.ultimaUbicacion.timestamp)) > SIN_SENAL_MS;
                if (sinSenal) {
                    pintarEstado('aviso', nombre + ' está en camino',
                        'No llegan posiciones desde ' + hora(d.ultimaUbicacion.timestamp) + '. Puede ser falta de cobertura.');
                } else if (alertas.length) {
                    pintarEstado('ok', nombre + ' está en camino',
                        'Hubo una alerta a las ' + hora(ultimaAlerta.fechaCreacion) + ', pero después confirmó con su PIN que está bien.');
                } else {
                    pintarEstado('ok', nombre + ' está en camino', 'Todo va bien.');
                }
                document.title = 'TamZuri · ' + nombre + ' en camino';
                break;
            }
            case 'INCIDENCIA':
                pintarEstado('aviso', 'Comprobando que ' + nombre + ' está bien…',
                    (pendiente ? TEXTO_TIPO[pendiente.tipo] + '. ' : '') + 'Se le ha pedido su PIN de seguridad.');
                break;
            case 'ALERTA':
                pintarEstado('alerta', '⚠️ ALERTA: ' + nombre + ' puede necesitar ayuda',
                    (ultimaAlerta ? TEXTO_TIPO[ultimaAlerta.tipo] + ' (' + hora(ultimaAlerta.fechaCreacion) + '). ' : '') +
                    'Llámala y, si no contesta, llama al 112 indicando la ubicación del mapa.');
                break;
            case 'FINALIZADA':
                pintarEstado('fin', 'Trayecto finalizado',
                    nombre + ' terminó el trayecto a las ' + hora(d.fechaFin) + '. Por privacidad, el recorrido ya no se muestra.');
                document.title = 'TamZuri · Trayecto finalizado';
                break;
        }

        if (alertas.length > alertasVistas) {
            if (ultimoEstado !== null) avisarAlerta(d); // no suena al abrir la página por primera vez
            alertasVistas = alertas.length;
        }
        ultimoEstado = d.estado;

        // Datos
        $('destino').textContent = d.destinoNombre || '—';
        $('distancia').textContent = metros(d.distanciaDestino);
        $('inicio').textContent = fechaHora(d.fechaInicio);
        $('actualizado').textContent = d.ultimaUbicacion ? hace(d.ultimaUbicacion.timestamp) : '—';

        // Mapa
        const destino = [d.destinoLat, d.destinoLng];
        const origen = [d.origenLat, d.origenLng];
        if (!marcadorDestino) {
            marcadorDestino = L.marker(destino, { icon: icono('marcador--destino'), title: 'Destino' })
                .addTo(mapa).bindPopup('Destino: ' + (d.destinoNombre || ''));
            marcadorOrigen = L.marker(origen, { icon: icono('marcador--origen'), title: 'Salida' })
                .addTo(mapa).bindPopup('Salida');
        }

        const puntos = d.recorrido.map(p => [p.lat, p.lng]);
        if (linea) mapa.removeLayer(linea);
        if (puntos.length > 1) {
            linea = L.polyline(puntos, { color: d.estado === 'ALERTA' ? '#c62828' : '#7b3fa0', weight: 5, opacity: .8 }).addTo(mapa);
        }

        if (d.ultimaUbicacion) {
            const pos = [d.ultimaUbicacion.lat, d.ultimaUbicacion.lng];
            const clase = d.estado === 'ALERTA' ? 'marcador--alerta' : 'marcador--usuaria';
            if (!marcadorActual) {
                marcadorActual = L.marker(pos, { icon: icono(clase), title: nombre, zIndexOffset: 1000 }).addTo(mapa);
            } else {
                marcadorActual.setLatLng(pos).setIcon(icono(clase));
            }
            marcadorActual.bindPopup(nombre + '<br>' + hora(d.ultimaUbicacion.timestamp));
            const btn = $('btnComoLlegar');
            btn.href = 'https://www.google.com/maps?q=' + pos[0] + ',' + pos[1];
            btn.hidden = false;
        } else {
            if (marcadorActual) { mapa.removeLayer(marcadorActual); marcadorActual = null; }
            $('btnComoLlegar').hidden = true;
        }

        if (!encuadrado) {
            const limites = L.latLngBounds([origen, destino].concat(puntos));
            mapa.fitBounds(limites, { padding: [40, 40], maxZoom: 17 });
            encuadrado = true;
        }
        // En alerta, el mapa se centra en su última posición para localizarla rápido
        if (d.estado === 'ALERTA' && d.ultimaUbicacion && ultimoEstadoMapa !== 'ALERTA') {
            mapa.setView([d.ultimaUbicacion.lat, d.ultimaUbicacion.lng], 17);
        }
        ultimoEstadoMapa = d.estado;

        pintarIncidencias(d.incidencias);
    }

    function pintarIncidencias(lista) {
        const ul = $('incidencias');
        ul.innerHTML = '';
        if (!lista.length) {
            ul.innerHTML = '<li class="incidencias__vacio">Sin avisos por ahora.</li>';
            return;
        }
        lista.slice().reverse().forEach(i => {
            const li = document.createElement('li');
            li.className = 'incidencia incidencia--' + i.estado.toLowerCase();
            const titulo = document.createElement('strong');
            titulo.textContent = TEXTO_TIPO[i.tipo] || i.tipo;
            const info = document.createElement('span');
            info.textContent = hora(i.fechaCreacion) + ' · ' + (TEXTO_ESTADO_INC[i.estado] || i.estado);
            li.append(titulo, info);
            if (i.lat != null) {
                li.style.cursor = 'pointer';
                li.title = 'Ver en el mapa';
                li.addEventListener('click', () => mapa.setView([i.lat, i.lng], 18));
            }
            ul.appendChild(li);
        });
    }

    // ---------- Bucle de actualización ----------
    let temporizador = null;

    async function actualizar() {
        try {
            const res = await fetch('/api/seguimiento/' + encodeURIComponent(token), { cache: 'no-store' });
            if (res.status === 404) {
                pintarEstado('error', 'Enlace no válido', 'Este enlace de seguimiento no existe o ha sido eliminado.');
                clearInterval(temporizador);
                return;
            }
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const datos = await res.json();
            pintar(datos);
            if (datos.estado === 'FINALIZADA') clearInterval(temporizador);
        } catch (e) {
            // Sin conexión con el servidor: se mantiene lo último y se avisa sin borrar el mapa
            $('estadoTexto').textContent = 'No se puede conectar con el servidor. Reintentando…';
        }
    }

    // Pedir permiso de notificaciones al primer toque (los navegadores lo exigen así)
    document.addEventListener('click', function pedir() {
        if ('Notification' in window && Notification.permission === 'default') Notification.requestPermission();
        document.removeEventListener('click', pedir);
    });

    actualizar();
    temporizador = setInterval(actualizar, INTERVALO_MS);
})();
