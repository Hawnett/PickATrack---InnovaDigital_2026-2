package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KardexCalculatorTest {

    private val kardex = KardexCalculator(catalog)
    private val sample = SampleData.build(TODAY)

    private data class Row(val initial: Int, val ins: Int, val outs: Int, val final: Int, val required: Int, val toProduce: Int)

    private fun KardexDay.row() = Row(initial, totalIn, totalOut, finalStock, required, toProduce)

    @Test
    fun sampleData_todaySummary_matchesSpecTable() {
        val summary = kardex.summary(TODAY, sample.lots, sample.counts).associateBy { it.product.code }
        assertEquals(Row(40, 280, 280, 40, 300, 260), summary.getValue("PRD-1001").row())
        assertEquals(Row(23, 112, 0, 135, 140, 5), summary.getValue("PRD-1002").row())
        assertEquals(Row(12, 0, 0, 12, 90, 78), summary.getValue("PRD-1003").row())
        assertEquals(Row(30, 0, 0, 30, 160, 130), summary.getValue("PRD-1004").row())
        assertEquals(Row(18, 0, 0, 18, 110, 92), summary.getValue("PRD-1005").row())
        summary.values.forEach {
            assertNull(it.lastCount)
            assertNull(it.adjustment)
        }
    }

    @Test
    fun sampleData_countToday_resetsBalance() {
        val count = StockCount(99, "PRD-1002", TODAY, t("10:00:00"), countedQty = 130, systemQty = 135)
        val day = kardex.day(product("PRD-1002"), TODAY, sample.lots, sample.counts + count)
        assertEquals(130, day.lastCount)
        assertEquals(-5, day.adjustment)
        assertEquals(130, day.finalStock)
        assertEquals(10, day.toProduce)
    }

    @Test
    fun sampleData_countSystemQtyIsYesterdayFinalAtInsertTime() {
        val byCode = sample.counts.associateBy { it.code }
        assertEquals(25, byCode.getValue("PRD-1002").systemQty)
        assertEquals(23, byCode.getValue("PRD-1002").countedQty)
        assertEquals(32, byCode.getValue("PRD-1004").systemQty)
        assertEquals(30, byCode.getValue("PRD-1004").countedQty)
    }

    @Test
    fun movements_haveRunningBalance() {
        val day = kardex.day(product("PRD-1001"), TODAY, sample.lots, sample.counts)
        assertEquals(listOf(MovementType.IN, MovementType.OUT), day.movements.map { it.type })
        assertEquals(listOf(280, -280), day.movements.map { it.signedQty })
        assertEquals(listOf(320, 40), day.movements.map { it.balance })
        assertEquals(listOf("L-0212-001", "L-0212-001"), day.movements.map { it.lotNumber })
    }

    @Test
    fun initialStock_carriesFinalStockAcrossDays() {
        val d1 = TODAY.minusDays(5)
        val d2 = TODAY.minusDays(3) // día con movimiento solo de otro producto
        val lots = listOf(
            lot(1, "PRD-1003", produced = 80, date = d1, time = "08:00:00", shipment = ship(70, d1, "09:00:00")),
            lot(2, "PRD-1001", date = d2),
        )
        // Camote: base 12 + 80 − 70 = 22, se arrastra a d2 y a hoy.
        assertEquals(22, kardex.day(product("PRD-1003"), d2, lots, emptyList()).initial)
        assertEquals(22, kardex.day(product("PRD-1003"), TODAY, lots, emptyList()).initial)
        // Sin movimientos antes de d1: stock base.
        assertEquals(12, kardex.day(product("PRD-1003"), d1, lots, emptyList()).initial)
    }

    @Test
    fun shipmentOnLaterDay_entersOnClosureDayAndLeavesOnShipmentDay() {
        val lots = listOf(lot(1, "PRD-1003", produced = 80, date = YESTERDAY, shipment = ship(80, TODAY, "07:00:00")))
        val yesterday = kardex.day(product("PRD-1003"), YESTERDAY, lots, emptyList())
        assertEquals(Row(12, 80, 0, 92, 90, 0), yesterday.row())
        val today = kardex.day(product("PRD-1003"), TODAY, lots, emptyList())
        assertEquals(Row(92, 0, 80, 12, 90, 78), today.row())
    }

    @Test
    fun countFollowedByIncomeSameDay_keepsAddingAfterCount() {
        val lots = listOf(lot(1, "PRD-1003", produced = 80, time = "08:00:00", shipment = ship(80, TODAY, "09:00:00")))
        val counts = listOf(StockCount(1, "PRD-1003", TODAY, t("07:00:00"), countedQty = 10, systemQty = 12))
        val day = kardex.day(product("PRD-1003"), TODAY, lots, counts)
        assertEquals(listOf(MovementType.COUNT, MovementType.IN, MovementType.OUT), day.movements.map { it.type })
        assertEquals(listOf(10, 90, 10), day.movements.map { it.balance })
        assertEquals(-2, day.adjustment)
        assertEquals(10, day.lastCount)
        assertEquals(10, day.finalStock)
        // Y el día siguiente arranca desde ahí.
        assertEquals(10, kardex.day(product("PRD-1003"), TODAY.plusDays(1), lots, counts).initial)
    }

    @Test
    fun sameTime_lotMovementsBeforeCounts() {
        val lots = listOf(lot(1, "PRD-1003", produced = 80, time = "10:00:00"))
        val counts = listOf(StockCount(1, "PRD-1003", TODAY, t("10:00:00"), countedQty = 90, systemQty = 92))
        val day = kardex.day(product("PRD-1003"), TODAY, lots, counts)
        assertEquals(listOf(MovementType.IN, MovementType.COUNT), day.movements.map { it.type })
        assertEquals(-2, day.adjustment)
        assertEquals(90, day.finalStock)
    }

    @Test
    fun severalCounts_sumAdjustmentsAndKeepLast() {
        val counts = listOf(
            StockCount(1, "PRD-1005", TODAY, t("08:00:00"), countedQty = 15, systemQty = 18),
            StockCount(2, "PRD-1005", TODAY, t("12:00:00"), countedQty = 20, systemQty = 15),
        )
        val day = kardex.day(product("PRD-1005"), TODAY, emptyList(), counts)
        assertEquals(20, day.lastCount)
        assertEquals(2, day.adjustment) // −3 + 5
        assertEquals(20, day.finalStock)
    }

    @Test
    fun toProduce_isNeverNegative() {
        val lots = listOf(lot(1, "PRD-1003", produced = 200))
        val day = kardex.day(product("PRD-1003"), TODAY, lots, emptyList())
        assertEquals(212, day.finalStock)
        assertEquals(0, day.toProduce)
    }
}
