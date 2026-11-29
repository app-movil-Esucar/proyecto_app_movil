package com.example.esucar.ui.screen

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.example.esucar.ui.components.BarraNavegacionDocente
import com.example.esucar.ui.components.BarraNavegacionEstudiante
import com.example.esucar.ui.navegacion.navegarATab
import com.example.esucar.model.ConsultaResponse
import com.example.esucar.model.MensajeResponse
import com.example.esucar.network.RetrofitClient
import com.example.esucar.model.MensajeRequest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaConversacionConsulta(
    navController: NavController,
    consultaId: String = "1",
    perfilUsuario: String = "Estudiante"
) {
    val context = LocalContext.current
    val verde = Color(0xFF104D30)
    var nuevoMensaje by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    var enviandoMensaje by remember {
        mutableStateOf(false)
    }

    var consultaOnline by remember(consultaId) {
        mutableStateOf<ConsultaResponse?>(null)
    }
    var mensajesOnline by remember(consultaId) {
        mutableStateOf<List<MensajeResponse>>(emptyList())
    }
    var errorCargaOnline by remember(consultaId) {
        mutableStateOf("")
    }

    var miUsuarioId by remember {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(consultaId) {
        val token = RetrofitClient.tokenSesion
        if (token.isNullOrBlank()) {
            errorCargaOnline = "Tu sesión no está disponible."
        } else {
            try {
                val respuestaPerfil = RetrofitClient.apiService.obtenerPerfil(
                    token = "Bearer $token"
                )
                if (respuestaPerfil.isSuccessful) {
                    miUsuarioId = respuestaPerfil.body()?.firstOrNull()?.id
                }
                if (miUsuarioId == null) {
                    errorCargaOnline = "No se pudo identificar al usuario."
                    return@LaunchedEffect
                }

                val respuestaConsulta =
                    RetrofitClient.apiService.obtenerConsultaPorId(
                        token = "Bearer $token",
                        id = "eq.$consultaId"
                    )
                val respuestaMensajes =
                    RetrofitClient.apiService.obtenerMensajesConsulta(
                        token = "Bearer $token",
                        consultaId = "eq.$consultaId"
                    )
                if (respuestaConsulta.isSuccessful && respuestaMensajes.isSuccessful) {
                    consultaOnline = respuestaConsulta.body()?.firstOrNull()
                    mensajesOnline = respuestaMensajes.body().orEmpty()
                    if (consultaOnline == null) {
                        errorCargaOnline = "No se encontró la consulta."
                    }
                } else {
                    errorCargaOnline = "No se pudo cargar la conversación."
                }
            } catch (e: Exception) {
                errorCargaOnline = "Error de conexión con Supabase."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = consultaOnline?.asunto?.takeIf { it.isNotBlank() } ?: "Consulta",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Asignatura: ${consultaOnline?.codigo_asignatura ?: "Cargando..."} • $perfilUsuario",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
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
                    val estaRespondida = consultaOnline?.estado == "Respondida"
                    Surface(
                        color = if (estaRespondida) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = if (estaRespondida) "Respondida" else "Pendiente",
                            color = if (estaRespondida) verde else Color(0xFFC62828),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = verde)
            )
        },
        bottomBar = {
            if (perfilUsuario == "Docente") {
                BarraNavegacionDocente(
                    seleccionada = "consultas_docente",
                    onSeleccionar = { ruta -> navController.navegarATab(ruta, "inicio_docente") }
                )
            } else {
                BarraNavegacionEstudiante(
                    seleccionada = "consultas_estudiante",
                    onSeleccionar = { ruta -> navController.navegarATab(ruta, "inicio_estudiante") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF2F4EF))
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    consultaOnline?.let { consulta ->

                        val esMiConsulta = perfilUsuario == "Estudiante"
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (esMiConsulta) Alignment.End else Alignment.Start
                        ) {
                            Text(
                                text = if (esMiConsulta) "Tú" else "Estudiante",
                                fontSize = 11.sp,
                                color = Color.Gray,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(4.dp)
                            )
                            Card(
                                modifier = Modifier.widthIn(max = 290.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (esMiConsulta) verde else Color.White
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = consulta.asunto,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (esMiConsulta) Color.White else Color.DarkGray
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = consulta.mensaje,
                                        fontSize = 14.sp,
                                        color = if (esMiConsulta) Color.White else Color.DarkGray
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = consulta.created_at.substringBefore("T"),
                                        fontSize = 10.sp,
                                        color = if (esMiConsulta) Color.White else Color.Gray,
                                        modifier = Modifier.align(Alignment.End)
                                    )
                                }
                            }
                        }
                    }
                }

                items(mensajesOnline) { msg ->
                    // ALINEACIÓN SEGÚN PERFIL ACTUAL:
                    // Si el remitente del mensaje es el perfil con el que inicié sesión -> ES MI MENSAJE (Derecha, Verde)
                    // Si el mensaje es del otro rol -> ES EL OTRO USUARIO (Izquierda, Blanco)
                    val esMiMensaje = msg.autor_id == miUsuarioId
                    val alinearAlineacion = if (esMiMensaje) Alignment.End else Alignment.Start
                    val colorFondoGlobo = if (esMiMensaje) verde else Color.White
                    val colorTexto = if (esMiMensaje) Color.White else Color.DarkGray

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = alinearAlineacion
                    ) {
                        Text(
                            text = if (esMiMensaje) "Tú"
                            else if (perfilUsuario == "Docente") "Estudiante"
                            else "Docente",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )

                        Card(
                            shape = RoundedCornerShape(
                                topStart = 12.dp,
                                topEnd = 12.dp,
                                bottomStart = if (esMiMensaje) 12.dp else 2.dp,
                                bottomEnd = if (esMiMensaje) 2.dp else 12.dp
                            ),
                            colors = CardDefaults.cardColors(containerColor = colorFondoGlobo),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.widthIn(max = 290.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.contenido,
                                    fontSize = 14.sp,
                                    color = colorTexto
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = msg.created_at.substringBefore("T"),
                                    fontSize = 10.sp,
                                    color = if (esMiMensaje) Color.White.copy(alpha = 0.7f) else Color.Gray,
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }

            // Input box para enviar una nueva respuesta o mensaje en la conversación
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = nuevoMensaje,
                    onValueChange = { nuevoMensaje = it },
                    placeholder = { Text("Escribe un mensaje...") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = verde,
                        unfocusedBorderColor = Color.LightGray
                    )
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        val texto = nuevoMensaje.trim()
                        val token = RetrofitClient.tokenSesion
                        if (texto.isEmpty()) {
                            Toast.makeText(
                                context,
                                "Escribe un mensaje antes de enviarlo",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else if (consultaOnline == null) {
                            Toast.makeText(
                                context,
                                "La consulta todavía no está disponible",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else if (token.isNullOrBlank()) {
                            Toast.makeText(
                                context,
                                "Debes iniciar sesión nuevamente",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            scope.launch {
                                enviandoMensaje = true
                                try {
                                    val respuesta = RetrofitClient.apiService.enviarMensaje(
                                        token = "Bearer $token",
                                        request = MensajeRequest(
                                            consulta_id = consultaId,
                                            contenido = texto
                                        )
                                    )
                                    if (respuesta.isSuccessful) {
                                        nuevoMensaje = ""
                                        val resultadoMensajes =
                                            RetrofitClient.apiService.obtenerMensajesConsulta(
                                                token = "Bearer $token",
                                                consultaId = "eq.$consultaId"
                                            )
                                        if (resultadoMensajes.isSuccessful) {
                                            mensajesOnline = resultadoMensajes.body().orEmpty()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "Mensaje guardado, pero no se pudo actualizar la conversación",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                        val resultadoConsulta =
                                            RetrofitClient.apiService.obtenerConsultaPorId(
                                                token = "Bearer $token",
                                                id = "eq.$consultaId"
                                            )
                                        if (resultadoConsulta.isSuccessful) {
                                            consultaOnline = resultadoConsulta.body()?.firstOrNull()
                                        }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Error al enviar: ${respuesta.code()}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Error de conexión con Supabase",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } finally {
                                    enviandoMensaje = false
                                }
                            }
                        }
                    },
                    enabled = !enviandoMensaje && consultaOnline != null,
                    modifier = Modifier
                        .background(verde, shape = RoundedCornerShape(20.dp))
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
