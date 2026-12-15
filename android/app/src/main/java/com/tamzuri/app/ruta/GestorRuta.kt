package com.tamzuri.app.ruta

import android.content.Context
import android.content.Intent
import android.location.Location
import android.util.Log
import androidx.core.content.ContextCompat
import com.tamzuri.app.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Estado del trayecto que observan las pantallas (patrón "única fuente de verdad"). */
data class EstadoRuta(
    val ruta: RutaResponse? = null,
    val estado: String = "ACTIVA",          // ACTIVA / INCIDENCIA / ALERTA / FINALIZADA
    val incidencia: String? = null,         // PARADA / DESVIO mientras se espera el PIN
    val segundosRestantes: Int? = null,     // cuenta atrás visible
    val intentosRestantes: Int? = null,
    val distanciaDestino: Double? = null,
    val llegada: Boolean = false,
    val ultimoEnvio: Long? = null,          // hora (ms) del último envío correcto
    val ultimaUbicacion: Location? = null,
    val sinConexion: Boolean = false,
    val alertaEnviada: Boolean = false,
    val smsEnviado: Boolean = false,
    val mensaje: String? = null
)

/**
 * Cerebro del trayecto en la app. Lo usan tanto el servicio de GPS (envía posiciones)
 * como las pantallas (PIN, SOS, finalizar). Al ser un "object" vive mientras viva el proceso,
 * así la cuenta atrás sigue aunque la pantalla esté apagada o la app en segundo plano.
 */
object GestorRuta {

    private const val TAG = "TamZuri"
    private val api get() = RetrofitClient.api
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var cuentaAtras: Job? = null
    private lateinit var app: Context

    private val _estado = MutableStateFlow(EstadoRuta())
    val estado: StateFlow<EstadoRuta> = _estado.asStateFlow()

    fun init(context: Context) {
        app = context.applicationContext
    }

    val hayRuta: Boolean get() = _estado.value.ruta != null && _estado.value.estado != "FINALIZADA"

    // ------------------------------------------------------------ inicio / recuperación

    /** Se llama al crear la ruta: guarda el estado y arranca el servicio de GPS. */
    fun empezar(ruta: RutaResponse) {
        _estado.value = EstadoRuta(ruta = ruta, estado = ruta.estado)
        arrancarServicio()
    }

    /** Al abrir la app: si el servidor dice que hay una ruta en curso, la retoma. */
    suspend fun recuperar(): RutaResponse? {
        val r = api.rutaActiva()
        if (r.code() == 404 && hayRuta) limpiar() // se finalizó en otro sitio: se para el GPS
        if (!r.isSuccessful) return null
        val ruta = r.body() ?: return null
        if (_estado.value.ruta?.id != ruta.id) {
            _estado.value = EstadoRuta(ruta = ruta, estado = ruta.estado)
        }
        arrancarServicio()
        if (ruta.incidenciaPendiente != null && cuentaAtras == null) {
            iniciarCuentaAtras(ruta.incidenciaPendiente, ruta.segundosCuentaAtras)
        }
        return ruta
    }

    private fun arrancarServicio() {
        // Sin permiso de ubicación Android no deja arrancar un servicio de tipo "location"
        if (!tienePermisoUbicacion()) {
            _estado.update { it.copy(mensaje = "Sin permiso de ubicación: no se puede compartir tu posición") }
            return
        }
        ContextCompat.startForegroundService(app, Intent(app, RastreoService::class.java))
    }

    fun tienePermisoUbicacion() =
        ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED

    // ------------------------------------------------------------ GPS

