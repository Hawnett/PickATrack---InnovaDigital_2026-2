package pe.pickadeli.tracking.domain

/** Fila «etiqueta: valor» de un resumen. [prominent] = la cantidad principal, en grande. */
data class SummaryRow(
    val label: String,
    val value: String,
    val tone: Tone? = null,
    val prominent: Boolean = false,
)

/** Contenido de la pantalla de Confirmación (sección 6.5). */
data class ConfirmationContent(
    val title: String,
    val subtitle: String,
    /** ⚠ naranja si true; ✓ verde si false. */
    val withDifferences: Boolean,
    val rows: List<SummaryRow>,
)

object Confirmations {
    const val LOT_CLOSED = "Cierre guardado"
    const val LOT_CLOSED_WITH_DIFFERENCES = "Cierre guardado con diferencias"
    const val LOT_CLOSED_SUBTITLE = "Queda pendiente de carga por Logística."

    /** Confirmación de un cierre de Producción. */
    fun lotClosed(lot: Lot, product: Product): ConfirmationContent {
        val unit = product.unit
        val rows = buildList {
            add(SummaryRow("Producto", "${product.name} · ${product.code}"))
            add(SummaryRow("Lote", lot.lotNumber))
            add(SummaryRow("Cantidad real entregada", Formats.quantity(lot.producedQty, unit), prominent = true))
            add(SummaryRow("Cantidad esperada (plan)", Formats.quantity(lot.plannedQty, unit)))
            if (lot.hasProductionDiff) {
                add(SummaryRow("Diferencia", Formats.signedQuantity(lot.producedQty - lot.plannedQty, unit), Tone.WARNING))
            }
            if (lot.reason.isNotEmpty()) add(SummaryRow("Motivo", lot.reason))
            lot.inputUsed?.let { add(SummaryRow("Rendimiento", Yield.describe(lot.producedQty, it, lot.plannedQty, product))) }
            if (lot.notes.isNotEmpty()) add(SummaryRow("Observaciones", lot.notes))
            add(SummaryRow("Fecha y hora", Formats.recordDateTime(lot.date, lot.time)))
        }
        return ConfirmationContent(
            title = if (lot.hasProductionDiff) LOT_CLOSED_WITH_DIFFERENCES else LOT_CLOSED,
            subtitle = LOT_CLOSED_SUBTITLE,
            withDifferences = lot.hasProductionDiff,
            rows = rows,
        )
    }

    const val SHIPPED = "Carga confirmada sin diferencias"
    const val SHIPPED_WITH_DIFFERENCE = "Carga confirmada con diferencia"
    const val SHIPPED_PRODUCTION_DIFFERENCE = "Carga confirmada (el lote tuvo diferencia en Producción)"
    const val SHIPPED_SUBTITLE = "La cantidad cargada sale del stock."

    /** Confirmación de una carga de Logística. */
    fun shipmentConfirmed(lot: Lot, product: Product): ConfirmationContent {
        val s = checkNotNull(lot.shipment) { "El lote ${lot.lotNumber} no tiene carga" }
        val unit = product.unit
        val rows = buildList {
            add(SummaryRow("Producto", "${product.name} · ${product.code}"))
            add(SummaryRow("Lote", lot.lotNumber))
            add(SummaryRow("Cantidad cargada", Formats.quantity(s.shippedQty, unit), prominent = true))
            add(SummaryRow("Cantidad registrada por Producción", Formats.quantity(lot.producedQty, unit)))
            if (lot.hasShipmentDiff) {
                add(SummaryRow("Diferencia", Formats.signedQuantity(s.shippedQty - lot.producedQty, unit), Tone.WARNING))
            }
            if (s.reason.isNotEmpty()) add(SummaryRow("Motivo", s.reason))
            if (lot.hasProductionDiff) {
                add(SummaryRow("En Producción", LogisticsForm.productionSummary(lot).text, Tone.WARNING))
            }
            if (s.notes.isNotEmpty()) add(SummaryRow("Observaciones", s.notes))
            add(SummaryRow("Fecha y hora", Formats.recordDateTime(s.date, s.time)))
        }
        return ConfirmationContent(
            title = when {
                lot.hasShipmentDiff -> SHIPPED_WITH_DIFFERENCE
                lot.hasProductionDiff -> SHIPPED_PRODUCTION_DIFFERENCE
                else -> SHIPPED
            },
            subtitle = SHIPPED_SUBTITLE,
            withDifferences = lot.hasAnyDiff,
            rows = rows,
        )
    }
}

