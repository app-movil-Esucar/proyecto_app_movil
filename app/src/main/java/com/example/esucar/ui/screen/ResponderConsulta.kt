package com.example.esucar.ui.screen

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.esucar.ui.components.PieInstitucional
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.esucar.model.MensajeRequest
import com.example.esucar.network.RetrofitClient
import kotlinx.coroutines.launch
import com.example.esucar.model.ConsultaResponse


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaResponderConsulta(
    navController: NavController,
    consultaId: String = "1"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enviando by remember { mutableStateOf(false) }
    val verde = Color(0xFF104D30)
    var respuestaTexto by remember { mutableStateOf("") }

    var consultaReal by remember {
        mutableStateOf<ConsultaResponse?>(null)
    }
    var errorCarga by remember {
        mutableStateOf("")
    }

    var mensajeError by remember { mutableStateOf("") }

    //recuperar la consulta desde Supabase
    LaunchedEffect(consultaId) {
        val token = RetrofitClient.tokenSesion
        if (token.isNullOrBlank()) {
            errorCarga = "Tu sesión no está disponible."
        } else {
            try {
                val respuesta = RetrofitClient.apiService.obtenerConsultaPorId(
                    token = "Bearer $token",
                    id = "eq.$consultaId"
                )
                if (respuesta.isSuccessful) {
                    consultaReal = respuesta.body()?.firstOrNull()
                    if (consultaReal == null) {
                        errorCarga = "No se encontró la consulta."
                    }
                } else {
                    errorCarga = "Error al cargar la consulta: ${respuesta.code()}"
                }
            } catch (e: Exception) {
                errorCarga = "error."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = consultaReal?.asunto?.takeIf { it.isNotBlank() }?.let { "Responder: $it" }
                            ?: "Responder Consulta",
                        color = Color.White,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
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

            // Original Question Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    consultaReal?.let { consulta ->

                        Text(
                            text = "Consulta de carabinero alumno",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = verde
                        )
                        Text(
                            text = "Asignatura: ${consulta.asignatura} • Consulta #${
                                consulta.id.take(
                                    8
                                )
                            }",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Asunto: ${consulta.asunto}\n\n${consulta.mensaje}",
                            fontSize = 14.sp,
                            color = Color.DarkGray
                        )
                    } ?: Text(
                        text = errorCarga.ifBlank { "Cargando consulta..." },
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Redactar Respuesta Oficial",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = verde,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            OutlinedTextField(
                                value = respuestaTexto,
                                onValueChange = { respuestaTexto = it },
                                label = { Text("Escribe tu respuesta clara y fundamentada...") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = verde,
                                    focusedLabelColor = verde
                                )
                            )

                            if (mensajeError.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = mensajeError,
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 12.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    if (respuestaTexto.trim().length < 5) {
                                        mensajeError =
                                            "La respuesta debe contener al menos 5 caracteres."
                                    } else if (consultaId == "1") {
                                        mensajeError = "No se recibió el id de la consulta."
                                    } else {
                                        val token = RetrofitClient.tokenSesion
                                        if (token.isNullOrBlank()) {
                                            mensajeError =
                                                "Tu sesión no está disponible. Inicia sesión nuevamente."
                                        } else {
                                            scope.launch {
                                                enviando = true
                                                mensajeError = ""
                                                try {
                                                    val respuesta =
                                                        RetrofitClient.apiService.enviarMensaje(
                                                            token = "Bearer $token",
                                                            request = MensajeRequest(
                                                                consulta_id = consultaId,
                                                                contenido = respuestaTexto.trim()
                                                            )
                                                        )
                                                    if (respuesta.isSuccessful) {
                                                        Toast.makeText(
                                                            context,
                                                            "Respuesta enviada exitosamente",
                                                            Toast.LENGTH_SHORT
                                                        ).show()

                                                        navController.popBackStack()
                                                    } else {
                                                        mensajeError =
                                                            "No se pudo enviar la respuesta. Código: ${respuesta.code()}"
                                                    }
                                                } catch (e: Exception) {
                                                    mensajeError =
                                                        "Error de conexión. Inténtalo nuevamente."
                                                } finally {
                                                    enviando = false
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !enviando && consultaReal != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = verde)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Enviar Respuesta",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
