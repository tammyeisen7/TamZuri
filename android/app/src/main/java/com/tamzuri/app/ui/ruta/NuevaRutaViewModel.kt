package com.tamzuri.app.ui.ruta

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tamzuri.app.data.*
import com.tamzuri.app.ruta.GestorRuta
import com.tamzuri.app.ruta.Ubicacion
import kotlinx.coroutines.launch

class NuevaRutaViewModel : ViewModel() {

    var contactos by mutableStateOf<List<ContactoResponse>>(emptyList())
        private set
    var contactoSeleccionado by mutableStateOf<ContactoResponse?>(null)

    var textoBusqueda by mutableStateOf("")
    var resultados by mutableStateOf<List<LugarDto>>(emptyList())
        private set
    var destino by mutableStateOf<LugarDto?>(null)

    // Alternativa al buscador (útil en el emulador o sin conexión con OpenStreetMap)
    var modoCoordenadas by mutableStateOf(false)
    var latTexto by mutableStateOf("")
    var lngTexto by mutableStateOf("")

    var cargando by mutableStateOf(false)
        private set
    var buscando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            try {
                contactos = RetrofitClient.api.listarContactos()
                if (contactos.size == 1) contactoSeleccionado = contactos.first()
            } catch (e: Exception) {
                error = e.mensajeError()
            }
        }
    }

    fun recargarContactos() = viewModelScope.launch {
        runCatching { contactos = RetrofitClient.api.listarContactos() }
    }

    fun buscar() {
        if (textoBusqueda.trim().length < 3) {
            error = "Escribe al menos 3 letras para buscar"
            return
        }
        viewModelScope.launch {
            buscando = true
            error = null
            try {
                resultados = RetrofitClient.api.buscarLugares(textoBusqueda.trim())
                if (resultados.isEmpty()) error = "No se ha encontrado esa dirección"
            } catch (e: Exception) {
                error = e.mensajeError()
            } finally {
                buscando = false
            }
        }
    }

    fun elegirDestino(l: LugarDto) {
        destino = l
        resultados = emptyList()
    }

    fun mostrarError(msg: String) {
        error = msg
    }

    /** Destino final: el elegido en el buscador o el escrito a mano en coordenadas. */
    private fun destinoFinal(): LugarDto? {
        if (!modoCoordenadas) return destino
        val lat = latTexto.replace(',', '.').toDoubleOrNull()
        val lng = lngTexto.replace(',', '.').toDoubleOrNull()
        if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return LugarDto("Destino ($lat, $lng)", lat, lng)
    }

    /** Validación en el cliente (el servidor vuelve a validar). */
    fun formularioOk(): Boolean = contactoSeleccionado != null && destinoFinal() != null

    fun iniciar(context: Context, onOk: (RutaResponse) -> Unit) {
        val contacto = contactoSeleccionado ?: return mostrarError("Elige un contacto de confianza")
        val dest = destinoFinal() ?: return mostrarError(
            if (modoCoordenadas) "Coordenadas no válidas" else "Elige un destino")
        viewModelScope.launch {
            cargando = true
            error = null
            try {
                val origen = Ubicacion.actual(context)
                    ?: throw IllegalStateException("No se ha podido obtener tu ubicación. Activa el GPS")
                val ruta = RetrofitClient.api.iniciarRuta(
                    IniciarRutaRequest(contacto.id, origen.latitude, origen.longitude, dest.lat, dest.lng, dest.nombre)
                )
                GestorRuta.empezar(ruta)
                onOk(ruta)
            } catch (e: Exception) {
                error = e.mensajeError()
            } finally {
                cargando = false
            }
        }
    }
}
