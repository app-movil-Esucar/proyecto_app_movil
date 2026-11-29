package com.example.esucar.data

import android.content.Context
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.network.RetrofitClient
import com.example.esucar.utils.Conectividad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sincroniza el catálogo de materiales desde Supabase hacia la base local.
 *
 * Reemplaza el bloque de sincronización que estaba duplicado casi literalmente
 * en DetallesAsignatura.kt y MaterialesPorUnidad.kt.
 */
object MaterialRepository {

    /**
     * Descarga el catálogo remoto de materiales y lo fusiona en la base local:
     * inserta los que no existen (deduplicando por asignatura+unidad+nombre) y
     * actualiza la url_remota de los que ya existían, sin tocar su estado de
     * descarga local.
     *
     * @return Result.success con la cantidad de materiales procesados para [codigo],
     *         o Result.failure con el motivo (código HTTP o excepción) si la
     *         sincronización no pudo completarse.
     */
    suspend fun sincronizarMateriales(context: Context, db: DatabaseHelper, codigo: String): Result<Int> =
        withContext(Dispatchers.IO) {
            if (!Conectividad.hayConexion(context)) {
                return@withContext Result.failure(Exception("Sin conexión a Internet"))
            }
            try {
                val tokenAuth = RetrofitClient.tokenSesion ?: RetrofitClient.API_KEY
                val respuesta = RetrofitClient.apiService.obtenerMaterialesRemotos("Bearer $tokenAuth")

                if (!respuesta.isSuccessful) {
                    val err = respuesta.errorBody()?.string() ?: ""
                    android.util.Log.e("ESUCAR_DB", "Error HTTP ${respuesta.code()} al consultar materiales remotos: $err")
                    return@withContext Result.failure(
                        Exception("HTTP ${respuesta.code()} al sincronizar materiales: ${err.take(120)}")
                    )
                }

                val remotos = respuesta.body() ?: emptyList()
                android.util.Log.d("ESUCAR_DB", "Se obtuvieron ${remotos.size} materiales desde Supabase PostgreSQL")

                var procesados = 0
                for (mat in remotos) {
                    val url = mat.url_remota ?: ""
                    val tipoMat = mat.tipo ?: "PDF"
                    val esMismaAsignatura = codigo.isBlank() || mat.codigo_asignatura.equals(codigo, ignoreCase = true)
                    if (!esMismaAsignatura) continue

                    val id = db.insertarMaterial(mat.codigo_asignatura, mat.unidad, mat.nombre, tipoMat, url, mat.id.toInt())
                    if (url.isNotBlank() && id > 0) {
                        db.actualizarUrlRemota(id, url)
                    }
                    procesados++
                }

                Result.success(procesados)
            } catch (e: Exception) {
                android.util.Log.e("ESUCAR_DB", "Excepción al consultar materiales remotos", e)
                Result.failure(e)
            }
        }
}
