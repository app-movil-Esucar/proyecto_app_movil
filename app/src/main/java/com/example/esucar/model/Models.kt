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

data class MaterialRequest(
    val codigo_asignatura: String,
    val unidad: String,
    val nombre: String,
    val tipo: String = "PDF",
    val url_remota: String = ""
)

data class MaterialResponse(
    val id: Long = 0,
    val codigo_asignatura: String = "",
    val unidad: String = "",
    val nombre: String = "",
    val tipo: String? = "PDF",
    val estado: String? = "Pendiente",
    val url_remota: String? = "",
    val created_at: String? = ""
)

data class AsignaturaResponse(
    val codigo: String = "",
    val nombre: String = "",
    val area: String = "",
    val docente: String = "",
    val semestre: Int = 1,
    val total_unidades: Int = 4,
    val unidades_completadas: Int = 0,
    val progreso: Int = 0
)

data class ProgresoRequest(
    val estudiante_id: String,
    val codigo_asignatura: String,
    val materiales_leidos: Int,
    val total_materiales: Int,
    val porcentaje: Int
)

data class ProgresoResponse(
    val codigo_asignatura: String = "",
    val materiales_leidos: Int = 0,
    val total_materiales: Int = 0,
    val porcentaje: Int = 0
)


data class ProgresoUnidadRequest(
    val estudiante_id: String,
    val codigo_asignatura: String,
    val numero_unidad: Int,
    val completada: Boolean
)

data class ProgresoUnidadResponse(
    val estudiante_id: String,
    val codigo_asignatura: String,
    val numero_unidad: Int,
    val completada: Boolean
)





