package com.example.esucar.data

import android.content.Context
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.model.Asignatura
import com.example.esucar.network.RetrofitClient
import com.example.esucar.utils.Conectividad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sincroniza el catálogo de asignaturas desde Supabase hacia la base local.
 *
 * Reemplaza el bloque de sincronización que antes estaba embebido en
 * MisAsignaturas.kt. Lo usan también MiProgreso (Fase 3) y PublicarMaterial
 * (Fase 7), para que el catálogo de asignaturas sea el mismo en toda la app
 * y no dependa de qué pantalla se haya abierto primero.
 */
object AsignaturaRepository {

    suspend fun sincronizarAsignaturas(context: Context, db: DatabaseHelper): Result<Int> =
        withContext(Dispatchers.IO) {
            if (!Conectividad.hayConexion(context)) {
                return@withContext Result.failure(Exception("Sin conexión a Internet"))
            }
            try {
                val tokenAuth = RetrofitClient.tokenSesion ?: RetrofitClient.API_KEY
                val respuesta = RetrofitClient.apiService.obtenerAsignaturasRemotas("Bearer $tokenAuth")

                if (!respuesta.isSuccessful) {
                    val err = respuesta.errorBody()?.string() ?: ""
                    android.util.Log.e("ESUCAR_DB", "Error HTTP ${respuesta.code()} al consultar asignaturas remotas: $err")
                    return@withContext Result.failure(
                        Exception("HTTP ${respuesta.code()} al sincronizar asignaturas: ${err.take(120)}")
                    )
                }

                val remotos = respuesta.body() ?: emptyList()
                for (asig in remotos) {
                    db.insertarAsignatura(
                        Asignatura(
                            codigo = asig.codigo,
                            nombre = asig.nombre,
                            area = asig.area,
                            docente = asig.docente,
                            semestre = asig.semestre,
                            totalUnidades = asig.total_unidades,
                            unidadesCompletadas = asig.unidades_completadas,
                            progreso = asig.progreso
                        )
                    )
                }
                Result.success(remotos.size)
            } catch (e: Exception) {
                android.util.Log.e("ESUCAR_DB", "Excepción al consultar asignaturas remotas", e)
                Result.failure(e)
            }
        }
}
