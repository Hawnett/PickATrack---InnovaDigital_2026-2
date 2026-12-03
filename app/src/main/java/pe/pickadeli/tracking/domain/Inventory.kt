package pe.pickadeli.tracking.domain

import java.time.LocalDate
import java.time.LocalTime

/** Indicadores del resumen diario de Inventario (sección 6.4). */
data class InventoryIndicators(
    val toProduce: Int,
    val belowRequired: Int,
    val products: Int,
    val totalIn: Int,
    val totalOut: Int,
) {
    /** «2 de 5» */
    val belowRequiredText: String get() = "$belowRequired de $products"

    companion object {
        fun of(summary: List<KardexDay>) = InventoryIndicators(
            toProduce = summary.sumOf { it.toProduce },
            belowRequired = summary.count { it.isBelowRequired },
            products = summary.size,
            totalIn = summary.sumOf { it.totalIn },
            totalOut = summary.sumOf { it.totalOut },
        )
    }
}

/** Textos de «Inventario · Kárdex y conteo». */
object InventoryTexts {
    const val FORMULAS =
        "Stock final = stock inicial + ingresos − salidas. Ingresos: cierres de Producción. " +
            "Salidas: cargas de Logística. Un conteo físico reemplaza el saldo en ese momento. " +
            "A producir = requerido − stock final (si es mayor que 0)."
    const val COUNT_HELP =
        "Reemplaza al formulario de conteo. Escriba lo que cuenta físicamente; deje en blanco lo que no contó."
    const val INITIAL = "Stock inicial"
    const val NO_MOVEMENTS = "Sin movimientos este día."

    /** «Resumen diario del 02/12/2026 (hoy)» */
    fun summaryTitle(date: LocalDate, today: LocalDate): String =
        "Resumen diario del ${Formats.date(date)}" + if (date == today) " (hoy)" else ""

    /** «Conteo de inventario · hoy 02/12/2026» */
    fun countTitle(today: LocalDate): String = "Conteo de inventario · hoy ${Formats.date(today)}"

    /** «Kárdex · 02/12/2026 (hoy)» */
    fun kardexSubtitle(date: LocalDate, today: LocalDate): String =
        "Kárdex del ${Formats.date(date)}" + if (date == today) " (hoy)" else ""

    /** Cantidad con signo o «—» si no hubo (conteo y ajuste sin conteo en el día). */
    fun signedOrDash(n: Int?): String = n?.let { Formats.signed(it) } ?: LotDetails.EMPTY

    fun movementLabel(m: KardexMovement): String = when (m.type) {
        MovementType.IN -> "Ingreso · cierre de Producción"
        MovementType.OUT -> "Salida · carga de Logística"
        MovementType.COUNT -> "Conteo físico: ${m.countedQty}"
    }

    /** Proporción stock final / requerido para la mini barra, entre 0 y 1. */
    fun coverage(day: KardexDay): Float =
        if (day.required <= 0) 1f else (day.finalStock.toFloat() / day.required).coerceIn(0f, 1f)
}

/** Producto contado, listo para guardar. */
data class CountEntry(val product: Product, val countedQty: Int)

sealed interface CountValidation {
    /** [code] = fila con el error; null si el error es del formulario completo. */
    data class Invalid(val code: String?, val message: String) : CountValidation
    data class Valid(val entries: List<CountEntry>) : CountValidation
}

/** Reglas del conteo de inventario (sección 5.8). */
object StockCountForm {
    const val NONE = "Ingrese al menos una cantidad contada."
    const val INVALID = "La cantidad contada debe ser un número entero (0 o más)."
    const val MATCHES = "Coincide con el sistema"

    /** «Según sistema: 135 paquetes» */
    fun systemLine(systemQty: Int, unit: String): String = "Según sistema: ${Formats.quantity(systemQty, unit)}"

    /** Diferencia en vivo de una fila; null si está vacía. */
    fun feedback(text: String, systemQty: Int, unit: String): Feedback? = when (val c = QuantityCheck.of(text, systemQty)) {
        QuantityCheck.Empty -> null
        QuantityCheck.Invalid -> Feedback(ProductionForm.LIVE_INVALID, Tone.ERROR)
        is QuantityCheck.Valid ->
            if (c.matches) Feedback(MATCHES, Tone.OK)
            else Feedback("Diferencia: ${Formats.signedQuantity(c.difference, unit)}", Tone.WARNING)
    }

    /** Valida en el orden del catálogo: primero filas inválidas; luego, que haya al menos una. */
    fun validate(texts: Map<String, String>, products: List<Product>): CountValidation {
        val entries = mutableListOf<CountEntry>()
        for (p in products) {
            when (val q = Validation.parseQuantity(texts[p.code].orEmpty())) {
                Parsed.Empty -> Unit
                Parsed.Invalid -> return CountValidation.Invalid(p.code, INVALID)
                is Parsed.Valid -> entries += CountEntry(p, q.value)
            }
        }
        return if (entries.isEmpty()) CountValidation.Invalid(null, NONE) else CountValidation.Valid(entries)
    }

    /**
     * Conteos a guardar, con la fecha de hoy. [systemQty] es el stock final de hoy de cada producto
     * en el momento de guardar.
     */
    fun build(
        entries: List<CountEntry>,
        systemQty: (Product) -> Int,
        today: LocalDate,
        time: LocalTime,
        notes: String,
    ): List<StockCount> = entries.map {
        StockCount(
            code = it.product.code,
            date = today,
            time = time,
            countedQty = it.countedQty,
            systemQty = systemQty(it.product),
            notes = notes.trim().take(ProductionForm.NOTES_MAX_LENGTH),
        )
    }

    /** «130 contados · sistema 135 · −5» */
    fun countLine(count: StockCount): String =
        "${count.countedQty} contados · sistema ${count.systemQty} · ${Formats.signed(count.difference)}"
}
