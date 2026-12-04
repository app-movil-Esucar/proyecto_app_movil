package com.example.esucar.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.QuestionAnswer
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
import com.example.esucar.data.SesionUsuario
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.network.RetrofitClient
import com.example.esucar.ui.components.BarraNavegacionEstudiante
import com.example.esucar.ui.navegacion.navegarATab
import com.example.esucar.ui.components.EncabezadoEstudiante
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable

data class ProgresoAsignaturaItem(
    val codigo: String,
    val nombre: String,
    val porcentaje: Float,
    val unidadesTotal: Int,
    val unidadesCompletadas: Int
)

@Composable
fun PantallaMiProgreso(navController: NavController) {
    val verde = Color(0xFF104D30)
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }

    var listaProgresos by remember { mutableStateOf<List<ProgresoAsignaturaItem>>(emptyList()) }
    var avanceGeneralPct by remember { mutableIntStateOf(0) }
    var materialesLeidosTotal by remember { mutableIntStateOf(0) }
    var materialesTotalTotal by remember { mutableIntStateOf(0) }
    var dudasResueltas by remember { mutableIntStateOf(0) }
    var materialesDescargados by remember { mutableIntStateOf(0) }
    var cargando by remember { mutableStateOf(true) }

    // Progreso real por estudiante: sincroniza el catálogo y el progreso (recupera lo que
    // haya quedado pendiente de subir mientras el dispositivo estuvo sin conexión), y luego
    // cruza las asignaturas reales con el progreso remoto de este estudiante.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            AsignaturaRepository.sincronizarAsignaturas(context, databaseHelper)

            val asignaturas = databaseHelper.obtenerAsignaturas()
            val token = RetrofitClient.tokenSesion
            val progresoUnidades = if (!token.isNullOrBlank()) {
                try {
                    val respuesta =
                        RetrofitClient.apiService.obtenerProgresoUnidades(
                            token = "Bearer $token"
                        )
                    if (respuesta.isSuccessful) {
                        respuesta.body().orEmpty()
                    } else {
                        emptyList()
                    }
                } catch (e: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }
            val items = asignaturas.map { asig ->
                val total = asig.totalUnidades.coerceAtLeast(0)
                val completadas = progresoUnidades.count { unidad ->
                    unidad.codigo_asignatura == asig.codigo &&
                            unidad.completada &&
                            unidad.numero_unidad in 1..total
                }
                val porcentaje = if (total > 0) {
                    completadas.toFloat() / total
                } else {
                    0f
                }
                ProgresoAsignaturaItem(
                    codigo = asig.codigo,
                    nombre = asig.nombre,
                    porcentaje = porcentaje,
                    unidadesTotal = total,
                    unidadesCompletadas = completadas
                )
            }
            val totalUnidades = items.sumOf { it.unidadesTotal }
            val totalCompletadas = items.sumOf {
                it.unidadesCompletadas
            }
            val avance = if (totalUnidades > 0) {
                totalCompletadas * 100 / totalUnidades
            } else {
                0
            }

            val materialesLocales = asignaturas.flatMap { asignatura ->
                databaseHelper.obtenerMaterialesPorAsignatura(
                    asignatura.codigo
                )
            }
            val sumaTotal = materialesLocales.size
            val sumaLeidos = materialesLocales.count { material ->
                material.estado == "Leído" ||
                        material.estado == "Revisado"
            }

            val dudas = try {
                val tokenAuth = "Bearer ${RetrofitClient.tokenSesion ?: RetrofitClient.API_KEY}"
                val resp = RetrofitClient.apiService.obtenerConsultas(tokenAuth)
                if (resp.isSuccessful) resp.body()?.count { it.estado == "Respondida" } ?: 0 else 0
            } catch (e: Exception) {
                0
            }

            val descargados = databaseHelper.obtenerMaterialesDescargados().size

            withContext(Dispatchers.Main) {
                listaProgresos = items
                avanceGeneralPct = avance
                materialesLeidosTotal = sumaLeidos
                materialesTotalTotal = sumaTotal
                dudasResueltas = dudas
                materialesDescargados = descargados
                cargando = false
            }
        }
    }

    Scaffold(
        topBar = {
            EncabezadoEstudiante(
                nombre = SesionUsuario.nombre ?: "Estudiante",
                onNotificaciones = { navController.navigate("notificaciones") }
            )
        },
        bottomBar = {
            BarraNavegacionEstudiante(
                seleccionada = "progreso_estudiante",
                onSeleccionar = { ruta -> navController.navegarATab(ruta, "inicio_estudiante") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF2F4EF))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = "Mi Progreso Académico",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = verde,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Resumen General Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = verde),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Avance General",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$avanceGeneralPct%",
                            color = Color(0xFFE5B000),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${listaProgresos.sumOf { it.unidadesCompletadas }} de ${listaProgresos.sumOf { it.unidadesTotal }} unidades",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { avanceGeneralPct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp),
                        color = Color(0xFFE5B000),
                        trackColor = Color.White.copy(alpha = 0.3f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Stat Cards Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = verde)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("$materialesLeidosTotal Doc.", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = verde)
                        Text("Estudiados", fontSize = 11.sp, color = Color.Gray)
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.QuestionAnswer, contentDescription = null, tint = verde)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("$dudasResueltas Dudas", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = verde)
                        Text("Resueltas", fontSize = 11.sp, color = Color.Gray)
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = Color(0xFFE5B000))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("$materialesDescargados Mat.", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = verde)
                        Text("Descargados", fontSize = 11.sp, color = Color.Gray)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Detalle por Asignatura",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = verde,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (cargando) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = verde)
                }
            } else if (listaProgresos.isEmpty()) {
                Text(
                    text = "No hay asignaturas disponibles todavía.",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listaProgresos.forEach { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    navController.navigate(
                                        "detalle_asignatura/${item.codigo}"
                                    )
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = item.nombre,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = verde
                                        )
                                        Text(
                                            text = "${item.codigo} • ${item.unidadesCompletadas}/${item.unidadesTotal} Unidades",
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    Text(
                                        text = "${(item.porcentaje * 100).toInt()}%",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = verde
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                LinearProgressIndicator(
                                    progress = { item.porcentaje },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                    color = verde,
                                    trackColor = Color(0xFFE0E0E0),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
