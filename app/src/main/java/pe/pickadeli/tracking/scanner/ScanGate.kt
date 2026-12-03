package pe.pickadeli.tracking.scanner

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Deja pasar solo la primera lectura útil. La cámara entrega muchos cuadros por segundo
 * y el mismo QR se detecta varias veces; el escáner se cierra con la primera.
 * Es seguro llamarlo desde el hilo del analizador.
 */
class ScanGate {
    private val done = AtomicBoolean(false)

    val isDone: Boolean get() = done.get()

    /** Primer valor no vacío de [values] (sin espacios en los extremos) la primera vez; después, null. */
    fun offer(values: List<String?>): String? {
        val value = values.firstNotNullOfOrNull { v -> v?.trim()?.takeIf { it.isNotEmpty() } } ?: return null
        return if (done.compareAndSet(false, true)) value else null
    }
}
