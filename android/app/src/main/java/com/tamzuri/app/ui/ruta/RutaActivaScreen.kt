package com.tamzuri.app.ui.ruta

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.tamzuri.app.ruta.Avisos
import com.tamzuri.app.ruta.GestorRuta
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Verde = Color(0xFF2E7D32)
private val Naranja = Color(0xFFEF6C00)
private val Rojo = Color(0xFFC62828)

@Composable
fun RutaActivaScreen(onVolver: () -> Unit, onFinalizada: () -> Unit) {
    val e by GestorRuta.estado.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var confirmarFin by remember { mutableStateOf(false) }
    var confirmarSos by remember { mutableStateOf(false) }
    var pinManual by remember { mutableStateOf(false) }   // "Estoy bien" tras una alerta
    var error by remember { mutableStateOf<String?>(null) }
    var finalizando by remember { mutableStateOf(false) }

    // Reloj para refrescar el "hace X s" del último envío
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); ahora = System.currentTimeMillis() } }

    val ruta = e.ruta
    if (ruta == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No hay ningún trayecto en curso")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onFinalizada) { Text("Volver al inicio") }
        }
        return
    }

    val (color, titulo, texto) = when (e.estado) {
        "INCIDENCIA" -> Triple(Naranja, "Comprobando que estás bien…", "Introduce tu PIN de seguridad")
        "ALERTA" -> Triple(Rojo, "Alerta enviada",
            "Se ha avisado a ${ruta.contactoNombre ?: "tu contacto"}" + if (e.smsEnviado) " (también por SMS)." else ".")
        else -> Triple(Verde, "Todo va bien",
            "${ruta.contactoNombre ?: "Tu contacto"} puede ver tu trayecto en directo.")
    }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onVolver) { Text("← Inicio") }
            Spacer(Modifier.width(8.dp))
            Text("Trayecto en curso", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(12.dp))

        // ---------- Estado ----------
        Card(colors = CardDefaults.cardColors(containerColor = color, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(titulo, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(texto)
                if (e.estado == "ALERTA") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { pinManual = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                        Text("Estoy bien (introducir PIN)")
                    }
                }
            }
        }
        if (e.sinConexion) {
            Spacer(Modifier.height(8.dp))
            Text("⚠️ Sin conexión con el servidor. Se seguirá intentando.", color = MaterialTheme.colorScheme.error)
        }
        e.mensaje?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.primary)
        }

        // ---------- Datos ----------
        Spacer(Modifier.height(16.dp))
        Dato("Destino", ruta.destinoNombre ?: "—")
        Dato("Distancia hasta el destino", GestorRuta.formatearMetros(e.distanciaDestino))
        Dato("Contacto", listOfNotNull(ruta.contactoNombre, ruta.contactoTelefono).joinToString(" · ").ifEmpty { "—" })
        Dato("Última posición enviada", e.ultimoEnvio?.let { "hace ${((ahora - it) / 1000).coerceAtLeast(0)} s" } ?: "esperando GPS…")

        if (e.llegada) {
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Text("🎉 Has llegado a tu destino. Pulsa «Finalizar trayecto» para dejar de compartir tu ubicación.",
                    Modifier.padding(12.dp))
            }
        }

        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        // ---------- Acciones ----------
        Spacer(Modifier.height(20.dp))
        OutlinedButton(
            onClick = { Avisos.compartirEnlace(context, ruta.contactoTelefono, ruta.contactoNombre, ruta.enlace, ruta.destinoNombre) },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("VOLVER A COMPARTIR EL ENLACE") }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { confirmarSos = true },
            colors = ButtonDefaults.buttonColors(containerColor = Rojo),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text("SOS · PEDIR AYUDA", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { confirmarFin = true },
            enabled = !finalizando,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text(if (finalizando) "FINALIZANDO…" else "FINALIZAR TRAYECTO") }
    }

    // ---------- Diálogo de PIN con cuenta atrás (RF-06) ----------
    if (e.incidencia != null || pinManual) {
        PinDialog(
            tipo = e.incidencia,
            segundos = if (pinManual) null else e.segundosRestantes,
            intentos = e.intentosRestantes,
            onCerrar = if (pinManual) ({ pinManual = false }) else null,
            onConfirmar = { pin, onError ->
                scope.launch {
                    val msg = GestorRuta.verificarPin(pin)
                    if (msg == null) pinManual = false else onError(msg)
                }
            }
        )
    }

    if (confirmarSos) {
        AlertDialog(
            onDismissRequest = { confirmarSos = false },
            title = { Text("¿Pedir ayuda?") },
            text = { Text("Se avisará ahora mismo a ${ruta.contactoNombre ?: "tu contacto"} con tu ubicación.") },
            confirmButton = {
                TextButton(onClick = { GestorRuta.enviarAlerta("SOS"); confirmarSos = false }) {
                    Text("ENVIAR ALERTA", color = Rojo, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmarSos = false }) { Text("Cancelar") } }
        )
    }

    if (confirmarFin) {
        AlertDialog(
            onDismissRequest = { confirmarFin = false },
            title = { Text("Finalizar trayecto") },
            text = { Text("Se dejará de compartir tu ubicación y tu contacto verá que has llegado.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarFin = false
                    finalizando = true
                    scope.launch {
                        val msg = GestorRuta.finalizar()
                        finalizando = false
                        if (msg == null) onFinalizada() else error = msg
                    }
                }) { Text("Finalizar") }
            },
            dismissButton = { TextButton(onClick = { confirmarFin = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PinDialog(
    tipo: String?,
    segundos: Int?,
    intentos: Int?,
    onCerrar: (() -> Unit)?,
    onConfirmar: (String, (String) -> Unit) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var enviando by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onCerrar?.invoke() },
        // Si es una incidencia no se puede cerrar tocando fuera: hay que poner el PIN
        properties = DialogProperties(dismissOnBackPress = onCerrar != null, dismissOnClickOutside = onCerrar != null),
        title = {
            Text(when (tipo) {
                "PARADA" -> "Llevas un rato parada"
                "DESVIO" -> "Te has desviado del camino"
                else -> "Confirma que estás bien"
            })
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (segundos != null) {
                    Text("$segundos", fontSize = 56.sp, fontWeight = FontWeight.Bold,
                        color = if (segundos <= 10) Rojo else Naranja)
                    Text("Si no introduces tu PIN, avisaremos a tu contacto.", textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("PIN de seguridad") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                (error ?: intentos?.let { "Te quedan $it intento(s)" })?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = pin.length == 4 && !enviando,
                onClick = {
                    enviando = true
                    error = null
                    onConfirmar(pin) { msg -> error = msg; pin = ""; enviando = false }
                }
            ) { Text("CONFIRMAR") }
        },
        dismissButton = if (onCerrar != null) {
            { TextButton(onClick = onCerrar) { Text("Cancelar") } }
        } else null
    )
}
