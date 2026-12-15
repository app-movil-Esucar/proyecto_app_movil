package com.example.esucar.ui.screen

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.esucar.data.AsignaturaRepository
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.model.Asignatura
import com.example.esucar.network.RetrofitClient
import com.example.esucar.ui.components.PieInstitucional
import com.example.esucar.utils.FileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.RequestBody
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPublicarMaterial(navController: NavController) {
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }
    val scope = rememberCoroutineScope()

    val verde = Color(0xFF104D30)

    var unidadSeleccionada by remember { mutableStateOf("Unidad 1") }
    var titulo by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var nombreArchivoSeleccionado by remember { mutableStateOf("") }
    var uriArchivoSeleccionado by remember { mutableStateOf<Uri?>(null) }
    var mensajeError by remember { mutableStateOf("") }
    var publicando by remember { mutableStateOf(false) }

    var expandidoAsignatura by remember { mutableStateOf(false) }
    var expandidoUnidad by remember { mutableStateOf(false) }

    // Catálogo real de asignaturas (ya no una lista fija de 3): se sincroniza desde
    // Supabase para que el docente pueda publicar en cualquier asignatura existente,
    // incluida Doctrina Institucional (DOI-203), que antes quedaba fuera del selector.
    val asignaturasBD = remember {
        mutableStateListOf<Asignatura>().apply { addAll(databaseHelper.obtenerAsignaturas()) }
    }
    var asignaturaSeleccionada by remember {
        mutableStateOf(asignaturasBD.firstOrNull()?.nombre ?: "")
    }

    LaunchedEffect(Unit) {
        AsignaturaRepository.sincronizarAsignaturas(context, databaseHelper)
        val actualizadas = databaseHelper.obtenerAsignaturas()
        asignaturasBD.clear()
        asignaturasBD.addAll(actualizadas)
        if (asignaturaSeleccionada.isBlank()) {
            asignaturaSeleccionada = actualizadas.firstOrNull()?.nombre ?: ""
        }
    }

    val unidades = listOf("Unidad 1", "Unidad 2", "Unidad 3")


    // Selector de archivos PDF del dispositivo
    val launcherSelectorArchivo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val nombreDetectado = try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val indice = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME
                    )
                    if (
                        indice >= 0 &&
                        cursor.moveToFirst() &&
                        !cursor.isNull(indice)
                    ) {
                        cursor.getString(indice)
                    } else {
                        null
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "ESUCAR_ARCHIVO",
                    "Error al obtener nombre del PDF",
                    e
                )
                null
            }
            val nombreSeguro =
                nombreDetectado?.takeIf { it.isNotBlank() }
                    ?: "Documento_Adjunto.pdf"
            uriArchivoSeleccionado = uri
            nombreArchivoSeleccionado = nombreSeguro
            if (titulo.isBlank()) {
                titulo = nombreSeguro.substringBeforeLast(
                    ".",
                    nombreSeguro
                )
            }
            mensajeError = ""
            Toast.makeText(
                context,
                "Archivo seleccionado: $nombreSeguro",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Publicar Nuevo Material", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = verde)
            )
        },
        bottomBar = { PieInstitucional() }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF2F4EF))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Información del Recurso",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = verde,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    // Dropdown Asignatura
                    ExposedDropdownMenuBox(
                        expanded = expandidoAsignatura,
                        onExpandedChange = { expandidoAsignatura = !expandidoAsignatura }
                    ) {
                        OutlinedTextField(
                            value = asignaturaSeleccionada,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Asignatura") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandidoAsignatura) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expandidoAsignatura,
                            onDismissRequest = { expandidoAsignatura = false }
                        ) {
                            asignaturasBD.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.nombre) },
                                    onClick = {
                                        asignaturaSeleccionada = item.nombre
                                        expandidoAsignatura = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Dropdown Unidad
                    ExposedDropdownMenuBox(
                        expanded = expandidoUnidad,
                        onExpandedChange = { expandidoUnidad = !expandidoUnidad }
                    ) {
                        OutlinedTextField(
                            value = unidadSeleccionada,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Unidad") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandidoUnidad) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expandidoUnidad,
                            onDismissRequest = { expandidoUnidad = false }
                        ) {
                            unidades.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        unidadSeleccionada = item
                                        expandidoUnidad = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = titulo,
                        onValueChange = { titulo = it },
                        label = { Text("Título del Material") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = verde, focusedLabelColor = verde)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = descripcion,
                        onValueChange = { descripcion = it },
                        label = { Text("Descripción (opcional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = verde, focusedLabelColor = verde)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Botón de Selector de Archivos Nativo
                    OutlinedButton(
                        onClick = {
                            launcherSelectorArchivo.launch("application/pdf")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = if (nombreArchivoSeleccionado.isNotEmpty()) Icons.Outlined.CheckCircle else Icons.Outlined.FileUpload,
                            contentDescription = null,
                            tint = verde
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (nombreArchivoSeleccionado.isEmpty()) "Seleccionar PDF del dispositivo" else "Adjuntado: $nombreArchivoSeleccionado",
                            color = verde,
                            fontSize = 13.sp,
                            fontWeight = if (nombreArchivoSeleccionado.isNotEmpty()) FontWeight.Bold else FontWeight.Normal
                        )
                    }

                    if (mensajeError.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = mensajeError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            val codigoMap = asignaturasBD.firstOrNull { it.nombre == asignaturaSeleccionada }?.codigo

                            if (titulo.isBlank()) {
                                mensajeError = "Ingresa el título del material para continuar"
                            } else if (codigoMap.isNullOrBlank()) {
                                mensajeError = "Selecciona una asignatura válida"
                            } else {
                                publicando = true
                                mensajeError = ""

                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        try {
                                            var archivoGuardado: File? = null

                                            // Si el usuario adjuntó un archivo real desde su teléfono
                                            if (uriArchivoSeleccionado != null) {
                                                val carpeta = File(context.filesDir, "materiales").apply {
                                                    if (!exists()) mkdirs()
                                                }
                                                val nombreSanitizado = (if (nombreArchivoSeleccionado.isNotEmpty()) nombreArchivoSeleccionado else "documento.pdf")
                                                    .replace("[^a-zA-Z0-9._-]".toRegex(), "_")
                                                archivoGuardado = File(carpeta, nombreSanitizado)

                                                val uri = requireNotNull(uriArchivoSeleccionado)
                                                val input = context.contentResolver.openInputStream(uri)
                                                    ?: throw java.io.IOException(
                                                        "No se pudo abrir el PDF seleccionado"
                                                    )
                                                input.use { origen ->
                                                    FileOutputStream(archivoGuardado).use { destino ->
                                                        origen.copyTo(destino)
                                                    }
                                                }
                                                if (archivoGuardado.length() == 0L) {
                                                    throw java.io.IOException(
                                                        "El archivo PDF está vacío"
                                                    )
                                                }
                                            } else {
                                                // Si no adjuntó un PDF externo, generar el documento PDF institucional de demostración
                                                archivoGuardado = FileDownloader.generarPdfPlaceholder(
                                                    context = context,
                                                    nombreMaterial = titulo,
                                                    codigoAsignatura = codigoMap,
                                                    unidad = unidadSeleccionada
                                                )
                                            }

                                            if (archivoGuardado == null || !archivoGuardado.exists()) {
                                                withContext(Dispatchers.Main) {
                                                    publicando = false
                                                    mensajeError = "No se pudo preparar el archivo a publicar"
                                                }
                                                return@withContext
                                            }

                                            // Subir a Supabase Storage en una ruta única por asignatura/unidad/timestamp,
                                            // para que dos docentes nunca se sobreescriban un archivo con el mismo nombre.
                                            val tokenHeader = "Bearer ${RetrofitClient.tokenSesion ?: RetrofitClient.API_KEY}"
                                            val bytes = archivoGuardado.readBytes()
                                            val mediaType = MediaType.parse("application/pdf")
                                            val requestBody = RequestBody.create(mediaType, bytes)
                                            val nombreLimpio = archivoGuardado.name.replace("[^a-zA-Z0-9._-]".toRegex(), "_")
                                            val unidadSlug = unidadSeleccionada.replace("[^a-zA-Z0-9._-]".toRegex(), "_")
                                            val rutaObjeto = "$codigoMap/$unidadSlug/${System.currentTimeMillis()}_$nombreLimpio"

                                            android.util.Log.d("ESUCAR_STORAGE", "Iniciando subida a Supabase Storage: $rutaObjeto")

                                            var subidaExitosa = false
                                            var errorStorage = ""
                                            try {
                                                val respuesta = RetrofitClient.apiService.subirArchivoStorage(
                                                    token = tokenHeader,
                                                    bucket = RetrofitClient.BUCKET_MATERIALES,
                                                    filename = rutaObjeto,
                                                    body = requestBody
                                                )
                                                if (respuesta.isSuccessful) {
                                                    subidaExitosa = true
                                                } else {
                                                    errorStorage = "HTTP ${respuesta.code()} - ${respuesta.errorBody()?.string() ?: ""}"
                                                    android.util.Log.e("ESUCAR_STORAGE", errorStorage)
                                                }
                                            } catch (e: Exception) {
                                                errorStorage = e.localizedMessage ?: "Error de red desconocido"
                                                android.util.Log.e("ESUCAR_STORAGE", "Excepción al subir a Supabase", e)
                                            }

                                            if (!subidaExitosa) {
                                                // No se crea la fila remota: publicar metadatos de un archivo que no
                                                // llegó al bucket es lo que generaba materiales imposibles de abrir.
                                                withContext(Dispatchers.Main) {
                                                    publicando = false
                                                    mensajeError = "No se pudo subir el archivo: $errorStorage"
                                                    Toast.makeText(context, "Error al subir archivo: $errorStorage", Toast.LENGTH_LONG).show()
                                                }
                                                return@withContext
                                            }

                                            val urlRemotaPublica = "${RetrofitClient.BASE_URL}storage/v1/object/public/${RetrofitClient.BUCKET_MATERIALES}/$rutaObjeto"
                                            android.util.Log.d("ESUCAR_STORAGE", "¡Subida EXITOSA! URL: $urlRemotaPublica")

                                            // Registrar metadatos en la base de datos remota de Supabase PostgreSQL
                                            var idRemoto = 0
                                            val respPost = RetrofitClient.apiService.crearMaterialRemoto(
                                                token = tokenHeader,
                                                request = com.example.esucar.model.MaterialRequest(
                                                    codigo_asignatura = codigoMap,
                                                    unidad = unidadSeleccionada,
                                                    nombre = titulo,
                                                    tipo = "PDF",
                                                    url_remota = urlRemotaPublica
                                                )
                                            )
                                            if (!respPost.isSuccessful) {
                                                val detalleError = respPost.errorBody()
                                                    ?.string()
                                                    .orEmpty()
                                                android.util.Log.e(
                                                    "ESUCAR_DB",
                                                    "Error HTTP ${respPost.code()}: $detalleError"
                                                )
                                                throw IllegalStateException(
                                                    "El PDF se subió a Storage, pero no se pudo " +
                                                            "registrar en PostgreSQL. " +
                                                            "HTTP ${respPost.code()}"
                                                )
                                            }
                                            idRemoto = respPost.body()
                                                ?.firstOrNull()
                                                ?.id
                                                ?.toInt() ?: 0
                                            android.util.Log.d(
                                                "ESUCAR_DB",
                                                "Material registrado en PostgreSQL. ID: $idRemoto"
                                            )

                                            // Registrar el material en SQLite.
                                            // No marcarlo como descargado al publicarlo.
                                            // El estudiante lo guardará al abrirlo o descargarlo.
                                            databaseHelper.insertarMaterial(
                                                codigoAsignatura = codigoMap,
                                                unidad = unidadSeleccionada,
                                                nombre = titulo,
                                                tipo = "PDF",
                                                urlRemota = urlRemotaPublica,
                                                idRemoto = idRemoto
                                            )

                                            withContext(Dispatchers.Main) {
                                                publicando = false
                                                Toast.makeText(context, "¡Material '$titulo' publicado exitosamente!", Toast.LENGTH_LONG).show()
                                                navController.popBackStack()
                                            }
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                            withContext(Dispatchers.Main) {
                                                publicando = false
                                                mensajeError = "No fue posible publicar el material: ${e.localizedMessage}"
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !publicando,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = verde)
                    ) {
                        if (publicando) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Guardando...", fontSize = 15.sp)
                        } else {
                            Text("Publicar Material", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
