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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaSinConexion(navController: NavController) {
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }
    val verde = Color(0xFF104D30)

    var hayConexion by remember { mutableStateOf(Conectividad.hayConexion(context)) }

    val materialesBD = remember {
        mutableStateListOf<MaterialEstudio>()
    }
// Cargar únicamente los PDF reales guardados en el celular.

    LaunchedEffect(Unit) {
        val registrados = withContext(Dispatchers.IO) {
            databaseHelper.obtenerMaterialesDescargados()
        }
        val reales = registrados.filter { material ->
            val archivo = File(material.rutaLocal)

            material.rutaLocal.isNotBlank() &&
                    !material.sinArchivo &&
                    !archivo.name.startsWith("demo_") &&
                    FileDownloader.esPdfValido(archivo)
        }.distinctBy { material ->
            Triple(
                material.codigoAsignatura,
                material.unidad,
                material.nombre
            )
        }
        materialesBD.clear()
        materialesBD.addAll(reales)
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Icon(
                imageVector = Icons.Outlined.SignalWifiOff,
                contentDescription = if (hayConexion) "Con conexión" else "Sin Conexión",
                tint = if (hayConexion) verde else Color(0xFFE85D18),
                modifier = Modifier.size(36.dp)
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
                    "Tus PDF guardados están disponibles para leerlos sin internet."
                else
                    "Puedes abrir tus documentos guardados sin conexión.",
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
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Materiales Guardados Fuera de Línea",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = verde
                )
                Surface(
                    color = Color(0xFFE5B000),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Text(
                        text = "${materialesBD.size} guardados",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 5.dp
                        )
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
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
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
