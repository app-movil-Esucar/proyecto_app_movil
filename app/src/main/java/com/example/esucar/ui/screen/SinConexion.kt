package com.example.esucar.ui.screen

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FileDownloadDone
import androidx.compose.material.icons.outlined.SignalWifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.model.MaterialEstudio
import com.example.esucar.ui.components.BarraNavegacionEstudiante
import com.example.esucar.ui.navegacion.navegarATab
import com.example.esucar.utils.Conectividad
import com.example.esucar.utils.FileDownloader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaSinConexion(navController: NavController) {
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }
    val verde = Color(0xFF104D30)

    var hayConexion by remember { mutableStateOf(Conectividad.hayConexion(context)) }

    val materialesBD = remember {
        mutableStateListOf<MaterialEstudio>().apply {
            addAll(databaseHelper.obtenerMaterialesDescargados())
        }
    }

    // Inicializar materiales de muestra (sin archivo real) si no hay descargados previamente
    LaunchedEffect(Unit) {
        if (materialesBD.isEmpty()) {
            val mat1 = databaseHelper.obtenerMaterialPorId(1)
            if (mat1 != null && mat1.sinArchivo) {
                val f1 = FileDownloader.generarPdfPlaceholder(context, mat1.nombre, mat1.codigoAsignatura, mat1.unidad)
                if (f1 != null) {
                    databaseHelper.marcarComoDescargado(mat1.id, f1.absolutePath)
                }
            }

            val mat5 = databaseHelper.obtenerMaterialPorId(5)
            if (mat5 != null && mat5.sinArchivo) {
                val f5 = FileDownloader.generarPdfPlaceholder(context, mat5.nombre, mat5.codigoAsignatura, mat5.unidad)
                if (f5 != null) {
                    databaseHelper.marcarComoDescargado(mat5.id, f5.absolutePath)
                }
            }

            materialesBD.clear()
            materialesBD.addAll(databaseHelper.obtenerMaterialesDescargados())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Modo Sin Conexión", color = Color.White) },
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
        bottomBar = {
            BarraNavegacionEstudiante(
                seleccionada = "sin_conexion",
                onSeleccionar = { ruta -> navController.navegarATab(ruta, "inicio_estudiante") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF2F4EF))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Icon(
                imageVector = Icons.Outlined.SignalWifiOff,
                contentDescription = if (hayConexion) "Con conexión" else "Sin Conexión",
                tint = if (hayConexion) verde else Color(0xFFE85D18),
                modifier = Modifier.size(56.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (hayConexion) "Materiales Offline" else "Sin Conexión a Internet",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = verde
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (hayConexion)
                    "Tienes conexión a Internet. Aquí puedes revisar los documentos que ya guardaste en este dispositivo para leerlos sin conectarte."
                else
                    "Estás trabajando en modo fuera de línea. Puedes consultar tus documentos guardados en almacenamiento local sin conectarte a la base de datos.",
                fontSize = 12.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    hayConexion = Conectividad.hayConexion(context)
                    val mensaje = if (hayConexion) "Conexión detectada" else "Sigues sin conexión a Internet"
                    Toast.makeText(context, mensaje, Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = verde)
            ) {
                Text("Verificar Conexión", color = Color.White)
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Materiales Guardados Fuera de Línea",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = verde
                )

                Surface(
                    color = Color(0xFFE5B000),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${materialesBD.size} guardados",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (materialesBD.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tienes materiales guardados offline en este momento.",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(materialesBD) { material ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // Esta pantalla solo lista materiales ya descargados: se navega directo
                                    // con la ruta en caché. PantallaVisorPdf resuelve igual si hiciera falta
                                    // volver a descargar (p. ej. caché corrupta).
                                    navController.navigate(
                                        "visor_pdf?ruta=${Uri.encode(material.rutaLocal)}&titulo=${Uri.encode(material.nombre)}&id=${material.id}"
                                    )
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileDownloadDone,
                                    contentDescription = null,
                                    tint = verde,
                                    modifier = Modifier.size(26.dp)
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = material.nombre,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.DarkGray
                                    )
                                    Text(
                                        text = "${material.codigoAsignatura} • ${material.unidad} • PDF Local",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = "Abrir",
                                    tint = Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
