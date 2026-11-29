package com.example.esucar.utils

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object FileDownloader {

    /**
     * Resultado tipado de una descarga: evita que un fallo de red termine
     * devolviendo silenciosamente el PDF de respaldo como si fuera el real.
     */
    sealed class ResultadoDescarga {
        data class Exito(val archivo: File, val desdeCache: Boolean) : ResultadoDescarga()
        data object SinUrlRemota : ResultadoDescarga()
        data class ErrorRed(val motivo: String, val codigoHttp: Int? = null) : ResultadoDescarga()
    }

    private val client: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Comprueba que un archivo sea realmente un PDF leyendo su firma (`%PDF`),
     * en lugar de inferirlo por tamaño (criterio que resultó en falsos positivos
     * con el PDF de respaldo generado localmente).
     */
    fun esPdfValido(archivo: File): Boolean {
        if (!archivo.exists() || archivo.length() < 5) return false
        return try {
            archivo.inputStream().use { input ->
                val cabecera = ByteArray(5)
                val leidos = input.read(cabecera)
                leidos == 5 && cabecera.decodeToString() == "%PDF-"
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun hashCorto(texto: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(texto.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(8)
    }

    private fun archivoCache(context: Context, materialId: Int, urlRemota: String): File {
        val carpeta = File(context.filesDir, "materiales").apply {
            if (!exists()) mkdirs()
        }
        val clave = if (urlRemota.isNotBlank()) hashCorto(urlRemota) else "sin_url"
        return File(carpeta, "mat_${materialId}_$clave.pdf")
    }

    /**
     * Descarga el PDF real desde Supabase Storage, cacheándolo en disco con una clave
     * estable derivada del id del material y la URL de origen. Si la URL cambia, la
     * clave cambia y se vuelve a descargar automáticamente.
     *
     * No genera documentos de respaldo ante error: ese comportamiento ocultaba fallos
     * de red (ver [generarPdfPlaceholder] para los materiales de demostración).
     */
    suspend fun descargarArchivo(
        context: Context,
        materialId: Int,
        urlRemota: String
    ): ResultadoDescarga = withContext(Dispatchers.IO) {
        if (urlRemota.isBlank() || !(urlRemota.startsWith("http://") || urlRemota.startsWith("https://"))) {
            return@withContext ResultadoDescarga.SinUrlRemota
        }

        val archivoLocal = archivoCache(context, materialId, urlRemota)

        if (esPdfValido(archivoLocal)) {
            android.util.Log.d("ESUCAR_DOWNLOAD", "Usando caché válida: ${archivoLocal.absolutePath} (${archivoLocal.length()} bytes)")
            return@withContext ResultadoDescarga.Exito(archivoLocal, desdeCache = true)
        }
        // Si existía pero no era un PDF válido (descarga previa corrupta/incompleta), se descarta.
        if (archivoLocal.exists()) archivoLocal.delete()

        val archivoTmp = File(archivoLocal.parentFile, "${archivoLocal.name}.tmp")
        try {
            android.util.Log.d("ESUCAR_DOWNLOAD", "Iniciando descarga OkHttp desde Supabase: $urlRemota")

            val requestBuilder = okhttp3.Request.Builder().url(urlRemota)
            if (!urlRemota.contains("/object/public/")) {
                requestBuilder.addHeader("apikey", com.example.esucar.network.RetrofitClient.API_KEY)
            }

            val response = client.newCall(requestBuilder.build()).execute()
            response.use {
                if (!it.isSuccessful || it.body() == null) {
                    val errText = it.body()?.string()?.take(200) ?: ""
                    android.util.Log.e("ESUCAR_DOWNLOAD", "HTTP ${it.code()} al descargar de $urlRemota : $errText")
                    return@withContext ResultadoDescarga.ErrorRed(
                        motivo = errText.ifBlank { "Respuesta HTTP ${it.code()}" },
                        codigoHttp = it.code()
                    )
                }

                it.body()!!.byteStream().use { input ->
                    FileOutputStream(archivoTmp).use { output ->
                        input.copyTo(output)
                    }
                }
            }

            if (!esPdfValido(archivoTmp)) {
                archivoTmp.delete()
                android.util.Log.e("ESUCAR_DOWNLOAD", "El contenido descargado no es un PDF válido: $urlRemota")
                return@withContext ResultadoDescarga.ErrorRed("El archivo descargado no es un PDF válido")
            }

            // Escritura atómica: solo se reemplaza la caché cuando ya se confirmó un PDF completo y válido.
            if (archivoLocal.exists()) archivoLocal.delete()
            if (!archivoTmp.renameTo(archivoLocal)) {
                archivoTmp.copyTo(archivoLocal, overwrite = true)
                archivoTmp.delete()
            }

            android.util.Log.d("ESUCAR_DOWNLOAD", "¡Descarga de PDF REAL EXITOSA! Tamaño: ${archivoLocal.length()} bytes")
            ResultadoDescarga.Exito(archivoLocal, desdeCache = false)
        } catch (e: Exception) {
            archivoTmp.delete()
            android.util.Log.e("ESUCAR_DOWNLOAD", "Excepción al descargar PDF desde Supabase: ${e.localizedMessage}", e)
            ResultadoDescarga.ErrorRed(e.localizedMessage ?: "Error de red desconocido")
        }
    }

    /**
     * Genera un documento PDF institucional de ejemplo. Se usa únicamente para los
     * materiales de demostración sembrados en la base local (sin archivo real en
     * Supabase) — nunca como respaldo silencioso ante un error de descarga.
     */
    suspend fun generarPdfPlaceholder(
        context: Context,
        nombreMaterial: String,
        codigoAsignatura: String = "DER-101",
        unidad: String = "Unidad 1"
    ): File? = withContext(Dispatchers.IO) {
        try {
            val carpeta = File(context.filesDir, "materiales").apply {
                if (!exists()) mkdirs()
            }
            val nombreSanitizado = nombreMaterial
                .replace("[^a-zA-Z0-9._-]".toRegex(), "_")
                .take(40)
            val archivoLocal = File(carpeta, "demo_${nombreSanitizado}.pdf")

            if (esPdfValido(archivoLocal)) {
                return@withContext archivoLocal
            }

            val pdfDocument = PdfDocument()

            val pageInfo1 = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page1 = pdfDocument.startPage(pageInfo1)
            val canvas1: Canvas = page1.canvas

            val paintTitulo = Paint().apply {
                color = Color.parseColor("#104D30")
                textSize = 22f
                isFakeBoldText = true
            }

            val paintSubtitulo = Paint().apply {
                color = Color.parseColor("#E5B000")
                textSize = 14f
                isFakeBoldText = true
            }

            val paintTexto = Paint().apply {
                color = Color.DKGRAY
                textSize = 12f
            }

            val paintLinea = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
            }

            canvas1.drawText("ESUCAR - Escuela de Suboficiales", 50f, 60f, paintSubtitulo)
            canvas1.drawText("Material de Demostración", 50f, 85f, paintSubtitulo)
            canvas1.drawLine(50f, 95f, 545f, 95f, paintLinea)

            canvas1.drawText("Material: $nombreMaterial", 50f, 130f, paintTitulo)
            canvas1.drawText("Asignatura: $codigoAsignatura | $unidad", 50f, 160f, paintTexto)
            canvas1.drawText("Estado: Material de ejemplo (sin archivo real asociado)", 50f, 180f, paintTexto)

            canvas1.drawLine(50f, 200f, 545f, 200f, paintLinea)

            val lineasEjemplo = listOf(
                "1. Este es un material de demostración del catálogo local.",
                "No corresponde a un archivo publicado en Supabase Storage.",
                "",
                "2. Marco Normativo y Doctrina Institucional:",
                "- Los Carabineros en el ejercicio de sus funciones deben regirse por los principios",
                "  de legalidad, profesionalismo y pleno respeto a los Derechos Humanos.",
                "",
                "Página 1 de 1 — ESUCAR Material de Demostración"
            )

            var y = 230f
            for (linea in lineasEjemplo) {
                canvas1.drawText(linea, 50f, y, paintTexto)
                y += 24f
            }

            pdfDocument.finishPage(page1)

            FileOutputStream(archivoLocal).use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()

            archivoLocal
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
