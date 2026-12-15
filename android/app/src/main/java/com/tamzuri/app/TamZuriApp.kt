package com.tamzuri.app

import android.app.Application
import com.tamzuri.app.data.SessionManager
import com.tamzuri.app.ruta.Avisos
import com.tamzuri.app.ruta.GestorRuta

/** Se ejecuta una vez al arrancar el proceso: prepara sesión, gestor de ruta y canales de aviso. */
class TamZuriApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionManager.init(this)
        GestorRuta.init(this)
        Avisos.crearCanales(this)
    }
}
