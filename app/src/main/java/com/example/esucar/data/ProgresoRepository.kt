package com.example.esucar.data

import android.content.Context
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.model.ProgresoRequest
import com.example.esucar.model.ProgresoResponse
import com.example.esucar.network.RetrofitClient
import com.example.esucar.utils.Conectividad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Progreso real del estudiante, calculado a partir de los materiales marcados como
 * "Leído" en SQLite y sincronizado con la tabla `progreso_estudiante` de Supabase
 * (aislada por usuario mediante RLS: ver Fase 0 del plan de brechas de la pauta).
 *
 * Reemplaza los valores fijos que tenía ui/screen/MiProgreso.kt.
 */
object ProgresoRepository {

    /**
     * Recalcula el progreso de [codigoAsignatura] a partir de SQLite y lo sube a Supabase
     * por upsert (POST con on_conflict=estudiante_id,codigo_asignatura). Si no hay sesión
     * (SesionUsuario.id es null, p. ej. login en modo offline) o no hay conexión, devuelve
     * Result.failure sin lanzar excepción: el progreso local queda igual de correcto y se
     * reintenta la subida la próxima vez que se sincronice.
     */
    suspend fun recalcularYSubir(context: Context, db: DatabaseHelper, codigoAsignatura: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val estudianteId = SesionUsuario.id
                ?: return@withContext Result.failure(Exception("Sin sesión remota activa"))
            if (!Conectividad.hayConexion(context)) {
                return@withContext Result.failure(Exception("Sin conexión a Internet"))
            }

            try {
                val materiales = db.obtenerMaterialesPorAsignatura(codigoAsignatura)
                val total = materiales.size
                val leidos = materiales.count { it.estado == "Leído" || it.estado == "Revisado" }
                val porcentaje = if (total == 0) 0 else leidos * 100 / total

                val tokenAuth = RetrofitClient.tokenSesion ?: RetrofitClient.API_KEY
                val respuesta = RetrofitClient.apiService.guardarProgreso(
                    token = "Bearer $tokenAuth",
                    request = ProgresoRequest(
                        estudiante_id = estudianteId,
                        codigo_asignatura = codigoAsignatura,
                        materiales_leidos = leidos,
                        total_materiales = total,
                        porcentaje = porcentaje
                    )
                )

                if (!respuesta.isSuccessful) {
                    val err = respuesta.errorBody()?.string() ?: ""
                    android.util.Log.e("ESUCAR_PROGRESO", "Error HTTP ${respuesta.code()} al guardar progreso: $err")
                    return@withContext Result.failure(Exception("HTTP ${respuesta.code()}: ${err.take(120)}"))
                }
                Result.success(Unit)
            } catch (e: Exception) {
                android.util.Log.e("ESUCAR_PROGRESO", "Excepción al guardar progreso", e)
                Result.failure(e)
            }
        }

    /**
     * Progreso remoto del estudiante actual, indexado por código de asignatura.
     */
    suspend fun obtenerProgresoRemoto(context: Context): Result<Map<String, ProgresoResponse>> =
        withContext(Dispatchers.IO) {
            if (!Conectividad.hayConexion(context)) {
                return@withContext Result.failure(Exception("Sin conexión a Internet"))
            }
            try {
                val tokenAuth = RetrofitClient.tokenSesion ?: RetrofitClient.API_KEY
                val respuesta = RetrofitClient.apiService.obtenerProgreso("Bearer $tokenAuth")
                if (!respuesta.isSuccessful) {
                    val err = respuesta.errorBody()?.string() ?: ""
                    return@withContext Result.failure(Exception("HTTP ${respuesta.code()}: ${err.take(120)}"))
                }
                val lista = respuesta.body() ?: emptyList()
                Result.success(lista.associateBy { it.codigo_asignatura })
            } catch (e: Exception) {
                android.util.Log.e("ESUCAR_PROGRESO", "Excepción al consultar progreso remoto", e)
                Result.failure(e)
            }
        }

    /**
     * Recalcula y sube el progreso de todas las asignaturas del catálogo local. Se invoca
     * al abrir la pestaña de Progreso para recuperar lo que haya quedado pendiente de subir
     * mientras el dispositivo estuvo sin conexión.
     */
    suspend fun sincronizarTodo(context: Context, db: DatabaseHelper) = withContext(Dispatchers.IO) {
        for (asignatura in db.obtenerAsignaturas()) {
            recalcularYSubir(context, db, asignatura.codigo)
        }
    }
}
