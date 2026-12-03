package pe.pickadeli.tracking.ui.admin

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Escribe el CSV en la caché de la app y lo comparte con el menú del sistema (sección 8). */
object CsvSharing {
    private const val DIR = "exports"
    const val MIME = "text/csv"

    fun authority(context: Context) = "${context.packageName}.fileprovider"

    /**
     * Guarda [content] en UTF-8 (el BOM ya viene en el texto) y devuelve su Uri de FileProvider.
     * Borra exportaciones anteriores para no acumular archivos.
     */
    suspend fun write(context: Context, fileName: String, content: String): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        FileProvider.getUriForFile(context, authority(context), file)
    }

    /**
     * El Uri va también como ClipData: así el permiso de lectura pasa al menú de compartir
     * del sistema (que lee el archivo para la vista previa) y a la app elegida. Sin esto,
     * en un Xiaomi con Android 13 el menú fallaba con «Permission Denial».
     */
    fun shareIntent(uri: Uri, fileName: String): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Exportar a Excel (CSV)")
    }
}
