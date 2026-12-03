package pe.pickadeli.tracking.scanner

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.Closeable

/**
 * Analiza los cuadros de CameraX con ML Kit (solo QR) y entrega el texto del primer
 * QR leído. ML Kit también lee los QR en espejo (p. ej. en la pantalla de otro celular
 * vista por la cámara frontal o reflejados), así que no hace falta voltear la imagen.
 */
class QrAnalyzer(private val onCode: (String) -> Unit) : ImageAnalysis.Analyzer, Closeable {
    private val scanner = newScanner()
    private val gate = ScanGate()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        if (gate.isDone || media == null) {
            proxy.close()
            return
        }
        val input = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
        scanner.process(input)
            .addOnSuccessListener { barcodes -> gate.offer(barcodes.map { it.rawValue })?.let(onCode) }
            .addOnCompleteListener { proxy.close() }
    }

    override fun close() = scanner.close()

    companion object {
        fun newScanner(): BarcodeScanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
    }
}
