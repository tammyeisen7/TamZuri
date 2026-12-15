package com.tamzuri.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tamzuri.app.data.SessionManager
import com.tamzuri.app.ruta.GestorRuta

@Composable
fun HomeScreen(
    onIrAContactos: () -> Unit,
    onIniciarRuta: () -> Unit,
    onVerRutaActiva: () -> Unit,
    onHistorial: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    val estado by GestorRuta.estado.collectAsState()
    var comprobando by remember { mutableStateOf(true) }

    // Al entrar se pregunta al servidor si hay un trayecto a medias (p. ej. tras cerrar la app)
    LaunchedEffect(Unit) {
        runCatching { GestorRuta.recuperar() }
        comprobando = false
    }
    val enCurso = estado.ruta != null && estado.estado != "FINALIZADA"

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Hola, ${SessionManager.nombre ?: ""} 👋", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(32.dp))

        if (enCurso) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (estado.estado == "ALERTA") MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Tienes un trayecto en curso", fontWeight = FontWeight.Bold)
                    Text("Hacia ${estado.ruta?.destinoNombre ?: "tu destino"}")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onVerRutaActiva, modifier = Modifier.fillMaxWidth()) { Text("VER TRAYECTO") }
                }
            }
            Spacer(Modifier.height(16.dp))
        } else {
            Button(
                onClick = onIniciarRuta,
                enabled = !comprobando,
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text("INICIAR RUTA")
            }
            Spacer(Modifier.height(12.dp))
        }

        OutlinedButton(onClick = onIrAContactos, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("MIS CONTACTOS DE CONFIANZA")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onHistorial, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("MIS TRAYECTOS")
        }
        Spacer(Modifier.height(32.dp))
        TextButton(onClick = onCerrarSesion) { Text("Cerrar sesión") }
    }
}
