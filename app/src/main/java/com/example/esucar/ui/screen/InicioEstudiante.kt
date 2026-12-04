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
import com.example.esucar.data.AsignaturaRepository
import com.example.esucar.model.Asignatura
import com.example.esucar.model.ProgresoUnidadResponse

@Composable
fun PantallaInicioEstudiante(navController: NavController) {
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }

    val fondo = Color(0xFFF1F3F0)
    val verde = Color(0xFF104D30)
    val asignaturasBD = remember {
        mutableStateListOf<Asignatura>().apply {
            addAll(databaseHelper.obtenerAsignaturas())
        }
    }
    val unidadesGuardadas = remember {
        mutableStateListOf<ProgresoUnidadResponse>()
    }
    var progresoDisponible by remember {
        mutableStateOf(false)
    }
    var materialesLeidos by remember {
        mutableIntStateOf(0)
    }
    var materialesPendientes by remember {
        mutableIntStateOf(0)
    }
    var consultasAbiertas by remember {
        mutableIntStateOf(0)
    }
    LaunchedEffect(Unit) {
        // Actualizar el catálogo de asignaturas
        val asignaturasActualizadas = withContext(Dispatchers.IO) {
            AsignaturaRepository.sincronizarAsignaturas(
                context,
                databaseHelper
            )
            databaseHelper.obtenerAsignaturas()
        }
        asignaturasBD.clear()
        asignaturasBD.addAll(asignaturasActualizadas)
        // Recuperar las unidades completadas
        progresoDisponible = false
        val token = RetrofitClient.tokenSesion
        if (!token.isNullOrBlank()) {
            try {
                val respuesta =
                    RetrofitClient.apiService.obtenerProgresoUnidades(
                        token = "Bearer $token"
                    )
                if (respuesta.isSuccessful) {
                    unidadesGuardadas.clear()
                    unidadesGuardadas.addAll(
                        respuesta.body().orEmpty()
                    )
                    progresoDisponible = true
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "ESUCAR_INICIO",
                    "Error al recuperar unidades",
                    e
                )
            }
            // Mantener el conteo de consultas abiertas
            try {
                val respuesta =
                    RetrofitClient.apiService.obtenerConsultas(
                        "Bearer $token"
                    )
                if (respuesta.isSuccessful) {
                    consultasAbiertas =
                        respuesta.body().orEmpty().count {
                            it.estado != "Respondida"
                        }
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "ESUCAR_INICIO",
                    "Error al recuperar consultas",
                    e
                )
            }
        }

        val codigosAsignaturas = asignaturasBD.map {
            it.codigo
        }
        val materialesLocales = withContext(Dispatchers.IO) {
            codigosAsignaturas.flatMap { codigo ->
                databaseHelper.obtenerMaterialesPorAsignatura(codigo)
            }
        }
        materialesLeidos = materialesLocales.count { material ->
            material.estado == "Leído" ||
                    material.estado == "Revisado"
        }
        materialesPendientes =
            materialesLocales.size - materialesLeidos

    }
// Calcular avance del semestre 1 según los checkbox
    val asignaturasSemestre = asignaturasBD.filter {
        it.semestre == 1
    }
    val totalUnidadesGeneral = asignaturasBD.sumOf {
        it.totalUnidades.coerceAtLeast(0)
    }
    val unidadesCompletadasGeneral = unidadesGuardadas.count { unidad ->
        unidad.completada &&
                asignaturasBD.any { asignatura ->
                    asignatura.codigo == unidad.codigo_asignatura &&
                            unidad.numero_unidad in 1..asignatura.totalUnidades
                }
    }
    val avancePct = if (totalUnidadesGeneral > 0) {
        unidadesCompletadasGeneral * 100 / totalUnidadesGeneral
    } else {
        0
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
                if (progresoDisponible) {
                    TarjetaAvanceSemestre(
                        porcentaje = avancePct,
                        revisados = materialesLeidos,
                        pendientes = materialesPendientes,
                        consultas = consultasAbiertas,
                        semestre = "Todas las asignaturas",
                        asignaturas = asignaturasBD.size
                    )
                } else {
                    Text(
                        text = "Progreso no disponible. Revisa tu conexión.",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }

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

                        asignaturasSemestre.take(2).forEach { asig ->
                            val total = asig.totalUnidades.coerceAtLeast(0)
                            val completadas = unidadesGuardadas.count { unidad ->
                                unidad.codigo_asignatura == asig.codigo &&
                                        unidad.completada &&
                                        unidad.numero_unidad in 1..total
                            }
                            val porcentaje = if (total > 0) {
                                completadas * 100 / total
                            } else {
                                0
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                TarjetaAsignatura(
                                    codigo = asig.codigo,
                                    nombre = asig.nombre,
                                    unidadActual = completadas,
                                    totalUnidades = total,
                                    progreso = porcentaje,
                                    progresoDisponible = progresoDisponible,
                                    onClick = {
                                        navController.navigate(
                                            "detalle_asignatura/${asig.codigo}"
                                        )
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
