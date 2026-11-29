package com.example.esucar.data

/**
 * Datos del usuario autenticado en la sesión actual. Se pobla al iniciar sesión
 * (RetrofitClient.tokenSesion guarda el token; esto guarda quién es).
 *
 * `id` es el uuid de auth.users devuelto por el perfil remoto — lo necesita
 * ProgresoRepository para asociar el progreso al estudiante correcto. En el
 * fallback de login local (sin conexión) no hay uuid disponible, así que queda
 * en null y el progreso remoto simplemente no se sincroniza hasta la próxima
 * sesión con conexión.
 */
object SesionUsuario {
    var id: String? = null
    var nombre: String? = null
    var rol: String? = null

    fun limpiar() {
        id = null
        nombre = null
        rol = null
    }
}
