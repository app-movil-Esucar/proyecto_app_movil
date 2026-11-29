package com.example.esucar.ui.screen

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import com.example.esucar.model.ConsultaRequest
import com.example.esucar.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaNuevaConsulta(
    navController: NavController,
    codigo: String,
    unidad: String,
    material: String
) {
    val verde = Color(0xFF104D30)
    val context = LocalContext.current
    val databaseHelper = remember(context) { DatabaseHelper(context.applicationContext) }

    // Catálogo real de asignaturas (reemplaza la lista fija de 3 nombres, que no incluía
    // Doctrina Institucional y usaba un when(codigo) para adivinar el código remitido).
    val asignaturasBD = remember {
        mutableStateListOf<Asignatura>().apply { addAll(databaseHelper.obtenerAsignaturas()) }
    }
    var asignaturaSeleccionada by remember {
        mutableStateOf(
            asignaturasBD.firstOrNull { it.codigo.equals(codigo, ignoreCase = true) }
                ?: asignaturasBD.firstOrNull()
        )
    }
    var desplegado by remember { mutableStateOf(false) }
    var asunto by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var enviando by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AsignaturaRepository.sincronizarAsignaturas(context, databaseHelper)
        val actualizadas = withContext(Dispatchers.IO) { databaseHelper.obtenerAsignaturas() }
        asignaturasBD.clear()
        asignaturasBD.addAll(actualizadas)
        if (asignaturaSeleccionada == null) {
            asignaturaSeleccionada = actualizadas.firstOrNull { it.codigo.equals(codigo, ignoreCase = true) }
                ?: actualizadas.firstOrNull()
        }
    }

    Scaffold(
        containerColor = Color(0xFFF1F3F0)
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Volver"
                    )
                }

                Text(
                    text = "Nueva Consulta",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Envía una pregunta a tu docente",
                fontSize = 13.sp,
                color = Color.Gray
            )

            if (unidad.isNotBlank()) {
                OutlinedTextField(
                    value = "Unidad $unidad",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Unidad seleccionada") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (material.isNotBlank()) {
                OutlinedTextField(
                    value = material,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Material relacionado") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Selección de asignatura
            ExposedDropdownMenuBox(
                expanded = desplegado,
                onExpandedChange = { desplegado = it }
            ) {
                OutlinedTextField(
                    value = asignaturaSeleccionada?.nombre ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Asignatura") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = desplegado) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                )

                ExposedDropdownMenu(
                    expanded = desplegado,
                    onDismissRequest = { desplegado = false }
                ) {
                    asignaturasBD.forEach { opcion ->
                        DropdownMenuItem(
                            text = { Text(opcion.nombre) },
                            onClick = {
                                asignaturaSeleccionada = opcion
                                desplegado = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = asunto,
                onValueChange = { asunto = it },
                label = { Text("Asunto") },
                placeholder = { Text("Ej.: Duda sobre la guía de ejercicios") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = mensaje,
                onValueChange = { mensaje = it },
                label = { Text("Escribe tu consulta") },
                placeholder = { Text("Describe tu duda para que el docente pueda ayudarte") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                minLines = 5
            )

            Button(
                onClick = {
                    val token = RetrofitClient.tokenSesion
                    if (token.isNullOrBlank()) {
                        Toast.makeText(
                            context,
                            "Debes iniciar sesión nuevamente",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        enviando = true
                        val codigoSeleccionado = asignaturaSeleccionada?.codigo ?: codigo
                        val nombreAsignaturaSeleccionada = asignaturaSeleccionada?.nombre ?: ""
                        scope.launch {
                            try {
                                val respuesta =
                                    RetrofitClient.apiService.crearConsulta(
                                        token = "Bearer $token",
                                        request = ConsultaRequest(
                                            codigo_asignatura = codigoSeleccionado,
                                            asignatura = nombreAsignaturaSeleccionada,
                                            unidad = unidad.ifBlank { null },
                                            material = material.ifBlank { null },
                                            asunto = asunto.trim(),
                                            mensaje = mensaje.trim()
                                        )
                                    )
                                if (respuesta.isSuccessful) {
                                    Toast.makeText(
                                        context,
                                        "Consulta guardada en Supabase",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    asunto = ""
                                    mensaje = ""
                                } else {
                                    android.util.Log.e(
                                        "ESUCAR_CONSULTA",
                                        "Error HTTP: ${respuesta.code()}"
                                    )
                                    Toast.makeText(
                                        context,
                                        "No se pudo enviar la consulta",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } catch (e: Exception) {
                                android.util.Log.e(
                                    "ESUCAR_CONSULTA",
                                    "Error al enviar la consulta",
                                    e
                                )
                                Toast.makeText(
                                    context,
                                    "Error de conexión con Supabase",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } finally {
                                enviando = false
                            }
                        }
                    }
                },

                enabled = asignaturaSeleccionada != null && asunto.isNotBlank() && mensaje.isNotBlank() &&
                        !enviando,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = verde)
            ) {
                Text("Enviar Consulta")
            }
        }
    }
}
