package com.example.esucar.network

import com.example.esucar.model.LoginRequest
import com.example.esucar.model.RegistroRequest
import com.example.esucar.model.AuthResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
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
import com.example.esucar.model.ProgresoUnidadRequest
import com.example.esucar.model.ProgresoUnidadResponse
import retrofit2.http.Headers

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

    @POST("storage/v1/object/{bucket}/{filename}")
    suspend fun subirArchivoStorage(
        @Header("Authorization") token: String?,
        @Header("x-upsert") upsert: String = "true",
        @retrofit2.http.Path("bucket") bucket: String,
        @retrofit2.http.Path(value = "filename", encoded = true) filename: String,
        @Body body: okhttp3.RequestBody
    ): Response<ResponseBody>

    @POST("rest/v1/materiales")
    suspend fun crearMaterialRemoto(
        @Header("Authorization") token: String?,
        @Header("Prefer") prefer: String = "return=representation",
        @Body request: com.example.esucar.model.MaterialRequest
    ): Response<List<com.example.esucar.model.MaterialResponse>>

    @GET("rest/v1/materiales?select=*&order=created_at.desc")
    suspend fun obtenerMaterialesRemotos(
        @Header("Authorization") token: String?
    ): Response<List<com.example.esucar.model.MaterialResponse>>

    @DELETE("rest/v1/materiales")
    suspend fun eliminarMaterialRemoto(
        @Header("Authorization") token: String?,
        @Query("id") id: String          // formato PostgREST: "eq.5"
    ): Response<ResponseBody>

    @GET("rest/v1/asignaturas?select=*&order=semestre.asc")
    suspend fun obtenerAsignaturasRemotas(
        @Header("Authorization") token: String?
    ): Response<List<com.example.esucar.model.AsignaturaResponse>>

    @GET("rest/v1/progreso_estudiante?select=*")
    suspend fun obtenerProgreso(
        @Header("Authorization") token: String?
    ): Response<List<com.example.esucar.model.ProgresoResponse>>

    @POST("rest/v1/progreso_estudiante?on_conflict=estudiante_id,codigo_asignatura")
    suspend fun guardarProgreso(
        @Header("Authorization") token: String?,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @Body request: com.example.esucar.model.ProgresoRequest
    ): Response<ResponseBody>


    @GET("rest/v1/progreso_unidades?select=*")
    suspend fun obtenerProgresoUnidades(
        @Header("Authorization") token: String,
        @Query("codigo_asignatura") codigo: String? = null
    ): Response<List<ProgresoUnidadResponse>>


    @Headers("Prefer: resolution=merge-duplicates")
    @POST("rest/v1/progreso_unidades")
    suspend fun guardarProgresoUnidad(
        @Header("Authorization") token: String,
        @Body request: ProgresoUnidadRequest
    ): Response<Void>

}
