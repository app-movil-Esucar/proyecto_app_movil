package com.example.esucar.network

import com.example.esucar.model.LoginRequest
import com.example.esucar.model.RegistroRequest
import com.example.esucar.model.AuthResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import okhttp3.ResponseBody
import retrofit2.http.GET
import com.example.esucar.model.PerfilResponse
import retrofit2.http.Header
import com.example.esucar.model.ConsultaRequest
import com.example.esucar.model.ConsultaResponse
import com.example.esucar.model.MensajeRequest
import retrofit2.http.Query
import com.example.esucar.model.MensajeResponse

interface ApiService {

    @POST("auth/v1/signup")
    suspend fun registrarUsuario(
        @Body request: RegistroRequest
    ): Response<AuthResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<AuthResponse>

    @GET("rest/v1/perfiles?select=id,nombre,rol")
    suspend fun obtenerPerfil(
        @Header("Authorization") token: String
    ): Response<List<PerfilResponse>>

    @GET("auth/v1/health")
    suspend fun comprobarConexion(): Response<ResponseBody>

    @POST("rest/v1/consultas")
    suspend fun crearConsulta(
        @Header("Authorization") token: String,
        @Body request: ConsultaRequest
    ): Response<Void>

    @GET("rest/v1/consultas?select=*&order=created_at.desc")
    suspend fun obtenerConsultas(
        @Header("Authorization") token: String
    ): Response<List<ConsultaResponse>>

    @POST("rest/v1/mensajes_consulta")
    suspend fun enviarMensaje(
        @Header("Authorization") token: String,
        @Body request: MensajeRequest
    ): Response<Void>

    @GET("rest/v1/consultas?select=*")
    suspend fun obtenerConsultaPorId(
        @Header("Authorization") token: String,
        @Query("id") id: String
    ): Response<List<ConsultaResponse>>

    @GET("rest/v1/mensajes_consulta?select=*&order=created_at.asc")
    suspend fun obtenerMensajesConsulta(
        @Header("Authorization") token: String,
        @Query("consulta_id") consultaId: String
    ): Response<List<MensajeResponse>>


}
