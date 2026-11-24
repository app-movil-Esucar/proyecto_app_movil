package com.example.esucar.model

data class LoginRequest(
    val email: String,
    val password: String
)

data class DatosRegistro(
    val nombre: String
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

