package com.tamzuri.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tamzuri.app.data.SessionManager
import com.tamzuri.app.ruta.GestorRuta
import com.tamzuri.app.ui.auth.LoginScreen
import com.tamzuri.app.ui.auth.RegistroScreen
import com.tamzuri.app.ui.contactos.ContactosScreen
import com.tamzuri.app.ui.historial.HistorialScreen
import com.tamzuri.app.ui.home.HomeScreen
import com.tamzuri.app.ui.ruta.NuevaRutaScreen
import com.tamzuri.app.ui.ruta.RutaActivaScreen
import com.tamzuri.app.ui.theme.TamZuriTheme

class MainActivity : ComponentActivity() {

    companion object {
        /** La notificación de incidencia abre la app con este extra para ir directa al PIN. */
        const val EXTRA_ABRIR_RUTA = "abrir_ruta"
    }

    private val abrirRuta = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        abrirRuta.value = intent?.getBooleanExtra(EXTRA_ABRIR_RUTA, false) == true
        setContent {
            TamZuriTheme {
                val snackbar = remember { SnackbarHostState() }
                Scaffold(modifier = Modifier.fillMaxSize(), snackbarHost = { SnackbarHost(snackbar) }) { padding ->
                    AppNavegacion(Modifier.padding(padding), abrirRuta, snackbar)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_ABRIR_RUTA, false)) abrirRuta.value = true
    }
}

@Composable
fun AppNavegacion(modifier: Modifier = Modifier, abrirRuta: MutableState<Boolean>, snackbar: SnackbarHostState) {
    val nav = rememberNavController()
    // Se calcula una sola vez: si cambiara, NavHost reconstruiría el grafo y perdería la navegación
    val inicio = remember { if (SessionManager.token != null) "home" else "login" }
    val caducada by SessionManager.sesionCaducada.collectAsState()

    // Token caducado o cuenta desactivada: se vuelve al login
    LaunchedEffect(caducada) {
        if (caducada) {
            GestorRuta.limpiar()
            nav.navigate("login") { popUpTo(0) }
            snackbar.showSnackbar("Tu sesión ha caducado. Vuelve a iniciar sesión.")
            SessionManager.haVistoCaducidad()
        }
    }
    // Pulsar la notificación de incidencia lleva directamente a la ruta activa
    LaunchedEffect(abrirRuta.value) {
        if (abrirRuta.value && SessionManager.token != null) {
            nav.irARutaActiva()
            abrirRuta.value = false
        }
    }

    NavHost(navController = nav, startDestination = inicio, modifier = modifier) {
        composable("login") {
            LoginScreen(
                onLoginOk = { nav.navigate("home") { popUpTo("login") { inclusive = true } } },
                onIrARegistro = { nav.navigate("registro") }
            )
        }
        composable("registro") {
            RegistroScreen(
                onRegistroOk = { nav.navigate("home") { popUpTo("login") { inclusive = true } } },
                onVolver = { nav.popBackStack() }
            )
        }
        composable("home") {
            HomeScreen(
                onIrAContactos = { nav.navigate("contactos") },
                onIniciarRuta = { nav.navigate("nueva_ruta") },
                onVerRutaActiva = { nav.irARutaActiva() },
                onHistorial = { nav.navigate("historial") },
                onCerrarSesion = {
                    GestorRuta.limpiar()
                    SessionManager.cerrar()
                    nav.navigate("login") { popUpTo("home") { inclusive = true } }
                }
            )
        }
        composable("contactos") {
            ContactosScreen(onVolver = { nav.popBackStack() })
        }
        composable("nueva_ruta") {
            NuevaRutaScreen(
                onVolver = { nav.popBackStack() },
                onIrAContactos = { nav.navigate("contactos") },
                onRutaIniciada = {
                    nav.navigate("ruta_activa") { popUpTo("home") }
                }
            )
        }
        composable("ruta_activa") {
            RutaActivaScreen(
                onVolver = { nav.popBackStack("home", inclusive = false) },
                onFinalizada = { nav.navigate("home") { popUpTo("home") { inclusive = true } } }
            )
        }
        composable("historial") {
            HistorialScreen(onVolver = { nav.popBackStack() })
        }
    }
}

private fun NavHostController.irARutaActiva() {
    navigate("ruta_activa") {
        popUpTo("home")
        launchSingleTop = true
    }
}
