package pe.pickadeli.tracking.data.local

import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.Shipment
import pe.pickadeli.tracking.domain.StockCount
import java.time.LocalDate
import java.time.LocalTime

internal fun LocalDate.toDb(): Long = toEpochDay()
internal fun LocalTime.toDb(): Int = toSecondOfDay()
internal fun Long.toLocalDate(): LocalDate = LocalDate.ofEpochDay(this)
internal fun Int.toLocalTime(): LocalTime = LocalTime.ofSecondOfDay(toLong())

fun LotEntity.toDomain(): Lot {
    val shipment = if (shippedQty != null && shipDate != null && shipTime != null) {
        Shipment(shippedQty, shipDate.toLocalDate(), shipTime.toLocalTime(), shipReason.orEmpty(), shipNotes.orEmpty())
    } else null
    return Lot(
        id = id,
        code = code,
        lotNumber = lotNumber,
        plannedQty = plannedQty,
        producedQty = producedQty,
        inputUsed = inputUsed,
        date = closeDate.toLocalDate(),
        time = closeTime.toLocalTime(),
        reason = reason,
        notes = notes,
        shipment = shipment,
    )
}

fun Lot.toEntity(): LotEntity = LotEntity(
    id = id,
    code = code,
    lotNumber = lotNumber,
    plannedQty = plannedQty,
    producedQty = producedQty,
    inputUsed = inputUsed,
    closeDate = date.toDb(),
    closeTime = time.toDb(),
    reason = reason,
    notes = notes,
    shippedQty = shipment?.shippedQty,
    shipDate = shipment?.date?.toDb(),
    shipTime = shipment?.time?.toDb(),
    shipReason = shipment?.reason,
    shipNotes = shipment?.notes,
)

fun StockCountEntity.toDomain(): StockCount = StockCount(
    id = id,
    code = code,
    date = countDate.toLocalDate(),
    time = countTime.toLocalTime(),
    countedQty = countedQty,
    systemQty = systemQty,
    notes = notes,
)

fun StockCount.toEntity(): StockCountEntity = StockCountEntity(
    id = id,
    code = code,
    countDate = date.toDb(),
    countTime = time.toDb(),
    countedQty = countedQty,
    systemQty = systemQty,
    notes = notes,
)
