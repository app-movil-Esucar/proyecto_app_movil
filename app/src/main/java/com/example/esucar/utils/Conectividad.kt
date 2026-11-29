package com.example.esucar.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Detección real de conectividad a Internet. Se usa para distinguir "este material
 * no está descargado y además no hay red" (mensaje claro, sin intentar la descarga)
 * de un fallo de red genuino mientras sí hay conexión (donde sí vale la pena
 * reintentar). Requiere el permiso ACCESS_NETWORK_STATE declarado en el manifest.
 */
object Conectividad {
    fun hayConexion(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val red = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(red) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
