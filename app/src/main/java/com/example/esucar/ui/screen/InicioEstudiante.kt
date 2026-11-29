package com.example.esucar.ui.screen

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.esucar.data.ProgresoRepository
import com.example.esucar.data.SesionUsuario
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.ui.components.BarraNavegacionEstudiante
import com.example.esucar.ui.navegacion.navegarATab
import com.example.esucar.ui.components.EncabezadoEstudiante
import com.example.esucar.ui.components.TarjetaAsignatura
import com.example.esucar.ui.components.TarjetaAvanceSemestre
import com.example.esucar.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PantallaInicioEstudiante(navController: NavController) {
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }

    val fondo = Color(0xFFF1F3F0)
    val verde = Color(0xFF104D30)

    val asignaturasBD = remember { databaseHelper.obtenerAsignaturas() }

    var avancePct by remember { mutableIntStateOf(0) }
    var materialesLeidos by remember { mutableIntStateOf(0) }
    var materialesPendientes by remember { mutableIntStateOf(0) }
    var consultasAbiertas by remember { mutableIntStateOf(0) }

    // Progreso real del estudiante para la tarjeta de avance del semestre (antes mostraba
    // valores fijos: 62%, 18 revisados, 13 pendientes, 2 consultas).
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val progresoRemoto = ProgresoRepository.obtenerProgresoRemoto(context).getOrNull() ?: emptyMap()
            val leidos = progresoRemoto.values.sumOf { it.materiales_leidos }
            val total = progresoRemoto.values.sumOf { it.total_materiales }
            val pct = if (total > 0) leidos * 100 / total else 0

            val consultas = try {
                val tokenAuth = "Bearer ${RetrofitClient.tokenSesion ?: RetrofitClient.API_KEY}"
                val resp = RetrofitClient.apiService.obtenerConsultas(tokenAuth)
                if (resp.isSuccessful) {
                    val lista = resp.body() ?: emptyList()
                    lista.count { it.estado != "Respondida" }
                } else 0
            } catch (e: Exception) {
                0
            }

            withContext(Dispatchers.Main) {
                avancePct = pct
                materialesLeidos = leidos
                materialesPendientes = total - leidos
                consultasAbiertas = consultas
            }
        }
    }

    Scaffold(
        bottomBar = {
            BarraNavegacionEstudiante(
                seleccionada = "inicio_estudiante",
                onSeleccionar = { ruta -> navController.navegarATab(ruta, "inicio_estudiante") }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(fondo)
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            // Encabezado del estudiante con botón Cerrar Sesión
            EncabezadoEstudiante(
                nombre = SesionUsuario.nombre ?: "Estudiante",
                onNotificaciones = { navController.navigate("notificaciones") },
                onCerrarSesion = {

                    // Eliminar el token y los datos de sesión del estudiante
                    RetrofitClient.tokenSesion = null
                    SesionUsuario.limpiar()

                    Toast.makeText(context, "Sesión cerrada correctamente", Toast.LENGTH_SHORT).show()
                    navController.navigate("acceso") {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Avance del semestre
                TarjetaAvanceSemestre(
                    porcentaje = avancePct,
                    revisados = materialesLeidos,
                    pendientes = materialesPendientes,
                    consultas = consultasAbiertas,
                    semestre = "Semestre 1",
                    asignaturas = asignaturasBD.size
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Mis Asignaturas",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = verde
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (asignaturasBD.isEmpty()) {
                    Text("Cargando asignaturas...", color = Color.Gray, fontSize = 14.sp)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        asignaturasBD.take(2).forEach { asig ->
                            Box(modifier = Modifier.weight(1f)) {
                                TarjetaAsignatura(
                                    codigo = asig.codigo,
                                    nombre = asig.nombre,
                                    unidadActual = asig.unidadesCompletadas,
                                    totalUnidades = asig.totalUnidades,
                                    progreso = asig.progreso,
                                    onClick = {
                                        navController.navigate("detalle_asignatura/${asig.codigo}")
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Novedades
                Text(
                    text = "Novedades & Avisos",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = verde
                )

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    onClick = { navController.navigate("notificaciones") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Nuevo material de estudio disponible",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = verde
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Se ha publicado la guía de ejercicios de Derecho Penal I.",
                            fontSize = 12.sp,
                            color = Color.DarkGray
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Toca para ver todas las notificaciones →",
                            fontSize = 11.sp,
                            color = Color(0xFFE5B000),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
