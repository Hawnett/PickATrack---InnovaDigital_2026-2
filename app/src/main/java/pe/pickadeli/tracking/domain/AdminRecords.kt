package pe.pickadeli.tracking.domain

import java.time.LocalDate

/** Fila de la lista del administrador (sección 6.6). */
data class AdminRow(
    val lot: Lot,
    val product: Product,
    /** «Pollo a la plancha (paquete 250 g)» */
    val name: String,
    /** «PRD-1001 · Cierre 02/12/2026 · 07:45 · Lote L-0212-001» */
    val line: String,
    val expected: String,
    val real: String,
    /** Real resaltada si difiere del plan. */
    val realDiffers: Boolean,
    /** Cantidad cargada o «—» si está pendiente. */
    val shipped: String,
    /** Cargada resaltada si difiere de la real. */
    val shippedDiffers: Boolean,
)

/** Resultado de pulsar «Exportar a Excel (CSV)». */
sealed interface CsvExport {
    data class File(val fileName: String, val content: String, val rows: Int) : CsvExport
    data class Nothing(val message: String) : CsvExport
}

object AdminRecords {
    const val TITLE = "Administrador · Registros de lotes"
    const val EXPORT_EMPTY = "No hay registros para exportar con estos filtros."
    const val NO_RESULTS = "No hay registros con estos filtros."

    fun row(lot: Lot, catalog: Catalog): AdminRow {
        val product = catalog.productFor(lot.code)
        return AdminRow(
            lot = lot,
            product = product,
            name = product.name,
            line = "${lot.code} · Cierre ${Formats.dateTime(lot.date, lot.time)} · Lote ${lot.lotNumber}",
            expected = lot.plannedQty.toString(),
            real = lot.producedQty.toString(),
            realDiffers = lot.hasProductionDiff,
            shipped = lot.shipment?.shippedQty?.toString() ?: LotDetails.EMPTY,
            shippedDiffers = lot.hasShipmentDiff,
        )
    }

    /** «de 12 en total» */
    fun totalLabel(total: Int): String = "de $total en total"

    /** Exporta lo filtrado, en el mismo orden que la lista. */
    fun export(filtered: List<Lot>, catalog: Catalog, today: LocalDate): CsvExport =
        if (filtered.isEmpty()) CsvExport.Nothing(EXPORT_EMPTY)
        else CsvExport.File(LotCsvExporter.fileName(today), LotCsvExporter.export(filtered, catalog), filtered.size)

    /** Hay algún filtro aplicado (para habilitar «Limpiar filtros»). */
    fun isFiltered(filter: LotFilter): Boolean = filter != LotFilter()
}
