package com.tamzuri.app.ui.ruta

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tamzuri.app.ruta.Avisos

@Composable
fun NuevaRutaScreen(
    onVolver: () -> Unit,
    onIrAContactos: () -> Unit,
    onRutaIniciada: () -> Unit,
    vm: NuevaRutaViewModel = viewModel()
) {
    val context = LocalContext.current

    // Permisos: ubicación (obligatorio), notificaciones (Android 13+) y SMS (opcional, para la alerta)
    val permisos = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        add(Manifest.permission.SEND_SMS)
    }.toTypedArray()

    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        val ubicacionOk = r[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                r[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!ubicacionOk) {
            vm.mostrarError("TamZuri necesita tu ubicación para acompañarte")
        } else {
            vm.iniciar(context) { ruta ->
                // RF-02: se abre WhatsApp con el enlace para el contacto
                Avisos.compartirEnlace(context, ruta.contactoTelefono, ruta.contactoNombre, ruta.enlace, ruta.destinoNombre)
                onRutaIniciada()
            }
        }
    }

    // Al volver de la pantalla de contactos, se recarga la lista
    LaunchedEffect(Unit) { vm.recargarContactos() }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onVolver) { Text("← Volver") }
            Spacer(Modifier.width(8.dp))
            Text("Nuevo trayecto", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(12.dp))

        // ---------- 1. Contacto ----------
        Text("1. ¿Quién te acompaña?", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (vm.contactos.isEmpty()) {
            Text("Aún no tienes contactos de confianza.")
            TextButton(onClick = onIrAContactos) { Text("Añadir un contacto") }
        } else {
            vm.contactos.forEach { c ->
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(selected = vm.contactoSeleccionado?.id == c.id,
                            onClick = { vm.contactoSeleccionado = c })
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = vm.contactoSeleccionado?.id == c.id, onClick = { vm.contactoSeleccionado = c })
                    Column {
                        Text(c.nombre, fontWeight = FontWeight.SemiBold)
                        Text(c.telefono, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---------- 2. Destino ----------
        Text("2. ¿A dónde vas?", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        if (!vm.modoCoordenadas) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = vm.textoBusqueda, onValueChange = { vm.textoBusqueda = it },
                    label = { Text("Dirección o lugar") }, singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { vm.buscar() }, enabled = !vm.buscando) {
                    if (vm.buscando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Buscar")
                }
            }
            vm.resultados.forEach { l ->
                Text(
                    l.nombre, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().clickable { vm.elegirDestino(l) }.padding(vertical = 10.dp)
                )
                HorizontalDivider()
            }
            vm.destino?.let {
                Spacer(Modifier.height(8.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text("📍 ${it.nombre}", Modifier.padding(12.dp))
                }
            }
        } else {
            Row {
                OutlinedTextField(vm.latTexto, { vm.latTexto = it }, label = { Text("Latitud") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(vm.lngTexto, { vm.lngTexto = it }, label = { Text("Longitud") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
        }
        TextButton(onClick = { vm.modoCoordenadas = !vm.modoCoordenadas }) {
            Text(if (vm.modoCoordenadas) "Buscar por dirección" else "Introducir coordenadas a mano")
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "La salida será tu ubicación actual. Tu contacto recibirá un enlace para ver el trayecto en directo.",
            style = MaterialTheme.typography.bodySmall
        )

        vm.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { lanzador.launch(permisos) },
            enabled = !vm.cargando && vm.formularioOk(),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            if (vm.cargando) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text("EMPEZAR Y COMPARTIR ENLACE")
        }
    }
}