object CountConfirmations {
    const val SAVED = "Conteo guardado"
    const val SAVED_WITH_DIFFERENCES = "Conteo guardado con diferencias"
    const val SUBTITLE = "El conteo corrige el stock final de hoy en el kárdex."

    /** Confirmación de un conteo: una línea por producto, en el orden del catálogo. */
    fun countSaved(counts: List<StockCount>, catalog: Catalog): ConfirmationContent {
        val order = catalog.products.withIndex().associate { it.value.code to it.index }
        val sorted = counts.sortedBy { order[it.code] ?: Int.MAX_VALUE }
        val withDifferences = counts.any { it.difference != 0 }
        val rows = buildList {
            sorted.forEach { c ->
                add(
                    SummaryRow(
                        catalog.productFor(c.code).name,
                        StockCountForm.countLine(c),
                        tone = if (c.difference != 0) Tone.WARNING else null,
                    )
                )
            }
            sorted.firstOrNull()?.notes?.takeIf { it.isNotEmpty() }?.let { add(SummaryRow("Observaciones", it)) }
            sorted.firstOrNull()?.let { add(SummaryRow("Fecha y hora", Formats.recordDateTime(it.date, it.time))) }
        }
        return ConfirmationContent(
            title = if (withDifferences) SAVED_WITH_DIFFERENCES else SAVED,
            subtitle = SUBTITLE,
            withDifferences = withDifferences,
            rows = rows,
        )
    }
}

/** Secciones del detalle del lote (sección 6.7). */
object LotDetails {
    const val EMPTY = "—"
    const val PENDING = "Pendiente de carga"

    private fun withDiff(qty: Int, reference: Int, unit: String): String =
        if (qty == reference) Formats.quantity(qty, unit)
        else "${Formats.quantity(qty, unit)} (${Formats.signed(qty - reference)})"

    private fun orEmpty(text: String) = text.ifEmpty { EMPTY }

    fun production(lot: Lot, product: Product): List<SummaryRow> = listOf(
        SummaryRow("Esperada", Formats.quantity(lot.plannedQty, product.unit)),
        SummaryRow(
            "Real",
            withDiff(lot.producedQty, lot.plannedQty, product.unit),
            tone = if (lot.hasProductionDiff) Tone.WARNING else null,
        ),
        SummaryRow("Insumo", lot.inputUsed?.let { "${Formats.decimal(it)} ${product.inputUnit}" } ?: EMPTY),
        SummaryRow(
            "Rendimiento",
            lot.inputUsed?.let { Yield.describe(lot.producedQty, it, lot.plannedQty, product) } ?: EMPTY,
        ),
        SummaryRow("Fecha y hora", Formats.recordDateTime(lot.date, lot.time)),
        SummaryRow("Motivo", orEmpty(lot.reason)),
        SummaryRow("Observaciones", orEmpty(lot.notes)),
    )

    /** Filas de la carga, o null si el lote sigue pendiente (se muestra [PENDING]). */
    fun logistics(lot: Lot, product: Product): List<SummaryRow>? {
        val s = lot.shipment ?: return null
        return listOf(
            SummaryRow(
                "Cantidad cargada",
                withDiff(s.shippedQty, lot.producedQty, product.unit),
                tone = if (lot.hasShipmentDiff) Tone.WARNING else null,
            ),
            SummaryRow("Fecha y hora", Formats.recordDateTime(s.date, s.time)),
            SummaryRow("Motivo", orEmpty(s.reason)),
            SummaryRow("Observaciones", orEmpty(s.notes)),
        )
    }
}
