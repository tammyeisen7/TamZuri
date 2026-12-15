package com.tamzuri.app.data

import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // ---------- Autenticación ----------
    @POST("api/auth/login")
    suspend fun login(@Body req: LoginRequest): AuthResponse

    @POST("api/auth/registro")
    suspend fun registro(@Body req: RegistroRequest): AuthResponse

    // ---------- Contactos de confianza ----------
    @GET("api/contactos")
    suspend fun listarContactos(): List<ContactoResponse>

    @POST("api/contactos")
    suspend fun crearContacto(@Body req: ContactoRequest): ContactoResponse

    @PUT("api/contactos/{id}")
    suspend fun actualizarContacto(@Path("id") id: Long, @Body req: ContactoRequest): ContactoResponse

    @DELETE("api/contactos/{id}")
    suspend fun borrarContacto(@Path("id") id: Long): Response<Unit>

    // ---------- Rutas ----------
    @POST("api/rutas")
    suspend fun iniciarRuta(@Body req: IniciarRutaRequest): RutaResponse

    /** Devuelve 404 si no hay ninguna ruta en curso (por eso Response<>). */
    @GET("api/rutas/activa")
    suspend fun rutaActiva(): Response<RutaResponse>

    @GET("api/rutas")
    suspend fun historial(@Query("pagina") pagina: Int, @Query("tamano") tamano: Int): PaginaResponse<RutaResponse>

    @POST("api/rutas/{id}/ubicaciones")
    suspend fun enviarUbicacion(@Path("id") id: Long, @Body req: UbicacionRequest): UbicacionResponse

    @POST("api/rutas/{id}/verificar-pin")
    suspend fun verificarPin(@Path("id") id: Long, @Body req: PinRequest): PinResponse

    @POST("api/rutas/{id}/alerta")
    suspend fun enviarAlerta(@Path("id") id: Long, @Body req: AlertaRequest): RutaResponse

    @POST("api/rutas/{id}/finalizar")
    suspend fun finalizarRuta(@Path("id") id: Long): RutaResponse

    // ---------- Buscador de direcciones (OpenStreetMap a través del backend) ----------
    @GET("api/lugares")
    suspend fun buscarLugares(@Query("q") texto: String): List<LugarDto>
}
