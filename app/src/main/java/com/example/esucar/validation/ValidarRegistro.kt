package com.example.esucar.validation

import android.util.Patterns

data class ErroresRegistro(
    val nombre: String = "",
    val correo: String = "",
    val contrasena: String = "",
    val confirmarContrasena: String = ""
) {
    fun esValido(): Boolean {
        return nombre.isEmpty() &&
                correo.isEmpty() &&
                contrasena.isEmpty() &&
                confirmarContrasena.isEmpty()
    }
}

fun validarRegistro(
    nombre: String,
    correo: String,
    contrasena: String,
    confirmarContrasena: String,
    tipoUsuario: String
): ErroresRegistro {

    val errorNombre = when {
        nombre.isBlank() -> "Ingresa tu nombre"
        else -> ""
    }

    val correoLimpio = correo.trim().lowercase()
    val errorCorreo = when {
        correoLimpio.isBlank() ->
            "Ingresa tu correo electrónico"
        !Patterns.EMAIL_ADDRESS.matcher(correoLimpio).matches() ->
            "Ingresa un correo electrónico válido"
        tipoUsuario == "Estudiante" &&
                !correoLimpio.matches(
                    Regex("^[a-z0-9._-]+\\.estudiante@esucar\\.cl$")
                ) ->
            "Utiliza nombre.estudiante@esucar.cl"
        tipoUsuario == "Docente" &&
                !correoLimpio.matches(
                    Regex("^[a-z0-9._-]+\\.docente@esucar\\.cl$")
                ) ->
            "Utiliza nombre.docente@esucar.cl"
        else -> ""
    }

    val errorContrasena = when {
        contrasena.isBlank() -> "Ingresa una contraseña"
        contrasena.length < 8 ->
            "La contraseña debe tener al menos 8 caracteres"
        else -> ""
    }

    val errorConfirmacion = when {
        confirmarContrasena.isBlank() -> "Confirma tu contraseña"
        contrasena != confirmarContrasena ->
            "Las contraseñas no coinciden"
        else -> ""
    }

    return ErroresRegistro(
        nombre = errorNombre,
        correo = errorCorreo,
        contrasena = errorContrasena,
        confirmarContrasena = errorConfirmacion
    )
}