    /** El servicio llama aquí cada vez que toca enviar la posición. */
    suspend fun enviarUbicacion(loc: Location) {
        val ruta = _estado.value.ruta ?: return
        _estado.update { it.copy(ultimaUbicacion = loc) }
        try {
            val r = api.enviarUbicacion(ruta.id,
                UbicacionRequest(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy.toDouble() else null))
            _estado.update {
                it.copy(estado = r.estadoRuta, distanciaDestino = r.distanciaDestino, llegada = r.llegada,
                    ultimoEnvio = System.currentTimeMillis(), sinConexion = false,
                    alertaEnviada = it.alertaEnviada || r.estadoRuta == "ALERTA")
            }
            Avisos.actualizarNotificacionServicio(app,
                if (r.llegada) "Has llegado a tu destino. Pulsa para finalizar."
                else "Quedan ${formatearMetros(r.distanciaDestino)} hasta el destino")
            if (r.incidencia != null && cuentaAtras == null) {
                iniciarCuentaAtras(r.incidencia, r.segundosCuentaAtras)
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo enviar la ubicación: ${e.message}")
            _estado.update { it.copy(sinConexion = true) }
        }
    }

    // ------------------------------------------------------------ incidencia + PIN

    private fun iniciarCuentaAtras(tipo: String, segundos: Int) {
        val titulo = if (tipo == "DESVIO") "¿Te has desviado?" else "¿Va todo bien?"
        _estado.update { it.copy(estado = "INCIDENCIA", incidencia = tipo, segundosRestantes = segundos,
            intentosRestantes = null, mensaje = null) }
        Avisos.vibrarEnBucle(app)
        Avisos.notificarIncidencia(app, titulo, "Introduce tu PIN en $segundos segundos o avisaremos a tu contacto")
        cuentaAtras = scope.launch {
            var quedan = segundos
            while (quedan > 0) {
                delay(1000)
                quedan--
                _estado.update { it.copy(segundosRestantes = quedan) }
            }
            // Se acabó el tiempo sin PIN correcto -> alerta
            enviarAlerta("SIN_RESPUESTA")
        }
    }

    private fun pararCuentaAtras() {
        cuentaAtras?.cancel()
        cuentaAtras = null
        Avisos.pararVibracion(app)
        Avisos.quitarNotificacionIncidencia(app)
    }

    /** Devuelve null si todo ha ido bien o un mensaje de error para mostrar. */
    suspend fun verificarPin(pin: String): String? {
        val ruta = _estado.value.ruta ?: return "No hay ruta en curso"
        return try {
            val r = api.verificarPin(ruta.id, PinRequest(pin))
            when {
                r.correcto -> {
                    pararCuentaAtras()
                    _estado.update { it.copy(estado = r.estadoRuta, incidencia = null, segundosRestantes = null,
                        intentosRestantes = null, mensaje = "Gracias. Seguimos contigo.") }
                    null
                }
                r.alertaEnviada -> {
                    val yaEstabaEnAlerta = _estado.value.estado == "ALERTA"
                    pararCuentaAtras()
                    _estado.update { it.copy(estado = "ALERTA", incidencia = null, segundosRestantes = null, alertaEnviada = true, mensaje = null) }
                    if (!yaEstabaEnAlerta) avisarContactoPorSms() // no repetir el SMS
                    "PIN incorrecto. Se ha avisado a tu contacto."
                }
                else -> {
                    _estado.update { it.copy(intentosRestantes = r.intentosRestantes) }
                    "PIN incorrecto. Te queda ${r.intentosRestantes} intento(s)."
                }
            }
        } catch (e: Exception) {
            e.mensajeError()
        }
    }

    // ------------------------------------------------------------ alertas

    /** tipo = SIN_RESPUESTA (cuenta atrás agotada) o SOS (botón de emergencia). */
    fun enviarAlerta(tipo: String) {
        val ruta = _estado.value.ruta ?: return
        pararCuentaAtras()
        val loc = _estado.value.ultimaUbicacion
        _estado.update { it.copy(estado = "ALERTA", incidencia = null, segundosRestantes = null, alertaEnviada = true, mensaje = null) }
        scope.launch {
            try {
                api.enviarAlerta(ruta.id, AlertaRequest(tipo, loc?.latitude, loc?.longitude))
            } catch (e: Exception) {
                // Si no hay conexión, el servidor la enviará igualmente al ver que no llega el PIN
                Log.w(TAG, "No se pudo registrar la alerta: ${e.message}")
            }
            avisarContactoPorSms()
        }
    }

    private fun avisarContactoPorSms() {
        val s = _estado.value
        val ruta = s.ruta ?: return
        val enviado = Avisos.enviarSmsAlerta(app, ruta.contactoTelefono, SessionManager.nombre ?: "Tu contacto",
            s.ultimaUbicacion?.latitude ?: ruta.origenLat, s.ultimaUbicacion?.longitude ?: ruta.origenLng, ruta.enlace)
        _estado.update { it.copy(smsEnviado = it.smsEnviado || enviado) }
    }

    // ------------------------------------------------------------ fin

    suspend fun finalizar(): String? {
        val ruta = _estado.value.ruta ?: return null
        return try {
            api.finalizarRuta(ruta.id)
            limpiar()
            null
        } catch (e: Exception) {
            e.mensajeError()
        }
    }

    /** Para el GPS y borra el estado (al finalizar o al cerrar sesión). */
    fun limpiar() {
        pararCuentaAtras()
        app.stopService(Intent(app, RastreoService::class.java))
        _estado.value = EstadoRuta()
    }

    fun formatearMetros(m: Double?): String = when {
        m == null -> "—"
        m >= 1000 -> String.format("%.1f km", m / 1000)
        else -> "${m.toInt()} m"
    }
}