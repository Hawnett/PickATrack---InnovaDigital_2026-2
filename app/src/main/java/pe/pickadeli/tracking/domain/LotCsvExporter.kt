package pe.pickadeli.tracking.domain

import java.time.LocalDate

/** Exportación CSV para Excel en español (sección 8). */
object LotCsvExporter {
    const val BOM = "﻿"
    const val SEPARATOR = ";"
    const val EOL = "\r\n"

    val HEADERS = listOf(
        "Fecha cierre", "Hora cierre", "Código", "Producto", "Línea", "Lote", "Unidad",
        "Cantidad esperada", "Cantidad real (Producción)", "Insumo utilizado", "Unidad insumo",
        "Rendimiento", "Motivo Producción", "Observaciones Producción", "Fecha carga", "Hora carga",
        "Cantidad cargada (Logística)", "Motivo Logística", "Observaciones Logística", "Estado",
    )

    /** `registros_lotes_AAAA-MM-DD.csv` */
    fun fileName(today: LocalDate): String = "registros_lotes_$today.csv"

    fun export(lots: List<Lot>, catalog: Catalog): String = buildString {
        append(BOM)
        append(HEADERS.joinToString(SEPARATOR) { escape(it) }).append(EOL)
        lots.forEach { append(row(it, catalog).joinToString(SEPARATOR) { v -> escape(v) }).append(EOL) }
    }

    private fun row(lot: Lot, catalog: Catalog): List<String> {
        val product = catalog.find(lot.code)
        val s = lot.shipment
        return listOf(
            Formats.date(lot.date),
            Formats.time(lot.time),
            lot.code,
            protect(product?.name ?: lot.code),
            product?.line.orEmpty(),
            lot.lotNumber,
            product?.unit.orEmpty(),
            lot.plannedQty.toString(),
            lot.producedQty.toString(),
            lot.inputUsed?.let { Formats.decimal(it) }.orEmpty(),
            product?.inputUnit.orEmpty(),
            lot.inputUsed?.let { Formats.decimal(Yield.of(lot.producedQty, it)) }.orEmpty(),
            protect(lot.reason),
            protect(lot.notes),
            s?.let { Formats.date(it.date) }.orEmpty(),
            s?.let { Formats.time(it.time) }.orEmpty(),
            s?.shippedQty?.toString().orEmpty(),
            protect(s?.reason.orEmpty()),
            protect(s?.notes.orEmpty()),
            lot.statusText,
        )
    }

    /** Antepone `'` si el texto libre podría interpretarse como fórmula en Excel. */
    fun protect(value: String): String =
        if (value.isNotEmpty() && value[0] in FORMULA_START) "'$value" else value

    /** Comillas dobles si contiene `;`, `"` o saltos de línea; duplica las comillas internas. */
    fun escape(value: String): String =
        if (value.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value

    private val FORMULA_START = setOf('=', '+', '-', '@', '\t', '\r')
}
