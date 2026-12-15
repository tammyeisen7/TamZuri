package com.tamzuri.app.ruta

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*

/**
 * Servicio en primer plano (RF-03): sigue funcionando con la pantalla apagada o la app
 * en segundo plano. Escucha el GPS y envía la última posición al servidor cada 10 segundos.
 *
 * RNF-02 (batería): se usa un intervalo fijo de envío y el GPS solo pide actualizaciones
 * cada 5 s o al moverse 5 m, en lugar de continuamente.
 */
class RastreoService : Service(), LocationListener {

    companion object {
        const val INTERVALO_ENVIO_MS = 10_000L
        private const val INTERVALO_GPS_MS = 5_000L
        private const val DISTANCIA_GPS_M = 5f
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var bucle: Job? = null
    private var ultima: Location? = null
    private lateinit var lm: LocationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        lm = getSystemService(LOCATION_SERVICE) as LocationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notif = Avisos.notificacionServicio(this, "Compartiendo tu ubicación con tu contacto")
        val tipo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        try {
            ServiceCompat.startForeground(this, Avisos.ID_NOTIF_SERVICIO, notif, tipo)
        } catch (e: Exception) {
            Log.e("TamZuri", "No se pudo arrancar el servicio en primer plano", e)
            stopSelf()
            return START_NOT_STICKY
        }

        if (!tienePermiso()) {
            Log.w("TamZuri", "Sin permiso de ubicación: no se puede rastrear")
            stopSelf()
            return START_NOT_STICKY
        }
        // Si Android cerró la app y relanzó el servicio, se recupera la ruta desde el servidor
        if (!GestorRuta.hayRuta) {
            scope.launch {
                val ruta = runCatching { GestorRuta.recuperar() }.getOrNull()
                if (ruta == null) stopSelf()
            }
        }
        if (bucle == null) {
            pedirActualizaciones()
            bucle = scope.launch {
                while (isActive) {
                    (ultima ?: ultimaConocida())?.let { GestorRuta.enviarUbicacion(it) }
                    delay(INTERVALO_ENVIO_MS)
                }
            }
        }
        return START_STICKY
    }

    private fun tienePermiso() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun pedirActualizaciones() {
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { lm.isProviderEnabled(it) }
            .forEach { lm.requestLocationUpdates(it, INTERVALO_GPS_MS, DISTANCIA_GPS_M, this, Looper.getMainLooper()) }
    }

    @SuppressLint("MissingPermission")
    private fun ultimaConocida(): Location? =
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

    override fun onLocationChanged(location: Location) {
        // Nos quedamos con la posición más reciente; el bucle la envía cada 10 s
        ultima = location
    }

    // Necesarios en Android < 10 (en versiones nuevas tienen implementación por defecto)
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    override fun onDestroy() {
        bucle?.cancel()
        bucle = null
        lm.removeUpdates(this)
        scope.cancel()
        super.onDestroy()
    }
}
