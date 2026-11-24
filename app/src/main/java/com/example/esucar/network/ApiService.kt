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
}
