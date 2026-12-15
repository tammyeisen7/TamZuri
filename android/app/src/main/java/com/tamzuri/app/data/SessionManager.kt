package com.tamzuri.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Guarda la sesión (token JWT y nombre) en SharedPreferences para que:
 *  - no haya que iniciar sesión cada vez que se abre la app, y
 *  - el servicio de GPS pueda seguir enviando posiciones aunque se cierre la pantalla.
 */
object SessionManager {
    private const val PREFS = "tamzuri_sesion"
    private var prefs: SharedPreferences? = null

    var token: String? = null
        private set
    var nombre: String? = null
        private set

    /** Se pone a true cuando el servidor responde 401 (token caducado o cuenta desactivada). */
    private val _sesionCaducada = MutableStateFlow(false)
    val sesionCaducada: StateFlow<Boolean> = _sesionCaducada

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        token = prefs?.getString("token", null)
        nombre = prefs?.getString("nombre", null)
    }

    fun guardar(r: AuthResponse) {
        token = r.token
        nombre = r.nombre
        _sesionCaducada.value = false
        prefs?.edit()?.putString("token", r.token)?.putString("nombre", r.nombre)?.apply()
    }

    fun cerrar() {
        token = null
        nombre = null
        prefs?.edit()?.clear()?.apply()
    }

    fun marcarCaducada() {
        if (token != null) {
            cerrar()
            _sesionCaducada.value = true
        }
    }

    fun haVistoCaducidad() {
        _sesionCaducada.value = false
    }
}
