package com.example.esucar.ui.screen

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.WifiOff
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
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.utils.Conectividad
import com.example.esucar.utils.FileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PantallaDetalleMaterial(
    navController: NavController,
    nombreMaterial: String,
    codigo: String,
    unidad: String
) {
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val verde = Color(0xFF104D30)
    val fondo = Color(0xFFF1F3F0)

    var materialObj by remember { mutableStateOf<com.example.esucar.model.MaterialEstudio?>(null) }
    var esDescargado by remember { mutableStateOf(false) }
    var rutaLocal by remember { mutableStateOf("") }
    var descargando by remember { mutableStateOf(false) }
    var nombreAsignatura by remember { mutableStateOf("Asignatura $codigo") }

    LaunchedEffect(nombreMaterial) {
        val mat = withContext(Dispatchers.IO) {
            databaseHelper.obtenerMaterialPorNombre(nombreMaterial)
        }
        materialObj = mat
        val rutaValida = mat?.rutaLocal?.takeIf {
            it.isNotBlank() &&
                    FileDownloader.esPdfValido(java.io.File(it))
        } ?: ""
        // Si el PDF real ya existe, asegurar su registro en SQLite.
        if (
            mat != null &&
            rutaValida.isNotBlank() &&
            !mat.sinArchivo &&
            !mat.esDescargado
        ) {
            withContext(Dispatchers.IO) {
                databaseHelper.marcarComoDescargado(
                    mat.id,
                    rutaValida,
                    mat.urlRemota
                )
            }
        }
        esDescargado = rutaValida.isNotBlank()
        rutaLocal = rutaValida
    }

    // Nombre real de la asignatura leído de la tabla sincronizada desde Supabase, en vez
    // del when(codigo) fijo que mapeaba mal DOI-203 como "Derechos Humanos".
    LaunchedEffect(codigo) {
        val asig = withContext(Dispatchers.IO) { databaseHelper.obtenerAsignaturaPorCodigo(codigo) }
        nombreAsignatura = asig?.nombre ?: "Asignatura $codigo"
    }

    fun abrirODescargar(navegarAlTerminar: Boolean) {
        scope.launch {
            val matActual = withContext(Dispatchers.IO) { databaseHelper.obtenerMaterialPorNombre(nombreMaterial) }
            val matId = matActual?.id ?: materialObj?.id ?: 0
            val urlRemota = matActual?.urlRemota ?: materialObj?.urlRemota ?: ""
            val sinArchivo = matActual?.sinArchivo ?: materialObj?.sinArchivo ?: false

            val rutaActual = matActual?.rutaLocal ?: rutaLocal
            if (rutaActual.isNotBlank() && FileDownloader.esPdfValido(java.io.File(rutaActual))) {
                rutaLocal = rutaActual
                esDescargado = true
                if (navegarAlTerminar) {
                    navController.navigate(
                        "visor_pdf?ruta=${Uri.encode(rutaActual)}&titulo=${Uri.encode(nombreMaterial)}&id=$matId"
                    )
                }
                return@launch
            }

            if (sinArchivo && urlRemota.isBlank()) {
                descargando = true
                val archivo = withContext(Dispatchers.IO) {
                    FileDownloader.generarPdfPlaceholder(context, nombreMaterial, codigo, unidad)
                }
                descargando = false
                if (archivo != null) {
                    withContext(Dispatchers.IO) { databaseHelper.marcarComoDescargado(matId, archivo.absolutePath) }
                    esDescargado = true
                    rutaLocal = archivo.absolutePath
                    if (navegarAlTerminar) {
                        navController.navigate(
                            "visor_pdf?ruta=${Uri.encode(archivo.absolutePath)}&titulo=${Uri.encode(nombreMaterial)}&id=$matId"
                        )
                    }
                } else {
                    Toast.makeText(context, "No se pudo generar el documento de demostración", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }

            if (!Conectividad.hayConexion(context)) {
                Toast.makeText(context, "Sin conexión: este material no está descargado", Toast.LENGTH_LONG).show()
                return@launch
            }

            descargando = true
            val resultado = FileDownloader.descargarArchivo(context, matId, urlRemota)
            descargando = false

            when (resultado) {
                is FileDownloader.ResultadoDescarga.Exito -> {
                    withContext(Dispatchers.IO) {
                        databaseHelper.marcarComoDescargado(matId, resultado.archivo.absolutePath, urlRemota)
                    }
                    esDescargado = true
                    rutaLocal = resultado.archivo.absolutePath
                    if (navegarAlTerminar) {
                        navController.navigate(
                            "visor_pdf?ruta=${Uri.encode(resultado.archivo.absolutePath)}&titulo=${Uri.encode(nombreMaterial)}&id=$matId"
                        )
                    }
                }
                is FileDownloader.ResultadoDescarga.SinUrlRemota -> {
                    Toast.makeText(context, "Este material aún no tiene un archivo publicado", Toast.LENGTH_LONG).show()
                }
                is FileDownloader.ResultadoDescarga.ErrorRed -> {
                    Toast.makeText(context, "Error al descargar: ${resultado.motivo}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        bottomBar = {
            Button(
                onClick = {
                    navController.navigate(
                        "nueva_consulta?codigo=$codigo&unidad=$unidad&material=${Uri.encode(nombreMaterial)}"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE5B000),
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Consultar al docente sobre este material")
            }
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(fondo)
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {

            // Volver a la asignatura
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        navController.popBackStack()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowBack,
                        contentDescription = "Volver"
                    )
                }

                Text(
                    text = "$nombreAsignatura · Unidad $unidad",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tarjeta de vista previa
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFE0EEE5)
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = "Documento PDF",
                            tint = verde,
                            modifier = Modifier.size(70.dp)
                        )
                        if (esDescargado) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = verde,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Guardado fuera de línea",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = nombreMaterial,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF172B20)
            )

            Text(
                text = "Documento de Estudio · PDF · Formato Offline",
                fontSize = 12.sp,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Botones de acción: Abrir / Descargar
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { abrirODescargar(navegarAlTerminar = true) },
                    enabled = !descargando,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = verde
                    )
                ) {
                    if (descargando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Descargando...")
                    } else {
                        Text("Abrir Documento")
                    }
                }

                if (!esDescargado) {
                    OutlinedButton(
                        onClick = { abrirODescargar(navegarAlTerminar = false) },
                        enabled = !descargando,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (descargando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = verde,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Guardar Offline")
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            val matId = materialObj?.id ?: 0
                            scope.launch {
                                withContext(Dispatchers.IO) { databaseHelper.eliminarDescargaLocal(matId) }
                                esDescargado = false
                                rutaLocal = ""
                                Toast.makeText(context, "Descarga local eliminada", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFFC62828)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Borrar Descarga")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (materialObj != null) {
                Text(
                    text = "Estado del documento: ${materialObj?.estado}",
                    fontSize = 13.sp,
                    color = Color.DarkGray
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (
                    materialObj?.estado == "Leído" ||
                    materialObj?.estado == "Revisado"
                ) {
                    OutlinedButton(
                        onClick = {
                            val matId = materialObj?.id ?: 0
                            if (matId > 0) {
                                scope.launch {
                                    val actualizado = withContext(Dispatchers.IO) {
                                        databaseHelper.marcarMaterialComoPendiente(matId)
                                    }
                                    if (actualizado) {
                                        materialObj = materialObj?.copy(
                                            estado = "Pendiente"
                                        )
                                        Toast.makeText(
                                            context,
                                            "Documento marcado como pendiente",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "No se pudo actualizar el documento",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Volver a pendiente")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Tarjeta Informativa Offline
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WifiOff,
                        contentDescription = null,
                        tint = if (esDescargado) verde else Color.Gray,
                        modifier = Modifier.size(28.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = if (esDescargado) "Disponible sin conexión a Internet" else "Guardar para estudio fuera de línea",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.DarkGray
                        )

                        Text(
                            text = if (esDescargado) "Puedes abrir este documento en cualquier lugar sin gastar datos." else "Descárgalo para leerlo cuando no tengas cobertura.",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
