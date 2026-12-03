package pe.pickadeli.tracking.domain

import java.time.LocalDate
import java.time.LocalTime

/** Fecha fija para que las pruebas no dependan del reloj. */
val TODAY: LocalDate = LocalDate.of(2026, 12, 2)
val YESTERDAY: LocalDate = TODAY.minusDays(1)

val catalog = Catalog.Default

fun product(code: String): Product = catalog.find(code)!!

fun t(text: String): LocalTime = LocalTime.parse(text)

fun lot(
    id: Long,
    code: String = "PRD-1001",
    produced: Int = product(code).plannedPerLot,
    date: LocalDate = TODAY,
    time: String = "08:00:00",
    shipment: Shipment? = null,
    input: Double? = null,
    reason: String = "",
    notes: String = "",
) = Lot(
    id = id,
    code = code,
    lotNumber = "L-TEST-%03d".format(id),
    plannedQty = product(code).plannedPerLot,
    producedQty = produced,
    inputUsed = input,
    date = date,
    time = t(time),
    reason = reason,
    notes = notes,
    shipment = shipment,
)

fun ship(qty: Int, date: LocalDate = TODAY, time: String = "09:00:00", reason: String = "", notes: String = "") =
    Shipment(qty, date, t(time), reason, notes)
