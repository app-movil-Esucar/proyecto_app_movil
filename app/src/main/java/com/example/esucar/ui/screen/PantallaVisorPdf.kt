package com.example.esucar.ui.screen

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.esucar.data.ProgresoRepository
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.utils.FileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaVisorPdf(
    navController: NavController,
    titulo: String = "Documento de Estudio",
    rutaArchivo: String = "",
    materialId: Int = 0
) {
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }
    val verde = Color(0xFF104D30)

    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var fileDescriptor by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    val mutexRenderer = remember { Mutex() }

    var cargando by remember { mutableStateOf(true) }
    var errorMensaje by remember { mutableStateOf<String?>(null) }
    var totalPaginas by remember { mutableIntStateOf(0) }
    var intentoReintento by remember { mutableIntStateOf(0) }

    // Cierra el renderer y el descriptor anteriores al salir de la pantalla o al reintentar.
    DisposableEffect(Unit) {
        onDispose {
            pdfRenderer?.close()
            fileDescriptor?.close()
        }
    }

    LaunchedEffect(rutaArchivo, materialId, intentoReintento) {
        cargando = true
        errorMensaje = null
        pdfRenderer?.close()
        fileDescriptor?.close()
        pdfRenderer = null
        totalPaginas = 0

        try {
            val mat = withContext(Dispatchers.IO) {
                if (materialId > 0) databaseHelper.obtenerMaterialPorId(materialId)
                else databaseHelper.obtenerMaterialPorNombre(titulo)
            }

            var archivoTarget: File? = null

            // 1. Archivo ya validado en caché (ruta recibida por navegación, o ruta guardada en BD)
            val candidatos = listOfNotNull(
                rutaArchivo.takeIf { it.isNotBlank() },
                mat?.rutaLocal?.takeIf { it.isNotBlank() }
            )
            for (candidato in candidatos) {
                val f = File(candidato)
                if (FileDownloader.esPdfValido(f)) {
                    archivoTarget = f
                    break
                }
            }

            // 2. Si no hay archivo válido en caché, descargar o generar según corresponda
            if (archivoTarget == null) {
                val urlRemota = mat?.urlRemota ?: ""
                if (urlRemota.isNotBlank()) {
                    val resultado = withContext(Dispatchers.IO) {
                        FileDownloader.descargarArchivo(context, mat?.id ?: materialId, urlRemota)
                    }
                    when (resultado) {
                        is FileDownloader.ResultadoDescarga.Exito -> {
                            archivoTarget = resultado.archivo
                            if (mat != null) {
                                withContext(Dispatchers.IO) {
                                    databaseHelper.marcarComoDescargado(mat.id, resultado.archivo.absolutePath, urlRemota)
                                }
                            }
                        }
                        is FileDownloader.ResultadoDescarga.ErrorRed -> {
                            errorMensaje = "No se pudo descargar el archivo" +
                                (resultado.codigoHttp?.let { " (HTTP $it)" } ?: "") +
                                ": ${resultado.motivo}"
                        }
                        is FileDownloader.ResultadoDescarga.SinUrlRemota -> {
                            errorMensaje = "Este material no tiene un archivo publicado"
                        }
                    }
                } else if (mat?.sinArchivo == true) {
                    archivoTarget = withContext(Dispatchers.IO) {
                        FileDownloader.generarPdfPlaceholder(context, titulo, mat.codigoAsignatura, mat.unidad)
                    }
                } else {
                    errorMensaje = "No se encontró ningún archivo asociado a este material"
                }
            }

            if (archivoTarget != null && errorMensaje == null) {
                val descriptor = withContext(Dispatchers.IO) {
                    ParcelFileDescriptor.open(archivoTarget, ParcelFileDescriptor.MODE_READ_ONLY)
                }
                val renderer = withContext(Dispatchers.IO) { PdfRenderer(descriptor) }
                fileDescriptor = descriptor
                pdfRenderer = renderer
                totalPaginas = renderer.pageCount
                cargando = false

                // El documento se abrió correctamente: cuenta como leído para el progreso real
                // del estudiante. No bloquea la UI ni falla la apertura si no hay sesión o conexión.
                if (mat != null) {
                    withContext(Dispatchers.IO) {
                        databaseHelper.marcarMaterialComoLeido(mat.id)
                    }
                    ProgresoRepository.recalcularYSubir(context, databaseHelper, mat.codigoAsignatura)
                }
            } else {
                cargando = false
                if (errorMensaje == null) errorMensaje = "No se encontró el archivo para visualización"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            errorMensaje = "Error al abrir el documento: ${e.localizedMessage}"
            cargando = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = titulo,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = if (totalPaginas > 0) "$totalPaginas páginas • Modo Offline" else "Modo Offline",
                            fontSize = 11.sp,
                            color = Color(0xFFE0EEE5)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    Surface(
                        color = Color(0xFFE5B000),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Offline",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = verde)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF333333)),
            contentAlignment = Alignment.Center
        ) {
            when {
                cargando -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Abriendo documento...",
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    }
                }

                errorMensaje != null -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .padding(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = Color.Red,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Error de Lectura",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Red
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = errorMensaje ?: "",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { navController.popBackStack() }) {
                                    Text("Volver")
                                }
                                Button(
                                    onClick = { intentoReintento++ },
                                    colors = ButtonDefaults.buttonColors(containerColor = verde)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reintentar")
                                }
                            }
                        }
                    }
                }

                else -> {
                    val renderer = pdfRenderer
                    if (renderer == null) {
                        Text("No hay contenido para mostrar", color = Color.White)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(count = totalPaginas, key = { it }) { index ->
                                PaginaPdf(
                                    renderer = renderer,
                                    mutex = mutexRenderer,
                                    indice = index,
                                    totalPaginas = totalPaginas
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renderiza una única página del PDF de forma perezosa: el bitmap solo se genera
 * cuando el ítem entra en composición (al hacer scroll), y se libera al salir.
 * El acceso al [PdfRenderer] se serializa con [mutex] porque no admite uso concurrente.
 */
@Composable
private fun PaginaPdf(
    renderer: PdfRenderer,
    mutex: Mutex,
    indice: Int,
    totalPaginas: Int
) {
    var bitmap by remember(indice) { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(indice) {
        onDispose {
            bitmap?.recycle()
            bitmap = null
        }
    }

    LaunchedEffect(indice) {
        val resultado = withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val page = renderer.openPage(indice)
                    val escala = 2
                    val bmp = Bitmap.createBitmap(
                        page.width * escala,
                        page.height * escala,
                        Bitmap.Config.ARGB_8888
                    )
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bmp
                } catch (e: Exception) {
                    e.printStackTrace()
                    null
                }
            }
        }
        bitmap = resultado
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Página ${indice + 1}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF104D30))
                }
            }
            Surface(
                color = Color(0xFFEEEEEE),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Página ${indice + 1} de $totalPaginas",
                    fontSize = 10.sp,
                    color = Color.Gray,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth(),
                    fontWeight = FontWeight.Medium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
