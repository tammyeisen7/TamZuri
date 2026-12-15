package com.tamzuri.app.ruta

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.telephony.SmsManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tamzuri.app.MainActivity

/**
 * Todo lo que "sale" del móvil hacia la usuaria o el contacto:
 * notificaciones, vibración, SMS de alerta y compartir el enlace por WhatsApp.
 */
object Avisos {

    const val CANAL_SEGUIMIENTO = "seguimiento"
    const val CANAL_INCIDENCIAS = "incidencias"
    const val ID_NOTIF_SERVICIO = 1
    const val ID_NOTIF_INCIDENCIA = 2

    fun crearCanales(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)!!
        nm.createNotificationChannel(
            NotificationChannel(CANAL_SEGUIMIENTO, "Trayecto en curso", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "Aviso fijo mientras se comparte la ubicación" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CANAL_INCIDENCIAS, "Comprobación de seguridad", NotificationManager.IMPORTANCE_HIGH)
                .apply {
                    description = "Te pide el PIN cuando se detecta una parada o un desvío"
                    enableVibration(true)
                }
        )
    }

    /** Intent que abre la app directamente en la pantalla de la ruta activa. */
    fun intentAbrirRuta(context: Context): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_ABRIR_RUTA, true)
        }
        return PendingIntent.getActivity(context, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun notificacionServicio(context: Context, texto: String) =
        NotificationCompat.Builder(context, CANAL_SEGUIMIENTO)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("TamZuri te acompaña")
            .setContentText(texto)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(intentAbrirRuta(context))
            .build()

    @SuppressLint("MissingPermission") // se comprueba en puedeNotificar()
    fun actualizarNotificacionServicio(context: Context, texto: String) {
        if (!puedeNotificar(context)) return
        NotificationManagerCompat.from(context).notify(ID_NOTIF_SERVICIO, notificacionServicio(context, texto))
    }

    /** Notificación urgente que aparece aunque la app esté en segundo plano. */
    @SuppressLint("MissingPermission") // se comprueba en puedeNotificar()
    fun notificarIncidencia(context: Context, titulo: String, texto: String) {
        if (!puedeNotificar(context)) return
        val n = NotificationCompat.Builder(context, CANAL_INCIDENCIAS)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(intentAbrirRuta(context))
            .setFullScreenIntent(intentAbrirRuta(context), true)
            .build()
        NotificationManagerCompat.from(context).notify(ID_NOTIF_INCIDENCIA, n)
    }

    fun quitarNotificacionIncidencia(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_NOTIF_INCIDENCIA)
    }

    private fun puedeNotificar(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    // ---------------- Vibración ----------------

    private fun vibrador(context: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)!!.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    /** Vibra en bucle (0,6 s sí, 0,4 s no) hasta que se llame a pararVibracion(). */
    fun vibrarEnBucle(context: Context) {
        vibrador(context).vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 400), 0))
    }

    fun pararVibracion(context: Context) {
        vibrador(context).cancel()
    }

    // ---------------- SMS al contacto ----------------

    fun puedeEnviarSms(context: Context) =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED

    /**
     * Envía un SMS automático al contacto con la ubicación. Solo si la usuaria dio permiso;
     * si no, la alerta llega igualmente al visor web del contacto (el servidor la registra).
     */
    fun enviarSmsAlerta(context: Context, telefono: String?, nombre: String, lat: Double?, lng: Double?, enlace: String): Boolean {
        if (telefono.isNullOrBlank() || !puedeEnviarSms(context)) return false
        val ubicacion = if (lat != null && lng != null) " Ubicación: https://maps.google.com/?q=$lat,$lng" else ""
        val texto = "⚠️ TamZuri: $nombre puede necesitar ayuda.$ubicacion Seguimiento: $enlace"
        return try {
            val sms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)!!
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            sms.sendMultipartTextMessage(telefono, null, sms.divideMessage(texto), null, null)
            true
        } catch (e: Exception) {
            Log.e("TamZuri", "No se pudo enviar el SMS", e)
            false
        }
    }

    // ---------------- Compartir enlace ----------------

    /**
     * Abre WhatsApp directamente en el chat del contacto con el mensaje escrito.
     * Si WhatsApp no está instalado (p. ej. en el emulador), abre el selector de apps de Android.
     */
    fun compartirEnlace(context: Context, telefono: String?, contacto: String?, enlace: String, destino: String?) {
        val mensaje = "Hola${contacto?.let { " $it" } ?: ""}, voy de camino" +
                (destino?.let { " a $it" } ?: "") +
                ". Puedes seguir mi trayecto en directo aquí (no hace falta instalar nada): $enlace"
        val numero = telefono?.filter { it.isDigit() }?.let { if (it.length == 9) "34$it" else it }
        try {
            if (numero.isNullOrEmpty()) throw ActivityNotFoundException()
            val wa = Intent(Intent.ACTION_VIEW,
                Uri.parse("https://wa.me/$numero?text=${Uri.encode(mensaje)}")).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(wa)
        } catch (e: ActivityNotFoundException) {
            val envio = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, mensaje)
            }
            context.startActivity(Intent.createChooser(envio, "Compartir enlace de seguimiento")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
