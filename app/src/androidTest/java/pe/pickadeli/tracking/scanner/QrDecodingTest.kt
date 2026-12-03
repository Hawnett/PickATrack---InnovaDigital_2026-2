package pe.pickadeli.tracking.scanner

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.domain.CatalogData

/**
 * Los QR de prueba del prototipo (qr_prueba/ y qr_prueba_espejo/, copiados en assets)
 * se leen con el mismo cliente de ML Kit que usa el escáner, sin voltear la imagen.
 */
@RunWith(AndroidJUnit4::class)
class QrDecodingTest {
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets
    private val scanner = QrAnalyzer.newScanner()

    @After
    fun tearDown() = scanner.close()

    private fun load(path: String): Bitmap = assets.open(path).use { BitmapFactory.decodeStream(it) }

    private fun decode(bitmap: Bitmap): String? =
        ScanGate().offer(Tasks.await(scanner.process(InputImage.fromBitmap(bitmap, 0))).map { it.rawValue })

    @Test
    fun printedQr_isRead() {
        CatalogData.products.forEach { assertEquals(it.code, decode(load("qr/normal/${it.code}.png"))) }
    }

    @Test
    fun mirroredQr_isRead() {
        CatalogData.products.forEach { assertEquals(it.code, decode(load("qr/espejo/${it.code}.png"))) }
    }
}
