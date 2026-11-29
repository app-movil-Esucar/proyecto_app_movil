package com.example.esucar.model

data class MaterialEstudio(
    val nombre: String,
    val estado: String = "Pendiente",
    val id: Int = 0,
    val codigoAsignatura: String = "",
    val unidad: String = "Unidad 1",
    val tipo: String = "PDF",
    val fecha: String = "10 Oct 2024",
    val urlRemota: String = "",
    val rutaLocal: String = "",
    val esDescargado: Boolean = false,
    val sinArchivo: Boolean = false,
    val idRemoto: Int = 0
)
