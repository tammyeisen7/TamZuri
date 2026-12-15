package com.tamzuri.app.ui.historial

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tamzuri.app.data.RetrofitClient
import com.tamzuri.app.data.RutaResponse
import com.tamzuri.app.data.mensajeError
import kotlinx.coroutines.launch

/** Historial de trayectos con paginación (10 por página, botón "Cargar más"). */
class HistorialViewModel : ViewModel() {

    private val tamano = 10
    private var pagina = 0
    private var totalPaginas = 1

    var rutas by mutableStateOf<List<RutaResponse>>(emptyList())
        private set
    var cargando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    val hayMas get() = pagina < totalPaginas

    init {
        cargarMas()
    }

    fun cargarMas() {
        if (cargando || !hayMas) return
        viewModelScope.launch {
            cargando = true
            error = null
            try {
                val p = RetrofitClient.api.historial(pagina, tamano)
                rutas = rutas + p.contenido
                totalPaginas = p.totalPaginas
                pagina++
            } catch (e: Exception) {
                error = e.mensajeError()
            } finally {
                cargando = false
            }
        }
    }
}
