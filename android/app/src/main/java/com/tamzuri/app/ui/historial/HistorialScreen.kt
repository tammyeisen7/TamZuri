package com.tamzuri.app.ui.historial

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tamzuri.app.data.RutaResponse
import com.tamzuri.app.ruta.GestorRuta

@Composable
fun HistorialScreen(onVolver: () -> Unit, vm: HistorialViewModel = viewModel()) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onVolver) { Text("← Volver") }
            Spacer(Modifier.width(8.dp))
            Text("Mis trayectos", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(12.dp))

        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        if (vm.rutas.isEmpty() && !vm.cargando) {
            Text("Todavía no has hecho ningún trayecto.")
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.rutas, key = { it.id }) { r -> TarjetaRuta(r) }
            item {
                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    when {
                        vm.cargando -> CircularProgressIndicator()
                        vm.hayMas -> OutlinedButton(onClick = { vm.cargarMas() }) { Text("Cargar más") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaRuta(r: RutaResponse) {
    val (texto, color) = when (r.estado) {
        "FINALIZADA" -> "Finalizado" to Color(0xFF2E7D32)
        "ALERTA" -> "Alerta" to Color(0xFFC62828)
        "INCIDENCIA" -> "Comprobando" to Color(0xFFEF6C00)
        else -> "En curso" to Color(0xFF6A2C91)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.destinoNombre ?: "Destino", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(texto, color = color, fontWeight = FontWeight.SemiBold)
            }
            Text(formatearFecha(r.fechaInicio) + (r.fechaFin?.let { " → " + formatearHora(it) } ?: ""),
                style = MaterialTheme.typography.bodySmall)
            Text("Con ${r.contactoNombre ?: "contacto eliminado"} · ${GestorRuta.formatearMetros(r.distanciaRecorrida)}",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** "2026-12-14T22:10:05.123" -> "14/12/2026 22:10" (sin librerías extra). */
private fun formatearFecha(iso: String?): String {
    if (iso == null || iso.length < 16) return "—"
    return "${iso.substring(8, 10)}/${iso.substring(5, 7)}/${iso.substring(0, 4)} ${iso.substring(11, 16)}"
}

private fun formatearHora(iso: String): String = if (iso.length >= 16) iso.substring(11, 16) else ""
