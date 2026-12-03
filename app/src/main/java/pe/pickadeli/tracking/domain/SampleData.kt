package pe.pickadeli.tracking.domain

import java.time.LocalDate
import java.time.LocalTime

/**
 * Datos de ejemplo de la sección 10, con fechas relativas a [today].
 * Se generan en el orden de inserción para que los números de lote salgan correlativos.
 */
object SampleData {
    data class Dataset(val lots: List<Lot>, val counts: List<StockCount>)

    private data class Row(
        val daysAgo: Long,
        val code: String,
        val produced: Int,
        val input: Double,
        val time: String,
        val reason: String = "",
        val notes: String = "",
        val ship: ShipRow?,
    )

    private data class ShipRow(val qty: Int, val time: String, val reason: String = "", val notes: String = "")

    private val rows = listOf(
        Row(2, "PRD-1001", 280, 30.0, "07:40:12", ship = ShipRow(280, "09:10:05")),
        Row(2, "PRD-1002", 120, 60.0, "07:55:40", ship = ShipRow(120, "09:15:31")),
        Row(2, "PRD-1003", 76, 45.0, "08:10:03", "Merma", "Camote con partes en mal estado", ShipRow(76, "09:20:44")),
        Row(2, "PRD-1004", 150, 65.0, "08:30:27", ship = ShipRow(148, "09:30:10", "Producto dañado", "2 paquetes rotos al cargar")),
        Row(2, "PRD-1005", 100, 15.0, "08:45:51", ship = ShipRow(100, "09:40:22")),
        Row(1, "PRD-1001", 295, 31.5, "07:35:18", "Rendimiento", "El pollo rindió más de lo esperado", ShipRow(295, "09:05:47")),
        Row(1, "PRD-1002", 118, 60.0, "07:50:09", "Merma", ship = ShipRow(118, "09:12:30")),
        Row(1, "PRD-1003", 80, 45.0, "08:05:55", ship = ShipRow(80, "09:18:02")),
        Row(1, "PRD-1004", 150, 65.0, "08:20:36", ship = ShipRow(150, "09:25:14")),
        Row(1, "PRD-1005", 100, 15.0, "08:40:41", ship = ShipRow(100, "09:35:59")),
        Row(0, "PRD-1001", 280, 30.0, "07:45:20", ship = ShipRow(280, "09:00:33")),
        Row(0, "PRD-1002", 112, 58.0, "08:00:08", "Insumo insuficiente", "Llegaron 58 kg de choclo", null),
    )

    private val countRows = listOf("PRD-1002" to 23, "PRD-1004" to 30)
    private val COUNT_TIME: LocalTime = LocalTime.of(18, 0, 0)
    const val COUNT_NOTES = "Conteo de cierre"

    fun build(today: LocalDate, catalog: Catalog = Catalog.Default): Dataset {
        val lots = mutableListOf<Lot>()
        rows.forEachIndexed { index, r ->
            val date = today.minusDays(r.daysAgo)
            val product = requireNotNull(catalog.find(r.code)) { "Producto ${r.code} no está en el catálogo" }
            lots += Lot(
                id = index + 1L,
                code = r.code,
                lotNumber = LotNumbering.next(date, lots),
                plannedQty = product.plannedPerLot,
                producedQty = r.produced,
                inputUsed = r.input,
                date = date,
                time = LocalTime.parse(r.time),
                reason = r.reason,
                notes = r.notes,
                shipment = r.ship?.let { Shipment(it.qty, date, LocalTime.parse(it.time), it.reason, it.notes) },
            )
        }

        val yesterday = today.minusDays(1)
        val kardex = KardexCalculator(catalog)
        val counts = mutableListOf<StockCount>()
        countRows.forEachIndexed { index, (code, counted) ->
            val product = requireNotNull(catalog.find(code))
            val system = kardex.day(product, yesterday, lots, counts).finalStock
            counts += StockCount(index + 1L, code, yesterday, COUNT_TIME, counted, system, COUNT_NOTES)
        }
        return Dataset(lots, counts)
    }
}
