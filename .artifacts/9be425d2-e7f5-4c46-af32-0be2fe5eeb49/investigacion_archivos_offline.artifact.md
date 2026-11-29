# Propuesta de Arquitectura y Gestión de Archivos Fuera de Línea (Offline)

## 1. Visión General
Esta investigación describe cómo gestionar la descarga, almacenamiento local y visualización de archivos (principalmente PDFs y material de estudio) en la aplicación **ESUCAR** sin requerir conexión continua a la base de datos remota o a internet.

---

## 2. Arquitectura Offline-First

```mermaid
flowchart TD
    A[Usuario en DetalleMaterial] -->|Click Descargar| B{¿Hay Conexión?}
    B -->|Sí| C[Descargar vía Retrofit/OkHttp desde Supabase Storage]
    B -->|No / Modo Demo| D[Generar/Usar archivo en Almacenamiento Local]
    C --> E[Guardar archivo en context.filesDir/materiales/]
    D --> E
    E --> F[Actualizar SQLite: es_descargado = 1, ruta_local = path]
    F --> G[Actualizar Interfaz a 'Descargado']

    H[Usuario abre App en Modo Offline] --> I[Consultar SQLite local]
    I --> J[PantallaSinConexion / DetalleMaterial]
    J -->|Click Abrir| K[Visualizador Nativo PDF con PdfRenderer o Intent FileProvider]
```

---

## 3. Componentes Principales a Desarrollar

### A. Almacenamiento Físico Local (`File Management`)
- **Ubicación:** Usar `context.filesDir` (almacenamiento interno privado de la app).
- **Ventaja:** No requiere permisos de almacenamiento externos a partir de Android 10 (API 29+) y los archivos son seguros y aislados para la aplicación.
- **Estructura de Carpetas:** `/data/user/0/com.example.esucar/files/materiales/`

### B. Persistencia en Base de Datos Local (`DatabaseHelper.kt`)
Modificar la tabla `materiales` existente en `SQLiteOpenHelper` para almacenar el estado de la descarga local.

#### Cambios en la Tabla `materiales`:
- `url_remota` TEXT (URL del archivo en Supabase Storage o servidor)
- `ruta_local` TEXT (Ruta absoluta del archivo guardado en el dispositivo)
- `es_descargado` INTEGER (1 si está disponible offline, 0 si no)

### C. Gestor de Descargas (`DownloaderService` / `Retrofit`)
Implementar descarga asíncrona mediante **Retrofit (OkHttp Streaming)** o **Android DownloadManager**:

```kotlin
interface ApiService {
    @GET
    @Streaming
    suspend fun descargarArchivo(@Url url: String): Response<ResponseBody>
}
```

### D. Visualizador de PDFs Nativo en Compose (`PdfRenderer`)
Android incluye la API nativa `android.graphics.pdf.PdfRenderer`, que permite renderizar las páginas de un archivo PDF directamente en imágenes/bitmaps dentro de Jetpack Compose sin depender de librerías externas de terceros.

---

## 4. Plan de Implementación Paso a Paso en el Código

| Componente | Archivo | Modificación Proyectada |
| :--- | :--- | :--- |
| **Modelo** | [MaterialEstudio.kt](file:///C:/Users/Luciano%20Grandi/Desktop/Javiera%20Duoc/esucar/proyecto_app_movil/app/src/main/java/com/example/esucar/model/MaterialEstudio.kt) | Agregar campos `urlRemota`, `rutaLocal` y `esDescargado`. |
| **Base de Datos** | [DatabaseHelper.kt](file:///C:/Users/Luciano%20Grandi/Desktop/Javiera%20Duoc/esucar/proyecto_app_movil/app/src/main/java/com/example/esucar/database/DatabaseHelper.kt) | Actualizar esquema SQLite, métodos `guardarDescargaLocal()` y `obtenerMaterialesDescargados()`. |
| **API/Red** | [ApiService.kt](file:///C:/Users/Luciano%20Grandi/Desktop/Javiera%20Duoc/esucar/proyecto_app_movil/app/src/main/java/com/example/esucar/network/ApiService.kt) | Agregar endpoint de descarga streaming (`ResponseBody`). |
| **UI Detalle** | [DetalleMaterial.kt](file:///C:/Users/Luciano%20Grandi/Desktop/Javiera%20Duoc/esucar/proyecto_app_movil/app/src/main/java/com/example/esucar/ui/screen/DetalleMaterial.kt) | Conectar el botón "Descargar" a la lógica de guardado local y actualizar el botón "Abrir". |
| **UI Visor PDF** | `VisorPDF.kt` **[NUEVO]** | Crear pantalla con `PdfRenderer` para mostrar el documento página por página. |
| **UI Sin Conexión** | [SinConexion.kt](file:///C:/Users/Luciano%20Grandi/Desktop/Javiera%20Duoc/esucar/proyecto_app_movil/app/src/main/java/com/example/esucar/ui/screen/SinConexion.kt) | Conectar con `obtenerMaterialesDescargados()` para abrir directamente los materiales locales. |

---

## 5. Snippets de Código de Referencia

### 1. Guardado de Archivo en Almacenamiento Interno
```kotlin
fun guardarArchivoLocal(context: Context, nombreArchivo: String, body: ResponseBody): File? {
    return try {
        val carpeta = File(context.filesDir, "materiales").apply { if (!exists()) mkdirs() }
        val archivoLocal = File(carpeta, nombreArchivo)

        body.byteStream().use { input ->
            archivoLocal.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        archivoLocal
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
```

### 2. Renderizado de PDF con `PdfRenderer` en Jetpack Compose
```kotlin
@Composable
fun VisualizadorPdfScreen(file: File) {
    var bitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }

    LaunchedEffect(file) {
        withContext(Dispatchers.IO) {
            val fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(fileDescriptor)
            val list = mutableListOf<Bitmap>()

            for (i in 0 until pdfRenderer.pageCount) {
                val page = pdfRenderer.openPage(i)
                val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                list.add(bitmap)
                page.close()
            }
            pdfRenderer.close()
            bitmaps = list
        }
    }

    LazyColumn {
        items(bitmaps) { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().padding(8.dp)
            )
        }
    }
}
```
