package com.example.esucar.ui.screen

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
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
import com.example.esucar.data.MaterialRepository
import com.example.esucar.database.DatabaseHelper
import com.example.esucar.model.MaterialEstudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.esucar.network.RetrofitClient
import com.example.esucar.model.ProgresoUnidadRequest
import kotlinx.coroutines.launch

@Composable
fun PantallaDetalleAsignatura(
    navController: NavController,
    codigo: String
) {
    val verde = Color(0xFF104D30)
    val fondo = Color(0xFFF1F3F0)
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }

    val codigoTarget = remember(codigo) {
        when (codigo.uppercase()) {
            "DPE201", "DER-101" -> "DER-101"
            "GAP202", "PRO-201" -> "PRO-201"
            "DOI203", "DDHH-102" -> "DDHH-102"
            else -> codigo
        }
    }

    val materialesBD = remember(codigoTarget) {
        mutableStateListOf<MaterialEstudio>().apply {
            addAll(databaseHelper.obtenerMaterialesPorAsignatura(codigoTarget))
        }
    }

    // Sincronizar catálogo desde la API remota de Supabase al cargar la pantalla
    LaunchedEffect(codigoTarget) {
        MaterialRepository.sincronizarMateriales(context, databaseHelper, codigoTarget)
        withContext(Dispatchers.Main) {
            materialesBD.clear()
            materialesBD.addAll(databaseHelper.obtenerMaterialesPorAsignatura(codigoTarget))
        }
    }

    val asignaturaBD = remember(codigoTarget) { databaseHelper.obtenerAsignaturaPorCodigo(codigoTarget) }

    // Nombre real leído de la tabla sincronizada desde Supabase; el when(codigo) fijo que
    // existía antes mapeaba mal "DOI203" como "Derechos Humanos" (el real es DOI-203
    // "Doctrina Institucional").
    val nombreAsignatura = asignaturaBD?.nombre ?: "Asignatura ($codigoTarget)"

    val docenteAsignatura = asignaturaBD?.docente ?: "Prof. Laura Docente"

    // Agrupar materiales por Unidad dinámicamente desde SQLite con clave de lista

    val materialesPorUnidad = remember(
        materialesBD.toList(),
        asignaturaBD?.totalUnidades
    ) {
        val cantidadUnidades =
            asignaturaBD?.totalUnidades?.coerceAtLeast(0) ?: 0
        val materialesAgrupados = materialesBD.groupBy {
            it.unidad.trim()
        }
        (1..cantidadUnidades).associate { numero ->
            val nombreUnidad = "Unidad $numero"

            nombreUnidad to materialesAgrupados[nombreUnidad].orEmpty()
        }
    }
    val scope = rememberCoroutineScope()
    var guardandoProgreso by remember {
        mutableStateOf(false)
    }
    val unidadesMarcadas = remember(codigoTarget) {
        mutableStateMapOf<Int, Boolean>()
    }
    LaunchedEffect(codigoTarget) {
        val token = RetrofitClient.tokenSesion
        if (!token.isNullOrBlank()) {
            try {
                val respuesta =
                    RetrofitClient.apiService.obtenerProgresoUnidades(
                        token = "Bearer $token",
                        codigo = "eq.$codigoTarget"
                    )
                if (respuesta.isSuccessful) {
                    unidadesMarcadas.clear()
                    respuesta.body().orEmpty().forEach { unidad ->
                        unidadesMarcadas[unidad.numero_unidad] =
                            unidad.completada
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "ESUCAR_PROGRESO",
                    "Error al recuperar unidades completadas",
                    e
                )
            }
        }
    }

    val totalUnidades = asignaturaBD?.totalUnidades
        ?.coerceAtLeast(0) ?: 0
    val unidadesCompletadas = (1..totalUnidades).count { numero ->
        unidadesMarcadas[numero] == true
    }
    val progresoAsignatura = if (totalUnidades > 0) {
        unidadesCompletadas * 100 / totalUnidades
    } else {
        0
    }

    Scaffold(
        containerColor = fondo,
        bottomBar = {
            BotonesDetalleAsignatura(
                onDescargar = {
                    Toast.makeText(
                        context,
                        "Descargando unidad desde SQLite...",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onConsultar = {
                    navController.navigate("nueva_consulta?codigo=$codigo")
                }
            )
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Encabezado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        navController.navigate("mis_asignaturas")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowBack,
                        contentDescription = "Volver",
                        tint = verde
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = nombreAsignatura,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF172B20)
                    )

                    Text(
                        text = "$codigo · $docenteAsignatura",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }

            // Barra de progreso
            LinearProgressIndicator(
                progress = { progresoAsignatura / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                color = verde,
                trackColor = Color(0xFFE1E6E2)
            )

            // Contenido desplazable
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = "Unidades de la asignatura",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = verde
                )

                Spacer(modifier = Modifier.height(12.dp))


                materialesPorUnidad.forEach { (nombreUnidad, listaMat) ->
                    val numeroUnidad = nombreUnidad
                        .substringAfter("Unidad ", "")
                        .trim()
                        .toIntOrNull()
                    if (numeroUnidad != null) {
                        val leidos = listaMat.count {
                            it.estado == "Leído" || it.estado == "Revisado"
                        }
                        val total = listaMat.size
                        TarjetaUnidad(
                            numero = numeroUnidad,
                            titulo = nombreUnidad,
                            avance = "$leidos/$total",
                            contenido = listaMat,
                            completada = unidadesMarcadas[numeroUnidad] == true,
                            onCompletadaChange = { marcada ->
                                val token = RetrofitClient.tokenSesion
                                if (token.isNullOrBlank()) {
                                    Toast.makeText(
                                        context,
                                        "Debes iniciar sesión nuevamente",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else if (!guardandoProgreso) {
                                    scope.launch {
                                        guardandoProgreso = true
                                        try {
                                            val respuestaPerfil =
                                                RetrofitClient.apiService.obtenerPerfil(
                                                    "Bearer $token"
                                                )
                                            val perfil = if (respuestaPerfil.isSuccessful) {
                                                respuestaPerfil.body()?.firstOrNull()
                                            } else {
                                                null
                                            }
                                            if (perfil?.rol != "Estudiante") {
                                                Toast.makeText(
                                                    context,
                                                    "No se pudo identificar al estudiante",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                val respuesta =
                                                    RetrofitClient.apiService.guardarProgresoUnidad(
                                                        token = "Bearer $token",
                                                        request = ProgresoUnidadRequest(
                                                            estudiante_id = perfil.id,
                                                            codigo_asignatura = codigoTarget,
                                                            numero_unidad = numeroUnidad,
                                                            completada = marcada
                                                        )
                                                    )
                                                if (respuesta.isSuccessful) {
                                                    unidadesMarcadas[numeroUnidad] = marcada
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        "Error al guardar: ${respuesta.code()}",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                "Error de conexión con Supabase",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } finally {
                                            guardandoProgreso = false
                                        }
                                    }
                                }
                            },
                            onMaterialClick = { nombreMaterial ->
                                navController.navigate(
                                    "detalle_material/${Uri.encode(nombreMaterial)}?codigo=$codigo&unidad=$numeroUnidad"
                                )
                            }
                        )
                    } else {
                        Text(
                            text = "Unidad no reconocida: $nombreUnidad",
                            color = Color.Red
                        )
                    }
                }
            }
        }
    }
}

// Tarjeta desplegable de cada unidad
@Composable
private fun TarjetaUnidad(
    numero: Int,
    titulo: String,
    avance: String,
    contenido: List<MaterialEstudio>,
    completada: Boolean,
    onCompletadaChange: (Boolean) -> Unit,
    onMaterialClick: (String) -> Unit
) {
    var expandida by remember { mutableStateOf(true) }
    val verde = Color(0xFF104D30)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandida = !expandida }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = numero.toString(),
                    color = verde,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 12.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unidad $numero",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )

                    Text(
                        text = titulo,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = avance,
                    fontSize = 12.sp,
                    color = verde
                )

                Checkbox(
                    checked = completada,
                    onCheckedChange = onCompletadaChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = verde
                    )
                )

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = if (expandida) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expandida) "Contraer unidad" else "Expandir unidad",
                    tint = verde
                )
            }

            if (expandida) {
                HorizontalDivider()
                if (contenido.isEmpty()) {
                    Text(
                        text = "Aún no hay materiales publicados",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                contenido.forEach { material ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onMaterialClick(material.nombre) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = material.nombre,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = material.estado,
                            fontSize = 11.sp,
                            color = when (material.estado) {
                                "Revisado", "Leído" -> Color(0xFF104D30)
                                "En curso" -> Color(0xFFE85D18)
                                else -> Color.Gray
                            }
                        )
                    }
                }
            }
        }
    }
}

// Botones fijos en la parte inferior
@Composable
private fun BotonesDetalleAsignatura(
    onDescargar: () -> Unit,
    onConsultar: () -> Unit
) {
    val verde = Color(0xFF104D30)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onDescargar,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                tint = verde,
                modifier = Modifier.size(16.dp)
            )

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = "Descargar unidad",
                fontSize = 11.sp,
                color = verde
            )
        }

        Button(
            onClick = onConsultar,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = verde)
        ) {
            Text(
                text = "Consultar",
                fontSize = 12.sp
            )
        }
    }
}
