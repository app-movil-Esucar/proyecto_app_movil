package com.example.esucar.model

data class LoginRequest(
    val email: String,
    val password: String
)

data class DatosRegistro(
    val nombre: String,
    val tipo_solicitado: String = "Estudiante"
)

data class RegistroRequest(
    val email: String,
    val password: String,
    val data: DatosRegistro
)

data class AuthResponse(
    val access_token: String? = null,
    val refresh_token: String? = null,
    val expires_in: Long? = null
)

data class PerfilResponse(
    val id: String,
    val nombre: String,
    val rol: String
)

data class ConsultaRequest(
    val codigo_asignatura: String,
    val asignatura: String,
    val unidad: String?,
    val material: String?,
    val asunto: String,
    val mensaje: String
)

data class ConsultaResponse(
    val id: String,
    val codigo_asignatura: String,
    val asignatura: String,
    val unidad: String?,
    val material: String?,
    val asunto: String,
    val mensaje: String,
    val estado: String,
    val created_at: String
)

data class MensajeRequest(
    val consulta_id: String,
    val contenido: String
)

data class MensajeResponse(
    val id: String,
    val consulta_id: String,
    val autor_id: String,
    val contenido: String,
    val created_at: String
)




