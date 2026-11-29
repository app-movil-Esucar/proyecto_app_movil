package com.example.esucar.ui.navegacion

import androidx.navigation.NavController

/**
 * Navega a una pestaña de la barra inferior con el patrón estándar de
 * bottom-navigation: evita apilar una entrada por cada toque (lo que hacía que
 * el botón Atrás recorriera todo el historial de pestañas en vez de salir de
 * la app), y conserva el estado de cada pestaña al volver a ella.
 */
fun NavController.navegarATab(ruta: String, rutaInicio: String) {
    if (currentDestination?.route == ruta) return

    if (ruta == rutaInicio) {
        // Volver a la pestaña raíz (Inicio): hacer popUpTo(rutaInicio) y a la vez
        // navigate(rutaInicio) al MISMO destino es una combinación ambigua en
        // Navigation-Compose que puede dejar la pantalla visible sin cambiar aunque
        // el back stack sí se haya actualizado. Un popBackStack directo a esa ruta
        // no tiene esa ambigüedad: siempre dejará "rutaInicio" como destino actual.
        val volvio = popBackStack(rutaInicio, inclusive = false)
        if (!volvio) {
            // La ruta raíz no estaba en el back stack (caso límite): navegar igual.
            navigate(rutaInicio) { launchSingleTop = true }
        }
        return
    }

    navigate(ruta) {
        popUpTo(rutaInicio) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
