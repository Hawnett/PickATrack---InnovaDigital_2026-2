package pe.pickadeli.tracking.domain

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.max

enum class MovementType { IN, OUT, COUNT }

/** Un movimiento del kárdex de un producto en un día. */
data class KardexMovement(
    val type: MovementType,
    val time: LocalTime,
    /** Lote del ingreso o la salida; null en conteos. */
    val lotNumber: String?,
    /** Cantidad con signo: +ingreso, −salida, ajuste del conteo. */
    val signedQty: Int,
    /** Cantidad contada (solo conteos). */
    val countedQty: Int?,
    /** Saldo acumulado después del movimiento. */
    val balance: Int,
)

/** Resultado del kárdex de un producto en un día (sección 5.7, paso 3). */
data class KardexDay(
    val product: Product,
    val date: LocalDate,
    val initial: Int,
    val totalIn: Int,
    val totalOut: Int,
    /** Último contado del día, o null si no hubo conteo. */
    val lastCount: Int?,
    /** Suma de ajustes del día, o null si no hubo conteo. */
    val adjustment: Int?,
    val finalStock: Int,
    val movements: List<KardexMovement>,
) {
    val required: Int get() = product.requiredStock
    val toProduce: Int get() = max(0, required - finalStock)
    val isBelowRequired: Boolean get() = finalStock < required
}

/** Algoritmo exacto de la sección 5.7. */
class KardexCalculator(private val catalog: Catalog = Catalog.Default) {

    /** Resumen diario: una fila por producto del catálogo. */
    fun summary(date: LocalDate, lots: List<Lot>, counts: List<StockCount>): List<KardexDay> =
        catalog.products.map { day(it, date, lots, counts) }

    fun day(product: Product, date: LocalDate, lots: List<Lot>, counts: List<StockCount>): KardexDay {
        val productLots = lots.filter { it.code == product.code }
        val productCounts = counts.filter { it.code == product.code }
        val initial = initialStock(product, date, activeDays(lots, counts), productLots, productCounts)
        return walk(product, date, initial, productLots, productCounts)
    }

    /**
     * Stock inicial de [date]: stockBase arrastrando el stock final de cada día anterior
     * que tenga algún movimiento (de cualquier producto), en orden cronológico.
     */
    private fun initialStock(
        product: Product,
        date: LocalDate,
        activeDays: Set<LocalDate>,
        productLots: List<Lot>,
        productCounts: List<StockCount>,
    ): Int = activeDays.filter { it < date }.sorted().fold(product.baseStock) { stock, day ->
        walk(product, day, stock, productLots, productCounts).finalStock
    }

    private fun activeDays(lots: List<Lot>, counts: List<StockCount>): Set<LocalDate> = buildSet {
        lots.forEach { lot ->
            add(lot.date)
            lot.shipment?.let { add(it.date) }
        }
        counts.forEach { add(it.date) }
    }

    private class Event(
        val time: LocalTime,
        /** 0 = movimientos de lotes, 1 = conteos (a igual hora, primero los lotes). */
        val group: Int,
        /** Orden de registro (id). */
        val seq: Long,
        /** Dentro del mismo lote: 0 = ingreso, 1 = salida. */
        val sub: Int,
        val lot: Lot?,
        val count: StockCount?,
    )

    private val eventOrder = compareBy<Event>({ it.time }, { it.group }, { it.seq }, { it.sub })

    private fun walk(
        product: Product,
        date: LocalDate,
        initial: Int,
        productLots: List<Lot>,
        productCounts: List<StockCount>,
    ): KardexDay {
        val events = buildList {
            productLots.forEach { lot ->
                if (lot.date == date) add(Event(lot.time, 0, lot.id, 0, lot, null))
                val s = lot.shipment
                if (s != null && s.date == date) add(Event(s.time, 0, lot.id, 1, lot, null))
            }
            productCounts.forEach { c ->
                if (c.date == date) add(Event(c.time, 1, c.id, 0, null, c))
            }
        }.sortedWith(eventOrder)

        var balance = initial
        var totalIn = 0
        var totalOut = 0
        var lastCount: Int? = null
        var adjustment: Int? = null
        val movements = events.map { e ->
            when {
                e.count != null -> {
                    val adj = e.count.countedQty - balance
                    balance = e.count.countedQty
                    lastCount = e.count.countedQty
                    adjustment = (adjustment ?: 0) + adj
                    KardexMovement(MovementType.COUNT, e.time, null, adj, e.count.countedQty, balance)
                }
                e.sub == 0 -> {
                    val qty = e.lot!!.producedQty
                    balance += qty
                    totalIn += qty
                    KardexMovement(MovementType.IN, e.time, e.lot.lotNumber, qty, null, balance)
                }
                else -> {
                    val qty = e.lot!!.shipment!!.shippedQty
                    balance -= qty
                    totalOut += qty
                    KardexMovement(MovementType.OUT, e.time, e.lot.lotNumber, -qty, null, balance)
                }
            }
        }
        return KardexDay(product, date, initial, totalIn, totalOut, lastCount, adjustment, balance, movements)
    }
}
