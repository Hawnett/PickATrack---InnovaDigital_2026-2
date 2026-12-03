package pe.pickadeli.tracking.domain

import java.time.LocalDate
import java.time.LocalTime

/** Confirmación de carga de Logística sobre un lote. */
data class Shipment(
    val shippedQty: Int,
    val date: LocalDate,
    val time: LocalTime,
    val reason: String = "",
    val notes: String = "",
)

/** Lote cerrado por Producción. */
data class Lot(
    val id: Long = 0,
    val code: String,
    val lotNumber: String,
    /** Copiado del catálogo al crear; no cambia si luego cambia el catálogo. */
    val plannedQty: Int,
    val producedQty: Int,
    val inputUsed: Double?,
    val date: LocalDate,
    val time: LocalTime,
    val reason: String = "",
    val notes: String = "",
    /** null = pendiente de carga. */
    val shipment: Shipment? = null,
) {
    val isPending: Boolean get() = shipment == null
    val hasProductionDiff: Boolean get() = producedQty != plannedQty
    val hasShipmentDiff: Boolean get() = shipment != null && shipment.shippedQty != producedQty
    val hasAnyDiff: Boolean get() = hasProductionDiff || hasShipmentDiff

    /** Etiquetas de estado, sección 5.3. */
    val statusLabels: List<StatusLabel>
        get() = when {
            isPending && hasProductionDiff -> listOf(StatusLabel.PENDING, StatusLabel.WITH_DIFFERENCES)
            isPending -> listOf(StatusLabel.PENDING)
            hasAnyDiff -> listOf(StatusLabel.WITH_DIFFERENCES)
            else -> listOf(StatusLabel.NO_DIFFERENCES)
        }

    /** Texto de estado unido con « · » (CSV y accesibilidad). */
    val statusText: String get() = statusLabels.joinToString(" · ") { it.text }
}

/** Conteo físico de inventario de un producto. */
data class StockCount(
    val id: Long = 0,
    val code: String,
    val date: LocalDate,
    val time: LocalTime,
    val countedQty: Int,
    /** Saldo según el sistema en el momento del conteo. */
    val systemQty: Int,
    val notes: String = "",
) {
    val difference: Int get() = countedQty - systemQty
}

enum class Tone { OK, WARNING, INFO, ERROR }

enum class StatusLabel(val text: String, val tone: Tone) {
    PENDING("Pendiente de carga", Tone.INFO),
    WITH_DIFFERENCES("Con diferencias", Tone.WARNING),
    NO_DIFFERENCES("Sin diferencias", Tone.OK),
}
