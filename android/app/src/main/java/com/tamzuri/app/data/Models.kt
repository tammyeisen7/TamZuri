package com.tamzuri.app.data

// ---------- Autenticación ----------
data class LoginRequest(val email: String, val password: String)

data class RegistroRequest(
    val nombre: String,
    val email: String,
    val password: String,
    val pin: String,
    val telefono: String
)

data class AuthResponse(val token: String, val id: Long, val nombre: String, val email: String, val rol: String?)

// ---------- Contactos ----------
data class ContactoRequest(val nombre: String, val telefono: String)

data class ContactoResponse(val id: Long, val nombre: String, val telefono: String)

// ---------- Rutas ----------
data class IniciarRutaRequest(
    val contactoId: Long,
    val origenLat: Double,
    val origenLng: Double,
    val destinoLat: Double,
    val destinoLng: Double,
    val destinoNombre: String?
)

data class RutaResponse(
    val id: Long,
    val tokenSeguimiento: String,
    val enlace: String,
    val estado: String,              // ACTIVA, INCIDENCIA, ALERTA, FINALIZADA
    val contactoId: Long?,
    val contactoNombre: String?,
    val contactoTelefono: String?,
    val origenLat: Double,
    val origenLng: Double,
    val destinoLat: Double,
    val destinoLng: Double,
    val destinoNombre: String?,
    val fechaInicio: String?,
    val fechaFin: String?,
    val distanciaRecorrida: Double?,
    val incidenciaPendiente: String?, // PARADA / DESVIO si hay que pedir el PIN
    val segundosCuentaAtras: Int
)

data class UbicacionRequest(val latitud: Double, val longitud: Double, val precision: Double?)

data class UbicacionResponse(
    val estadoRuta: String,
    val incidencia: String?,
    val segundosCuentaAtras: Int,
    val distanciaDestino: Double,
    val llegada: Boolean
)

data class PinRequest(val pin: String)

data class PinResponse(val correcto: Boolean, val alertaEnviada: Boolean, val intentosRestantes: Int, val estadoRuta: String)

data class AlertaRequest(val tipo: String, val latitud: Double?, val longitud: Double?)

data class LugarDto(val nombre: String, val lat: Double, val lng: Double)

data class PaginaResponse<T>(
    val contenido: List<T>,
    val pagina: Int,
    val tamano: Int,
    val totalElementos: Long,
    val totalPaginas: Int
)
